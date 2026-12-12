package com.fady.fitness.desktop

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.fady.fitness.shared.FitnessProfile
import com.fady.fitness.shared.WorkoutLog
import com.fady.fitness.shared.TrainingTemplate
import com.fady.fitness.shared.trainingTemplates
import com.github.sarxos.webcam.Webcam
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.awt.image.BufferedImage
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.imageio.ImageIO
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

// ---------------------------------------------------------------------------------------------
// Persistence — identical file locations and JSON shapes as before, so saved data stays valid.
// ---------------------------------------------------------------------------------------------
private val gson = Gson()
private val appDirectory: File by lazy {
    File(System.getProperty("user.home"), ".personalized-fitness-tracker").apply { mkdirs() }
}
private val workoutFile get() = File(appDirectory, "workouts.json")
private val profileFile get() = File(appDirectory, "profile.json")
private val customExerciseFile get() = File(appDirectory, "custom-exercises.json")

internal fun loadLogs(): List<WorkoutLog> = runCatching {
    if (!workoutFile.exists()) emptyList()
    else (gson.fromJson<List<WorkoutLog>>(workoutFile.readText(), object : TypeToken<List<WorkoutLog>>() {}.type) ?: emptyList())
        .map { it.copy(repsPerSet = it.repsPerSet ?: emptyList()) }
}.getOrDefault(emptyList())

internal fun saveLogs(logs: List<WorkoutLog>) { workoutFile.writeText(gson.toJson(logs)) }

private fun emptyProfile() = FitnessProfile(name = "My profile", age = 0, heightCm = 0.0, weightKg = 0.0)

internal fun loadProfile(): FitnessProfile = runCatching {
    if (!profileFile.exists()) emptyProfile()
    else {
        val loaded = gson.fromJson<FitnessProfile>(profileFile.readText(), FitnessProfile::class.java) ?: emptyProfile()
        loaded.copy(
            name = loaded.name ?: "My profile",
            sex = loaded.sex ?: "Not specified",
            photos = loaded.photos ?: emptyList(),
            weightHistory = loaded.weightHistory ?: emptyList(),
            avatarId = loaded.avatarId ?: "athlete"
        )
    }
}.getOrDefault(emptyProfile())

internal fun saveProfile(profile: FitnessProfile) { profileFile.writeText(gson.toJson(profile)) }

internal fun loadCustomExercises(): List<TrainingTemplate> = runCatching {
    if (!customExerciseFile.exists()) emptyList()
    else gson.fromJson<List<TrainingTemplate>>(customExerciseFile.readText(), object : TypeToken<List<TrainingTemplate>>() {}.type) ?: emptyList()
}.getOrDefault(emptyList())

internal fun saveCustomExercises(items: List<TrainingTemplate>) { customExerciseFile.writeText(gson.toJson(items)) }

internal fun chooseProfilePhoto(): String? {
    val chooser = JFileChooser().apply {
        dialogTitle = "Choose a profile photo"
        fileFilter = FileNameExtensionFilter("Image files", "jpg", "jpeg", "png", "bmp")
    }
    if (chooser.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) return null
    val source = chooser.selectedFile
    return runCatching {
        val extension = source.extension.ifBlank { "jpg" }.lowercase()
        val destination = File(appDirectory, "profile-photo-${System.currentTimeMillis()}.$extension")
        source.copyTo(destination, overwrite = true)
        destination.absolutePath
    }.getOrNull()
}

internal fun captureWebcamPhoto(): String? {
    var webcam: Webcam? = null
    return try {
        webcam = Webcam.getDefault() ?: return null
        webcam.open()
        val image: BufferedImage? = webcam.image
        webcam.close()
        if (image == null) null else {
            val destination = File(appDirectory, "profile-camera-${System.currentTimeMillis()}.jpg")
            ImageIO.write(image, "JPG", destination)
            destination.absolutePath
        }
    } catch (_: Exception) {
        null
    } finally {
        runCatching { if (webcam?.isOpen == true) webcam.close() }
    }
}

// ---------------------------------------------------------------------------------------------
// Calculations — unchanged logic.
// ---------------------------------------------------------------------------------------------
internal fun bmiValue(weightKg: Double, heightCm: Double): Double? {
    if (weightKg <= 0.0 || heightCm <= 0.0) return null
    val heightM = heightCm / 100.0
    return weightKg / (heightM * heightM)
}

internal fun bmiLabel(bmi: Double): String = when {
    bmi < 18.5 -> "Below healthy range"
    bmi < 25.0 -> "Healthy range"
    bmi < 30.0 -> "Above healthy range"
    else -> "Obesity range"
}

internal fun basalMetabolicRate(age: Int, sex: String, weightKg: Double, heightCm: Double): Int? {
    if (age <= 0 || weightKg <= 0.0 || heightCm <= 0.0 || sex !in listOf("Male", "Female")) return null
    val value = 10.0 * weightKg + 6.25 * heightCm - 5.0 * age + if (sex == "Male") 5.0 else -161.0
    return value.toInt()
}

internal fun formatNumber(value: Double): String = if (value % 1.0 == 0.0) value.toInt().toString() else String.format("%.1f", value)

internal fun formatDate(timestamp: Long): String = runCatching {
    java.time.Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
        .format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
}.getOrDefault("—")

internal fun formatShortDate(timestamp: Long, includeYear: Boolean): String = runCatching {
    java.time.Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
        .format(DateTimeFormatter.ofPattern(if (includeYear) "MMM d yy" else "MMM d"))
}.getOrDefault("—")

internal fun formatIsoDate(timestamp: Long): String = runCatching {
    java.time.Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate().toString()
}.getOrDefault("—")

/** Pace in minutes per km, e.g. 5.5 -> "5:30 /km". */
internal fun formatPace(minutesPerKm: Double): String {
    val total = (minutesPerKm * 60.0).toInt()
    return "%d:%02d /km".format(total / 60, total % 60)
}

internal fun paceOf(minutes: Int, distanceKm: Double): Double? =
    if (minutes > 0 && distanceKm > 0.0) minutes / distanceKm else null

internal fun formatInput(value: Double): String = if (value <= 0.0) "" else formatNumber(value)

// ---------------------------------------------------------------------------------------------
// Which monitoring variables belong to which cardio exercise.
// ---------------------------------------------------------------------------------------------
internal data class CardioFields(
    val speed: Boolean = false,
    val incline: Boolean = false,
    val resistance: Boolean = false,
    val cadence: Boolean = false,
    val distance: Boolean = false,
    /** Pace is derived from duration and distance, not typed in. */
    val pace: Boolean = false
)

internal fun cardioFieldsFor(exerciseName: String): CardioFields {
    val n = exerciseName.lowercase()
    return when {
        n.contains("treadmill") -> CardioFields(speed = true, incline = true)
        n.contains("stationary") -> CardioFields(resistance = true, distance = true)
        n.contains("elliptical") || n.contains("stair climber") -> CardioFields(resistance = true)
        n.contains("outdoor cycling") -> CardioFields(speed = true, distance = true)
        n.contains("cycling") -> CardioFields(speed = true, distance = true)
        n.contains("rowing") -> CardioFields(cadence = true, distance = true)
        n.contains("jump rope") || n.contains("battle ropes") -> CardioFields(cadence = true)
        listOf("walking", "running", "hiking", "rucking").any { n.contains(it) } -> CardioFields(distance = true, pace = true)
        listOf("swimming", "skating", "skiing").any { n.contains(it) } -> CardioFields(distance = true)
        else -> CardioFields()
    }
}

// ---------------------------------------------------------------------------------------------
// Form state held above the layout so it survives orientation switches and tab changes.
// ---------------------------------------------------------------------------------------------
internal class ProfileForm(p: FitnessProfile) {
    var name by mutableStateOf(p.name)
    var age by mutableStateOf(if (p.age > 0) p.age.toString() else "")
    var sex by mutableStateOf(p.sex)
    var height by mutableStateOf(formatInput(p.heightCm))
    var weight by mutableStateOf(formatInput(p.weightKg))
    var activeCalories by mutableStateOf(p.averageDailyActiveCalories?.toString().orEmpty())
    var message by mutableStateOf("Profile information is stored on this PC.")
}

internal class TrainingForm {
    var selectedName by mutableStateOf(trainingTemplates.first().name)
    var search by mutableStateOf("")
    var dropdown by mutableStateOf(false)
    var dateText by mutableStateOf(LocalDate.now().toString())
    var weight by mutableStateOf("20")
    var setsText by mutableStateOf("3")
    var repsPerSet by mutableStateOf(listOf("10", "10", "10"))
    var duration by mutableStateOf("30")
    var distance by mutableStateOf("")
    var speed by mutableStateOf("")
    var incline by mutableStateOf("")
    var resistance by mutableStateOf("")
    var cadence by mutableStateOf("")
    var avgHeartRate by mutableStateOf("")
    var status by mutableStateOf("Choose an exercise and record the session.")
    var customName by mutableStateOf("")
    var customKind by mutableStateOf("strength")

    fun select(name: String) {
        selectedName = name
        duration = "30"; distance = ""; speed = ""; incline = ""
        resistance = ""; cadence = ""; avgHeartRate = ""
    }
}

internal class UiState(profile: FitnessProfile) {
    val profileForm = ProfileForm(profile)
    val trainingForm = TrainingForm()
    val profileScroll = ScrollState(0)
    val profileSideScroll = ScrollState(0)
    val trainingFormScroll = ScrollState(0)
    val trainingPageScroll = ScrollState(0)
    val historyListState = LazyListState()
    val progressScroll = ScrollState(0)
    var progressSelected by mutableStateOf("")
}
