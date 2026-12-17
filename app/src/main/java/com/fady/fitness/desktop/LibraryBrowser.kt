package com.fady.fitness.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fady.fitness.shared.ExerciseInfo
import com.fady.fitness.shared.ExerciseLibrary
import com.fady.fitness.shared.MuscleGroups

/** Full-screen, offline browser for the exercise & activity library with search and filters. */
@Composable
internal fun ExerciseLibraryDialog(
    custom: List<ExerciseInfo>,
    onDismiss: () -> Unit,
    onSelect: (ExerciseInfo) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("Resistance") }
    var group by remember { mutableStateOf<String?>(null) }
    var equipment by remember { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf<String?>(null) }
    val kind = when (type) { "Resistance" -> "strength"; "Activities" -> "cardio"; else -> null }
    val groups = when (type) {
        "Resistance" -> MuscleGroups.all
        "Activities" -> ExerciseLibrary.activityGroups
        else -> listOf("Custom")
    }
    val results = remember(query, kind, group, equipment, custom, type) {
        val base = if (type == "Custom") custom.filter { it.matches(query) }
        else ExerciseLibrary.search(query, group, if (type == "Resistance") equipment else null, kind, custom)
        base.sortedBy { it.name }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.fillMaxWidth(0.96f).fillMaxHeight(0.94f), shape = RoundedCornerShape(22.dp), color = NavySurface,
            border = androidx.compose.foundation.BorderStroke(1.dp, AccentCyan.copy(alpha = 0.5f))
        ) {
            Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        SectionLabel("EXERCISE LIBRARY")
                        Text(
                            "${ExerciseLibrary.resistance.size} resistance exercises · ${ExerciseLibrary.activities.size} activities · ${custom.size} custom · works offline",
                            color = MutedText, fontSize = 11.sp
                        )
                    }
                    TextButton(onClick = onDismiss) { Text("Close", color = AccentCyan) }
                }
                NeonField(query, { query = it }, "Search name, muscle, equipment…", Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Resistance", "Activities", "Custom").forEach { t ->
                        SelectChip(t, type == t) { type = t; group = null; equipment = null }
                    }
                }
                ChipRow(listOf("All") + groups, group ?: "All") { group = if (it == "All") null else it }
                if (type == "Resistance") {
                    ChipRow(listOf("Any equipment") + ExerciseLibrary.equipmentTypes, equipment ?: "Any equipment") {
                        equipment = if (it == "Any equipment") null else it
                    }
                }
                Text("${results.size} results", color = MutedText, fontSize = 11.sp)
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(results, key = { it.name }) { e ->
                        LibraryRow(e, expanded == e.name, { expanded = if (expanded == e.name) null else e.name }) { onSelect(e) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChipRow(options: List<String>, selected: String, onPick: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { SelectChip(it, it == selected) { onPick(it) } }
    }
}

@Composable
private fun LibraryRow(e: ExerciseInfo, open: Boolean, onToggle: () -> Unit, onSelect: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(Color(0x1AFFFFFF)).clickable(onClick = onToggle).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(e.name, color = InkWhite, fontWeight = FontWeight.SemiBold)
                Text(
                    if (e.isResistance) "${e.category} · ${e.equipment} · ${e.mechanics} · ${e.difficulty}"
                    else "${e.category} · ${e.intensities.size} intensity level${if (e.intensities.size == 1) "" else "s"}",
                    color = MutedText, fontSize = 11.sp
                )
            }
            GlowButton("Use", primary = false, onClick = onSelect)
        }
        AnimatedVisibility(open) { ExerciseDetails(e, Modifier.padding(top = 8.dp)) }
    }
}

@Composable
internal fun ExerciseDetails(e: ExerciseInfo, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (e.aliases.isNotEmpty()) DetailLine("Also called", e.aliases.joinToString(", "))
        if (e.isResistance) {
            DetailLine("Primary", e.primaryMuscles.joinToString(", "))
            DetailLine("Secondary", e.secondaryMuscles.joinToString(", "))
            DetailLine("Equipment", e.equipment)
            DetailLine("Pattern", e.movementPattern)
            DetailLine("Type", "${e.mechanics} · ${e.difficulty} · ${if (e.weighted) "Weighted (external load)" else "Unweighted (bodyweight)"}")
            DetailLine("Measured in", if (e.measure == "seconds") "seconds per set" else "reps per set")
        } else {
            e.intensities.forEach { DetailLine(it.label, "${formatNumber(it.met)} MET  (Compendium ${it.source})") }
        }
        if (e.instructions.isNotBlank()) DetailLine("How", e.instructions)
        if (e.safety.isNotBlank()) DetailLine("Safety", e.safety)
        if (e.variations.isNotEmpty()) DetailLine("Variations", e.variations.take(12).joinToString(", ") + if (e.variations.size > 12) "…" else "")
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    if (value.isNotBlank()) Row {
        Text("$label  ", color = AccentCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text(value, color = InkWhite, fontSize = 11.sp)
    }
}
