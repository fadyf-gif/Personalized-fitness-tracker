package com.fady.fitness

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import java.util.UUID
import kotlin.math.max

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

private val trainingTemplates = listOf(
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FitnessTrackerApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FitnessTrackerApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("fitness_data", android.content.Context.MODE_PRIVATE) }
    val gson = remember { Gson() }
    val profileType = object : TypeToken<List<FitnessProfile>>() {}.type
    val workoutType = object : TypeToken<List<WorkoutLog>>() {}.type
    val profiles = remember {
        mutableStateListOf<FitnessProfile>().apply {
            val saved = runCatching { gson.fromJson<List<FitnessProfile>>(prefs.getString("profiles", "[]"), profileType) }.getOrNull()
            if (saved.isNullOrEmpty()) add(FitnessProfile(name = "My profile")) else addAll(saved)
        }
    }
    val workouts = remember {
        mutableStateListOf<WorkoutLog>().apply {
            val saved = runCatching { gson.fromJson<List<WorkoutLog>>(prefs.getString("workouts", "[]"), workoutType) }.getOrNull()
            if (!saved.isNullOrEmpty()) addAll(saved)
        }
    }
    var selectedProfileId by remember { mutableStateOf(prefs.getString("selected_profile", null) ?: profiles.first().id) }
    var tab by remember { mutableIntStateOf(0) }
    var showAddProfile by remember { mutableStateOf(false) }
    val activeProfile = profiles.firstOrNull { it.id == selectedProfileId } ?: profiles.first()

    fun persistProfiles() {
        prefs.edit().putString("profiles", gson.toJson(profiles.toList())).putString("selected_profile", selectedProfileId).apply()
    }
    fun persistWorkouts() { prefs.edit().putString("workouts", gson.toJson(workouts.toList())).apply() }
    fun updateProfile(updated: FitnessProfile) {
        val index = profiles.indexOfFirst { it.id == updated.id }
        if (index >= 0) profiles[index] = updated else profiles.add(updated)
        persistProfiles()
    }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF245B4A),
            secondary = Color(0xFFB5D8C8),
            background = Color(0xFFF5F7F4),
            surface = Color(0xFFFFFFFF)
        )
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("PERSONALIZED FITNESS", fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                            Text(activeProfile.name, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    },
                    actions = {
                        TextButton(onClick = { tab = 3 }) {
                            Icon(Icons.Default.Person, contentDescription = "Profiles")
                            Spacer(Modifier.width(4.dp))
                            Text("Profiles")
                        }
                    }
                )
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Home") })
                    NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Icon(Icons.Default.FitnessCenter, null) }, label = { Text("Log") })
                    NavigationBarItem(selected = tab == 2, onClick = { tab = 2 }, icon = { Icon(Icons.Default.ShowChart, null) }, label = { Text("Progress") })
                    NavigationBarItem(selected = tab == 3, onClick = { tab = 3 }, icon = { Icon(Icons.Default.Person, null) }, label = { Text("Profiles") })
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (tab) {
                    0 -> DashboardScreen(activeProfile, workouts.filter { it.profileId == activeProfile.id }, onLog = { tab = 1 })
                    1 -> WorkoutEntryScreen(activeProfile, onSave = {
                        workouts.add(0, it)
                        persistWorkouts()
                        tab = 0
                    })
                    2 -> ProgressScreen(activeProfile, workouts.filter { it.profileId == activeProfile.id })
                    else -> ProfilesScreen(
                        profiles = profiles,
                        active = activeProfile,
                        onSelect = { selectedProfileId = it.id; persistProfiles() },
                        onAdd = { showAddProfile = true },
                        onUpdate = ::updateProfile
                    )
                }
            }
        }
        if (showAddProfile) {
            AddProfileDialog(
                onDismiss = { showAddProfile = false },
                onCreate = {
                    profiles.add(it)
                    selectedProfileId = it.id
                    persistProfiles()
                    showAddProfile = false
                }
            )
        }
    }
}

@Composable
fun DashboardScreen(profile: FitnessProfile, logs: List<WorkoutLog>, onLog: () -> Unit) {
    val todayStart = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val todayCalories = logs.filter { it.date >= todayStart }.sumOf { it.calories }
    val weekCalories = logs.filter { it.date >= todayStart - 6L * 24 * 60 * 60 * 1000 }.sumOf { it.calories }
    val weekMinutes = logs.filter { it.date >= todayStart - 6L * 24 * 60 * 60 * 1000 }.sumOf { it.minutes }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Spacer(Modifier.height(6.dp))
            Text("Your training overview", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("A record of consistency, not perfection.", color = Color.Gray)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("Today", todayCalories.toString(), "estimated kcal", Modifier.weight(1f))
                MetricCard("This week", weekCalories.toString(), "estimated kcal", Modifier.weight(1f))
                MetricCard("Training", weekMinutes.toString(), "minutes / 7 days", Modifier.weight(1f))
            }
        }
        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Calories by day", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text("Estimated energy expenditure · last 7 days", fontSize = 12.sp, color = Color.Gray)
                    Spacer(Modifier.height(12.dp))
                    WeeklyCaloriesChart(logs)
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Recent workouts", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                TextButton(onClick = onLog) { Icon(Icons.Default.Add, null); Text("Add") }
            }
        }
        if (logs.isEmpty()) item { EmptyState("No workouts recorded yet", "Log your first session to start building your training history.") }
        items(logs.take(8)) { log -> WorkoutRow(log) }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
fun MetricCard(title: String, value: String, unit: String, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text(title, color = Color.Gray, fontSize = 11.sp)
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(unit, color = Color.Gray, fontSize = 10.sp)
        }
    }
}

@Composable
fun WeeklyCaloriesChart(logs: List<WorkoutLog>) {
    val days = (6 downTo 0).map { offset ->
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -offset)
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
        val start = cal.timeInMillis
        val end = start + 24L * 60 * 60 * 1000
        val total = logs.filter { it.date >= start && it.date < end }.sumOf { it.calories }
        Pair(cal.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, java.util.Locale.getDefault()) ?: "", total)
    }
    val maxValue = max(1, days.maxOf { it.second })
    Canvas(Modifier.fillMaxWidth().height(132.dp)) {
        val gap = 12.dp.toPx()
        val barWidth = (size.width - gap * 8) / 7
        days.forEachIndexed { index, item ->
            val height = size.height * item.second.toFloat() / maxValue.toFloat()
            val left = gap + index * (barWidth + gap)
            drawRoundRect(
                color = Color(0xFFB5D8C8),
                topLeft = androidx.compose.ui.geometry.Offset(left, size.height - height),
                size = androidx.compose.ui.geometry.Size(barWidth, height.coerceAtLeast(3.dp.toPx())),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx())
            )
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        days.forEach { Text(it.first, fontSize = 10.sp, color = Color.Gray) }
    }
    Text("Peak day: " + (days.maxByOrNull { it.second }?.let { it.first + " · " + it.second + " kcal" } ?: "—"), fontSize = 11.sp, color = Color.Gray)
}

@Composable
fun WorkoutEntryScreen(profile: FitnessProfile, onSave: (WorkoutLog) -> Unit) {
    var activity by remember { mutableStateOf(trainingTemplates.first().name) }
    var showTemplates by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("30") }
    var load by remember { mutableStateOf("") }
    var sets by remember { mutableStateOf("") }
    var reps by remember { mutableStateOf("") }
    var distance by remember { mutableStateOf("") }
    var skips by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    val template = trainingTemplates.first { it.name == activity }
    val duration = minutes.toIntOrNull() ?: 0
    val weight = profile.weightKg.coerceAtLeast(1.0)
    val calories = (template.met * 3.5 * weight / 200.0 * duration).toInt()
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Spacer(Modifier.height(8.dp))
            Text("Log a workout", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("Choose an activity. The fields adapt to what you are tracking.", color = Color.Gray)
        }
        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Activity template", fontWeight = FontWeight.SemiBold)
                    OutlinedButton(onClick = { showTemplates = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(activity + "  ▾")
                    }
                    if (template.name == "Custom activity") {
                        OutlinedTextField(value = customName, onValueChange = { customName = it }, label = { Text("Activity name") }, modifier = Modifier.fillMaxWidth())
                    }
                    OutlinedTextField(value = minutes, onValueChange = { minutes = it.filter(Char::isDigit) }, label = { Text("Duration (minutes)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    when (template.kind) {
                        "strength" -> {
                            OutlinedTextField(value = load, onValueChange = { load = it }, label = { Text("Weight lifted (kg, total or working weight)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = sets, onValueChange = { sets = it.filter(Char::isDigit) }, label = { Text("Sets") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                                OutlinedTextField(value = reps, onValueChange = { reps = it.filter(Char::isDigit) }, label = { Text("Reps / set") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            }
                        }
                        "rope" -> OutlinedTextField(value = skips, onValueChange = { skips = it.filter(Char::isDigit) }, label = { Text("Total skips") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                        "distance" -> OutlinedTextField(value = distance, onValueChange = { distance = it }, label = { Text("Distance (km)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                    Divider()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("Estimated calories", color = Color.Gray, fontSize = 12.sp)
                            Text(if (duration > 0) "$calories kcal" else "Enter duration", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Text("MET-based estimate", fontSize = 10.sp, color = Color.Gray)
                    }
                    Text("Based on " + profile.weightKg + " kg body weight. Actual expenditure can differ.", fontSize = 11.sp, color = Color.Gray)
                    Button(
                        onClick = {
                            if (duration > 0) {
                                val name = if (template.name == "Custom activity" && customName.isNotBlank()) customName.trim() else template.name
                                onSave(WorkoutLog(
                                    profileId = profile.id, activity = name, category = template.category,
                                    minutes = duration, calories = calories,
                                    loadKg = load.toDoubleOrNull() ?: 0.0,
                                    sets = sets.toIntOrNull() ?: 0, reps = reps.toIntOrNull() ?: 0,
                                    distanceKm = distance.toDoubleOrNull() ?: 0.0,
                                    skips = skips.toIntOrNull() ?: 0, notes = notes
                                ))
                            }
                        },
                        enabled = duration > 0,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save workout") }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
    if (showTemplates) {
        AlertDialog(
            onDismissRequest = { showTemplates = false },
            title = { Text("Choose training or sport") },
            text = {
                LazyColumn(Modifier.heightIn(max = 480.dp)) {
                    items(trainingTemplates) { item ->
                        TextButton(onClick = { activity = item.name; showTemplates = false }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(item.name, color = Color.Black)
                                Text(item.category + " · " + item.met + " MET", fontSize = 11.sp, color = Color.Gray)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTemplates = false }) { Text("Close") } }
        )
    }
}

@Composable
fun WorkoutRow(log: WorkoutLog) {
    Card(shape = RoundedCornerShape(14.dp)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).background(Color(0xFFE4F0EA), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = Color(0xFF245B4A))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(log.activity, fontWeight = FontWeight.SemiBold)
                Text(log.category + " · " + log.minutes + " min", color = Color.Gray, fontSize = 12.sp)
                val detail = when {
                    log.skips > 0 -> log.skips.toString() + " skips"
                    log.loadKg > 0 -> log.loadKg.toString() + " kg · " + log.sets + " sets × " + log.reps
                    log.distanceKm > 0 -> log.distanceKm.toString() + " km"
                    else -> log.notes
                }
                if (detail.isNotBlank()) Text(detail, fontSize = 11.sp, color = Color.Gray)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(log.calories.toString(), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text("kcal est.", fontSize = 10.sp, color = Color.Gray)
            }
        }
    }
}

@Composable
fun ProgressScreen(profile: FitnessProfile, logs: List<WorkoutLog>) {
    val sorted = profile.weightHistory.sortedBy { it.date }
    val totalWorkouts = logs.size
    val totalMinutes = logs.sumOf { it.minutes }
    LazyColumn(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("Progress & trends", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("Review training volume and body-weight check-ins.", color = Color.Gray)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("Sessions", totalWorkouts.toString(), "all recorded", Modifier.weight(1f))
                MetricCard("Minutes", totalMinutes.toString(), "all recorded", Modifier.weight(1f))
            }
        }
        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Body weight", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text("kg · recorded check-ins", fontSize = 12.sp, color = Color.Gray)
                    Spacer(Modifier.height(12.dp))
                    if (sorted.size >= 2) WeightTrendChart(sorted) else Text("Add at least two weight check-ins to see a trend.", color = Color.Gray, modifier = Modifier.padding(vertical = 22.dp))
                    if (sorted.isNotEmpty()) Text("Latest: " + sorted.last().weightKg + " kg", fontWeight = FontWeight.SemiBold)
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Training distribution", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    val grouped = logs.groupBy { it.category }.mapValues { it.value.sumOf { row -> row.minutes } }.toList().sortedByDescending { it.second }
                    if (grouped.isEmpty()) Text("Your activity mix will appear after you log workouts.", color = Color.Gray)
                    grouped.forEach { (category, mins) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(category)
                            Text(mins.toString() + " min", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Calorie estimates", fontWeight = FontWeight.SemiBold)
                    Text("The app uses MET × 3.5 × body weight (kg) ÷ 200 × minutes. MET values are population-level approximations, not personal measurements.", color = Color.Gray, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun WeightTrendChart(entries: List<WeightEntry>) {
    val values = entries.takeLast(12)
    val low = values.minOf { it.weightKg }
    val high = values.maxOf { it.weightKg }
    Canvas(Modifier.fillMaxWidth().height(130.dp)) {
        val range = (high - low).coerceAtLeast(1.0)
        val points = values.mapIndexed { index, entry ->
            androidx.compose.ui.geometry.Offset(
                x = if (values.size == 1) size.width / 2 else size.width * index / (values.size - 1),
                y = size.height - ((entry.weightKg - low) / range).toFloat() * (size.height - 12.dp.toPx()) - 6.dp.toPx()
            )
        }
        points.zipWithNext().forEach { (a, b) -> drawLine(Color(0xFF245B4A), a, b, strokeWidth = 3.dp.toPx()) }
        points.forEach { drawCircle(Color(0xFF245B4A), radius = 5.dp.toPx(), center = it) }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(values.first().weightKg.toString() + " kg", fontSize = 10.sp, color = Color.Gray)
        Text(values.last().weightKg.toString() + " kg", fontSize = 10.sp, color = Color.Gray)
    }
}

@Composable
fun ProfilesScreen(
    profiles: List<FitnessProfile>,
    active: FitnessProfile,
    onSelect: (FitnessProfile) -> Unit,
    onAdd: () -> Unit,
    onUpdate: (FitnessProfile) -> Unit
) {
    var age by remember(active.id) { mutableStateOf(active.age.toString()) }
    var sex by remember(active.id) { mutableStateOf(active.sex) }
    var height by remember(active.id) { mutableStateOf(active.heightCm.toString()) }
    var weight by remember(active.id) { mutableStateOf(active.weightKg.toString()) }
    var bodyType by remember(active.id) { mutableStateOf(active.bodyType) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap: Bitmap? ->
        if (bitmap != null) {
            val file = File(context.filesDir, "progress_" + System.currentTimeMillis() + ".jpg")
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            onUpdate(active.copy(photos = active.photos + file.absolutePath))
        }
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Spacer(Modifier.height(8.dp))
            Text("Profiles & body metrics", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("Each profile has separate workouts, measurements and photos.", color = Color.Gray)
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                profiles.forEach { profile ->
                    FilterChip(selected = profile.id == active.id, onClick = { onSelect(profile) }, label = { Text(profile.name) })
                }
                AssistChip(onClick = onAdd, label = { Text("Add profile") }, leadingIcon = { Icon(Icons.Default.Add, null) })
            }
        }
        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Body profile", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                    OutlinedTextField(value = age, onValueChange = { age = it.filter(Char::isDigit) }, label = { Text("Age (years)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = sex, onValueChange = { sex = it }, label = { Text("Sex (optional; for future personalization)") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = height, onValueChange = { height = it }, label = { Text("Height (cm)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = weight, onValueChange = { weight = it }, label = { Text("Weight (kg)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = bodyType, onValueChange = { bodyType = it }, label = { Text("Body type / build (optional)") }, modifier = Modifier.fillMaxWidth())
                    Button(onClick = {
                        val w = weight.toDoubleOrNull()
                        val h = height.toDoubleOrNull()
                        if (w != null && w > 0 && h != null && h > 0) {
                            val updated = active.copy(age = age.toIntOrNull() ?: active.age, sex = sex, heightCm = h, weightKg = w, bodyType = bodyType)
                            onUpdate(updated)
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Save body profile") }
                    OutlinedButton(onClick = {
                        val w = weight.toDoubleOrNull()
                        if (w != null && w > 0) {
                            val entry = WeightEntry(System.currentTimeMillis(), w)
                            onUpdate(active.copy(weightKg = w, weightHistory = active.weightHistory + entry))
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Save weight check-in") }
                    Text("BMI (reference only): " + runCatching {
                        val h = (height.toDoubleOrNull() ?: active.heightCm) / 100.0
                        val w = weight.toDoubleOrNull() ?: active.weightKg
                        String.format(java.util.Locale.US, "%.1f", w / (h * h))
                    }.getOrDefault("—"), color = Color.Gray, fontSize = 12.sp)
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Progress photos", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                            Text("Stored privately on this device.", color = Color.Gray, fontSize = 11.sp)
                        }
                        Button(onClick = { cameraLauncher.launch(null) }) {
                            Icon(Icons.Default.CameraAlt, null)
                            Spacer(Modifier.width(4.dp))
                            Text("Take photo")
                        }
                    }
                    if (active.photos.isEmpty()) Text("No progress photos yet.", color = Color.Gray)
                    active.photos.takeLast(6).reversed().forEach { path ->
                        val bitmap = remember(path) { BitmapFactory.decodeFile(path) }
                        if (bitmap != null) {
                            Image(bitmap.asImageBitmap(), contentDescription = "Progress photo", modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp))
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
fun AddProfileDialog(onDismiss: () -> Unit, onCreate: (FitnessProfile) -> Unit) {
    var name by remember { mutableStateOf("") }
    var age by remember { mutableStateOf("30") }
    var height by remember { mutableStateOf("170") }
    var weight by remember { mutableStateOf("75") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(age, { age = it.filter(Char::isDigit) }, label = { Text("Age") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(height, { height = it }, label = { Text("Height (cm)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(weight, { weight = it }, label = { Text("Weight (kg)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val h = height.toDoubleOrNull() ?: 170.0
                val w = weight.toDoubleOrNull() ?: 75.0
                if (name.isNotBlank() && h > 0 && w > 0) onCreate(FitnessProfile(name = name.trim(), age = age.toIntOrNull() ?: 30, heightCm = h, weightKg = w))
            }) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun EmptyState(title: String, detail: String) {
    Card(shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(detail, color = Color.Gray, fontSize = 12.sp)
        }
    }
}
