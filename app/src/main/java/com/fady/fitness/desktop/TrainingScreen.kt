package com.fady.fitness.desktop

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import com.fady.fitness.shared.TrainingTemplate
import com.fady.fitness.shared.WorkoutLog
import com.fady.fitness.shared.trainingTemplates
import java.time.LocalDate
import java.time.ZoneId

private class FieldSpec(val label: String, val value: String, val decimal: Boolean, val onChange: (String) -> Unit)

@Composable
internal fun TrainingScreen(
    profileId: String,
    logs: List<WorkoutLog>,
    customExercises: List<TrainingTemplate>,
    form: TrainingForm,
    formScroll: ScrollState,
    pageScroll: ScrollState,
    listState: LazyListState,
    portrait: Boolean,
    onSave: (WorkoutLog) -> Unit,
    onDelete: (String) -> Unit,
    onAddCustom: (TrainingTemplate) -> Unit
) {
    val catalogue = trainingTemplates + customExercises
    val selected = catalogue.firstOrNull { it.name == form.selectedName } ?: catalogue.first()
    val visibleLogs = logs.filter { it.activity == form.selectedName }
        .sortedWith(compareByDescending<WorkoutLog> { it.date }.thenByDescending { it.id })

    if (portrait) {
        Column(Modifier.fillMaxSize().verticalScroll(pageScroll), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            EntryPanel(profileId, catalogue, selected, form, true, onSave, onAddCustom, Modifier.fillMaxWidth())
            HistoryPanel(form.selectedName, visibleLogs, onDelete, null, Modifier.fillMaxWidth())
        }
    } else {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(formScroll)) {
                EntryPanel(profileId, catalogue, selected, form, false, onSave, onAddCustom, Modifier.fillMaxWidth())
            }
            HistoryPanel(form.selectedName, visibleLogs, onDelete, listState, Modifier.weight(1.05f).fillMaxHeight())
        }
    }
}

@Composable
private fun EntryPanel(
    profileId: String,
    catalogue: List<TrainingTemplate>,
    selected: TrainingTemplate,
    form: TrainingForm,
    portrait: Boolean,
    onSave: (WorkoutLog) -> Unit,
    onAddCustom: (TrainingTemplate) -> Unit,
    modifier: Modifier
) {
    val setCount = form.setsText.toIntOrNull()?.coerceIn(1, 15) ?: 0
    val totalReps = form.repsPerSet.sumOf { it.toIntOrNull() ?: 0 }

    GlassPanel(modifier) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionLabel("NEW SESSION")
            NeonField(
                form.dateText, { form.dateText = it }, "Training date (YYYY-MM-DD)", Modifier.fillMaxWidth(),
                supporting = "Defaults to today. Change it to backdate a session."
            )

            // Exercise search — suggestions update while typing and never steal focus from the field.
            Box {
                NeonField(
                    form.search,
                    {
                        form.search = it
                        form.dropdown = true
                        catalogue.firstOrNull { c -> c.name.equals(it.trim(), ignoreCase = true) }
                            ?.let { match -> if (match.name != form.selectedName) form.select(match.name) }
                    },
                    "Exercise name — search catalogue", Modifier.fillMaxWidth()
                )
                val matches = catalogue.filter { it.name.contains(form.search, ignoreCase = true) }.take(100)
                DropdownMenu(
                    expanded = form.dropdown && matches.isNotEmpty(),
                    onDismissRequest = { form.dropdown = false },
                    modifier = Modifier.heightIn(max = 320.dp).background(MenuSurface),
                    properties = PopupProperties(focusable = false)
                ) {
                    matches.forEach { item ->
                        DropdownMenuItem(
                            text = { Text("${item.name}  ·  ${item.category}", color = InkWhite) },
                            onClick = {
                                form.select(item.name)
                                form.search = item.name
                                form.dropdown = false
                            }
                        )
                    }
                }
            }
            Text(
                "${selected.name.uppercase()}  ·  ${selected.category.uppercase()}  /  ${if (selected.kind == "strength") "RESISTANCE" else "CARDIO"}",
                color = AccentCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold
            )

            if (selected.kind == "strength") {
                StrengthFields(form, setCount, totalReps, portrait)
            } else {
                CardioFieldsBlock(form, selected, portrait)
            }

            GlowButton("Save training entry", Modifier.fillMaxWidth()) {
                saveEntry(profileId, selected, form, setCount, onSave)
            }
            Text(form.status, color = MutedText, fontSize = 11.sp)

            HorizontalDivider(color = Color(0x333A6BC8))
            SectionLabel("ADD A CUSTOM EXERCISE")
            NeonField(form.customName, { form.customName = it }, "Exercise name", Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectChip("Resistance", form.customKind == "strength") { form.customKind = "strength" }
                SelectChip("Cardio", form.customKind == "cardio") { form.customKind = "cardio" }
            }
            GlowButton("Add to exercise catalogue", Modifier.fillMaxWidth(), primary = false) {
                if (form.customName.isBlank()) {
                    form.status = "Enter a custom exercise name."
                } else {
                    val name = form.customName.trim()
                    onAddCustom(TrainingTemplate(name, "Custom", 4.0, form.customKind))
                    form.select(name)
                    form.search = name
                    form.customName = ""
                    form.status = "Custom exercise added to your catalogue."
                }
            }
        }
    }
}

@Composable
private fun StrengthFields(form: TrainingForm, setCount: Int, totalReps: Int, portrait: Boolean) {
    val weightField: @Composable (Modifier) -> Unit = { mod ->
        NeonField(form.weight, { form.weight = it.filter { c -> c.isDigit() || c == '.' } }, "Weight lifted (kg)", mod)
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
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            weightField(Modifier.weight(1f)); setsField(Modifier.weight(1f))
        }
    }
    if (setCount > 0) {
        Text("REPS PER SET", color = MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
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
            Text("TOTAL REPS", color = MutedText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            AnimatedNumber(totalReps.toDouble(), { it.toInt().toString() }, AccentCyan, 26.sp)
        }
    }
}

@Composable
private fun CardioFieldsBlock(form: TrainingForm, selected: TrainingTemplate, portrait: Boolean) {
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
        "Only metrics relevant to this exercise are shown. Leave optional fields blank if you did not track them.",
        color = MutedText, fontSize = 10.sp
    )
}

private fun saveEntry(
    profileId: String,
    selected: TrainingTemplate,
    form: TrainingForm,
    setCount: Int,
    onSave: (WorkoutLog) -> Unit
) {
    val parsedDate = runCatching { LocalDate.parse(form.dateText.trim()) }.getOrNull()
    if (parsedDate == null) {
        form.status = "Date must use YYYY-MM-DD."
        return
    }
    val timestamp = parsedDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    if (selected.kind == "strength") {
        val kg = form.weight.toDoubleOrNull()
        val reps = form.repsPerSet.map { it.toIntOrNull() ?: 0 }
        if (kg == null || kg <= 0 || setCount !in 1..15 || reps.any { it <= 0 }) {
            form.status = "Enter a valid load, set count, and reps for every set."
        } else {
            onSave(
                WorkoutLog(
                    profileId = profileId, activity = selected.name, category = selected.category,
                    date = timestamp, minutes = 0, calories = 0, loadKg = kg,
                    sets = setCount, reps = reps.sum(), repsPerSet = reps
                )
            )
            form.status = "Saved: ${selected.name} · ${reps.sum()} total reps."
        }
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
            (form.avgHeartRate.isNotBlank() && (heartRateValue == null || heartRateValue !in 30..240))
        if (mins == null || mins <= 0 || invalidOptional) {
            form.status = "Enter a valid duration. Optional metrics must be non-negative numbers."
        } else {
            onSave(
                WorkoutLog(
                    profileId = profileId, activity = selected.name, category = selected.category,
                    date = timestamp, minutes = mins, calories = 0,
                    distanceKm = distanceParsed ?: 0.0,
                    speedKph = speedValue, inclinePercent = inclineValue,
                    resistanceLevel = resistanceValue, cadencePerMin = cadenceValue,
                    averageHeartRateBpm = heartRateValue
                )
            )
            form.status = "Saved: ${selected.name} · $mins minutes."
        }
    }
}

@Composable
private fun HistoryPanel(
    selectedName: String,
    logs: List<WorkoutLog>,
    onDelete: (String) -> Unit,
    listState: LazyListState?,
    modifier: Modifier
) {
    GlassPanel(modifier) {
        Column(Modifier.padding(18.dp)) {
            SectionLabel("SESSION HISTORY")
            Text("$selectedName · ${logs.size} recorded sessions", color = MutedText, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            Box(Modifier.padding(top = 12.dp))
            if (logs.isEmpty()) {
                Text("No sessions recorded for $selectedName yet.", color = MutedText, modifier = Modifier.padding(top = 12.dp))
            } else if (listState != null) {
                LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    items(logs, key = { it.id }) { log -> HistoryItem(log, onDelete) }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    logs.forEach { log -> HistoryItem(log, onDelete) }
                }
            }
        }
    }
}

@Composable
private fun HistoryItem(log: WorkoutLog, onDelete: (String) -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Color(0x1AFFFFFF)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(log.activity, color = InkWhite, fontWeight = FontWeight.SemiBold)
            Text(formatIsoDate(log.date), color = MutedText, fontSize = 10.sp)
            Text(
                if (log.sets > 0) "${formatNumber(log.loadKg)} kg · ${log.sets} sets · ${log.reps} reps"
                else buildString {
                    append("${log.minutes} min")
                    if (log.distanceKm > 0) append(" · ${formatNumber(log.distanceKm)} km")
                    if (cardioFieldsFor(log.activity).pace) {
                        paceOf(log.minutes, log.distanceKm)?.let { append(" · ${formatPace(it)}") }
                    }
                    log.speedKph?.let { append(" · ${formatNumber(it)} km/h") }
                    log.inclinePercent?.let { append(" · ${formatNumber(it)}% incline") }
                    log.resistanceLevel?.let { append(" · resistance ${formatNumber(it)}") }
                    log.cadencePerMin?.let { append(" · ${formatNumber(it)}/min") }
                    log.averageHeartRateBpm?.let { append(" · avg HR $it bpm") }
                },
                color = AccentCyan, fontSize = 12.sp
            )
            if (log.repsPerSet.isNotEmpty()) {
                Text("Set breakdown: ${log.repsPerSet.joinToString(" / ")}", color = MutedText, fontSize = 10.sp)
            }
        }
        GlowButton("Delete", primary = false, danger = true) { onDelete(log.id) }
    }
}
