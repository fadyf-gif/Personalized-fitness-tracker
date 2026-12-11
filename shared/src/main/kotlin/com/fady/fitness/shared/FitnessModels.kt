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
    val weightHistory: List<WeightEntry> = emptyList()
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
    val notes: String = ""
)
data class TrainingTemplate(
    val name: String,
    val category: String,
    val met: Double,
    val kind: String
)

val trainingTemplates = listOf(
    TrainingTemplate("Resistance training / weights", "Strength", 5.0, "strength"),
    TrainingTemplate("Bodyweight circuit", "Strength", 6.0, "strength"),
    TrainingTemplate("Powerlifting", "Strength", 6.0, "strength"),
    TrainingTemplate("CrossFit / HIIT", "Conditioning", 8.0, "cardio"),
    TrainingTemplate("Treadmill running", "Cardio", 8.3, "distance"),
    TrainingTemplate("Outdoor running", "Cardio", 8.3, "distance"),
    TrainingTemplate("Walking", "Cardio", 3.5, "distance"),
    TrainingTemplate("Hiking", "Cardio", 6.0, "distance"),
    TrainingTemplate("Cycling", "Cardio", 7.5, "distance"),
    TrainingTemplate("Stationary bike", "Cardio", 6.8, "distance"),
    TrainingTemplate("Jump rope", "Cardio", 11.8, "rope"),
    TrainingTemplate("Swimming", "Cardio", 7.0, "distance"),
    TrainingTemplate("Rowing machine", "Cardio", 7.0, "distance"),
    TrainingTemplate("Elliptical", "Cardio", 5.0, "cardio"),
    TrainingTemplate("Stair climber", "Cardio", 8.0, "cardio"),
    TrainingTemplate("Dance / Zumba", "Sport", 5.5, "cardio"),
    TrainingTemplate("Basketball", "Sport", 6.5, "cardio"),
    TrainingTemplate("Soccer / football", "Sport", 7.0, "cardio"),
    TrainingTemplate("Tennis", "Sport", 7.3, "cardio"),
    TrainingTemplate("Badminton", "Sport", 5.5, "cardio"),
    TrainingTemplate("Volleyball", "Sport", 4.0, "cardio"),
    TrainingTemplate("Boxing / heavy bag", "Sport", 7.8, "cardio"),
    TrainingTemplate("Martial arts", "Sport", 7.0, "cardio"),
    TrainingTemplate("Golf", "Sport", 4.8, "distance"),
    TrainingTemplate("Yoga", "Mobility", 2.5, "cardio"),
    TrainingTemplate("Pilates", "Mobility", 3.0, "cardio"),
    TrainingTemplate("Stretching / mobility", "Mobility", 2.3, "cardio"),
    TrainingTemplate("Skating", "Sport", 7.0, "distance"),
    TrainingTemplate("Skiing", "Sport", 6.0, "distance"),
    TrainingTemplate("Custom activity", "Custom", 4.0, "cardio")
)


/** MET-based gross energy estimate; this is an estimate, not a measured calorie value. */
fun estimateCalories(met: Double, bodyWeightKg: Double, durationMinutes: Int): Int {
    if (met <= 0.0 || bodyWeightKg <= 0.0 || durationMinutes <= 0) return 0
    return (met * 3.5 * bodyWeightKg / 200.0 * durationMinutes).toInt()
}
