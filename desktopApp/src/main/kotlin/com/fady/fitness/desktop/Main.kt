package com.fady.fitness.desktop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import com.fady.fitness.shared.*
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.github.sarxos.webcam.Webcam
import java.awt.image.BufferedImage
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.imageio.ImageIO
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

private val gson = Gson()
private val appDirectory: File by lazy {
    File(System.getProperty("user.home"), ".personalized-fitness-tracker").apply { mkdirs() }
}
private val workoutFile get() = File(appDirectory, "workouts.json")
private val profileFile get() = File(appDirectory, "profile.json")
private val customExerciseFile get() = File(appDirectory, "custom-exercises.json")

private val background = Color(0xFF080D19)
private val sidebar = Color(0xFF0D1526)
private val panel = Color(0xFF141F34)
private val panelAlt = Color(0xFF1A2942)
private val accent = Color(0xFF168BFF)
private val cyan = Color(0xFF36C8F4)
private val muted = Color(0xFF9AAAC1)
private val white = Color(0xFFF4F7FC)

private fun loadLogs(): List<WorkoutLog> = runCatching {
    if (!workoutFile.exists()) emptyList()
    else (gson.fromJson<List<WorkoutLog>>(workoutFile.readText(), object : TypeToken<List<WorkoutLog>>() {}.type) ?: emptyList())
        .map { it.copy(repsPerSet = it.repsPerSet ?: emptyList()) }
}.getOrDefault(emptyList())

private fun saveLogs(logs: List<WorkoutLog>) { workoutFile.writeText(gson.toJson(logs)) }

private fun loadProfile(): FitnessProfile = runCatching {
    if (!profileFile.exists()) FitnessProfile(name = "My profile", age = 0, heightCm = 0.0, weightKg = 0.0)
    else {
        val loaded = gson.fromJson<FitnessProfile>(profileFile.readText(), FitnessProfile::class.java)
            ?: FitnessProfile(name = "My profile", age = 0, heightCm = 0.0, weightKg = 0.0)
        loaded.copy(
            photos = loaded.photos ?: emptyList(),
            avatarId = loaded.avatarId ?: "athlete"
        )
    }
}.getOrDefault(FitnessProfile(name = "My profile", age = 0, heightCm = 0.0, weightKg = 0.0))

private fun saveProfile(profile: FitnessProfile) { profileFile.writeText(gson.toJson(profile)) }

private fun loadCustomExercises(): List<TrainingTemplate> = runCatching {
    if (!customExerciseFile.exists()) emptyList()
    else gson.fromJson<List<TrainingTemplate>>(customExerciseFile.readText(), object : TypeToken<List<TrainingTemplate>>() {}.type) ?: emptyList()
}.getOrDefault(emptyList())

private fun saveCustomExercises(items: List<TrainingTemplate>) { customExerciseFile.writeText(gson.toJson(items)) }

private fun chooseProfilePhoto(): String? {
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

private fun captureWebcamPhoto(): String? {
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

private fun bmiValue(weightKg: Double, heightCm: Double): Double? {
    if (weightKg <= 0.0 || heightCm <= 0.0) return null
    val heightM = heightCm / 100.0
    return weightKg / (heightM * heightM)
}

private fun bmiLabel(bmi: Double): String = when {
    bmi < 18.5 -> "Below healthy range"
    bmi < 25.0 -> "Healthy range"
    bmi < 30.0 -> "Above healthy range"
    else -> "Obesity range"
}

private fun basalMetabolicRate(age: Int, sex: String, weightKg: Double, heightCm: Double): Int? {
    if (age <= 0 || weightKg <= 0.0 || heightCm <= 0.0 || sex !in listOf("Male", "Female")) return null
    val value = 10.0 * weightKg + 6.25 * heightCm - 5.0 * age + if (sex == "Male") 5.0 else -161.0
    return value.toInt()
}

fun main() = androidx.compose.ui.window.application {
    androidx.compose.ui.window.Window(
        onCloseRequest = ::exitApplication,
        title = "Personalized Fitness Tracker"
    ) {
        WindowApp()
    }
}

@Composable
private fun WindowApp() {
    var profile by remember { mutableStateOf(loadProfile()) }
    var logs by remember {
        mutableStateOf(loadLogs().map { if (it.profileId == "default") it.copy(profileId = profile.id) else it })
    }
    var customExercises by remember { mutableStateOf(loadCustomExercises()) }
    var tab by remember { mutableIntStateOf(0) }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = accent,
            secondary = cyan,
            background = background,
            surface = panel,
            onPrimary = Color.White,
            onSecondary = Color(0xFF06111D),
            onBackground = white,
            onSurface = white
        )
    ) {
        Row(Modifier.fillMaxSize().background(background)) {
            Column(
                Modifier.width(226.dp).fillMaxHeight().background(sidebar).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("PFT", color = cyan, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                Text("FITNESS SYSTEM", color = white, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("TRAIN • TRACK • IMPROVE", color = muted, fontSize = 10.sp, letterSpacing = 1.2.sp)
                Spacer(Modifier.height(22.dp))
                SideTab("01", "Profile", tab == 0) { tab = 0 }
                SideTab("02", "Training", tab == 1) { tab = 1 }
                SideTab("03", "Progress", tab == 2) { tab = 2 }
                Spacer(Modifier.weight(1f))
                HorizontalDivider(color = panelAlt)
                Text(profile.name.ifBlank { "Athlete profile" }, color = white, fontWeight = FontWeight.SemiBold)
                Text("Local data • This PC", color = muted, fontSize = 11.sp)
            }

            Column(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 28.dp, vertical = 22.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            when (tab) { 0 -> "ATHLETE PROFILE"; 1 -> "TRAINING LOG"; else -> "PERFORMANCE ANALYTICS" },
                            color = cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp
                        )
                        Text(
                            when (tab) { 0 -> "Your baseline"; 1 -> "Record every session"; else -> "Progress over time" },
                            color = white, fontSize = 27.sp, fontWeight = FontWeight.Bold
                        )
                    }
                    Text("PERSONALIZED FITNESS TRACKER", color = muted, fontSize = 10.sp, letterSpacing = 1.sp)
                }
                Spacer(Modifier.height(22.dp))
                when (tab) {
                    0 -> ProfileScreen(profile, onSave = { updated -> profile = updated; saveProfile(updated) })
                    1 -> TrainingScreen(
                        profileId = profile.id,
                        logs = logs,
                        customExercises = customExercises,
                        onSave = { entry -> logs = listOf(entry) + logs; saveLogs(logs) },
                        onDelete = { id -> logs = logs.filterNot { it.id == id }; saveLogs(logs) },
                        onAddCustom = { item ->
                            if (customExercises.none { it.name.equals(item.name, ignoreCase = true) } &&
                                trainingTemplates.none { it.name.equals(item.name, ignoreCase = true) }) {
                                customExercises = customExercises + item
                                saveCustomExercises(customExercises)
                            }
                        }
                    )
                    else -> ProgressScreen(logs.filter { it.profileId == profile.id }, customExercises)
                }
            }
        }
    }
}

@Composable
private fun SideTab(number: String, label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(if (selected) Color(0xFF173B63) else Color.Transparent, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(horizontal = 13.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(number, color = if (selected) cyan else muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(13.dp))
        Text(label, color = if (selected) white else muted, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
        if (selected) {
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(6.dp).background(cyan, CircleShape))
        }
    }
}

@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = panel),
        content = content
    )
}

@Composable
private fun ProfileScreen(profile: FitnessProfile, onSave: (FitnessProfile) -> Unit) {
    var name by remember(profile.id) { mutableStateOf(profile.name) }
    var age by remember(profile.id) { mutableStateOf(profile.age.toString()) }
    var sex by remember(profile.id) { mutableStateOf(profile.sex) }
    var height by remember(profile.id) { mutableStateOf(profile.heightCm.toString()) }
    var weight by remember(profile.id) { mutableStateOf(profile.weightKg.toString()) }
    var activeCalories by remember(profile.id) { mutableStateOf(profile.averageDailyActiveCalories?.toString().orEmpty()) }
    var avatarId by remember(profile.id) { mutableStateOf(profile.avatarId) }
    var photoPath by remember(profile.id) { mutableStateOf(profile.photos.firstOrNull().orEmpty()) }
    var message by remember { mutableStateOf("Profile information is stored on this PC.") }

    val parsedAge = age.toIntOrNull() ?: 0
    val parsedHeight = height.toDoubleOrNull() ?: 0.0
    val parsedWeight = weight.toDoubleOrNull() ?: 0.0
    val bmi = bmiValue(parsedWeight, parsedHeight)
    val bmr = basalMetabolicRate(parsedAge, sex, parsedWeight, parsedHeight)
    val parsedActiveCalories = activeCalories.toIntOrNull()
    val dailyCalories = if (bmr != null && parsedActiveCalories != null && parsedActiveCalories in 0..10000) bmr + parsedActiveCalories else null
    val photoBitmap = remember(photoPath) {
        if (photoPath.isBlank()) null
        else runCatching { ImageIO.read(File(photoPath))?.toComposeImageBitmap() }.getOrNull()
    }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Panel(Modifier.weight(0.82f).fillMaxHeight()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("ATHLETE ID", color = cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Box(Modifier.size(170.dp), contentAlignment = Alignment.Center) {
                    if (photoBitmap != null) {
                        Image(photoBitmap, contentDescription = "Profile photo", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                        AthleteAvatar(sex, avatarId, Modifier.fillMaxSize())
                    }
                }
                Text(name.ifBlank { "Your profile" }, color = white, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val selected = chooseProfilePhoto()
                        if (selected != null) { photoPath = selected; message = "Profile photo selected." }
                    }) { Text("Choose photo") }
                    Button(onClick = {
                        val captured = captureWebcamPhoto()
                        if (captured != null) { photoPath = captured; message = "Photo captured from webcam." }
                        else message = "No camera was found or the camera could not be opened."
                    }) { Text("Take photo") }
                }
                Text("OR CHOOSE AN AVATAR", color = muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("athlete", "runner", "strength").forEach { id ->
                        FilterChip(
                            selected = avatarId == id,
                            onClick = { avatarId = id; photoPath = "" },
                            label = { Text(id.replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                Text(message, color = muted, fontSize = 11.sp)
            }
        }

        Column(Modifier.weight(1.4f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Panel(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("PERSONAL DATA", color = cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    OutlinedTextField(name, { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Text("GENDER", color = muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GenderChoice("Male", sex == "Male", { sex = "Male" }, Modifier.weight(1f))
                        GenderChoice("Female", sex == "Female", { sex = "Female" }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(age, { age = it.filter(Char::isDigit) }, label = { Text("Age (years)") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(height, { height = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Height (cm)") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(weight, { weight = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Weight (kg)") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    OutlinedTextField(
                        activeCalories,
                        { activeCalories = it.filter(Char::isDigit) },
                        label = { Text("Average daily active calories (kcal)") },
                        supportingText = { Text("Use the average ACTIVE calories from your watch or fitness tracker, excluding resting calories.") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            if (name.isBlank() || sex !in listOf("Male", "Female") || parsedAge !in 18..110 || parsedHeight !in 100.0..250.0 || parsedWeight !in 25.0..350.0 || (activeCalories.isNotBlank() && (parsedActiveCalories == null || parsedActiveCalories !in 0..10000))) {
                                message = "Check the name, age, height, weight, and active-calorie average."
                            } else {
                                val updated = profile.copy(
                                    name = name.trim(), age = parsedAge, sex = sex,
                                    heightCm = parsedHeight, weightKg = parsedWeight,
                                    avatarId = avatarId,
                                    photos = if (photoPath.isBlank()) emptyList() else listOf(photoPath)
                                )
                                onSave(updated)
                                message = "Profile saved."
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save profile") }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Panel(Modifier.weight(1f)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("BODY MASS INDEX", color = muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text(bmi?.let { String.format("%.1f", it) } ?: "—", color = white, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                        Text(bmi?.let(::bmiLabel) ?: "Enter height and weight", color = cyan, fontSize = 12.sp)
                        Text("Weight ÷ height²", color = muted, fontSize = 10.sp)
                    }
                }
                Panel(Modifier.weight(1.35f)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("ESTIMATED DAILY CALORIES", color = muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text(dailyCalories?.let { "${it} kcal" } ?: "—", color = white, fontSize = 29.sp, fontWeight = FontWeight.Bold)
                        Text("BMR + active calories", color = cyan, fontSize = 12.sp)
                        Text("BMR: ${bmr?.let { "$it kcal" } ?: "—"}  ·  Active: ${parsedActiveCalories?.let { "$it kcal" } ?: "not entered"}", color = muted, fontSize = 10.sp)
                    }
                }
            }
            Panel(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("HOW THE ESTIMATES WORK", color = cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("BMI = weight (kg) ÷ height (m)². Adult BMI categories are screening ranges, not a body-fat measurement.", color = muted, fontSize = 12.sp)
                    Text("BMR is estimated with the Mifflin–St Jeor equation. Daily calorie maintenance = BMR + your average daily ACTIVE calories from a wearable or other tracker. Enter active calories excluding resting energy; this is an estimate, not a weight-loss target.", color = muted, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun GenderChoice(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        color = if (selected) Color(0xFF173B63) else panelAlt,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) accent else Color.Transparent)
    ) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AthleteAvatar(label, "athlete", Modifier.size(66.dp))
            Text(label, color = white, fontWeight = FontWeight.SemiBold)
            Text(if (selected) "Selected" else "Select", color = if (selected) cyan else muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun AthleteAvatar(sex: String, style: String, modifier: Modifier = Modifier) {
    val bodyColor = when (style) {
        "runner" -> Color(0xFF27A7C9)
        "strength" -> Color(0xFF4C8FE8)
        else -> Color(0xFF2586D8)
    }
    Canvas(modifier) {
        val centerX = size.width / 2f
        val headRadius = size.minDimension * 0.15f
        drawCircle(Color(0xFFFFC99C), headRadius, Offset(centerX, size.height * 0.25f))
        val shoulder = if (sex == "Female") 0.25f else 0.31f
        val torso = Path().apply {
            moveTo(centerX - size.width * shoulder, size.height * 0.47f)
            quadraticTo(centerX, size.height * 0.37f, centerX + size.width * shoulder, size.height * 0.47f)
            lineTo(centerX + size.width * 0.22f, size.height * 0.82f)
            lineTo(centerX - size.width * 0.22f, size.height * 0.82f)
            close()
        }
        drawPath(torso, bodyColor)
        drawRoundRect(Color(0xFF263B58), Offset(centerX - size.width * 0.22f, size.height * 0.78f), Size(size.width * 0.44f, size.height * 0.18f), androidx.compose.ui.geometry.CornerRadius(size.width * 0.08f))
        drawCircle(Color(0xFFB5D7F5).copy(alpha = 0.18f), size.minDimension * 0.48f, Offset(centerX, size.height * 0.52f), style = Stroke(size.minDimension * 0.018f))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrainingScreen(
    profileId: String,
    logs: List<WorkoutLog>,
    customExercises: List<TrainingTemplate>,
    onSave: (WorkoutLog) -> Unit,
    onDelete: (String) -> Unit,
    onAddCustom: (TrainingTemplate) -> Unit
) {
    val catalogue = trainingTemplates + customExercises
    var selectedName by remember { mutableStateOf(trainingTemplates.first().name) }
    var search by remember { mutableStateOf("") }
    var dropdown by remember { mutableStateOf(false) }
    var dateText by remember { mutableStateOf(LocalDate.now().toString()) }
    var weight by remember { mutableStateOf("20") }
    var setsText by remember { mutableStateOf("3") }
    var repsPerSet by remember { mutableStateOf(listOf("10", "10", "10")) }
    var duration by remember { mutableStateOf("30") }
    var distance by remember { mutableStateOf("") }
    var speed by remember { mutableStateOf("") }
    var incline by remember { mutableStateOf("") }
    var resistance by remember { mutableStateOf("") }
    var cadence by remember { mutableStateOf("") }
    var avgHeartRate by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Choose an exercise and record the session.") }
    var customName by remember { mutableStateOf("") }
    var customKind by remember { mutableStateOf("strength") }

    val selected = catalogue.firstOrNull { it.name == selectedName } ?: catalogue.first()
    LaunchedEffect(selectedName) {
        duration = "30"
        distance = ""
        speed = ""
        incline = ""
        resistance = ""
        cadence = ""
        avgHeartRate = ""
    }
    val visibleLogs = logs.filter { it.activity == selectedName }
        .sortedWith(compareByDescending<WorkoutLog> { it.date }.thenByDescending { it.id })
    val setCount = setsText.toIntOrNull()?.coerceIn(1, 15) ?: 0
    val totalReps = repsPerSet.sumOf { it.toIntOrNull() ?: 0 }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Panel(Modifier.weight(1f).fillMaxHeight()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("NEW SESSION", color = cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                OutlinedTextField(
                    dateText,
                    { dateText = it },
                    label = { Text("Training date (YYYY-MM-DD)") },
                    supportingText = { Text("Defaults to today. Change it to backdate a session.") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Box {
                    OutlinedTextField(
                        search,
                        { search = it; dropdown = true },
                        label = { Text("Exercise name — search catalogue") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    DropdownMenu(
                        expanded = dropdown,
                        onDismissRequest = { dropdown = false },
                        modifier = Modifier.heightIn(max = 320.dp).background(panel),
                        properties = PopupProperties(focusable = false)
                    ) {
                        catalogue.filter { it.name.contains(search, ignoreCase = true) }
                            .take(100)
                            .forEach { item ->
                                DropdownMenuItem(
                                    text = { Text("${item.name}  ·  ${item.category}") },
                                    onClick = { selectedName = item.name; search = item.name; dropdown = false }
                                )
                            }
                    }
                }
                Text("${selected.category.uppercase()}  /  ${if (selected.kind == "strength") "RESISTANCE" else "CARDIO"}", color = cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                if (selected.kind == "strength") {
                    OutlinedTextField(weight, { weight = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Weight lifted (kg)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(
                        setsText,
                        {
                            setsText = it.filter(Char::isDigit)
                            val count = it.toIntOrNull()?.coerceIn(1, 15) ?: 0
                            if (count in 1..15) repsPerSet = List(count) { index -> repsPerSet.getOrNull(index) ?: "10" }
                        },
                        label = { Text("Number of sets") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    if (setCount > 0) {
                        Text("REPS PER SET", color = muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        repsPerSet.forEachIndexed { index, value ->
                            OutlinedTextField(
                                value,
                                { updated -> repsPerSet = repsPerSet.toMutableList().also { it[index] = updated.filter(Char::isDigit) } },
                                label = { Text("Set ${index + 1} reps") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("TOTAL REPS", color = muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(totalReps.toString(), color = cyan, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    OutlinedTextField(duration, { duration = it.filter(Char::isDigit) }, label = { Text("Duration (minutes)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    val exercise = selected.name.lowercase()
                    val needsSpeed = listOf("treadmill", "walking", "running", "cycling").any { exercise.contains(it) }
                    val needsIncline = exercise.contains("incline treadmill") || exercise.contains("treadmill")
                    val needsResistance = listOf("cycling", "elliptical", "stair climber", "stationary bike").any { exercise.contains(it) }
                    val needsCadence = listOf("rowing", "jump rope", "battle ropes").any { exercise.contains(it) }
                    val needsDistance = listOf("walking", "running", "cycling", "rowing", "swimming", "hiking", "rucking", "skating", "skiing").any { exercise.contains(it) }
                    if (needsSpeed) OutlinedTextField(speed, { speed = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Average speed (km/h)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    if (needsIncline) OutlinedTextField(incline, { incline = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Incline (%)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    if (needsResistance) OutlinedTextField(resistance, { resistance = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Resistance level") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    if (needsCadence) OutlinedTextField(cadence, { cadence = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text(if (exercise.contains("rowing")) "Stroke rate (strokes/min)" else if (exercise.contains("jump rope")) "Jump rate (skips/min)" else "Work rate (cycles/min)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    if (needsDistance) OutlinedTextField(distance, { distance = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Distance (km)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(avgHeartRate, { avgHeartRate = it.filter(Char::isDigit) }, label = { Text("Average heart rate (bpm)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Text("Only metrics relevant to this exercise are shown. Leave optional fields blank if you did not track them.", color = muted, fontSize = 10.sp)
                }

                Button(
                    onClick = {
                        val parsedDate = runCatching { LocalDate.parse(dateText.trim()) }.getOrNull()
                        if (parsedDate == null) {
                            status = "Date must use YYYY-MM-DD."
                        } else if (selected.kind == "strength") {
                            val kg = weight.toDoubleOrNull()
                            val reps = repsPerSet.map { it.toIntOrNull() ?: 0 }
                            if (kg == null || kg <= 0 || setCount !in 1..15 || reps.any { it <= 0 }) {
                                status = "Enter a valid load, set count, and reps for every set."
                            } else {
                                val timestamp = parsedDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                                onSave(
                                    WorkoutLog(
                                        profileId = profileId, activity = selected.name, category = selected.category,
                                        date = timestamp, minutes = 0, calories = 0, loadKg = kg,
                                        sets = setCount, reps = reps.sum(), repsPerSet = reps
                                    )
                                )
                                status = "Saved: ${selected.name} · ${reps.sum()} total reps."
                            }
                        } else {
                            val mins = duration.toIntOrNull()
                            val speedValue = speed.toDoubleOrNull()
                            val inclineValue = incline.toDoubleOrNull()
                            val resistanceValue = resistance.toDoubleOrNull()
                            val cadenceValue = cadence.toDoubleOrNull()
                            val distanceParsed = distance.toDoubleOrNull()
                            val distanceValue = distanceParsed ?: 0.0
                            val heartRateValue = avgHeartRate.toIntOrNull()
                            val invalidOptional = listOf(
                                speedValue to speed, inclineValue to incline, resistanceValue to resistance,
                                cadenceValue to cadence, distanceParsed to distance
                            ).any { (value, raw) -> raw.isNotBlank() && (value == null || value < 0.0) } ||
                                (avgHeartRate.isNotBlank() && (heartRateValue == null || heartRateValue !in 30..240))
                            if (mins == null || mins <= 0 || invalidOptional) {
                                status = "Enter a valid duration. Optional metrics must be non-negative numbers."
                            } else {
                                val timestamp = parsedDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                                onSave(
                                    WorkoutLog(
                                        profileId = profileId, activity = selected.name, category = selected.category,
                                        date = timestamp, minutes = mins, calories = 0,
                                        distanceKm = distanceValue,
                                        speedKph = speedValue,
                                        inclinePercent = inclineValue,
                                        resistanceLevel = resistanceValue,
                                        cadencePerMin = cadenceValue,
                                        averageHeartRateBpm = heartRateValue
                                    )
                                )
                                status = "Saved: ${selected.name} · $mins minutes."
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save training entry") }
                Text(status, color = muted, fontSize = 11.sp)
                HorizontalDivider(color = panelAlt)
                Text("ADD A CUSTOM EXERCISE", color = cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                OutlinedTextField(customName, { customName = it }, label = { Text("Exercise name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = customKind == "strength", onClick = { customKind = "strength" }, label = { Text("Resistance") })
                    FilterChip(selected = customKind == "cardio", onClick = { customKind = "cardio" }, label = { Text("Cardio") })
                }
                OutlinedButton(
                    onClick = {
                        if (customName.isBlank()) status = "Enter a custom exercise name."
                        else {
                            onAddCustom(TrainingTemplate(customName.trim(), "Custom", 4.0, customKind))
                            selectedName = customName.trim()
                            search = customName.trim()
                            customName = ""
                            status = "Custom exercise added to your catalogue."
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Add to exercise catalogue") }
            }
        }

        Panel(Modifier.weight(1.05f).fillMaxHeight()) {
            Column(Modifier.fillMaxSize().padding(18.dp)) {
                Text("SESSION HISTORY", color = cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                Text("${selectedName} · ${visibleLogs.size} recorded sessions", color = muted, fontSize = 12.sp)
                Spacer(Modifier.height(12.dp))
                if (visibleLogs.isEmpty()) {
                    Text("No sessions recorded for $selectedName yet.", color = muted)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        items(visibleLogs, key = { it.id }) { log ->
                            Surface(color = panelAlt, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(log.activity, color = white, fontWeight = FontWeight.SemiBold)
                                        val date = runCatching { java.time.Instant.ofEpochMilli(log.date).atZone(ZoneId.systemDefault()).toLocalDate().toString() }.getOrDefault("—")
                                        Text(date, color = muted, fontSize = 10.sp)
                                        Text(
                                            if (log.sets > 0) "${log.loadKg} kg · ${log.sets} sets · ${log.reps} reps"
                                            else buildString {
                                                append("${log.minutes} min")
                                                if (log.distanceKm > 0) append(" · ${formatNumber(log.distanceKm)} km")
                                                log.speedKph?.let { append(" · ${formatNumber(it)} km/h") }
                                                log.inclinePercent?.let { append(" · ${formatNumber(it)}% incline") }
                                                log.resistanceLevel?.let { append(" · resistance ${formatNumber(it)}") }
                                                log.cadencePerMin?.let { append(" · ${formatNumber(it)}/min") }
                                                log.averageHeartRateBpm?.let { append(" · avg HR $it bpm") }
                                            },
                                            color = cyan, fontSize = 12.sp
                                        )
                                        if (log.repsPerSet.isNotEmpty()) Text("Set breakdown: ${log.repsPerSet.joinToString(" / ")}", color = muted, fontSize = 10.sp)
                                    }
                                    TextButton(onClick = { onDelete(log.id) }) { Text("Delete", color = Color(0xFFFF8290)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressScreen(logs: List<WorkoutLog>, customExercises: List<TrainingTemplate>) {
    val exerciseNames = logs.sortedByDescending { it.date }.map { it.activity }.distinct()
    var selectedName by remember(logs) { mutableStateOf(exerciseNames.firstOrNull().orEmpty()) }
    var entriesDropdown by remember { mutableStateOf(false) }
    val series = logs.filter { it.activity == selectedName }.sortedBy { it.date }
    val latest = series.lastOrNull()
    val isStrength = latest?.sets?.let { it > 0 } ?: false

    Panel(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("EXERCISE PROGRESSION", color = cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            Box(Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { entriesDropdown = true },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = exerciseNames.isNotEmpty()
                ) {
                    Text(
                        selectedName.ifBlank { "No saved exercises yet" },
                        color = white
                    )
                }
                DropdownMenu(
                    expanded = entriesDropdown,
                    onDismissRequest = { entriesDropdown = false },
                    modifier = Modifier.heightIn(max = 360.dp).background(panel)
                ) {
                    exerciseNames.forEach { exerciseName ->
                        val count = logs.count { it.activity == exerciseName }
                        DropdownMenuItem(
                            text = {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(exerciseName, color = white)
                                    Text("$count sessions", color = muted, fontSize = 11.sp)
                                }
                            },
                            onClick = { selectedName = exerciseName; entriesDropdown = false }
                        )
                    }
                }
            }
            if (series.isEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text("No saved training entries yet. Add sessions in the Training tab.", color = muted)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SummaryMetric("SESSIONS", series.size.toString(), Modifier.weight(1f))
                    SummaryMetric("FIRST ENTRY", series.firstOrNull()?.let { formatDate(it.date) } ?: "—", Modifier.weight(1f))
                    SummaryMetric("LATEST ENTRY", series.lastOrNull()?.let { formatDate(it.date) } ?: "—", Modifier.weight(1f))
                    SummaryMetric(
                        if (isStrength) "LATEST LOAD" else "LATEST DURATION",
                        if (isStrength) latest?.let { "${formatNumber(it.loadKg)} kg" } ?: "—"
                        else latest?.let { "${it.minutes} min" } ?: "—",
                        Modifier.weight(1f)
                    )
                }
                Text(
                    if (isStrength) "Resistance progression · load and total reps across all saved sessions"
                    else "Cardio progression · duration across all saved sessions",
                    color = muted, fontSize = 12.sp
                )
                if (isStrength) {
                    StrengthProgressChart(series, Modifier.fillMaxWidth().height(330.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        Text("● Load (kg)", color = accent, fontSize = 11.sp)
                        Text("● Total reps", color = cyan, fontSize = 11.sp)
                        Spacer(Modifier.weight(1f))
                        Text("Left axis: kg · Right axis: reps", color = muted, fontSize = 10.sp)
                    }
                } else {
                    val values = series.map { it.minutes.toDouble() }
                    ProgressChart(values, series.map { it.date }, false, Modifier.fillMaxWidth().weight(1f))
                }
                Surface(color = panelAlt, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("LATEST SESSION · $selectedName", color = cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("${formatDate(latest!!.date)}", color = white, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (isStrength) "${formatNumber(latest.loadKg)} kg · ${latest.sets} sets · ${latest.reps} total reps"
                            else buildString {
                                append("${latest.minutes} minutes")
                                if (latest.distanceKm > 0) append(" · ${formatNumber(latest.distanceKm)} km")
                                latest.speedKph?.let { append(" · ${formatNumber(it)} km/h") }
                                latest.averageHeartRateBpm?.let { append(" · avg HR $it bpm") }
                            },
                            color = muted, fontSize = 12.sp
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Oldest: ${formatDate(series.first().date)}", color = muted, fontSize = 10.sp)
                    Text("Newest: ${formatDate(series.last().date)}", color = muted, fontSize = 10.sp)
                }
            }
            Text("The dropdown contains one option per exercise, regardless of how many sessions you have recorded.", color = muted, fontSize = 11.sp)
        }
    }
}
@Composable
private fun SummaryMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier, color = panelAlt, shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(label, color = muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
            Text(value, color = white, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun StrengthProgressChart(series: List<WorkoutLog>, modifier: Modifier = Modifier) {
    val ordered = series.sortedBy { it.date }
    val loads = ordered.map { it.loadKg }
    val reps = ordered.map { it.reps.toDouble() }
    val minLoad = (loads.minOrNull() ?: 0.0).coerceAtMost(0.0)
    val maxLoad = (loads.maxOrNull() ?: 1.0).coerceAtLeast(minLoad + 1.0)
    val minReps = (reps.minOrNull() ?: 0.0).coerceAtMost(0.0)
    val maxReps = (reps.maxOrNull() ?: 1.0).coerceAtLeast(minReps + 1.0)
    val minDate = ordered.minOfOrNull { it.date } ?: 0L
    val maxDate = ordered.maxOfOrNull { it.date } ?: minDate
    val grid = Color(0xFF2A3B55)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("LOAD · KG", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text("TOTAL REPS", color = cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            val left = 58.dp.toPx()
            val right = 58.dp.toPx()
            val top = 14.dp.toPx()
            val bottom = 28.dp.toPx()
            val chartWidth = (size.width - left - right).coerceAtLeast(1f)
            val chartHeight = (size.height - top - bottom).coerceAtLeast(1f)
            for (i in 0..4) {
                val y = top + chartHeight * i / 4f
                drawLine(grid, Offset(left, y), Offset(left + chartWidth, y), strokeWidth = 1.dp.toPx())
            }
            drawLine(muted, Offset(left, top), Offset(left, top + chartHeight), strokeWidth = 1.dp.toPx())
            drawLine(muted, Offset(left + chartWidth, top), Offset(left + chartWidth, top + chartHeight), strokeWidth = 1.dp.toPx())
            drawLine(muted, Offset(left, top + chartHeight), Offset(left + chartWidth, top + chartHeight), strokeWidth = 1.dp.toPx())

            fun points(values: List<Double>, min: Double, max: Double): List<Offset> = values.mapIndexed { index, value ->
                val timeFraction = if (maxDate > minDate) {
                    ((ordered[index].date - minDate).toDouble() / (maxDate - minDate).toDouble()).toFloat()
                } else if (values.size > 1) index / (values.size - 1).toFloat() else 0.5f
                val x = left + chartWidth * timeFraction
                val y = top + chartHeight - ((value - min) / (max - min)).toFloat() * chartHeight
                Offset(x, y)
            }
            fun drawSeries(points: List<Offset>, color: Color) {
                if (points.isNotEmpty()) {
                    val path = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        points.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    drawPath(path, color, style = Stroke(width = 3.dp.toPx()))
                    points.forEach { drawCircle(color, radius = 4.5.dp.toPx(), center = it) }
                }
            }
            drawSeries(points(loads, minLoad, maxLoad), accent)
            drawSeries(points(reps, minReps, maxReps), cyan)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("${formatNumber(maxLoad)} kg", color = muted, fontSize = 10.sp)
                Text("${formatNumber(minLoad)} kg", color = muted, fontSize = 10.sp)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("${formatNumber(maxReps)} reps", color = muted, fontSize = 10.sp)
                Text("${formatNumber(minReps)} reps", color = muted, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun ProgressChart(values: List<Double>, dates: List<Long>, strength: Boolean, modifier: Modifier = Modifier) {
    val minValue = values.minOrNull() ?: 0.0
    val maxValue = values.maxOrNull() ?: 1.0
    val range = (maxValue - minValue).coerceAtLeast(1.0)
    val grid = Color(0xFF2A3B55)
    Canvas(modifier) {
        val left = 54.dp.toPx()
        val right = 22.dp.toPx()
        val top = 24.dp.toPx()
        val bottom = 44.dp.toPx()
        val chartWidth = (size.width - left - right).coerceAtLeast(1f)
        val chartHeight = (size.height - top - bottom).coerceAtLeast(1f)

        for (i in 0..4) {
            val y = top + chartHeight * i / 4f
            drawLine(grid, Offset(left, y), Offset(left + chartWidth, y), strokeWidth = 1.dp.toPx())
        }
        drawLine(muted, Offset(left, top), Offset(left, top + chartHeight), strokeWidth = 1.dp.toPx())
        drawLine(muted, Offset(left, top + chartHeight), Offset(left + chartWidth, top + chartHeight), strokeWidth = 1.dp.toPx())

        if (values.isNotEmpty()) {
            val points = values.mapIndexed { index, value ->
                val x = if (values.size == 1) left + chartWidth / 2f else left + chartWidth * index / (values.size - 1).toFloat()
                val y = top + chartHeight - ((value - minValue) / range).toFloat() * chartHeight
                Offset(x, y)
            }
            val path = Path().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
            }
            drawPath(path, accent, style = Stroke(width = 3.dp.toPx()))
            points.forEach { drawCircle(cyan, radius = 5.dp.toPx(), center = it) }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("MIN  ${formatNumber(minValue)}", color = muted, fontSize = 10.sp)
        Text("MAX  ${formatNumber(maxValue)}", color = muted, fontSize = 10.sp)
    }
}

private fun formatNumber(value: Double): String = if (value % 1.0 == 0.0) value.toInt().toString() else String.format("%.1f", value)
private fun formatDate(timestamp: Long): String = runCatching {
    java.time.Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
}.getOrDefault("—")
