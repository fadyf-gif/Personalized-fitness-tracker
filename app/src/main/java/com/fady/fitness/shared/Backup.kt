package com.fady.fitness.shared

/*
 * One-file backup of everything the app stores. Plain JSON, written to a location the user picks
 * (Downloads, Google Drive, USB…), so it works offline and can be moved to a new phone.
 * Profile photos are referenced by on-device path only and are not copied into the backup.
 */

const val BACKUP_FORMAT = "personalized-fitness-tracker-backup"
const val BACKUP_VERSION = 1

data class BackupBundle(
    val format: String? = BACKUP_FORMAT,
    val version: Int? = BACKUP_VERSION,
    val exportedAt: Long? = null,
    val appVersion: String? = null,
    val weightUnit: String? = null,
    val profiles: List<FitnessProfile>? = null,
    val workouts: List<WorkoutLog>? = null,
    val customExercises: List<TrainingTemplate>? = null,
    val foods: List<FoodEntry>? = null,
    val savedFoods: List<SavedFood>? = null,
    val savedMeals: List<SavedMeal>? = null,
    val routines: List<Routine>? = null
)

data class BackupSummary(
    val profiles: Int, val workouts: Int, val foods: Int, val savedFoods: Int,
    val savedMeals: Int, val routines: Int, val customExercises: Int, val exportedAt: Long?
) {
    fun describe(): String = "$profiles profile${if (profiles == 1) "" else "s"}, $workouts workouts, $foods food entries, " +
        "$savedFoods frequent foods, $savedMeals saved meals, $routines routines, $customExercises custom exercises"
}

fun BackupBundle.summary() = BackupSummary(
    profiles.orEmpty().size, workouts.orEmpty().size, foods.orEmpty().size, savedFoods.orEmpty().size,
    savedMeals.orEmpty().size, routines.orEmpty().size, customExercises.orEmpty().size, exportedAt
)

/** Returns an error message, or null when the file looks like a usable backup. */
fun validateBackup(b: BackupBundle?): String? = when {
    b == null -> "The file is empty or is not a backup."
    b.format != BACKUP_FORMAT -> "This file is not a Personalized Fitness Tracker backup."
    (b.version ?: 0) > BACKUP_VERSION -> "This backup was made by a newer version of the app. Update the app first."
    (b.version ?: 0) < 1 -> "This backup's version is not recognised."
    b.profiles.isNullOrEmpty() && b.workouts.isNullOrEmpty() && b.foods.isNullOrEmpty() -> "The backup contains no profiles, workouts or food entries."
    b.profiles.orEmpty().any { it.id.isNullOrBlank() || it.name.isNullOrBlank() } -> "A profile in the backup is missing its id or name."
    b.workouts.orEmpty().any { it.id.isNullOrBlank() || it.profileId.isNullOrBlank() || it.activity.isNullOrBlank() } -> "A workout in the backup is incomplete."
    b.foods.orEmpty().any { it.id.isNullOrBlank() || it.profileId.isNullOrBlank() || it.name.isNullOrBlank() } -> "A food entry in the backup is incomplete."
    else -> null
}

/** Adds incoming records whose key is new; records already on the device are kept as they are. */
fun <T> mergeByKey(existing: List<T>, incoming: List<T>, key: (T) -> String): List<T> {
    val seen = existing.map(key).toHashSet()
    return existing + incoming.filter { seen.add(key(it)) }
}

data class AppData(
    val profiles: List<FitnessProfile>,
    val workouts: List<WorkoutLog>,
    val customExercises: List<TrainingTemplate>,
    val foods: List<FoodEntry>,
    val savedFoods: List<SavedFood>,
    val savedMeals: List<SavedMeal>,
    val routines: List<Routine>
)

fun AppData.toBackup(now: Long, unit: WeightUnit, appVersion: String) = BackupBundle(
    BACKUP_FORMAT, BACKUP_VERSION, now, appVersion, unit.name,
    profiles, workouts, customExercises, foods, savedFoods, savedMeals, routines
)

/** Merge keeps everything on the device and adds anything new from the backup. */
fun AppData.mergedWith(b: BackupBundle) = AppData(
    mergeByKey(profiles, b.profiles.orEmpty()) { it.id },
    mergeByKey(workouts, b.workouts.orEmpty()) { it.id },
    mergeByKey(customExercises, b.customExercises.orEmpty()) { it.name.lowercase() },
    mergeByKey(foods, b.foods.orEmpty()) { it.id },
    mergeByKey(savedFoods, b.savedFoods.orEmpty()) { it.name.lowercase() },
    mergeByKey(savedMeals, b.savedMeals.orEmpty()) { it.name.lowercase() },
    mergeByKey(routines, b.routines.orEmpty()) { it.id }
)

/** Replace swaps the device data for the backup's contents. */
fun BackupBundle.toAppData() = AppData(
    profiles.orEmpty(), workouts.orEmpty(), customExercises.orEmpty(), foods.orEmpty(),
    savedFoods.orEmpty(), savedMeals.orEmpty(), routines.orEmpty()
)
