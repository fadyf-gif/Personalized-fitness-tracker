package com.fady.fitness.desktop

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fady.fitness.shared.*
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File

private val gson = Gson()
private val dataFile: File by lazy {
    val dir = File(System.getProperty("user.home"), ".personalized-fitness-tracker")
    dir.mkdirs()
    File(dir, "workouts.json")
}
private fun loadLogs(): List<WorkoutLog> = runCatching {
    if (!dataFile.exists()) emptyList()
    else gson.fromJson<List<WorkoutLog>>(dataFile.readText(), object : TypeToken<List<WorkoutLog>>() {}.type) ?: emptyList()
}.getOrDefault(emptyList())
private fun saveLogs(logs: List<WorkoutLog>) {
    dataFile.writeText(gson.toJson(logs))
}

fun main() = androidx.compose.ui.window.application {
    androidx.compose.ui.window.Window(onCloseRequest = ::exitApplication, title = "Personalized Fitness Tracker") {
        WindowApp()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WindowApp() {
    var logs by remember { mutableStateOf(loadLogs()) }
    var selected by remember { mutableStateOf(trainingTemplates.first()) }
    var minutes by remember { mutableStateOf("30") }
    var bodyWeight by remember { mutableStateOf("85") }
    var load by remember { mutableStateOf("0") }
    var sets by remember { mutableStateOf("3") }
    var reps by remember { mutableStateOf("10") }
    var distance by remember { mutableStateOf("0") }
    var skips by remember { mutableStateOf("0") }
    var notes by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Data is saved locally on this Windows account.") }
    val totalCalories = logs.sumOf { it.calories }

    MaterialTheme {
        Scaffold(
            topBar = { TopAppBar(title = { Text("Personalized Fitness Tracker — Windows") }) }
        ) { padding ->
            Row(Modifier.fillMaxSize().padding(padding).padding(20.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Log a workout", style = MaterialTheme.typography.headlineSmall)
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                        OutlinedTextField(selected.name, { }, readOnly = true, label = { Text("Training / sport") }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            trainingTemplates.forEach { template ->
                                DropdownMenuItem(text = { Text("${template.category} — ${template.name}") }, onClick = { selected = template; expanded = false })
                            }
                        }
                    }
                    OutlinedTextField(minutes, { minutes = it }, label = { Text("Duration (minutes)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(bodyWeight, { bodyWeight = it }, label = { Text("Body weight (kg) — calorie estimate") }, modifier = Modifier.fillMaxWidth())
                    when (selected.kind) {
                        "strength" -> {
                            OutlinedTextField(load, { load = it }, label = { Text("Weight lifted (kg)") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(sets, { sets = it }, label = { Text("Sets") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(reps, { reps = it }, label = { Text("Reps per set") }, modifier = Modifier.fillMaxWidth())
                        }
                        "distance" -> OutlinedTextField(distance, { distance = it }, label = { Text("Distance (km)") }, modifier = Modifier.fillMaxWidth())
                        "rope" -> OutlinedTextField(skips, { skips = it }, label = { Text("Jump-rope skips") }, modifier = Modifier.fillMaxWidth())
                    }
                    OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                    Button(onClick = {
                        val mins = minutes.toIntOrNull()
                        val kg = bodyWeight.toDoubleOrNull()
                        if (mins == null || mins <= 0 || kg == null || kg <= 0) {
                            status = "Enter a valid duration and body weight."
                        } else {
                            val calories = (selected.met * 3.5 * kg / 200.0 * mins).toInt()
                            val entry = WorkoutLog(
                                profileId = "default", activity = selected.name, category = selected.category,
                                minutes = mins, calories = calories,
                                loadKg = load.toDoubleOrNull() ?: 0.0, sets = sets.toIntOrNull() ?: 0,
                                reps = reps.toIntOrNull() ?: 0, distanceKm = distance.toDoubleOrNull() ?: 0.0,
                                skips = skips.toIntOrNull() ?: 0, notes = notes
                            )
                            logs = listOf(entry) + logs
                            saveLogs(logs)
                            status = "Workout saved. Estimated energy: $calories kcal."
                            notes = ""
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Save workout") }
                    Text(status, style = MaterialTheme.typography.bodySmall)
                }
                Column(Modifier.weight(1.25f).fillMaxHeight()) {
                    Text("Training history", style = MaterialTheme.typography.headlineSmall)
                    Text("${logs.size} sessions  •  $totalCalories kcal recorded", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(logs, key = { it.id }) { log ->
                            ElevatedCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(log.activity, style = MaterialTheme.typography.titleMedium)
                                    Text("${log.category} • ${log.minutes} min • ${log.calories} kcal")
                                    if (log.loadKg > 0) Text("${log.loadKg} kg • ${log.sets} sets × ${log.reps} reps")
                                    if (log.distanceKm > 0) Text("${log.distanceKm} km")
                                    if (log.skips > 0) Text("${log.skips} skips")
                                    if (log.notes.isNotBlank()) Text(log.notes)
                                    TextButton(onClick = {
                                        logs = logs.filterNot { it.id == log.id }
                                        saveLogs(logs)
                                    }) { Text("Delete") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
