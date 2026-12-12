package com.fady.fitness.desktop

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fady.fitness.shared.WorkoutLog

private val LoadBlue = Color(0xFF5AA2FF)

@Composable
internal fun ProgressScreen(
    logs: List<WorkoutLog>,
    ui: UiState,
    scroll: ScrollState,
    portrait: Boolean
) {
    // One dropdown entry per unique exercise, never per saved session.
    val exerciseNames = logs.sortedByDescending { it.date }.map { it.activity }.distinct()
    val selectedName = if (ui.progressSelected in exerciseNames) ui.progressSelected else exerciseNames.firstOrNull().orEmpty()
    var menuOpen by remember { mutableStateOf(false) }
    val series = logs.filter { it.activity == selectedName }.sortedBy { it.date }
    val latest = series.lastOrNull()
    val isStrength = latest?.let { it.sets > 0 } ?: false
    val chartHeight = if (portrait) 270.dp else 340.dp

    Column(
        Modifier.fillMaxSize().verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("EXERCISE PROGRESSION")
                Box(Modifier.fillMaxWidth()) {
                    GlowButton(
                        if (selectedName.isBlank()) "No saved exercises yet" else "$selectedName   ▾",
                        Modifier.fillMaxWidth(), primary = false
                    ) { if (exerciseNames.isNotEmpty()) menuOpen = true }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        modifier = Modifier.heightIn(max = 360.dp).background(MenuSurface)
                    ) {
                        exerciseNames.forEach { name ->
                            val count = logs.count { it.activity == name }
                            DropdownMenuItem(
                                text = {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(name, color = InkWhite)
                                        Text("  $count sessions", color = MutedText, fontSize = 11.sp)
                                    }
                                },
                                onClick = { ui.progressSelected = name; menuOpen = false }
                            )
                        }
                    }
                }
                Text(
                    "The dropdown contains one option per exercise, regardless of how many sessions you have recorded.",
                    color = MutedText, fontSize = 11.sp
                )
            }
        }

        if (series.isEmpty() || latest == null) {
            GlassPanel(Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                    Text("No saved training entries yet. Add sessions in the Training tab.", color = MutedText)
                }
            }
            return@Column
        }

        val dates = series.map { it.date }

        val metrics = buildList {
            add("SESSIONS" to series.size.toString())
            add("FIRST ENTRY" to formatDate(series.first().date))
            add("LATEST ENTRY" to formatDate(latest.date))
            if (isStrength) {
                add("LATEST LOAD" to "${formatNumber(latest.loadKg)} kg")
                add("BEST LOAD" to "${formatNumber(series.maxOf { it.loadKg })} kg")
            } else {
                add("LATEST DURATION" to "${latest.minutes} min")
            }
        }
        val perRow = if (portrait) 2 else metrics.size
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            metrics.chunked(perRow).forEach { rowItems ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    rowItems.forEach { (label, value) -> SummaryMetric(label, value, Modifier.weight(1f)) }
                    repeat(perRow - rowItems.size) { Box(Modifier.weight(1f)) }
                }
            }
        }

        if (isStrength) {
            val weightSeries = ChartSeries("Weight", "kg", LoadBlue, series.map { it.loadKg })
            val repsSeries = ChartSeries("Reps", "reps", AccentCyan, series.map { it.reps.toDouble() })
            GlassPanel(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Resistance progression · weight (left axis) and repetitions (right axis) by session date",
                        color = MutedText, fontSize = 12.sp
                    )
                    ChartLegend(weightSeries, repsSeries)
                    LineChart(dates, weightSeries, repsSeries, Modifier.fillMaxWidth().height(chartHeight), selectedName)
                }
            }
        } else {
            cardioSeries(series).chunked(if (portrait) 1 else 2).forEach { rowItems ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    rowItems.forEach { s ->
                        GlassPanel(Modifier.weight(1f)) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "${s.label.uppercase()} (${s.unit})",
                                    color = s.color, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp
                                )
                                LineChart(dates, s, null, Modifier.fillMaxWidth().height(if (portrait) 220.dp else 240.dp), selectedName)
                            }
                        }
                    }
                    if (rowItems.size == 1 && !portrait) Box(Modifier.weight(1f))
                }
            }
        }

        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionLabel("LATEST SESSION · ${selectedName.uppercase()}")
                Text(formatDate(latest.date), color = InkWhite, fontWeight = FontWeight.SemiBold)
                Text(
                    if (isStrength) "${formatNumber(latest.loadKg)} kg · ${latest.sets} sets · ${latest.reps} total reps"
                    else buildString {
                        append("${latest.minutes} minutes")
                        if (latest.distanceKm > 0) append(" · ${formatNumber(latest.distanceKm)} km")
                        if (cardioFieldsFor(latest.activity).pace) paceOf(latest.minutes, latest.distanceKm)?.let { append(" · ${formatPace(it)}") }
                        latest.speedKph?.let { append(" · ${formatNumber(it)} km/h") }
                        latest.inclinePercent?.let { append(" · ${formatNumber(it)}% incline") }
                        latest.resistanceLevel?.let { append(" · resistance ${formatNumber(it)}") }
                        latest.averageHeartRateBpm?.let { append(" · avg HR $it bpm") }
                    },
                    color = MutedText, fontSize = 12.sp
                )
            }
        }
    }
}

/** Builds only the variables this exercise actually has data for (pace is derived from duration and distance). */
private fun cardioSeries(series: List<WorkoutLog>): List<ChartSeries> {
    val fields = cardioFieldsFor(series.first().activity)
    val out = mutableListOf<ChartSeries>()
    out += ChartSeries("Duration", "min", AccentCyan, series.map { it.minutes.toDouble() })
    if (series.any { it.distanceKm > 0 }) {
        out += ChartSeries("Distance", "km", LoadBlue, series.map { if (it.distanceKm > 0) it.distanceKm else null })
    }
    if (fields.pace && series.any { paceOf(it.minutes, it.distanceKm) != null }) {
        out += ChartSeries("Pace", "min/km", Color(0xFF7FE6C8), series.map { paceOf(it.minutes, it.distanceKm) }) { formatPaceAxis(it) }
    }
    if (series.any { it.speedKph != null }) out += ChartSeries("Speed", "km/h", Color(0xFFA68BFF), series.map { it.speedKph })
    if (series.any { it.inclinePercent != null }) out += ChartSeries("Incline", "%", Color(0xFFFFB86B), series.map { it.inclinePercent })
    if (series.any { it.resistanceLevel != null }) out += ChartSeries("Resistance", "level", Color(0xFFFF7BA9), series.map { it.resistanceLevel })
    if (series.any { it.cadencePerMin != null }) out += ChartSeries("Rate", "/min", Color(0xFF9BD65A), series.map { it.cadencePerMin })
    if (series.any { it.averageHeartRateBpm != null }) {
        out += ChartSeries("Heart rate", "bpm", Color(0xFFFF8290), series.map { it.averageHeartRateBpm?.toDouble() })
    }
    return out
}

private fun formatPaceAxis(v: Double): String {
    val total = (v * 60.0).toInt()
    return "%d:%02d".format(total / 60, total % 60)
}

@Composable
private fun SummaryMetric(label: String, value: String, modifier: Modifier = Modifier) {
    GlassPanel(modifier) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(label, color = MutedText, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
            Text(value, color = InkWhite, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}
