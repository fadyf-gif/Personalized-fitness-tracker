package com.fady.fitness.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fady.fitness.shared.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
internal fun GoalsScreen(
    profile: FitnessProfile,
    logs: List<WorkoutLog>,
    foods: List<FoodEntry>,
    custom: List<ExerciseInfo>,
    form: GoalForm,
    scroll: ScrollState,
    portrait: Boolean,
    onSave: (FitnessProfile) -> Unit
) {
    val ctx = energyContext(profile)
    val mine = logs.filter { it.profileId == profile.id }
    val days = summarizeDays(profile, mine, foods, custom)
    val today = LocalDate.now().toEpochDay()
    val feedback = remember(profile, mine, foods, UnitPrefs.unit) { buildFeedback(profile, ctx, days, mine, today) }

    Column(Modifier.fillMaxSize().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (profile.goalWeightKg == null || ctx.bmr == null) GettingStarted(ctx.bmr != null, weighIns(profile).size, foods.any { it.profileId == profile.id })
        feedback?.let { FeedbackCard(it) }
        if (portrait) {
            PlanPanel(profile, ctx, form, onSave)
            WeekPanel(profile, ctx, days, today)
            MeasurementPanel(profile, form, onSave)
            GuidePanel()
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    PlanPanel(profile, ctx, form, onSave)
                    GuidePanel()
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    WeekPanel(profile, ctx, days, today)
                    MeasurementPanel(profile, form, onSave)
                }
            }
        }
    }
}

private fun buildFeedback(profile: FitnessProfile, ctx: EnergyContext, days: Map<Long, DaySummary>, logs: List<WorkoutLog>, today: Long): Feedback? {
    val plan = ctx.plan ?: return null
    val m = ctx.maintenance ?: return null
    val (up, tracked) = strengthTrend(logs, today)
    return evaluateProgress(
        FeedbackInputs(
            today = today,
            goalIsLoss = plan.kgToGo > 0,
            plannedDailyDeficit = plan.plannedDailyDeficit,
            dailyTarget = plan.dailyTarget,
            intakeFloor = plan.floor,
            currentWeightKg = ctx.weightKg,
            days = days,
            maintenance = m.maintenance,
            method = ctx.method,
            weights = weighIns(profile).map { epochDayOf(it.date) to it.weightKg },
            waists = (profile.measurements ?: emptyList()).mapNotNull { mm -> mm.waistCm?.let { epochDayOf(mm.date) to it } },
            strengthTrendUp = up,
            strengthTrendTracked = tracked,
            unit = UnitPrefs.unit
        )
    )
}

@Composable
private fun GettingStarted(profileComplete: Boolean, weighInCount: Int, hasFood: Boolean) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("GETTING STARTED")
            listOf(
                profileComplete to "Fill in age, sex, height and weight on the Profile tab — needed for your calorie estimates.",
                false to "Below, set a goal weight and a weekly rate (0.25–0.5 kg ≈ 0.5–1 lb per week is a sustainable start), then tap Save plan.",
                false to "Choose how exercise is counted. If unsure, keep \"Sedentary baseline + logged exercise\".",
                hasFood to "Log what you eat on the Food tab — even rough entries help.",
                (weighInCount >= 2) to "Weigh in a few times a week, ideally same time of day. Trends matter more than single days."
            ).forEachIndexed { i, (done, text) ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (done) "✓" else "${i + 1}", color = if (done) GoodGreen else AccentCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(text, color = if (done) MutedText else InkWhite, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun FeedbackCard(f: Feedback) {
    val color = when (f.status) {
        ProgressStatus.ON_TRACK -> GoodGreen
        ProgressStatus.SLOWER -> AccentCyan
        ProgressStatus.INSUFFICIENT -> MutedText
        ProgressStatus.NEEDS_ATTENTION -> AmberSoft
    }
    AnimatedVisibility(true, enter = fadeIn() + slideInVertically { -it / 3 }) {
        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        f.status.label.uppercase(), color = Color(0xFF06111D), fontSize = 10.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(color).padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                    if (f.celebrate) Text("★", color = GoldPill, fontSize = 16.sp)
                }
                Text(f.headline, color = InkWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                f.details.forEach { Text("• $it", color = MutedText, fontSize = 12.sp) }
            }
        }
    }
}

@Composable
private fun PlanPanel(profile: FitnessProfile, ctx: EnergyContext, form: GoalForm, onSave: (FitnessProfile) -> Unit) {
    // When the display unit changes, an untouched goal box re-opens in the new unit (stored kg unchanged).
    androidx.compose.runtime.LaunchedEffect(UnitPrefs.unit) {
        val o = form.goalOriginalKg
        if (o != null && form.goalUnit != UnitPrefs.unit && form.goalWeight == weightEditText(o, form.goalUnit)) {
            form.goalWeight = weightEditText(o, UnitPrefs.unit); form.goalUnit = UnitPrefs.unit
        }
        if (form.weighIn.isBlank()) form.weighInUnit = UnitPrefs.unit
    }
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("YOUR PLAN")
            UnitPreferenceSelector()
            WeightField(
                form.goalWeight, form.goalUnit, { form.goalWeight = it }, { form.goalUnit = it }, "Goal weight", Modifier.fillMaxWidth(),
                supporting = "Current: ${fmtWeight(ctx.weightKg)}"
            )
            Text("PLANNED RATE (${UnitPrefs.unit.symbol.uppercase()} PER WEEK)", color = MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // Rates are kg values underneath; labels follow the display unit.
                listOf("0.25", "0.5", "0.75", "1").forEach { r ->
                    SelectChip(fmtWeight(r.toDouble(), 2), form.weeklyRate == r || form.weeklyRate == formatNumber(r.toDouble())) { form.weeklyRate = r }
                }
            }
            Text("ACTIVITY LEVEL", color = MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ActivityLevel.entries.forEach { l -> SelectChip(l.label, form.activity == l.name) { form.activity = l.name } }
            }
            Text(ActivityLevel.of(form.activity).description, color = MutedText, fontSize = 10.sp)
            Text("HOW EXERCISE IS COUNTED", color = MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            EnergyMethod.entries.forEach { mth ->
                SelectChip(mth.label, form.method == mth.name, Modifier.fillMaxWidth()) { form.method = mth.name }
            }
            Text(
                if (form.method == EnergyMethod.BASELINE_PLUS_EXERCISE.name)
                    "Maintenance = BMR × 1.2. Each logged workout adds its NET calories (above resting) to expenditure. Activity level is not used, so nothing is counted twice."
                else "Maintenance = BMR × activity factor${if ((profile.averageDailyActiveCalories ?: 0) > 0) " (or BMR + your wearable's active calories)" else ""}. Logged workouts are already part of this and are shown for information only.",
                color = MutedText, fontSize = 11.sp
            )
            GlowButton("Save plan", Modifier.fillMaxWidth()) {
                // Converted to kg on save; kg is what the profile stores.
                val gw = WeightInput(form.goalWeight, form.goalUnit, form.goalOriginalKg).toKgOrNull()
                val rate = form.weeklyRate.toDoubleOrNull()
                when {
                    form.goalWeight.isNotBlank() && (gw == null || gw !in 30.0..350.0) -> form.status = "Enter a goal weight between ${weightRangeMessage(30.0, 350.0, form.goalUnit)}."
                    rate == null || rate !in 0.0..1.0 -> form.status = "Choose a weekly rate up to ${fmtWeight(1.0, 2)}."
                    else -> {
                        onSave(profile.copy(goalWeightKg = gw, weeklyGoalKg = rate, activityLevel = form.activity, energyMethod = form.method))
                        form.goalOriginalKg = gw
                        form.status = "Plan saved."
                    }
                }
            }
            if (form.status.isNotBlank()) Text(form.status, color = MutedText, fontSize = 11.sp)

            val plan = ctx.plan; val m = ctx.maintenance
            if (plan == null || m == null || ctx.bmr == null) {
                Text("Add age, sex (Male/Female), height and weight in Profile to calculate BMR and targets.", color = AmberSoft, fontSize = 12.sp)
                return@Column
            }
            val tdee = (ctx.bmr * ctx.level.factor).toInt()
            TileGrid(
                listOf(
                    { mod -> MetricTile("BMR", "${ctx.bmr} kcal", "Mifflin–St Jeor", modifier = mod) },
                    { mod -> MetricTile("TDEE (ACTIVITY)", "$tdee kcal", "BMR × ${ctx.level.factor}", modifier = mod) },
                    { mod -> MetricTile("MAINTENANCE USED", "${m.maintenance} kcal", m.basis, modifier = mod) },
                    { mod -> MetricTile("DAILY TARGET", "${plan.dailyTarget} kcal", "Recommended intake", color = AccentCyan, modifier = mod) },
                    { mod -> MetricTile("DAILY DEFICIT", "${plan.plannedDailyDeficit} kcal", "${fmtWeight(plan.weeklyLossKg, 2)}/week (${formatNumber(plan.weeklyLossKg)} kg × 7,700 ÷ 7)", modifier = mod) },
                    { mod ->
                        MetricTile(
                            "TIME TO GOAL", plan.daysToGoal?.let { "~${(it / 7.0).let { w -> Math.round(w * 10) / 10.0 }} weeks" } ?: "—",
                            plan.daysToGoal?.let { "around ${LocalDate.now().plusDays(it.toLong()).format(DateTimeFormatter.ofPattern("MMM d, yyyy"))} (approx.)" } ?: "Set a goal below your current weight",
                            modifier = mod
                        )
                    }
                ), 2
            )
            plan.notes.forEach { Text("• $it", color = AmberSoft, fontSize = 11.sp) }
        }
    }
}

@Composable
private fun WeekPanel(profile: FitnessProfile, ctx: EnergyContext, days: Map<Long, DaySummary>, today: Long) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("THIS WEEK (LAST 7 DAYS)")
            val m = ctx.maintenance
            if (m == null) { Text("Complete your profile to see your weekly balance.", color = MutedText, fontSize = 12.sp); return@Column }
            val week = (today - 6..today).mapNotNull { days[it] }
            val foodDays = week.filter { it.intake != null }
            val consumed = foodDays.sumOf { it.intake!! }
            val exercise = CalorieRange.sum(week.map { it.exerciseNet })
            val balances = foodDays.map { dayBalance(it.intake!!, m.maintenance, ctx.method, it.exerciseNet) }
            val cumulative = CalorieRange.sum(balances.map { it.deficit })
            TileGrid(
                listOf(
                    { mod -> MetricTile("CONSUMED", "$consumed kcal", "${foodDays.size} of 7 days logged", modifier = mod) },
                    { mod -> MetricTile("MAINTENANCE", "${m.maintenance * foodDays.size} kcal", "${m.maintenance} × logged days", modifier = mod) },
                    { mod ->
                        MetricTile("EXERCISE (NET)", if (exercise == CalorieRange.ZERO) "—" else exercise.label(),
                            if (ctx.method == EnergyMethod.ACTIVITY_TDEE) "Info only (already in TDEE)" else "Counted in expenditure", modifier = mod)
                    },
                    { mod ->
                        MetricTile("CUMULATIVE BALANCE", if (foodDays.isEmpty()) "—" else "${signedRange(cumulative)} kcal",
                            if (foodDays.isEmpty()) "Log food to see this" else "≈ ${fmtWeight(kgFromDeficit(cumulative.mid.toDouble()), 2)} (planning estimate)",
                            color = if (cumulative.mid >= 0) GoodGreen else AmberSoft, modifier = mod)
                    }
                ), 2
            )
            Text("Unlogged days are left out rather than assumed, so the weekly balance reflects only what you recorded.", color = MutedText, fontSize = 10.sp)

            val start = weighIns(profile).firstOrNull()?.weightKg ?: profile.weightKg
            val goal = profile.goalWeightKg
            if (goal != null && start > goal) {
                val lost = (start - ctx.weightKg).coerceAtLeast(0.0)
                val total = start - goal
                Text("PROGRESS TOWARD GOAL", color = MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                ProgressBar((lost / total).toFloat(), GoodGreen)
                Text("${fmtWeight(profile, lost)} of ${fmtWeight(profile, total)} · start ${fmtWeight(profile, start)} → goal ${fmtWeight(profile, goal)}", color = InkWhite, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun MeasurementPanel(profile: FitnessProfile, form: GoalForm, onSave: (FitnessProfile) -> Unit) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("WEIGH-IN & BODY MEASUREMENTS")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                WeightField(form.weighIn, form.weighInUnit, { form.weighIn = it }, { form.weighInUnit = it }, "Today's weight", Modifier.weight(1f))
                GlowButton("Log", primary = false) {
                    val v = WeightInput(form.weighIn, form.weighInUnit).toKgOrNull()
                    if (v == null || v !in 25.0..350.0) { form.status = "Enter a body weight between ${weightRangeMessage(25.0, 350.0, form.weighInUnit)}."; return@GlowButton }
                    val today = LocalDate.now().toEpochDay()
                    val history = (profile.weightHistory ?: emptyList()).filterNot { epochDayOf(it.date) == today } + WeightEntry(System.currentTimeMillis(), v)
                    onSave(profile.copy(weightKg = v, weightHistory = history.sortedBy { it.date }))
                    form.weighIn = ""; form.status = "Weigh-in saved. Calorie estimates for new activity now use ${fmtWeight(profile, v)}."
                }
            }
            Text("Measurements in cm — all optional", color = MutedText, fontSize = 10.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NeonField(form.waist, { form.waist = it.filter { c -> c.isDigit() || c == '.' } }, "Waist", Modifier.weight(1f))
                NeonField(form.hip, { form.hip = it.filter { c -> c.isDigit() || c == '.' } }, "Hips", Modifier.weight(1f))
                NeonField(form.chest, { form.chest = it.filter { c -> c.isDigit() || c == '.' } }, "Chest", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NeonField(form.arm, { form.arm = it.filter { c -> c.isDigit() || c == '.' } }, "Arm", Modifier.weight(1f))
                NeonField(form.thigh, { form.thigh = it.filter { c -> c.isDigit() || c == '.' } }, "Thigh", Modifier.weight(1f))
                GlowButton("Save", primary = false, modifier = Modifier.weight(1f)) {
                    val raw = listOf(form.waist, form.hip, form.chest, form.arm, form.thigh)
                    val vals = raw.map { it.toDoubleOrNull() }
                    if (raw.all { it.isBlank() } || raw.indices.any { raw[it].isNotBlank() && (vals[it] == null || vals[it]!! !in 10.0..300.0) }) {
                        form.status = "Enter at least one measurement between 10 and 300 cm."; return@GlowButton
                    }
                    val mm = BodyMeasurement(System.currentTimeMillis(), vals[0], vals[1], vals[2], vals[3], vals[4])
                    val today = LocalDate.now().toEpochDay()
                    onSave(profile.copy(measurements = (profile.measurements ?: emptyList()).filterNot { epochDayOf(it.date) == today } + mm))
                    form.waist = ""; form.hip = ""; form.chest = ""; form.arm = ""; form.thigh = ""
                    form.status = "Measurements saved."
                }
            }
            if (form.status.isNotBlank()) Text(form.status, color = MutedText, fontSize = 11.sp)
            val recentW = weighIns(profile).takeLast(5).reversed()
            if (recentW.isNotEmpty()) {
                Text("RECENT WEIGH-INS", color = MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                recentW.forEach { w ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(formatDate(w.date), color = InkWhite, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Text(fmtWeight(profile, w.weightKg), color = AccentCyan, fontSize = 12.sp)
                        Text("  ✕", color = DangerSoft, fontSize = 12.sp, modifier = Modifier.clickable {
                            onSave(profile.copy(weightHistory = (profile.weightHistory ?: emptyList()) - w))
                        })
                    }
                }
            }
            val recentM = (profile.measurements ?: emptyList()).sortedBy { it.date }.takeLast(4).reversed()
            recentM.forEach { mm ->
                Row(Modifier.fillMaxWidth()) {
                    Text(formatDate(mm.date), color = InkWhite, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Text(listOfNotNull(mm.waistCm?.let { "waist ${formatNumber(it)}" }, mm.hipCm?.let { "hips ${formatNumber(it)}" },
                        mm.chestCm?.let { "chest ${formatNumber(it)}" }, mm.armCm?.let { "arm ${formatNumber(it)}" }, mm.thighCm?.let { "thigh ${formatNumber(it)}" }
                    ).joinToString(" · ") + " cm", color = AccentCyan, fontSize = 11.sp)
                    Text("  ✕", color = DangerSoft, fontSize = 12.sp, modifier = Modifier.clickable {
                        onSave(profile.copy(measurements = (profile.measurements ?: emptyList()) - mm))
                    })
                }
            }
            Text("Progress photos can be added from the Profile tab. Measurements, strength and photos help show changes the scale can miss.", color = MutedText, fontSize = 10.sp)
        }
    }
}

@Composable
private fun GuidePanel() {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("HOW THE NUMBERS FIT TOGETHER")
            listOf("1 lb" to "3,500 kcal", "2 lb" to "7,000 kcal", "1 kg" to "7,700 kcal", "5 kg" to "38,500 kcal").forEach { (w, k) ->
                Row(Modifier.fillMaxWidth()) {
                    Text(w, color = InkWhite, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Text("≈ $k cumulative deficit", color = AccentCyan, fontSize = 12.sp)
                }
            }
            listOf(
                "The 7,700 kcal/kg rule is a planning approximation, not a guaranteed conversion. Real loss usually slows over time because a smaller body uses less energy and the body adapts (metabolic adaptation).",
                "Day-to-day scale changes are mostly water — salt, carbohydrate, hormones and a hard workout can shift it by 1–2 kg (about 2–4 lbs). Look at the trend over several weeks.",
                "Food intake is usually the biggest lever. Activity helps health, fitness and muscle retention; it is not something to 'earn' food with, and extra exercise to cancel out eating isn't recommended.",
                "Your daily target is not raised when you exercise. Exercise calories are estimates with real uncertainty, so eating them all back can erase the deficit. If you feel unusually hungry or tired, a slower rate is a sensible choice.",
                "Strength training while losing weight helps preserve muscle. Body composition can change even when weight barely moves — that's why the app also tracks waist, strength and consistency.",
                "The app's minimum target (1,200 kcal women / 1,500 kcal men) is a common general guide, not medical advice. For medical conditions, pregnancy or a history of disordered eating, follow your clinician's guidance."
            ).forEach { Text("• $it", color = MutedText, fontSize = 12.sp) }
        }
    }
}
