package com.fady.fitness.shared

import java.util.UUID
import kotlin.math.roundToInt

/*
 * Live workout sessions and saved routines.
 *
 * A session is edited as text (exactly what the user typed, plus the unit chosen beside each
 * exercise's weights) and is converted to kilograms only when it is finished. It is then saved as
 * ordinary WorkoutLog records — one per exercise — so history, calories and graphs work unchanged.
 */

data class SetDraft(
    val weight: String = "",
    val reps: String = "",
    val done: Boolean = false,
    /** Exact kg when this set was pre-filled from history/routine, kept if the text is not edited. */
    val originalKg: Double? = null
)

data class ExerciseDraft(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    /** "kg" or "lbs" — the unit the weights of this exercise are typed in. */
    val unit: String = WeightUnit.KG.symbol,
    val restSeconds: Int = DEFAULT_REST_SECONDS,
    val sets: List<SetDraft> = listOf(SetDraft()),
    val effort: String = ResistanceEffort.MODERATE
) {
    val weightUnit: WeightUnit get() = WeightUnit.of(unit)
}

data class SessionDraft(
    val profileId: String,
    val startedAt: Long = System.currentTimeMillis(),
    val routineName: String? = null,
    val style: String = TrainingStyle.TRADITIONAL,
    val exercises: List<ExerciseDraft> = emptyList()
)

data class RoutineItem(
    val name: String,
    val sets: Int = 3,
    /** Target reps (or seconds for timed holds). */
    val target: Int = 10,
    /** Optional starting weight in kg. History takes priority when the exercise has been logged before. */
    val weightKg: Double? = null,
    val restSeconds: Int = DEFAULT_REST_SECONDS
)

data class Routine(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val items: List<RoutineItem> = emptyList()
)

/** Starter templates written on first run; they are ordinary routines the user can edit or delete. */
val starterRoutines: List<Routine> = listOf(
    Routine(name = "Full body — home gym", items = listOf(
        RoutineItem("Barbell Back Squat", 3, 8, restSeconds = 120),
        RoutineItem("Barbell Bench Press", 3, 8, restSeconds = 120),
        RoutineItem("One-Arm Dumbbell Row", 3, 10),
        RoutineItem("Romanian Deadlift", 3, 10, restSeconds = 120),
        RoutineItem("Landmine Press", 3, 10),
        RoutineItem("Face Pull", 3, 15, restSeconds = 60),
        RoutineItem("Plank", 3, 45, restSeconds = 60)
    )),
    Routine(name = "Upper body", items = listOf(
        RoutineItem("Barbell Bench Press", 4, 6, restSeconds = 150),
        RoutineItem("Barbell Bent-Over Row", 4, 8, restSeconds = 120),
        RoutineItem("Seated Dumbbell Shoulder Press", 3, 10),
        RoutineItem("Lat Pulldown", 3, 10),
        RoutineItem("Hammer Curl", 3, 12, restSeconds = 60),
        RoutineItem("Rope Triceps Pushdown", 3, 12, restSeconds = 60)
    )),
    Routine(name = "Lower body", items = listOf(
        RoutineItem("Barbell Back Squat", 4, 6, restSeconds = 150),
        RoutineItem("Romanian Deadlift", 3, 8, restSeconds = 120),
        RoutineItem("Dumbbell Bulgarian Split Squat", 3, 10),
        RoutineItem("Lying Leg Curl", 3, 12, restSeconds = 60),
        RoutineItem("Standing Calf Raise", 3, 15, restSeconds = 60),
        RoutineItem("Hanging Knee Raise", 3, 12, restSeconds = 60)
    ))
)

private fun canonical(name: String, custom: List<ExerciseInfo>) = ExerciseLibrary.find(name, custom)?.name ?: name

/** Most recent log of an exercise for a profile (used to pre-fill weights). */
fun lastLogFor(name: String, profileId: String, logs: List<WorkoutLog>, custom: List<ExerciseInfo> = emptyList()): WorkoutLog? {
    val c = canonical(name, custom)
    return logs.filter { it.profileId == profileId && it.sets > 0 && canonical(it.activity, custom) == c }.maxByOrNull { it.date }
}

/** Builds an exercise for a session, pre-filled from the last time it was logged, else from the routine. */
fun exerciseDraftFor(
    item: RoutineItem, profileId: String, logs: List<WorkoutLog>, unit: WeightUnit, custom: List<ExerciseInfo> = emptyList()
): ExerciseDraft {
    val last = lastLogFor(item.name, profileId, logs, custom)
    val count = item.sets.coerceIn(1, 15)
    val sets = List(count) { i ->
        val kg = when {
            last != null && last.repsPerSet.isNotEmpty() -> setLoadKg(last, i.coerceAtMost(last.repsPerSet.size - 1))
            last != null -> last.loadKg
            else -> item.weightKg
        }
        SetDraft(weight = kg?.let { weightEditText(it, unit) } ?: "", reps = item.target.toString(), originalKg = kg?.takeIf { it > 0 })
    }
    return ExerciseDraft(name = canonical(item.name, custom), unit = unit.symbol, restSeconds = item.restSeconds, sets = sets)
}

fun sessionFromRoutine(
    routine: Routine, profileId: String, logs: List<WorkoutLog>, unit: WeightUnit,
    custom: List<ExerciseInfo> = emptyList(), now: Long = System.currentTimeMillis()
) = SessionDraft(profileId, now, routine.name, exercises = routine.items.map { exerciseDraftFor(it, profileId, logs, unit, custom) })

/** Kilograms for one set, or null for an invalid entry. Blank weight = 0 kg (bodyweight). */
fun setKg(set: SetDraft, unit: WeightUnit): Double? =
    if (set.weight.isBlank()) 0.0 else WeightInput(set.weight, unit, set.originalKg).toKgOrNull()

/** A set counts when it has reps (or seconds) entered. "Done" ticks only drive the rest timer. */
fun countedSets(e: ExerciseDraft): List<SetDraft> = e.sets.filter { (it.reps.toIntOrNull() ?: 0) > 0 }

data class SessionResult(val logs: List<WorkoutLog>, val errors: List<String>, val minutes: Int)

/**
 * Converts a finished session into WorkoutLogs. Weights are converted to kg here and nowhere else.
 * Real elapsed time is shared across exercises in proportion to their sets, so the calorie estimate
 * uses measured session time (below 1 minute it falls back to the sets × (work + rest) estimate).
 */
fun finishSession(
    draft: SessionDraft, endAt: Long, bodyWeightKg: Double?, custom: List<ExerciseInfo> = emptyList(),
    zone: java.time.ZoneId = java.time.ZoneId.systemDefault()
): SessionResult {
    val errors = mutableListOf<String>()
    val elapsedMin = ((endAt - draft.startedAt) / 60000.0).coerceIn(0.0, 300.0)
    val totalSets = draft.exercises.sumOf { countedSets(it).size }
    val date = java.time.Instant.ofEpochMilli(draft.startedAt).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
    val logs = mutableListOf<WorkoutLog>()
    draft.exercises.forEach { e ->
        val sets = countedSets(e)
        if (sets.isEmpty()) return@forEach
        val info = ExerciseLibrary.find(e.name, custom)
        val loads = sets.map { setKg(it, e.weightUnit) }
        val reps = sets.map { it.reps.toIntOrNull() ?: 0 }
        when {
            loads.any { it == null || it > 1000 } -> { errors += "${e.name}: check the weights."; return@forEach }
            reps.any { it !in 1..3600 } -> { errors += "${e.name}: reps/seconds must be 1–3600."; return@forEach }
            info?.weighted == true && loads.any { it!! <= 0.0 } -> { errors += "${e.name}: enter the weight for every set."; return@forEach }
        }
        val kg = loads.map { it!! }
        val minutes = if (elapsedMin >= 1 && totalSets > 0) (elapsedMin * sets.size / totalSets).roundToInt().coerceAtLeast(1) else 0
        val block = ResistanceBlock((info?.mechanics ?: "Compound") == "Compound", sets.size, minutes.toDouble().takeIf { it > 0 }, e.restSeconds, e.effort, draft.style)
        val est = bodyWeightKg?.takeIf { it > 0 }?.let { estimateResistanceSession(listOf(block), it) }
        logs += WorkoutLog(
            profileId = draft.profileId, activity = info?.name ?: e.name, category = info?.category ?: "Custom",
            date = date, minutes = minutes, calories = est?.estimate?.gross?.mid ?: 0,
            loadKg = kg.max(), sets = sets.size, reps = reps.sum(), repsPerSet = reps,
            loadsPerSetKg = if (kg.distinct().size > 1) kg else null,
            intensityLabel = e.effort, restSeconds = e.restSeconds, trainingStyle = draft.style,
            bodyWeightKg = bodyWeightKg, caloriesLow = est?.estimate?.gross?.low, caloriesHigh = est?.estimate?.gross?.high,
            notes = draft.routineName?.let { "Session: $it" } ?: "Session"
        )
    }
    if (logs.isEmpty() && errors.isEmpty()) errors += "Enter reps for at least one set before finishing."
    return SessionResult(if (errors.isEmpty()) logs else emptyList(), errors, elapsedMin.roundToInt())
}

/** Saves the session's exercises as a routine (targets from the most common reps; weights in kg). */
fun routineFromSession(name: String, draft: SessionDraft): Routine = Routine(
    name = name.trim(),
    items = draft.exercises.filter { it.sets.isNotEmpty() }.map { e ->
        val reps = e.sets.mapNotNull { it.reps.toIntOrNull() }.filter { it > 0 }
        val target = reps.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: 10
        val firstKg = e.sets.firstNotNullOfOrNull { setKg(it, e.weightUnit)?.takeIf { kg -> kg > 0 } }
        RoutineItem(e.name, e.sets.size, target, firstKg, e.restSeconds)
    }
)

fun validateRoutine(r: Routine): String? = when {
    r.name.isBlank() -> "Give the routine a name."
    r.items.isEmpty() -> "Add at least one exercise."
    r.items.any { it.sets !in 1..15 } -> "Sets must be 1–15."
    r.items.any { it.target !in 1..3600 } -> "Targets must be 1–3600."
    r.items.any { it.restSeconds !in 0..900 } -> "Rest must be 0–900 seconds."
    else -> null
}
