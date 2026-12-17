package com.fady.fitness.desktop

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fady.fitness.shared.*
import kotlinx.coroutines.delay

/** Training tab: guided workout sessions (with routines) or the original quick log form. */
@Composable
internal fun TrainingTab(
    profile: FitnessProfile,
    logs: List<WorkoutLog>,
    customs: List<TrainingTemplate>,
    routines: List<Routine>,
    session: SessionDraft?,
    ui: UiState,
    portrait: Boolean,
    onSession: (SessionDraft?) -> Unit,
    onRoutines: (List<Routine>) -> Unit,
    onSaveLogs: (List<WorkoutLog>) -> Unit,
    onSave: (WorkoutLog) -> Unit,
    onDelete: (String) -> Unit,
    onAddCustom: (TrainingTemplate) -> Unit,
    onUpdate: (WorkoutLog) -> Unit
) {
    val mine = session?.takeIf { it.profileId == profile.id }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectChip(if (mine != null) "● Workout in progress" else "Workout & routines", ui.trainingMode == "Workout", Modifier.weight(1f)) { ui.trainingMode = "Workout" }
            SelectChip("Quick log & history", ui.trainingMode == "Quick", Modifier.weight(1f)) { ui.trainingMode = "Quick" }
        }
        Box(Modifier.weight(1f)) {
            if (ui.trainingMode == "Quick") {
                TrainingScreen(
                    profile, logs, customs, ui.trainingForm, ui.trainingFormScroll, ui.trainingPageScroll, ui.historyListState,
                    portrait, onSave, onDelete, onAddCustom, onUpdate
                )
            } else {
                SessionScreen(profile, logs, customs, routines, session, ui, onSession, onRoutines, onSaveLogs)
            }
        }
    }
}

@Composable
private fun SessionScreen(
    profile: FitnessProfile,
    logs: List<WorkoutLog>,
    customs: List<TrainingTemplate>,
    routines: List<Routine>,
    session: SessionDraft?,
    ui: UiState,
    onSession: (SessionDraft?) -> Unit,
    onRoutines: (List<Routine>) -> Unit,
    onSaveLogs: (List<WorkoutLog>) -> Unit
) {
    val custom = remember(customs) { customs.map { it.toExerciseInfo() } }
    val otherProfileSession = session != null && session.profileId != profile.id
    val active = session?.takeIf { it.profileId == profile.id }

    if (ui.sessionLibraryOpen) {
        ExerciseLibraryDialog(custom, onDismiss = { ui.sessionLibraryOpen = false }) { e ->
            ui.sessionLibraryOpen = false
            if (!e.isResistance) { ui.sessionStatus = "${e.name} is a duration activity — log it from Quick log."; return@ExerciseLibraryDialog }
            val edit = ui.editingRoutine
            if (edit != null) {
                ui.editingRoutine = edit.copy(items = edit.items + RoutineItemEdit(e.name, "3", if (e.measure == "seconds") "30" else "10", "", UnitPrefs.unit, DEFAULT_REST_SECONDS.toString(), null))
            } else if (active != null) {
                onSession(active.copy(exercises = active.exercises + exerciseDraftFor(RoutineItem(e.name, 3, if (e.measure == "seconds") 30 else 10), profile.id, logs, UnitPrefs.unit, custom)))
            }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(ui.sessionScroll), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (ui.sessionStatus.isNotBlank()) Text(ui.sessionStatus, color = AccentCyan, fontSize = 12.sp)
        when {
            ui.editingRoutine != null -> RoutineEditor(ui, routines, onRoutines)
            active != null -> ActiveSession(profile, logs, custom, active, ui, onSession, onRoutines, routines, onSaveLogs)
            else -> {
                if (otherProfileSession) {
                    GlassPanel(Modifier.fillMaxWidth()) {
                        Text("Another profile has a workout in progress. Finish it from that profile, or start a new one here (the other will be discarded).",
                            color = AmberSoft, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
                    }
                }
                StartPanel(profile, logs, custom, routines, ui, onSession, onRoutines)
            }
        }
    }
}

@Composable
private fun StartPanel(
    profile: FitnessProfile, logs: List<WorkoutLog>, custom: List<ExerciseInfo>, routines: List<Routine>,
    ui: UiState, onSession: (SessionDraft?) -> Unit, onRoutines: (List<Routine>) -> Unit
) {
    var deleting by remember { mutableStateOf<Routine?>(null) }
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("START A WORKOUT")
            Text("Log each set as you go — different weights per set, a rest timer, and the session's real duration for the calorie estimate.", color = MutedText, fontSize = 12.sp)
            GlowButton("Start empty workout", Modifier.fillMaxWidth()) {
                ui.sessionStatus = ""; onSession(SessionDraft(profile.id))
            }
        }
    }
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("ROUTINES", Modifier.weight(1f))
                GlowButton("+ New routine", primary = false) { ui.editingRoutine = RoutineEdit.of(null, UnitPrefs.unit) }
            }
            if (routines.isEmpty()) Text("No routines yet. Create one, or finish a workout and save it as a routine.", color = MutedText, fontSize = 12.sp)
            routines.forEach { r ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0x1AFFFFFF)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(r.name, color = InkWhite, fontWeight = FontWeight.Bold)
                    Text(r.items.joinToString(" · ") { "${it.name} ${it.sets}×${it.target}" }, color = MutedText, fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlowButton("Start", Modifier.weight(1f)) {
                            ui.sessionStatus = ""
                            onSession(sessionFromRoutine(r, profile.id, logs, UnitPrefs.unit, custom))
                        }
                        GlowButton("Edit", primary = false) { ui.editingRoutine = RoutineEdit.of(r, UnitPrefs.unit) }
                        GlowButton("Delete", primary = false, danger = true) { deleting = r }
                    }
                }
            }
            Text("Starting weights come from the last time you logged each exercise, shown in ${UnitPrefs.unit.symbol}.", color = MutedText, fontSize = 10.sp)
        }
    }
    deleting?.let { r ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete \"${r.name}\"?") },
            text = { Text("This removes the routine only. Workouts you logged with it stay in your history.") },
            confirmButton = { TextButton(onClick = { onRoutines(routines.filterNot { it.id == r.id }); deleting = null }) { Text("Delete", color = DangerSoft) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } }
        )
    }
}

private fun fmtClock(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

private fun restAlert(context: Context) {
    runCatching {
        val v: Vibrator? = if (Build.VERSION.SDK_INT >= 31) (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        else @Suppress("DEPRECATION") (context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)
        v?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 250, 150, 250), -1))
    }
    runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80).startTone(ToneGenerator.TONE_PROP_BEEP2, 300) }
}

@Composable
private fun ActiveSession(
    profile: FitnessProfile, logs: List<WorkoutLog>, custom: List<ExerciseInfo>, s: SessionDraft, ui: UiState,
    onSession: (SessionDraft?) -> Unit, onRoutines: (List<Routine>) -> Unit, routines: List<Routine>, onSaveLogs: (List<WorkoutLog>) -> Unit
) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var alerted by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(250) } }
    val restLeft = ui.restEndsAt?.let { ((it - now) / 1000.0).let { r -> kotlin.math.ceil(r).toLong() } }
    LaunchedEffect(restLeft) {
        if (restLeft != null && restLeft <= 0 && !alerted) { alerted = true; restAlert(context) }
        if (restLeft != null && restLeft > 0) alerted = false
    }
    fun update(e: ExerciseDraft) = onSession(s.copy(exercises = s.exercises.map { if (it.id == e.id) e else it }))
    fun startRest(seconds: Int, label: String) {
        if (seconds <= 0) return
        ui.restTotalSeconds = seconds; ui.restLabel = label; ui.restEndsAt = System.currentTimeMillis() + seconds * 1000L
    }

    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SectionLabel((s.routineName ?: "Workout").uppercase())
                    Text(fmtClock((now - s.startedAt) / 1000), color = InkWhite, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("${s.exercises.sumOf { countedSets(it).size }} sets logged", color = AccentCyan, fontSize = 12.sp)
                    Text("Weights shown per exercise", color = MutedText, fontSize = 10.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectChip("Traditional sets", s.style == TrainingStyle.TRADITIONAL, Modifier.weight(1f)) { onSession(s.copy(style = TrainingStyle.TRADITIONAL)) }
                SelectChip("Circuit / supersets", s.style == TrainingStyle.CIRCUIT, Modifier.weight(1f)) { onSession(s.copy(style = TrainingStyle.CIRCUIT)) }
            }
        }
    }

    if (restLeft != null) {
        val done = restLeft <= 0
        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (done) "REST COMPLETE — NEXT SET" else "REST · ${ui.restLabel.uppercase()}", color = if (done) GoodGreen else AccentCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(if (done) "Go!" else fmtClock(restLeft), color = if (done) GoodGreen else InkWhite, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    }
                    if (!done) {
                        GlowButton("−15", primary = false) { ui.restEndsAt = (ui.restEndsAt ?: now) - 15_000 }
                        Box(Modifier.width(6.dp))
                        GlowButton("+15", primary = false) { ui.restEndsAt = (ui.restEndsAt ?: now) + 15_000 }
                        Box(Modifier.width(6.dp))
                    }
                    GlowButton(if (done) "Dismiss" else "Skip", primary = done) { ui.restEndsAt = null }
                }
                if (!done) ProgressBar(1f - restLeft / ui.restTotalSeconds.coerceAtLeast(1).toFloat(), AccentCyan)
            }
        }
    }

    s.exercises.forEachIndexed { idx, e -> ExerciseCard(profile, logs, custom, e, idx, s, ::update, onSession, ::startRest) }

    GlowButton("+ Add exercise", Modifier.fillMaxWidth(), primary = false) { ui.sessionLibraryOpen = true }

    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            GlowButton("Finish & save workout", Modifier.fillMaxWidth()) {
                val r = finishSession(s, System.currentTimeMillis(), bodyWeightOn(profile, System.currentTimeMillis()).takeIf { it > 0 }, custom)
                if (r.errors.isNotEmpty()) { ui.sessionStatus = r.errors.joinToString("  "); return@GlowButton }
                onSaveLogs(r.logs)
                ui.restEndsAt = null
                val day = epochDayOf(r.logs.first().date)
                val est = estimateResistanceDay(logs.filter { it.profileId == profile.id && epochDayOf(it.date) == day } + r.logs, profile, custom)
                ui.sessionStatus = "Saved ${r.logs.size} exercises · ${r.logs.sumOf { it.sets }} sets · ${r.minutes} min" +
                    (est?.let { " · today's resistance estimate ${it.estimate.gross.label()}" } ?: "") + ". See them in Quick log & history or Progress."
                onSession(null)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                NeonField(ui.routineName, { ui.routineName = it }, "Save as routine — name", Modifier.weight(1f))
                GlowButton("Save", primary = false) {
                    val r = routineFromSession(ui.routineName.ifBlank { s.routineName.orEmpty() }, s)
                    val err = validateRoutine(r)
                    if (err != null) { ui.sessionStatus = err; return@GlowButton }
                    val existing = routines.firstOrNull { it.name.equals(r.name, true) }
                    onRoutines(if (existing != null) routines.map { if (it.id == existing.id) r.copy(id = existing.id) else it } else routines + r)
                    ui.sessionStatus = "${if (existing != null) "Updated" else "Saved"} routine \"${r.name}\"."; ui.routineName = ""
                }
            }
            GlowButton("Discard workout", Modifier.fillMaxWidth(), primary = false, danger = true) { confirmDiscard = true }
        }
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Discard this workout?") },
            text = { Text("Nothing from this session will be saved. Your earlier history is not affected.") },
            confirmButton = { TextButton(onClick = { confirmDiscard = false; ui.restEndsAt = null; ui.sessionStatus = "Workout discarded."; onSession(null) }) { Text("Discard", color = DangerSoft) } },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Keep going") } }
        )
    }
}

@Composable
private fun ExerciseCard(
    profile: FitnessProfile, logs: List<WorkoutLog>, custom: List<ExerciseInfo>, e: ExerciseDraft, idx: Int, s: SessionDraft,
    update: (ExerciseDraft) -> Unit, onSession: (SessionDraft?) -> Unit, startRest: (Int, String) -> Unit
) {
    val info = ExerciseLibrary.find(e.name, custom)
    val seconds = info?.measure == "seconds"
    val last = remember(e.name, logs) { lastLogFor(e.name, profile.id, logs, custom) }
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(e.name, color = InkWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(listOfNotNull(info?.equipment, info?.mechanics, if (info?.weighted == false) "bodyweight (add load if used)" else null).joinToString(" · "), color = MutedText, fontSize = 10.sp)
                }
                Text("↑", color = if (idx > 0) AccentCyan else MutedText, fontSize = 18.sp, modifier = Modifier.clickable(enabled = idx > 0) {
                    val l = s.exercises.toMutableList(); l.add(idx - 1, l.removeAt(idx)); onSession(s.copy(exercises = l))
                }.padding(6.dp))
                Text("↓", color = if (idx < s.exercises.size - 1) AccentCyan else MutedText, fontSize = 18.sp, modifier = Modifier.clickable(enabled = idx < s.exercises.size - 1) {
                    val l = s.exercises.toMutableList(); l.add(idx + 1, l.removeAt(idx)); onSession(s.copy(exercises = l))
                }.padding(6.dp))
                Text("✕", color = DangerSoft, modifier = Modifier.clickable { onSession(s.copy(exercises = s.exercises.filterNot { it.id == e.id })) }.padding(6.dp))
            }
            if (last != null) {
                Text(
                    "Last time (${formatDate(last.date)}): " + last.repsPerSet.indices.joinToString(", ") { i ->
                        val kg = setLoadKg(last, i); (if (kg > 0) "${weightNumber(kg, UnitPrefs.unit)}×" else "") + last.repsPerSet[i]
                    } + if (last.loadKg > 0) " (${UnitPrefs.unit.symbol})" else "",
                    color = GoldPill, fontSize = 11.sp
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Weights in", color = MutedText, fontSize = 11.sp)
                WeightUnit.entries.forEach { u -> SelectChip(u.symbol, e.weightUnit == u) { update(e.copy(unit = u.symbol)) } }
                Box(Modifier.weight(1f))
                NeonField(e.restSeconds.toString(), { v -> update(e.copy(restSeconds = v.filter(Char::isDigit).take(3).toIntOrNull()?.coerceAtMost(900) ?: 0)) }, "Rest s", Modifier.width(96.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ResistanceEffort.all.forEach { ef -> SelectChip(ef, e.effort == ef, Modifier.weight(1f)) { update(e.copy(effort = ef)) } }
            }
            e.sets.forEachIndexed { i, set ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (set.done) GoodGreen.copy(alpha = 0.12f) else Color.Transparent).padding(2.dp)) {
                    Text("${i + 1}", color = MutedText, fontWeight = FontWeight.Bold, modifier = Modifier.width(18.dp))
                    NeonField(set.weight, { v -> update(e.copy(sets = e.sets.mapIndexed { j, st -> if (j == i) st.copy(weight = v.filter { c -> c.isDigit() || c == '.' }) else st })) },
                        e.weightUnit.symbol, Modifier.weight(1f))
                    NeonField(set.reps, { v -> update(e.copy(sets = e.sets.mapIndexed { j, st -> if (j == i) st.copy(reps = v.filter(Char::isDigit).take(4)) else st })) },
                        if (seconds) "sec" else "reps", Modifier.weight(1f))
                    Text(
                        if (set.done) "✓" else "○", color = if (set.done) GoodGreen else AccentCyan, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            val nowDone = !set.done
                            update(e.copy(sets = e.sets.mapIndexed { j, st -> if (j == i) st.copy(done = nowDone) else st }))
                            if (nowDone && (set.reps.toIntOrNull() ?: 0) > 0) startRest(e.restSeconds, e.name)
                        }.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    Text("✕", color = MutedText, modifier = Modifier.clickable { update(e.copy(sets = e.sets.filterIndexed { j, _ -> j != i })) }.padding(4.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlowButton("+ Add set", Modifier.weight(1f), primary = false) {
                    if (e.sets.size >= 15) return@GlowButton
                    val prev = e.sets.lastOrNull()
                    update(e.copy(sets = e.sets + SetDraft(prev?.weight.orEmpty(), prev?.reps.orEmpty(), false, prev?.originalKg)))
                }
            }
            Text("Tap ○ when a set is done to start the rest timer. Sets with reps entered are saved; empty rows are ignored.", color = MutedText, fontSize = 10.sp)
        }
    }
}

@Composable
private fun RoutineEditor(ui: UiState, routines: List<Routine>, onRoutines: (List<Routine>) -> Unit) {
    val edit = ui.editingRoutine ?: return
    fun set(items: List<RoutineItemEdit>) { ui.editingRoutine = edit.copy(items = items) }
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel(if (edit.id == null) "NEW ROUTINE" else "EDIT ROUTINE")
            NeonField(edit.name, { ui.editingRoutine = edit.copy(name = it) }, "Routine name", Modifier.fillMaxWidth())
            edit.items.forEachIndexed { i, it ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0x1AFFFFFF)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}. ${it.name}", color = InkWhite, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("↑", color = AccentCyan, modifier = Modifier.clickable(enabled = i > 0) { val l = edit.items.toMutableList(); l.add(i - 1, l.removeAt(i)); set(l) }.padding(6.dp))
                        Text("↓", color = AccentCyan, modifier = Modifier.clickable(enabled = i < edit.items.size - 1) { val l = edit.items.toMutableList(); l.add(i + 1, l.removeAt(i)); set(l) }.padding(6.dp))
                        Text("✕", color = DangerSoft, modifier = Modifier.clickable { set(edit.items.filterIndexed { j, _ -> j != i }) }.padding(6.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NeonField(it.sets, { v -> set(edit.items.mapIndexed { j, x -> if (j == i) x.copy(sets = v.filter(Char::isDigit).take(2)) else x }) }, "Sets", Modifier.weight(1f))
                        NeonField(it.target, { v -> set(edit.items.mapIndexed { j, x -> if (j == i) x.copy(target = v.filter(Char::isDigit).take(4)) else x }) },
                            if (ExerciseLibrary.find(it.name)?.measure == "seconds") "Seconds" else "Reps", Modifier.weight(1f))
                        NeonField(it.rest, { v -> set(edit.items.mapIndexed { j, x -> if (j == i) x.copy(rest = v.filter(Char::isDigit).take(3)) else x }) }, "Rest s", Modifier.weight(1f))
                    }
                    WeightField(it.weight, it.unit, { v -> set(edit.items.mapIndexed { j, x -> if (j == i) x.copy(weight = v) else x }) },
                        { u -> set(edit.items.mapIndexed { j, x -> if (j == i) x.copy(unit = u) else x }) }, "Starting weight (optional)", Modifier.fillMaxWidth())
                }
            }
            GlowButton("+ Add exercise", Modifier.fillMaxWidth(), primary = false) { ui.sessionLibraryOpen = true }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlowButton("Save routine", Modifier.weight(1f)) {
                    val (r, err) = edit.build()
                    if (r == null) { ui.sessionStatus = err.orEmpty(); return@GlowButton }
                    onRoutines(if (routines.any { it.id == r.id }) routines.map { x -> if (x.id == r.id) r else x } else routines + r)
                    ui.sessionStatus = "Routine \"${r.name}\" saved."; ui.editingRoutine = null
                }
                GlowButton("Cancel", primary = false) { ui.editingRoutine = null; ui.sessionStatus = "" }
            }
            Text("Starting weights are only used the first time; after that the app pre-fills what you last lifted.", color = MutedText, fontSize = 10.sp)
        }
    }
}
