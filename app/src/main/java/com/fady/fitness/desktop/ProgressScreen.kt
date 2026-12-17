package com.fady.fitness.desktop

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fady.fitness.shared.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

private val LoadBlue = Color(0xFF5AA2FF)
private val BurnOrange = Color(0xFFFFA45B)
private val FoodPink = Color(0xFFFF7BA9)
private val WeightGreen = Color(0xFF7FE6C8)
private val VolumePurple = Color(0xFFA68BFF)

private val ranges = linkedMapOf("7D" to 7L, "30D" to 30L, "90D" to 90L, "1Y" to 365L, "All" to null)
private val buckets = listOf("Daily", "Weekly", "Monthly")

private fun bucketStart(day: Long, bucket: String): Long {
    val d = LocalDate.ofEpochDay(day)
    return when (bucket) {
        "Weekly" -> d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()
        "Monthly" -> d.withDayOfMonth(1).toEpochDay()
        else -> day
    }
}

/** One plotted series: x = bucket start day, y + optional band. Only buckets that have data appear. */
private class Plot(val days: List<Long>, val values: List<Double>, val low: List<Double>? = null, val high: List<Double>? = null)

private fun <T> plotOf(items: List<Pair<Long, T>>, bucket: String, agg: (List<T>) -> Double?): Plot {
    val grouped = items.groupBy { bucketStart(it.first, bucket) }.toSortedMap()
    val keys = mutableListOf<Long>(); val vals = mutableListOf<Double>()
    grouped.forEach { (k, v) -> agg(v.map { it.second })?.let { keys += k; vals += it } }
    return Plot(keys, vals)
}

private fun rangePlot(items: List<Pair<Long, CalorieRange>>, bucket: String): Plot {
    val grouped = items.groupBy { bucketStart(it.first, bucket) }.toSortedMap()
    val sums = grouped.mapValues { (_, v) -> CalorieRange.sum(v.map { it.second }) }
    return Plot(sums.keys.toList(), sums.values.map { it.mid.toDouble() }, sums.values.map { it.low.toDouble() }, sums.values.map { it.high.toDouble() })
}

private fun movingAverage(v: List<Double>, window: Int = 5): List<Double?> =
    if (v.size < window) v.map { null } else v.indices.map { i -> if (i < window - 1) null else v.subList(i - window + 1, i + 1).average() }

@Composable
internal fun ProgressScreen(
    profile: FitnessProfile,
    logs: List<WorkoutLog>,
    foods: List<FoodEntry>,
    custom: List<ExerciseInfo>,
    ui: UiState,
    scroll: ScrollState,
    portrait: Boolean
) {
    val today = LocalDate.now().toEpochDay()
    val from = ranges[ui.progressRange]?.let { today - it + 1 } ?: Long.MIN_VALUE
    val bucket = ui.progressBucket
    val mine = logs.filter { it.profileId == profile.id }
    val myFood = foods.filter { it.profileId == profile.id }
    val allDays = remember(profile, mine, myFood) { summarizeDays(profile, mine, myFood, custom) }
    val days = allDays.filterKeys { it in from..today }.toSortedMap()
    val ctx = energyContext(profile)
    val unit = weightUnit(profile)
    val chartH = if (portrait) 210.dp else 240.dp
    val per = if (portrait) 1 else 2
    val bucketWord = when (bucket) { "Weekly" -> "per week"; "Monthly" -> "per month"; else -> "per day" }

    Column(Modifier.fillMaxSize().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("TIME RANGE")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ranges.keys.forEach { r -> SelectChip(r, ui.progressRange == r) { ui.progressRange = r } }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    buckets.forEach { b -> SelectChip(b, bucket == b) { ui.progressBucket = b } }
                }
                Text("Each graph shows one measurement against time. Only graphs with recorded data are shown; days without records are left out, not treated as zero.", color = MutedText, fontSize = 11.sp)
            }
        }

        BurnSummary(allDays, today, portrait)

        val graphs = mutableListOf<@Composable (Modifier) -> Unit>()
        fun add(title: String, note: String, plot: Plot, series: (List<Long>) -> ChartSeries) {
            if (plot.days.isEmpty()) return
            graphs += { mod ->
                GlassPanel(mod) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val s = series(plot.days)
                        Text(title, color = s.color, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        if (note.isNotBlank()) Text(note, color = MutedText, fontSize = 10.sp)
                        LineChart(plot.days.map { startOfDay(it) }, s, null, Modifier.fillMaxWidth().height(chartH), title + bucket + ui.progressRange)
                    }
                }
            }
        }

        // 1. Body weight
        val w = weighIns(profile).map { epochDayOf(it.date) to showWeight(profile, it.weightKg) }.filter { it.first in from..today }
        val wp = plotOf(w, bucket) { it.average() }
        add("BODY WEIGHT ($unit)", if (wp.values.size >= 5) "Dashed line = 5-point moving average (smoothed, not a measurement)." else "", wp) {
            ChartSeries("Weight", unit, WeightGreen, wp.values, trend = movingAverage(wp.values))
        }
        // 2. Calories consumed
        val food = days.values.filter { it.intake != null }.map { it.epochDay to it.intake!!.toDouble() }
        val fp = plotOf(food, bucket) { it.average() }
        add("CALORIES CONSUMED (kcal/day)", if (bucket == "Daily") "" else "Average of logged days in each ${bucket.lowercase().removeSuffix("ly")}.", fp) {
            ChartSeries("Consumed", "kcal/day", FoodPink, fp.values, formatter = { v -> v.toInt().toString() }, bars = true)
        }
        // 3. Exercise calories (range)
        val burn = days.values.filter { it.exerciseGross.high > 0 }.map { it.epochDay to it.exerciseGross }
        val bp = rangePlot(burn, bucket)
        add("EXERCISE CALORIES BURNED (kcal $bucketWord, gross)", "Shaded band = estimated range; line = middle of the range.", bp) {
            ChartSeries("Burned", "kcal", BurnOrange, bp.values, { v -> v.toInt().toString() }, bp.low, bp.high)
        }
        // 4. Deficit / surplus
        ctx.maintenance?.let { m ->
            val bal = days.values.filter { it.intake != null }.map { it.epochDay to dayBalance(it.intake!!, m.maintenance, ctx.method, it.exerciseNet).deficit }
            val dp = rangePlot(bal, bucket)
            add("ESTIMATED DEFICIT (+) / SURPLUS (−) (kcal $bucketWord)", "Logged food days only. ${ctx.method.label}.", dp) {
                ChartSeries("Deficit", "kcal", GoodGreen, dp.values, { v -> v.toInt().toString() }, dp.low, dp.high, bars = true)
            }
        }
        // 5. Duration
        val dur = days.values.filter { it.minutes > 0 }.map { it.epochDay to it.minutes }
        val durP = plotOf(dur, bucket) { it.sum() }
        add("WORKOUT DURATION (min $bucketWord)", "Resistance time is estimated from sets × (work + rest) when not entered.", durP) {
            ChartSeries("Duration", "min", AccentCyan, durP.values, { v -> v.toInt().toString() }, bars = true)
        }
        // 6. Frequency
        val freq = days.values.filter { it.sessions > 0 }.map { it.epochDay to it.sessions.toDouble() }
        val frP = plotOf(freq, bucket) { it.sum() }
        add("WORKOUT FREQUENCY (sessions $bucketWord)", "A day's resistance exercises count as one session; each duration activity counts separately.", frP) {
            ChartSeries("Sessions", "sessions", LoadBlue, frP.values, { v -> formatNumber(v) }, bars = true)
        }
        // 7. Volume
        val vol = days.values.filter { it.volumeKg > 0 }.map { it.epochDay to showWeight(profile, it.volumeKg) }
        val vP = plotOf(vol, bucket) { it.sum() }
        add("TRAINING VOLUME ($unit $bucketWord)", "Volume = load × reps summed over externally loaded sets (bodyweight-only sets excluded).", vP) {
            ChartSeries("Volume", unit, VolumePurple, vP.values, { v -> v.toInt().toString() }, bars = true)
        }
        // 9. Distance
        val dist = days.values.filter { it.distanceKm > 0 }.map { it.epochDay to (if (unit == "lb") kmToMiles(it.distanceKm) else it.distanceKm) }
        val distP = plotOf(dist, bucket) { it.sum() }
        val dUnit = if (unit == "lb") "mi" else "km"
        add("DISTANCE ($dUnit $bucketWord)", "", distP) { ChartSeries("Distance", dUnit, WeightGreen, distP.values, bars = true) }
        // 10. Sets and reps — separate graphs
        val setsP = plotOf(days.values.filter { it.sets > 0 }.map { it.epochDay to it.sets.toDouble() }, bucket) { it.sum() }
        add("SETS ($bucketWord)", "All resistance exercises.", setsP) { ChartSeries("Sets", "sets", AccentCyan, setsP.values, { v -> v.toInt().toString() }, bars = true) }
        val repsP = plotOf(days.values.filter { it.reps > 0 }.map { it.epochDay to it.reps.toDouble() }, bucket) { it.sum() }
        add("REPETITIONS ($bucketWord)", "Includes seconds for timed holds.", repsP) { ChartSeries("Reps", "reps", LoadBlue, repsP.values, { v -> v.toInt().toString() }, bars = true) }
        // 11. Waist
        val waist = (profile.measurements ?: emptyList()).mapNotNull { m -> m.waistCm?.let { epochDayOf(m.date) to (if (unit == "lb") cmToIn(it) else it) } }.filter { it.first in from..today }
        val wtP = plotOf(waist, bucket) { it.average() }
        val lUnit = if (unit == "lb") "in" else "cm"
        add("WAIST ($lUnit)", "", wtP) { ChartSeries("Waist", lUnit, FoodPink, wtP.values) }

        if (graphs.isEmpty()) {
            GlassPanel(Modifier.fillMaxWidth()) {
                Text("No records in this range yet. Log training, food or a weigh-in to see graphs.", color = MutedText, modifier = Modifier.padding(30.dp))
            }
        }
        graphs.chunked(per).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { it(Modifier.weight(1f)) }
                if (row.size < per) Box(Modifier.weight(1f))
            }
        }

        ExerciseProgress(profile, mine.filter { epochDayOf(it.date) in from..today }, custom, ui, portrait, chartH)
    }
}

@Composable
private fun BurnSummary(days: Map<Long, DaySummary>, today: Long, portrait: Boolean) {
    val weekStart = bucketStart(today, "Weekly")
    val monthStart = bucketStart(today, "Monthly")
    fun sum(from: Long) = days.filterKeys { it in from..today }.values.let { v -> CalorieRange.sum(v.map { it.exerciseGross }) to v.sumOf { it.minutes } }
    val (d, dm) = sum(today); val (w, wm) = sum(weekStart); val (m, mm) = sum(monthStart)
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("ESTIMATED EXERCISE CALORIES")
            TileGrid(
                listOf(
                    { mod -> MetricTile("TODAY", if (d == CalorieRange.ZERO) "—" else d.label(), "${dm.toInt()} min", modifier = mod) },
                    { mod -> MetricTile("THIS WEEK", if (w == CalorieRange.ZERO) "—" else w.label(), "${wm.toInt()} min since Monday", modifier = mod) },
                    { mod -> MetricTile("THIS MONTH", if (m == CalorieRange.ZERO) "—" else m.label(), "${mm.toInt()} min", modifier = mod) }
                ), if (portrait) 1 else 3
            )
            Text(
                "Gross estimates (including resting energy) from Compendium MET values and your body weight on each day. Ranges reflect individual variation; resistance sessions carry wider ranges. See the methodology note in the app's docs.",
                color = MutedText, fontSize = 10.sp
            )
        }
    }
}

/** Exercise-specific graphs — each variable on its own chart so different exercises/units are never mixed. */
@Composable
private fun ExerciseProgress(profile: FitnessProfile, logs: List<WorkoutLog>, custom: List<ExerciseInfo>, ui: UiState, portrait: Boolean, chartH: androidx.compose.ui.unit.Dp) {
    val names = logs.sortedByDescending { it.date }.map { canonicalName(it.activity, custom) }.distinct()
    val selectedName = if (ui.progressSelected in names) ui.progressSelected else names.firstOrNull().orEmpty()
    var menuOpen by remember { mutableStateOf(false) }
    val series = logs.filter { canonicalName(it.activity, custom) == selectedName }.sortedBy { it.date }
    val latest = series.lastOrNull()
    val isStrength = latest?.let { it.sets > 0 } ?: false
    val unit = weightUnit(profile)

    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("EXERCISE-SPECIFIC PROGRESSION")
            Box(Modifier.fillMaxWidth()) {
                GlowButton(if (selectedName.isBlank()) "No saved exercises in this range" else "$selectedName   ▾", Modifier.fillMaxWidth(), primary = false) {
                    if (names.isNotEmpty()) menuOpen = true
                }
                DropdownMenu(menuOpen, { menuOpen = false }, Modifier.heightIn(max = 360.dp).background(MenuSurface)) {
                    names.forEach { name ->
                        DropdownMenuItem(
                            text = {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(name, color = InkWhite)
                                    Text("  ${logs.count { canonicalName(it.activity, custom) == name }} sessions", color = MutedText, fontSize = 11.sp)
                                }
                            },
                            onClick = { ui.progressSelected = name; menuOpen = false }
                        )
                    }
                }
            }
            Text("Strength graphs are per exercise so different lifts are never compared on one scale.", color = MutedText, fontSize = 10.sp)
        }
    }
    if (series.isEmpty() || latest == null) return
    val dates = series.map { it.date }
    val charts = mutableListOf<Pair<String, ChartSeries>>()
    if (isStrength) {
        val e1rm = series.map { l -> epley1Rm(l.loadKg, l.repsPerSet.maxOrNull() ?: (l.reps / l.sets.coerceAtLeast(1)))?.let { showWeight(profile, it) } }
        if (e1rm.any { it != null } && series.any { it.loadKg > 0 } && ExerciseLibrary.find(selectedName, custom)?.measure != "seconds")
            charts += "ESTIMATED 1-REP MAX ($unit) · Epley, best set" to ChartSeries("e1RM", unit, GoldPill, e1rm, trend = movingAverage(e1rm.filterNotNull()).let { if (e1rm.all { it != null }) it else null })
        if (series.any { it.loadKg > 0 }) charts += "LOAD ($unit)" to ChartSeries("Load", unit, LoadBlue, series.map { showWeight(profile, it.loadKg) })
        charts += "TOTAL REPS PER SESSION" to ChartSeries("Reps", if (ExerciseLibrary.find(selectedName, custom)?.measure == "seconds") "s" else "reps", AccentCyan, series.map { it.reps.toDouble() })
        charts += "SETS PER SESSION" to ChartSeries("Sets", "sets", VolumePurple, series.map { it.sets.toDouble() }, bars = true)
        if (series.any { volumeKg(it) > 0 }) charts += "VOLUME PER SESSION ($unit)" to ChartSeries("Volume", unit, VolumePurple, series.map { showWeight(profile, volumeKg(it)) }, bars = true)
    } else {
        charts += "DURATION (min)" to ChartSeries("Duration", "min", AccentCyan, series.map { it.minutes.toDouble() })
        val est = series.map { estimateCardioLog(it, profile, custom) }
        if (est.any { it != null }) charts += "ESTIMATED CALORIES (kcal, gross range)" to ChartSeries(
            "Calories", "kcal", BurnOrange, est.map { it?.gross?.mid?.toDouble() }, { v -> v.toInt().toString() },
            est.map { it?.gross?.low?.toDouble() }, est.map { it?.gross?.high?.toDouble() }
        )
        if (series.any { it.distanceKm > 0 }) charts += "DISTANCE (km)" to ChartSeries("Distance", "km", LoadBlue, series.map { it.distanceKm.takeIf { d -> d > 0 } })
        if (cardioFieldsFor(latest.activity).pace && series.any { paceOf(it.minutes, it.distanceKm) != null })
            charts += "PACE (min/km)" to ChartSeries("Pace", "min/km", WeightGreen, series.map { paceOf(it.minutes, it.distanceKm) }, formatter = { v -> "%d:%02d".format((v * 60).toInt() / 60, (v * 60).toInt() % 60) })
        if (series.any { it.speedKph != null }) charts += "SPEED (km/h)" to ChartSeries("Speed", "km/h", VolumePurple, series.map { it.speedKph })
        if (series.any { it.inclinePercent != null }) charts += "INCLINE (%)" to ChartSeries("Incline", "%", AmberSoft, series.map { it.inclinePercent })
        if (series.any { it.resistanceLevel != null }) charts += "RESISTANCE (level)" to ChartSeries("Resistance", "level", FoodPink, series.map { it.resistanceLevel })
        if (series.any { it.cadencePerMin != null }) charts += "RATE (/min)" to ChartSeries("Rate", "/min", GoodGreen, series.map { it.cadencePerMin })
        if (series.any { it.averageHeartRateBpm != null }) charts += "HEART RATE (bpm)" to ChartSeries("Heart rate", "bpm", DangerSoft, series.map { it.averageHeartRateBpm?.toDouble() })
    }
    val per = if (portrait) 1 else 2
    charts.chunked(per).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            row.forEach { (title, s) ->
                GlassPanel(Modifier.weight(1f)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(title, color = s.color, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        if (s.trend != null) Text("Dashed line = moving average (smoothed).", color = MutedText, fontSize = 10.sp)
                        LineChart(dates, s, null, Modifier.fillMaxWidth().height(chartH), selectedName + title)
                    }
                }
            }
            if (row.size < per) Box(Modifier.weight(1f))
        }
    }
}
