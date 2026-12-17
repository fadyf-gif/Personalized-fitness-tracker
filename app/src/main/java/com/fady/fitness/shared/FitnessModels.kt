package com.fady.fitness.shared

import java.util.UUID

data class WeightEntry(val date: Long, val weightKg: Double)
data class FitnessProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val age: Int = 30,
    val sex: String = "Not specified",
    val heightCm: Double = 170.0,
    val weightKg: Double = 75.0,
    val bodyType: String = "Not specified",
    val photos: List<String> = emptyList(),
    val weightHistory: List<WeightEntry> = emptyList(),
    val avatarId: String = "athlete",
    val averageDailyActiveCalories: Int? = null,
    // ---- Weight-management fields (nullable: older saved profiles do not contain them) ----
    val goalWeightKg: Double? = null,
    /** Planned weekly change in kg; positive = loss. */
    val weeklyGoalKg: Double? = null,
    /** One of [ActivityLevel] names. */
    val activityLevel: String? = null,
    /** One of [EnergyMethod] names. */
    val energyMethod: String? = null,
    val measurements: List<BodyMeasurement>? = null,
    /** Legacy per-profile unit from an earlier build; only read once to seed the global setting. Data is always stored in kg. */
    val weightUnit: String? = null
)

data class BodyMeasurement(
    val date: Long,
    val waistCm: Double? = null,
    val hipCm: Double? = null,
    val chestCm: Double? = null,
    val armCm: Double? = null,
    val thighCm: Double? = null
)
data class WorkoutLog(
    val id: String = UUID.randomUUID().toString(),
    val profileId: String,
    val activity: String,
    val category: String,
    val date: Long = System.currentTimeMillis(),
    val minutes: Int,
    val calories: Int,
    val loadKg: Double = 0.0,
    val sets: Int = 0,
    val reps: Int = 0,
    val distanceKm: Double = 0.0,
    val skips: Int = 0,
    val notes: String = "",
    val repsPerSet: List<Int> = emptyList(),
    val speedKph: Double? = null,
    val inclinePercent: Double? = null,
    val resistanceLevel: Double? = null,
    val cadencePerMin: Double? = null,
    val averageHeartRateBpm: Int? = null,
    // ---- Calorie-estimate inputs and results (nullable for older saved logs) ----
    /** Intensity label chosen for duration activities, or effort level for resistance training. */
    val intensityLabel: String? = null,
    /** MET used for duration activities at the time of logging. */
    val met: Double? = null,
    /** Rest between sets (resistance). */
    val restSeconds: Int? = null,
    /** "Traditional" or "Circuit" for resistance work. */
    val trainingStyle: String? = null,
    /** Body weight used for the estimate (kg). */
    val bodyWeightKg: Double? = null,
    /** Gross calorie estimate range stored for the record; recalculated from inputs when displayed. */
    val caloriesLow: Int? = null,
    val caloriesHigh: Int? = null,
    /** Per-set loads in kg (same order as repsPerSet) when sets used different weights; null = loadKg for every set. */
    val loadsPerSetKg: List<Double>? = null
)
data class TrainingTemplate(
    val name: String,
    val category: String,
    val met: Double,
    val kind: String,
    /** Added in the library upgrade; null for custom exercises saved by older versions. */
    val equipment: String? = null
)

/**
 * Backwards-compatible catalogue view of the full exercise library. Older code and saved logs refer to
 * exercises by name; every name from the original catalogue still exists in [ExerciseLibrary].
 */
val trainingTemplates: List<TrainingTemplate> by lazy { ExerciseLibrary.all.map { it.toTemplate() } }

/** MET-based gross energy estimate; an estimate, not a measured calorie value. */
fun estimateCalories(met: Double, bodyWeightKg: Double, durationMinutes: Int): Int {
    if (met <= 0.0 || bodyWeightKg <= 0.0 || durationMinutes <= 0) return 0
    return (met * 3.5 * bodyWeightKg / 200.0 * durationMinutes).toInt()
}
