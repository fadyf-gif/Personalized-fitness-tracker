package com.fady.fitness.desktop

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
internal fun FoodScreen(
    profile: FitnessProfile,
    foods: List<FoodEntry>,
    savedFoods: List<SavedFood>,
    savedMeals: List<SavedMeal>,
    logs: List<WorkoutLog>,
    custom: List<ExerciseInfo>,
    ui: UiState,
    scroll: ScrollState,
    portrait: Boolean,
    onFoods: (List<FoodEntry>) -> Unit,
    onSavedFoods: (List<SavedFood>) -> Unit,
    onSavedMeals: (List<SavedMeal>) -> Unit
) {
    val mine = foods.filter { it.profileId == profile.id }
    val day = ui.foodDay
    val ctx = energyContext(profile)
    val summaries = summarizeDays(profile, logs, mine, custom)
    val form = ui.foodForm

    Column(Modifier.fillMaxSize().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        DayPicker(day) { ui.foodDay = it }
        Dashboard(profile, ctx, intakeForDay(mine, day), summaries[day])
        if (portrait) {
            AddFoodPanel(profile, form, day, mine, savedFoods, onFoods, onSavedFoods)
            DayEntries(form, mine.filter { it.epochDay == day }, mine, onFoods)
            SavedMealsPanel(profile, form, day, mine, savedMeals, onFoods, onSavedMeals)
            WeekHistory(mine, ctx, day) { ui.foodDay = it }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    AddFoodPanel(profile, form, day, mine, savedFoods, onFoods, onSavedFoods)
                    SavedMealsPanel(profile, form, day, mine, savedMeals, onFoods, onSavedMeals)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    DayEntries(form, mine.filter { it.epochDay == day }, mine, onFoods)
                    WeekHistory(mine, ctx, day) { ui.foodDay = it }
                }
            }
        }
    }
}

@Composable
private fun DayPicker(day: Long, onDay: (Long) -> Unit) {
    val today = LocalDate.now().toEpochDay()
    val label = when (day) {
        today -> "Today"
        today - 1 -> "Yesterday"
        else -> LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy"))
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GlowButton("‹", primary = false) { onDay(day - 1) }
        Text(label, color = InkWhite, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
        if (day != today) GlowButton("Today", primary = false) { onDay(today) }
        GlowButton("›", primary = false) { if (day < today) onDay(day + 1) }
    }
}

@Composable
private fun Dashboard(profile: FitnessProfile, ctx: EnergyContext, intake: DayIntake, summary: DaySummary?) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("DAILY CALORIE BALANCE")
            val plan = ctx.plan
            val m = ctx.maintenance
            if (plan == null || m == null) {
                Text("Add age, sex, height and weight in Profile to see your calorie target and balance. Food logging still works without them.", color = MutedText, fontSize = 12.sp)
                Text("Consumed: ${intake.calories} kcal", color = InkWhite, fontWeight = FontWeight.Bold)
                return@Column
            }
            val exNet = summary?.exerciseNet ?: CalorieRange.ZERO
            val bal = dayBalance(intake.calories, m.maintenance, ctx.method, exNet)
            val remaining = plan.dailyTarget - intake.calories
            val logged = intake.entries > 0
            val (statusColor, statusText) = when {
                !logged -> MutedText to "Nothing logged yet for this day."
                intake.calories > m.maintenance + bal.exerciseCredited.mid -> AmberSoft to "Above estimated expenditure — a surplus for this day."
                intake.calories > plan.dailyTarget -> AmberSoft to "Over target but still below estimated expenditure."
                remaining > 600 -> AccentCyan to "Within target. If the day is over, make sure you've logged everything — very low intakes aren't the goal."
                else -> GoodGreen to "Within your daily target."
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${intake.calories}", color = statusColor, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                Text("of ${plan.dailyTarget} kcal target", color = MutedText, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
            }
            ProgressBar(intake.calories / plan.dailyTarget.toFloat().coerceAtLeast(1f), statusColor)
            Text(statusText, color = statusColor, fontSize = 12.sp)
            val per = 2
            TileGrid(
                listOf(
                    { mod -> MetricTile("REMAINING", if (remaining >= 0) "$remaining kcal" else "${-remaining} kcal over", "Target − consumed (exercise not added)", modifier = mod) },
                    { mod -> MetricTile("MAINTENANCE", "${m.maintenance} kcal", m.basis, modifier = mod) },
                    { mod ->
                        MetricTile(
                            "EXERCISE (NET)", if (exNet == CalorieRange.ZERO) "—" else exNet.label(),
                            if (ctx.method == EnergyMethod.ACTIVITY_TDEE) "Already in your TDEE — not added again" else "Added to expenditure, not to your allowance",
                            modifier = mod
                        )
                    },
                    { mod ->
                        MetricTile(
                            if (bal.deficit.mid >= 0) "EST. DEFICIT" else "EST. SURPLUS",
                            if (!logged) "—" else if (bal.deficit.mid >= 0) "${signedRange(bal.deficit)} kcal" else "${signedRange(CalorieRange(-bal.deficit.high, -bal.deficit.low))} kcal",
                            "Expenditure ${bal.expenditure.label()} − intake",
                            color = if (bal.deficit.mid >= 0) GoodGreen else AmberSoft, modifier = mod
                        )
                    },
                    { mod -> MetricTile("PLANNED DEFICIT", "${plan.plannedDailyDeficit} kcal/day", "${formatNumber(plan.weeklyLossKg)} kg/week plan", modifier = mod) },
                    { mod ->
                        val goal = profile.goalWeightKg
                        MetricTile("GOAL", if (goal == null) "Not set" else fmtWeight(profile, goal),
                            if (goal == null) "Set one in Goals" else "${formatNumber(Math.round(plan.kgToGo * 10) / 10.0)} kg to go", modifier = mod)
                    }
                ), per
            )
            if (intake.proteinG != null || intake.carbsG != null || intake.fatG != null) {
                Text(
                    "Macros (from values you entered): " + listOfNotNull(
                        intake.proteinG?.let { "protein ${formatNumber(Math.round(it * 10) / 10.0)} g" },
                        intake.carbsG?.let { "carbs ${formatNumber(Math.round(it * 10) / 10.0)} g" },
                        intake.fatG?.let { "fat ${formatNumber(Math.round(it * 10) / 10.0)} g" }
                    ).joinToString(" · "),
                    color = MutedText, fontSize = 11.sp
                )
            }
        }
    }
}

private fun basisLabel(basis: String) = when (basis) {
    CalorieBasis.PER_100G -> "kcal per 100 g"
    CalorieBasis.TOTAL -> "Total kcal"
    else -> "kcal per serving"
}

@Composable
private fun AddFoodPanel(
    profile: FitnessProfile, form: FoodForm, day: Long, all: List<FoodEntry>, saved: List<SavedFood>,
    onFoods: (List<FoodEntry>) -> Unit, onSaved: (List<SavedFood>) -> Unit
) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel(if (form.editingId != null) "EDIT FOOD ENTRY" else "ADD FOOD OR DRINK")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Meal.all.forEach { m -> SelectChip(m, form.meal == m) { form.meal = m } }
            }
            if (saved.isNotEmpty() && form.editingId == null) {
                Text("FREQUENT FOODS — TAP TO FILL", color = MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    saved.forEach { f ->
                        SelectChip(f.name, form.name == f.name) {
                            form.name = f.name; form.basis = f.basis; form.calories = formatNumber(f.calorieValue)
                            form.quantity = formatNumber(f.defaultQuantity); form.serving = f.servingDescription.orEmpty()
                            form.protein = f.proteinG?.let(::formatNumber).orEmpty(); form.carbs = f.carbsG?.let(::formatNumber).orEmpty()
                            form.fat = f.fatG?.let(::formatNumber).orEmpty(); form.estimated = f.estimated == true
                        }
                    }
                }
            }
            NeonField(form.name, { form.name = it }, "Food or drink name", Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SelectChip("Per serving", form.basis == CalorieBasis.PER_SERVING) { form.basis = CalorieBasis.PER_SERVING; if (form.quantity == "100") form.quantity = "1" }
                SelectChip("Per 100 g", form.basis == CalorieBasis.PER_100G) { form.basis = CalorieBasis.PER_100G; if (form.quantity == "1") form.quantity = "100" }
                SelectChip("Total", form.basis == CalorieBasis.TOTAL) { form.basis = CalorieBasis.TOTAL }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NeonField(form.calories, { form.calories = it.filter { c -> c.isDigit() || c == '.' } }, basisLabel(form.basis), Modifier.weight(1f))
                if (form.basis != CalorieBasis.TOTAL) {
                    NeonField(
                        form.quantity, { form.quantity = it.filter { c -> c.isDigit() || c == '.' } },
                        if (form.basis == CalorieBasis.PER_100G) "Grams eaten" else "Servings", Modifier.weight(1f)
                    )
                }
            }
            NeonField(form.serving, { form.serving = it }, "Serving size (optional, e.g. 1 cup, 250 ml)", Modifier.fillMaxWidth())
            Text(
                "OPTIONAL MACROS (${if (form.basis == CalorieBasis.PER_100G) "per 100 g" else if (form.basis == CalorieBasis.TOTAL) "total" else "per serving"}) — leave blank if unknown",
                color = MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NeonField(form.protein, { form.protein = it.filter { c -> c.isDigit() || c == '.' } }, "Protein g", Modifier.weight(1f))
                NeonField(form.carbs, { form.carbs = it.filter { c -> c.isDigit() || c == '.' } }, "Carbs g", Modifier.weight(1f))
                NeonField(form.fat, { form.fat = it.filter { c -> c.isDigit() || c == '.' } }, "Fat g", Modifier.weight(1f))
            }
            SelectChip(if (form.estimated) "✓ These values are my estimates" else "Mark values as estimated", form.estimated) { form.estimated = !form.estimated }
            val cal = form.calories.toDoubleOrNull()
            val qty = if (form.basis == CalorieBasis.TOTAL) 1.0 else form.quantity.toDoubleOrNull()
            if (cal != null && qty != null) Text("Entry total: ${foodCalories(form.basis, cal, qty)} kcal", color = AccentCyan, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlowButton(if (form.editingId != null) "Update entry" else "Add to ${form.meal}", Modifier.weight(1f)) {
                    val p = form.protein.toDoubleOrNull(); val c = form.carbs.toDoubleOrNull(); val f = form.fat.toDoubleOrNull()
                    val badMacro = listOf(form.protein, form.carbs, form.fat).any { it.isNotBlank() && it.toDoubleOrNull() == null }
                    val v = validateFood(form.name, form.basis, cal, qty, listOf(p, c, f))
                    if (!v.ok || badMacro) { form.status = if (badMacro) "Macros must be numbers." else v.message; return@GlowButton }
                    val entry = FoodEntry(
                        id = form.editingId ?: java.util.UUID.randomUUID().toString(), profileId = profile.id,
                        epochDay = all.firstOrNull { it.id == form.editingId }?.epochDay ?: day, meal = form.meal, name = form.name.trim(),
                        basis = form.basis, calorieValue = cal!!, quantity = qty ?: 1.0,
                        servingDescription = form.serving.trim().ifBlank { null }, proteinG = p, carbsG = c, fatG = f,
                        estimated = form.estimated
                    )
                    onFoods(if (form.editingId != null) all.map { if (it.id == form.editingId) entry else it } else all + entry)
                    form.status = "${if (form.editingId != null) "Updated" else "Added"} ${entry.name} · ${entry.totalCalories} kcal."
                    form.clear()
                }
                if (form.editingId != null) GlowButton("Cancel", primary = false) { form.clear(); form.status = "" }
            }
            GlowButton("Save as frequent food", Modifier.fillMaxWidth(), primary = false) {
                val v = validateFood(form.name, form.basis, cal, qty, emptyList())
                if (!v.ok) { form.status = v.message; return@GlowButton }
                val sf = SavedFood(
                    name = form.name.trim(), basis = form.basis, calorieValue = cal!!, defaultQuantity = qty ?: 1.0,
                    servingDescription = form.serving.trim().ifBlank { null }, proteinG = form.protein.toDoubleOrNull(),
                    carbsG = form.carbs.toDoubleOrNull(), fatG = form.fat.toDoubleOrNull(), estimated = form.estimated
                )
                onSaved(saved.filterNot { it.name.equals(sf.name, true) } + sf)
                form.status = "Saved \"${sf.name}\" to frequent foods."
            }
            if (saved.isNotEmpty()) {
                Text("Remove a frequent food:", color = MutedText, fontSize = 10.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    saved.forEach { f -> SelectChip("✕ ${f.name}", false) { onSaved(saved - f) } }
                }
            }
            if (form.status.isNotBlank()) Text(form.status, color = MutedText, fontSize = 11.sp)
            Text("Calories and macros are exactly what you enter — the app never fills in nutrition values for you.", color = MutedText, fontSize = 10.sp)
        }
    }
}

@Composable
private fun DayEntries(form: FoodForm, entries: List<FoodEntry>, all: List<FoodEntry>, onFoods: (List<FoodEntry>) -> Unit) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("FOOD LOG")
            Meal.all.forEach { meal ->
                val items = entries.filter { it.meal == meal }.sortedBy { it.createdAt }
                Row(Modifier.fillMaxWidth()) {
                    Text(meal.uppercase(), color = AccentCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("${items.sumOf { it.totalCalories }} kcal", color = InkWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                if (items.isEmpty()) Text("Nothing logged", color = MutedText, fontSize = 11.sp)
                items.forEach { e ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0x14FFFFFF)).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(e.name + if (e.estimated == true) "  (est.)" else "", color = InkWhite, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(
                                when (e.basis) {
                                    CalorieBasis.PER_100G -> "${formatNumber(e.quantity)} g @ ${formatNumber(e.calorieValue)} kcal/100 g"
                                    CalorieBasis.TOTAL -> "Total entered"
                                    else -> "${formatNumber(e.quantity)} × ${formatNumber(e.calorieValue)} kcal" + (e.servingDescription?.let { " ($it)" } ?: "")
                                } + listOfNotNull(
                                    scaleNutrient(e.basis, e.proteinG, e.quantity)?.let { " · P ${formatNumber(Math.round(it * 10) / 10.0)} g" },
                                    scaleNutrient(e.basis, e.carbsG, e.quantity)?.let { " · C ${formatNumber(Math.round(it * 10) / 10.0)} g" },
                                    scaleNutrient(e.basis, e.fatG, e.quantity)?.let { " · F ${formatNumber(Math.round(it * 10) / 10.0)} g" }
                                ).joinToString(""),
                                color = MutedText, fontSize = 10.sp
                            )
                        }
                        Text("${e.totalCalories}", color = AccentCyan, fontWeight = FontWeight.Bold)
                        Text("Edit", color = AccentCyan, fontSize = 11.sp, modifier = Modifier.clickable {
                            form.editingId = e.id; form.meal = e.meal; form.name = e.name; form.basis = e.basis
                            form.calories = formatNumber(e.calorieValue); form.quantity = formatNumber(e.quantity)
                            form.serving = e.servingDescription.orEmpty(); form.protein = e.proteinG?.let(::formatNumber).orEmpty()
                            form.carbs = e.carbsG?.let(::formatNumber).orEmpty(); form.fat = e.fatG?.let(::formatNumber).orEmpty()
                            form.estimated = e.estimated == true; form.status = "Editing ${e.name}."
                        }.padding(4.dp))
                        Text("✕", color = DangerSoft, modifier = Modifier.clickable { onFoods(all.filterNot { it.id == e.id }) }.padding(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedMealsPanel(
    profile: FitnessProfile, form: FoodForm, day: Long, all: List<FoodEntry>, meals: List<SavedMeal>,
    onFoods: (List<FoodEntry>) -> Unit, onMeals: (List<SavedMeal>) -> Unit
) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("SAVED MEALS")
            val current = all.filter { it.epochDay == day && it.meal == form.meal }
            Text("Save this day's ${form.meal.lowercase()} (${current.size} items) as a reusable meal:", color = MutedText, fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                NeonField(form.mealName, { form.mealName = it }, "Meal name", Modifier.weight(1f))
                GlowButton("Save", primary = false) {
                    when {
                        form.mealName.isBlank() -> form.status = "Name the meal first."
                        current.isEmpty() -> form.status = "Log items in ${form.meal} first."
                        else -> {
                            val items = current.map {
                                SavedFood(name = it.name, basis = it.basis, calorieValue = it.calorieValue, defaultQuantity = it.quantity,
                                    servingDescription = it.servingDescription, proteinG = it.proteinG, carbsG = it.carbsG, fatG = it.fatG, estimated = it.estimated)
                            }
                            onMeals(meals.filterNot { it.name.equals(form.mealName.trim(), true) } + SavedMeal(name = form.mealName.trim(), items = items))
                            form.status = "Saved meal \"${form.mealName.trim()}\"."; form.mealName = ""
                        }
                    }
                }
            }
            meals.forEach { m ->
                val kcal = m.items.sumOf { foodCalories(it.basis, it.calorieValue, it.defaultQuantity) }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0x14FFFFFF)).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(m.name, color = InkWhite, fontWeight = FontWeight.SemiBold)
                        Text("${m.items.size} items · $kcal kcal", color = MutedText, fontSize = 10.sp)
                    }
                    GlowButton("Add to ${form.meal}", primary = false) {
                        onFoods(all + m.items.map {
                            FoodEntry(profileId = profile.id, epochDay = day, meal = form.meal, name = it.name, basis = it.basis,
                                calorieValue = it.calorieValue, quantity = it.defaultQuantity, servingDescription = it.servingDescription,
                                proteinG = it.proteinG, carbsG = it.carbsG, fatG = it.fatG, estimated = it.estimated)
                        })
                        form.status = "Added ${m.name} to ${form.meal}."
                    }
                    Text("✕", color = DangerSoft, modifier = Modifier.clickable { onMeals(meals - m) }.padding(4.dp))
                }
            }
        }
    }
}

@Composable
private fun WeekHistory(all: List<FoodEntry>, ctx: EnergyContext, day: Long, onDay: (Long) -> Unit) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("LAST 7 DAYS")
            val days = (day - 6..day).toList().reversed()
            val totals = days.map { d -> d to intakeForDay(all, d) }
            val logged = totals.filter { it.second.entries > 0 }
            Text(
                if (logged.isEmpty()) "No intake logged in this week."
                else "Average on ${logged.size} logged day${if (logged.size == 1) "" else "s"}: ${logged.sumOf { it.second.calories } / logged.size} kcal · total ${logged.sumOf { it.second.calories }} kcal",
                color = MutedText, fontSize = 11.sp
            )
            val target = ctx.plan?.dailyTarget ?: 2000
            totals.forEach { (d, intake) ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onDay(d) }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(LocalDate.ofEpochDay(d).format(DateTimeFormatter.ofPattern("EEE d")), color = if (d == day) AccentCyan else InkWhite, fontSize = 12.sp, modifier = Modifier.width(56.dp))
                    Box(Modifier.weight(1f)) {
                        if (intake.entries > 0) ProgressBar(intake.calories / (target * 1.3f), if (intake.calories <= target) GoodGreen else AmberSoft)
                        else Text("not logged", color = MutedText, fontSize = 10.sp)
                    }
                    Text(if (intake.entries > 0) "${intake.calories}" else "—", color = InkWhite, fontSize = 12.sp, modifier = Modifier.width(48.dp))
                }
            }
        }
    }
}
