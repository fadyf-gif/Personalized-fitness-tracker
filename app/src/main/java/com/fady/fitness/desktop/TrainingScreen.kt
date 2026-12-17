package com.fady.fitness.desktop

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.window.PopupProperties
import com.fady.fitness.shared.*
import java.time.LocalDate
import java.time.ZoneId

private class FieldSpec(val label: String, val value: String, val decimal: Boolean, val onChange: (String) -> Unit)

/** Canonical name so logs saved under an alias still group with their library entry. */
internal fun canonicalName(name: String, custom: List<ExerciseInfo> = emptyList()): String =
    ExerciseLibrary.find(name, custom)?.name ?: name

@Composable
internal fun TrainingScreen(
    profile: FitnessProfile,
    logs: List<WorkoutLog>,
    customExercises: List<TrainingTemplate>,
    form: TrainingForm,
    formScroll: ScrollState,
    pageScroll: ScrollState,
    listState: LazyListState,
    portrait: Boolean,
    onSave: (WorkoutLog) -> Unit,
    onDelete: (String) -> Unit,
    onAddCustom: (TrainingTemplate) -> Unit,
    onUpdate: (WorkoutLog) -> Unit = {}
) {
    val custom = remember(customExercises) { customExercises.map { it.toExerciseInfo() } }
    // Follow the global unit unless the user is mid-entry with a different unit chosen on purpose.
    androidx.compose.runtime.LaunchedEffect(UnitPrefs.unit) {
        val o = form.weightOriginalKg
        if (o != null && form.weight == weightEditText(o, form.weightUnit)) {
            form.weight = weightEditText(o, UnitPrefs.unit); form.weightUnit = UnitPrefs.unit
        } else if (o == null && form.editingId == null && form.weight in listOf("", "0", "20")) form.weightUnit = UnitPrefs.unit
    }
    val selected = ExerciseLibrary.find(form.selectedName, custom) ?: ExerciseLibrary.all.first()
    val myLogs = logs.filter { it.profileId == profile.id }
    val visibleLogs = myLogs.filter { canonicalName(it.activity, custom) == selected.name }
        .sortedWith(compareByDescending<WorkoutLog> { it.date }.thenByDescending { it.id })

    if (form.libraryOpen) {
        ExerciseLibraryDialog(custom, onDismiss = { form.libraryOpen = false }) { e ->
            form.select(e.name); form.search = e.name; form.libraryOpen = false
        }
    }

    if (portrait) {
        Column(Modifier.fillMaxSize().verticalScroll(pageScroll), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            EntryPanel(profile, custom, selected, form, true, onSave, onUpdate, myLogs, onAddCustom, Modifier.fillMaxWidth())
            HistoryPanel(profile, selected.name, visibleLogs, myLogs, custom, onDelete, { form.loadForEdit(it, canonicalName(it.activity, custom)) }, null, Modifier.fillMaxWidth())
        }
    } else {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(formScroll)) {
                EntryPanel(profile, custom, selected, form, false, onSave, onUpdate, myLogs, onAddCustom, Modifier.fillMaxWidth())
            }
            HistoryPanel(profile, selected.name, visibleLogs, myLogs, custom, onDelete, { form.loadForEdit(it, canonicalName(it.activity, custom)) }, listState, Modifier.weight(1.05f).fillMaxHeight())
        }
    }
}

@Composable
private fun EntryPanel(
    profile: FitnessProfile,
    custom: List<ExerciseInfo>,
    selected: ExerciseInfo,
    form: TrainingForm,
    portrait: Boolean,
    onSave: (WorkoutLog) -> Unit,
    onUpdate: (WorkoutLog) -> Unit,
    myLogs: List<WorkoutLog>,
    onAddCustom: (TrainingTemplate) -> Unit,
    modifier: Modifier
) {
    val setCount = form.setsText.toIntOrNull()?.coerceIn(1, 15) ?: 0
    val totalReps = form.repsPerSet.sumOf { it.toIntOrNull() ?: 0 }
    var showDetails by remember { mutableStateOf(false) }

    GlassPanel(modifier) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionLabel(if (form.editingId != null) "EDIT SESSION" else "NEW SESSION")
            NeonField(
                form.dateText, { form.dateText = it }, "Training date (YYYY-MM-DD)", Modifier.fillMaxWidth(),
                supporting = "Defaults to today. Change it to backdate a session."
            )

            Box {
                NeonField(
                    form.search,
                    {
                        form.search = it
                        form.dropdown = true
                        ExerciseLibrary.find(it, custom)?.let { match -> if (match.name != form.selectedName) form.select(match.name) }
                    },
                    "Search exercise or activity", Modifier.fillMaxWidth()
                )
                val matches = if (form.search.isBlank()) emptyList() else ExerciseLibrary.search(form.search, custom = custom).take(60)
                DropdownMenu(
                    expanded = form.dropdown && matches.isNotEmpty(),
                    onDismissRequest = { form.dropdown = false },
                    modifier = Modifier.heightIn(max = 320.dp).background(MenuSurface),
                    properties = PopupProperties(focusable = false)
                ) {
                    matches.forEach { item ->
                        DropdownMenuItem(
                            text = { Text("${item.name}  ·  ${item.category}", color = InkWhite) },
                            onClick = { form.select(item.name); form.search = item.name; form.dropdown = false }
                        )
                    }
                }
            }
            GlowButton("Browse library by muscle, equipment or activity", Modifier.fillMaxWidth(), primary = false) { form.libraryOpen = true }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${selected.name.uppercase()}  ·  ${selected.category.uppercase()}  /  ${if (selected.isResistance) "RESISTANCE" else "DURATION ACTIVITY"}",
                    color = AccentCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
                )
                Text(if (showDetails) "Hide info" else "Info", color = AccentCyan, fontSize = 11.sp,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0x1AFFFFFF)).clickable { showDetails = !showDetails }.padding(horizontal = 10.dp, vertical = 4.dp))
            }
            if (showDetails) ExerciseDetails(selected)

            if (selected.isResistance) {
                StrengthFields(form, selected, setCount, totalReps, portrait)
                ResistanceEstimatePreview(profile, selected, form, setCount)
            } else {
                CardioFieldsBlock(form, selected, portrait)
                CardioEstimatePreview(profile, selected, form)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlowButton(if (form.editingId != null) "Update training entry" else "Save training entry", Modifier.weight(1f)) {
                    val original = myLogs.firstOrNull { it.id == form.editingId }
                    saveEntry(profile, selected, form, setCount, original) { log -> if (original != null) onUpdate(log) else onSave(log) }
                }
                if (form.editingId != null) GlowButton("Cancel", primary = false) { form.cancelEdit() }
            }
            Text(form.status, color = MutedText, fontSize = 11.sp)

            HorizontalDivider(color = Color(0x333A6BC8))
            CustomExerciseForm(form, onAddCustom)
        }
    }
}

@Composable
private fun CustomExerciseForm(form: TrainingForm, onAddCustom: (TrainingTemplate) -> Unit) {
    SectionLabel("ADD A CUSTOM EXERCISE OR ACTIVITY")
    NeonField(form.customName, { form.customName = it }, "Name", Modifier.fillMaxWidth())
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SelectChip("Resistance", form.customKind == "strength") { form.customKind = "strength"; form.customGroup = "Full body" }
        SelectChip("Duration activity", form.customKind == "cardio") { form.customKind = "cardio"; form.customGroup = "Custom" }
    }
    if (form.customKind == "strength") {
        Text("MUSCLE GROUP", color = MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MuscleGroups.all.forEach { g -> SelectChip(g, form.customGroup == g) { form.customGroup = g } }
        }
        Text("EQUIPMENT", color = MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ExerciseLibrary.equipmentTypes.forEach { e -> SelectChip(e, form.customEquipment == e) { form.customEquipment = e } }
        }
    } else {
        NeonField(
            form.customMet, { form.customMet = it.filter { c -> c.isDigit() || c == '.' } }, "MET value", Modifier.fillMaxWidth(),
            supporting = "Look up the closest activity in the Compendium of Physical Activities. 3 = light, 4–6 = moderate, 7+ = vigorous."
        )
    }
    GlowButton("Add to my library", Modifier.fillMaxWidth(), primary = false) {
        val name = form.customName.trim()
        val met = form.customMet.toDoubleOrNull()
        when {
            name.isBlank() -> form.status = "Enter a custom exercise name."
            ExerciseLibrary.find(name) != null -> form.status = "\"$name\" already exists in the library — search for it instead."
            form.customKind == "cardio" && (met == null || met !in 1.0..25.0) -> form.status = "Enter a MET value between 1 and 25."
            else -> {
                onAddCustom(
                    TrainingTemplate(
                        name, if (form.customKind == "strength") form.customGroup else "Custom",
                        if (form.customKind == "cardio") met!! else 4.0, form.customKind,
                        if (form.customKind == "strength") form.customEquipment else null
                    )
                )
                form.select(name); form.search = name; form.customName = ""
                form.status = "Custom entry added to your library."
            }
        }
    }
}

@Composable
private fun StrengthFields(form: TrainingForm, info: ExerciseInfo, setCount: Int, totalReps: Int, portrait: Boolean) {
    val seconds = info.measure == "seconds"
    val weightField: @Composable (Modifier) -> Unit = { mod ->
        WeightField(
            form.weight, form.weightUnit, { form.weight = it }, { form.weightUnit = it },
            if (info.weighted) "Weight lifted" else "Added load (0 = bodyweight)", mod,
            supporting = form.weightInput.toKgOrNull()?.takeIf { it > 0 && form.weightUnit != UnitPrefs.unit }
                ?.let { "= ${fmtWeight(it, 2)}" }
        )
    }
    val setsField: @Composable (Modifier) -> Unit = { mod ->
        NeonField(
            form.setsText,
            {
                form.setsText = it.filter(Char::isDigit)
                val count = form.setsText.toIntOrNull()?.coerceIn(1, 15) ?: 0
                if (count in 1..15) form.repsPerSet = List(count) { index -> form.repsPerSet.getOrNull(index) ?: "10" }
            },
            "Number of sets", mod
        )
    }
    if (portrait) {
        weightField(Modifier.fillMaxWidth()); setsField(Modifier.fillMaxWidth())
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { weightField(Modifier.weight(1f)); setsField(Modifier.weight(1f)) }
    }
    if (setCount > 0) {
        Text(if (seconds) "SECONDS PER SET" else "REPS PER SET", color = MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        val perRow = if (portrait) 2 else 3
        form.repsPerSet.withIndex().toList().chunked(perRow).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowItems.forEach { (index, value) ->
                    NeonField(
                        value,
                        { updated -> form.repsPerSet = form.repsPerSet.toMutableList().also { it[index] = updated.filter(Char::isDigit) } },
                        "Set ${index + 1}", Modifier.weight(1f)
                    )
                }
                repeat(perRow - rowItems.size) { Box(Modifier.weight(1f)) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (seconds) "TOTAL SECONDS" else "TOTAL REPS", color = MutedText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            AnimatedNumber(totalReps.toDouble(), { it.toInt().toString() }, AccentCyan, 26.sp)
        }
    }
    Text("EFFORT", color = MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ResistanceEffort.all.forEach { e -> SelectChip(e, form.effort == e, Modifier.weight(1f)) { form.effort = e } }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SelectChip("Traditional sets", form.style == TrainingStyle.TRADITIONAL, Modifier.weight(1f)) { form.style = TrainingStyle.TRADITIONAL }
        SelectChip("Circuit / supersets", form.style == TrainingStyle.CIRCUIT, Modifier.weight(1f)) { form.style = TrainingStyle.CIRCUIT }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        NeonField(form.restSeconds, { form.restSeconds = it.filter(Char::isDigit) }, "Rest between sets (s)", Modifier.weight(1f))
        NeonField(form.strengthMinutes, { form.strengthMinutes = it.filter(Char::isDigit) }, "Time on exercise (min, optional)", Modifier.weight(1f))
    }
}

@Composable
private fun EstimateCard(title: String, range: CalorieRange?, lines: List<String>) {
    val shape = RoundedCornerShape(14.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(Color(0x1A38D5FF)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, color = AccentCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Text(range?.label() ?: "Enter the details above", color = InkWhite, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        lines.forEach { Text(it, color = MutedText, fontSize = 10.sp) }
    }
}

@Composable
private fun CardioEstimatePreview(profile: FitnessProfile, info: ExerciseInfo, form: TrainingForm) {
    val minutes = form.duration.toDoubleOrNull() ?: 0.0
    val kg = bodyWeightOn(profile, System.currentTimeMillis())
    val level = info.intensities.getOrNull(form.intensityIndex) ?: info.intensities.firstOrNull()
    val inputs = ActivityInputs(info.name, minutes, kg, level?.met, form.speed.toDoubleOrNull(), form.incline.toDoubleOrNull(), form.distance.toDoubleOrNull())
    val met = resolveMet(inputs)
    val est = if (met != null && minutes > 0 && kg > 0) estimateFromMet(met.first, kg, minutes) else null
    EstimateCard(
        "ESTIMATED CALORIES (GROSS)", est?.gross,
        if (est == null) listOf(if (kg <= 0) "Add your weight in Profile to estimate calories." else "")
        else listOf(
            "Net above resting: ${est.net.label()} · ${formatNumber(met!!.first.let { Math.round(it * 10) / 10.0 })} MET via ${met.second} · ${fmtWeight(kg)}",
            "Shown as a range because MET values describe an average person; your real cost can differ by about ±15%."
        )
    )
}

@Composable
private fun ResistanceEstimatePreview(profile: FitnessProfile, info: ExerciseInfo, form: TrainingForm, setCount: Int) {
    val kg = bodyWeightOn(profile, System.currentTimeMillis())
    val block = ResistanceBlock(info.mechanics == "Compound", setCount, form.strengthMinutes.toDoubleOrNull(), form.restSeconds.toIntOrNull(), form.effort, form.style)
    val est = if (setCount > 0 && kg > 0) estimateResistanceSession(listOf(block), kg) else null
    EstimateCard(
        "THIS EXERCISE'S SHARE OF THE SESSION", est?.estimate?.gross,
        listOf(
            if (est != null) "≈${formatNumber(Math.round(est.minutes * 10) / 10.0)} min incl. rest · ${info.mechanics.lowercase()} · ${form.style.lowercase()}" else "",
            "Resistance calories are reported per day as a session range (all exercises together), because per-set estimates would be misleading."
        ).filter { it.isNotBlank() }
    )
}

@Composable
private fun CardioFieldsBlock(form: TrainingForm, selected: ExerciseInfo, portrait: Boolean) {
    if (selected.intensities.size > 1) {
        Text("INTENSITY", color = MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            selected.intensities.forEachIndexed { i, l ->
                SelectChip("${l.label} · ${formatNumber(l.met)} MET", form.intensityIndex == i) { form.intensityIndex = i }
            }
        }
    }
    val fields = cardioFieldsFor(selected.name)
    val specs = buildList {
        add(FieldSpec("Duration (minutes)", form.duration, false) { form.duration = it })
        if (fields.speed) add(FieldSpec("Average speed (km/h)", form.speed, true) { form.speed = it })
        if (fields.incline) add(FieldSpec("Incline (%)", form.incline, true) { form.incline = it })
        if (fields.resistance) add(FieldSpec("Resistance level", form.resistance, true) { form.resistance = it })
        if (fields.cadence) {
            val n = selected.name.lowercase()
            val label = when {
                n.contains("rowing") -> "Stroke rate (strokes/min)"
                n.contains("jump rope") -> "Jump rate (skips/min)"
                else -> "Work rate (cycles/min)"
            }
            add(FieldSpec(label, form.cadence, true) { form.cadence = it })
        }
        if (fields.distance) add(FieldSpec("Distance (km)", form.distance, true) { form.distance = it })
        add(FieldSpec("Average heart rate (bpm)", form.avgHeartRate, false) { form.avgHeartRate = it })
    }
    specs.chunked(if (portrait) 1 else 2).forEach { rowSpecs ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            rowSpecs.forEach { spec ->
                NeonField(
                    spec.value,
                    { v -> spec.onChange(if (spec.decimal) v.filter { c -> c.isDigit() || c == '.' } else v.filter(Char::isDigit)) },
                    spec.label, Modifier.weight(1f)
                )
            }
            if (rowSpecs.size == 1 && !portrait) Box(Modifier.weight(1f))
        }
    }
    if (fields.pace) {
        val pace = paceOf(form.duration.toIntOrNull() ?: 0, form.distance.toDoubleOrNull() ?: 0.0)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("PACE (calculated)", color = MutedText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(pace?.let(::formatPace) ?: "—", color = AccentCyan, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
    Text(
        "Only metrics relevant to this activity are shown. Speed, incline and distance refine the calorie estimate when entered.",
        color = MutedText, fontSize = 10.sp
    )
}

private fun saveEntry(profile: FitnessProfile, selected: ExerciseInfo, form: TrainingForm, setCount: Int, original: WorkoutLog?, onSave: (WorkoutLog) -> Unit) {
    val parsedDate = runCatching { LocalDate.parse(form.dateText.trim()) }.getOrNull()
    if (parsedDate == null) { form.status = "Date must use YYYY-MM-DD."; return }
    if (parsedDate.isAfter(LocalDate.now())) { form.status = "The date cannot be in the future."; return }
    val timestamp = parsedDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    // Body weight recorded on the original log is kept when editing; new logs use the weigh-in history.
    val kgBody = (original?.bodyWeightKg ?: bodyWeightOn(profile, timestamp)).takeIf { it > 0 }
    val baseId = original?.id ?: java.util.UUID.randomUUID().toString()
    if (selected.isResistance) {
        // Converted to kilograms here; kg is the only unit ever stored.
        val kg = if (form.weight.isBlank()) 0.0 else form.weightInput.toKgOrNull()
        val reps = form.repsPerSet.map { it.toIntOrNull() ?: 0 }
        val rest = form.restSeconds.ifBlank { "90" }.toIntOrNull()
        val minutes = form.strengthMinutes.ifBlank { "0" }.toIntOrNull()
        val loadOk = kg != null && kg >= 0 && kg <= 1000 && (!selected.weighted || kg > 0)
        if (!loadOk || setCount !in 1..15 || reps.any { it !in 1..3600 } || rest == null || rest !in 0..900 || minutes == null || minutes !in 0..600) {
            form.status = if (selected.weighted && (kg ?: 0.0) <= 0) "Enter the weight lifted for this weighted exercise."
            else "Check load, sets, ${if (selected.measure == "seconds") "seconds" else "reps"} per set, rest (0–900 s) and time (0–600 min)."
            return
        }
        val block = ResistanceBlock(selected.mechanics == "Compound", setCount, minutes.toDouble().takeIf { it > 0 }, rest, form.effort, form.style)
        val est = kgBody?.let { estimateResistanceSession(listOf(block), it) }
        onSave(
            WorkoutLog(
                id = baseId, profileId = profile.id, notes = original?.notes ?: "", skips = original?.skips ?: 0, activity = selected.name, category = selected.category,
                date = timestamp, minutes = minutes, calories = est?.estimate?.gross?.mid ?: 0, loadKg = kg!!,
                sets = setCount, reps = reps.sum(), repsPerSet = reps,
                // Per-set weights from a workout session survive an edit unless the weight or set count changes.
                loadsPerSetKg = original?.loadsPerSetKg?.takeIf { kg == original.loadKg && it.size == setCount },
                intensityLabel = form.effort, restSeconds = rest, trainingStyle = form.style, bodyWeightKg = kgBody,
                caloriesLow = est?.estimate?.gross?.low, caloriesHigh = est?.estimate?.gross?.high
            )
        )
        form.status = "${if (original != null) "Updated" else "Saved"}: ${selected.name} · ${if (kg!! > 0) fmtWeight(kg, 2) + " · " else ""}${reps.sum()} total ${if (selected.measure == "seconds") "seconds" else "reps"}."
        form.editingId = null; form.weightOriginalKg = null
    } else {
        val mins = form.duration.toIntOrNull()
        val speedValue = form.speed.toDoubleOrNull()
        val inclineValue = form.incline.toDoubleOrNull()
        val resistanceValue = form.resistance.toDoubleOrNull()
        val cadenceValue = form.cadence.toDoubleOrNull()
        val distanceParsed = form.distance.toDoubleOrNull()
        val heartRateValue = form.avgHeartRate.toIntOrNull()
        val invalidOptional = listOf(
            speedValue to form.speed, inclineValue to form.incline, resistanceValue to form.resistance,
            cadenceValue to form.cadence, distanceParsed to form.distance
        ).any { (value, raw) -> raw.isNotBlank() && (value == null || value < 0.0) } ||
            (form.avgHeartRate.isNotBlank() && (heartRateValue == null || heartRateValue !in 30..240)) ||
            (speedValue != null && speedValue > 80) || (inclineValue != null && inclineValue > 40) || (distanceParsed != null && distanceParsed > 500)
        if (mins == null || mins !in 1..1440 || invalidOptional) {
            form.status = "Enter a duration of 1–1440 minutes. Optional metrics must be realistic, non-negative numbers."
            return
        }
        val level = selected.intensities.getOrNull(form.intensityIndex) ?: selected.intensities.firstOrNull()
        val met = resolveMet(ActivityInputs(selected.name, mins.toDouble(), kgBody ?: 0.0, level?.met, speedValue, inclineValue, distanceParsed))?.first
        val est = if (met != null && kgBody != null) estimateFromMet(met, kgBody, mins.toDouble()) else null
        onSave(
            WorkoutLog(
                id = baseId, profileId = profile.id, notes = original?.notes ?: "", skips = original?.skips ?: 0, activity = selected.name, category = selected.category,
                date = timestamp, minutes = mins, calories = est?.gross?.mid ?: 0,
                distanceKm = distanceParsed ?: 0.0,
                speedKph = speedValue, inclinePercent = inclineValue,
                resistanceLevel = resistanceValue, cadencePerMin = cadenceValue,
                averageHeartRateBpm = heartRateValue,
                intensityLabel = level?.label, met = level?.met, bodyWeightKg = kgBody,
                caloriesLow = est?.gross?.low, caloriesHigh = est?.gross?.high
            )
        )
        form.status = "${if (original != null) "Updated" else "Saved"}: ${selected.name} · $mins minutes${est?.let { " · ${it.gross.label()} (estimate)" }.orEmpty()}."
        form.editingId = null
    }
}

@Composable
private fun HistoryPanel(
    profile: FitnessProfile,
    selectedName: String,
    logs: List<WorkoutLog>,
    allMine: List<WorkoutLog>,
    custom: List<ExerciseInfo>,
    onDelete: (String) -> Unit,
    onEdit: (WorkoutLog) -> Unit,
    listState: LazyListState?,
    modifier: Modifier
) {
    val byDay = remember(allMine) { allMine.groupBy { epochDayOf(it.date) } }
    GlassPanel(modifier) {
        Column(Modifier.padding(18.dp)) {
            SectionLabel("SESSION HISTORY")
            Text("$selectedName · ${logs.size} recorded sessions", color = MutedText, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            Box(Modifier.padding(top = 12.dp))
            if (logs.isEmpty()) {
                Text("No sessions recorded for $selectedName yet.", color = MutedText, modifier = Modifier.padding(top = 12.dp))
            } else if (listState != null) {
                LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    items(logs, key = { it.id }) { log -> HistoryItem(log, profile, byDay, custom, onDelete, onEdit) }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    logs.forEach { log -> HistoryItem(log, profile, byDay, custom, onDelete, onEdit) }
                }
            }
        }
    }
}

@Composable
private fun HistoryItem(log: WorkoutLog, profile: FitnessProfile, byDay: Map<Long, List<WorkoutLog>>, custom: List<ExerciseInfo>, onDelete: (String) -> Unit, onEdit: (WorkoutLog) -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val calorieLine = if (log.sets > 0) {
        estimateResistanceDay(byDay[epochDayOf(log.date)].orEmpty(), profile, custom)?.let {
            "Resistance session that day: ${it.estimate.gross.label()} (≈${it.minutes.toInt()} min, estimate)"
        }
    } else estimateCardioLog(log, profile, custom)?.let {
        "Estimated ${it.gross.label()} gross · ${it.net.label()} net" + (log.intensityLabel?.let { l -> " · $l" } ?: "")
    }
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Color(0x1AFFFFFF)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(log.activity, color = InkWhite, fontWeight = FontWeight.SemiBold)
            Text(formatIsoDate(log.date), color = MutedText, fontSize = 10.sp)
            Text(
                if (log.sets > 0) "${if (log.loadKg > 0) (if (log.loadsPerSetKg != null) "Top set " else "") + fmtWeight(log.loadKg) else "Bodyweight"} · ${log.sets} sets · ${log.reps} ${if (ExerciseLibrary.find(log.activity, custom)?.measure == "seconds") "s" else "reps"}"
                else buildString {
                    append("${log.minutes} min")
                    if (log.distanceKm > 0) append(" · ${formatNumber(log.distanceKm)} km")
                    if (cardioFieldsFor(log.activity).pace) paceOf(log.minutes, log.distanceKm)?.let { append(" · ${formatPace(it)}") }
                    log.speedKph?.let { append(" · ${formatNumber(it)} km/h") }
                    log.inclinePercent?.let { append(" · ${formatNumber(it)}% incline") }
                    log.resistanceLevel?.let { append(" · resistance ${formatNumber(it)}") }
                    log.cadencePerMin?.let { append(" · ${formatNumber(it)}/min") }
                    log.averageHeartRateBpm?.let { append(" · avg HR $it bpm") }
                },
                color = AccentCyan, fontSize = 12.sp
            )
            if (log.repsPerSet.isNotEmpty()) Text(
                "Set breakdown: " + if (log.loadsPerSetKg != null) log.repsPerSet.indices.joinToString(" / ") { i -> "${fmtWeight(setLoadKg(log, i))} × ${log.repsPerSet[i]}" }
                else log.repsPerSet.joinToString(" / "),
                color = MutedText, fontSize = 10.sp
            )
            calorieLine?.let { Text(it, color = GoldPill, fontSize = 10.sp) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            GlowButton("Edit", primary = false) { onEdit(log) }
            GlowButton("Delete", primary = false, danger = true) { onDelete(log.id) }
        }
    }
}
