package com.fady.fitness.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fady.fitness.shared.BackupBundle
import com.fady.fitness.shared.summary

/** Profile-tab panel for exporting and restoring all app data. */
@Composable
internal fun BackupPanel(status: String, canUndo: Boolean, onExport: () -> Unit, onImport: () -> Unit, onUndo: () -> Unit) {
    var confirmUndo by remember { mutableStateOf(false) }
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("BACKUP & RESTORE")
            Text(
                "Save everything — all profiles, workouts, food logs, routines, goals and settings — to one file you choose " +
                    "(Downloads, Google Drive, USB…). Restore it on this or a new phone. Profile photos are not included.",
                color = MutedText, fontSize = 11.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlowButton("Export backup", Modifier.weight(1f), onClick = onExport)
                GlowButton("Restore from file", Modifier.weight(1f), primary = false, onClick = onImport)
            }
            if (canUndo) GlowButton("Undo last restore", Modifier.fillMaxWidth(), primary = false) { confirmUndo = true }
            if (status.isNotBlank()) Text(status, color = AccentCyan, fontSize = 11.sp)
        }
    }
    if (confirmUndo) {
        AlertDialog(
            onDismissRequest = { confirmUndo = false },
            title = { Text("Undo the last restore?") },
            text = { Text("Your data goes back to how it was just before the last restore. Anything logged since then will be removed.") },
            confirmButton = { TextButton(onClick = { confirmUndo = false; onUndo() }) { Text("Undo restore") } },
            dismissButton = { TextButton(onClick = { confirmUndo = false }) { Text("Cancel") } }
        )
    }
}

/** Asks how to apply a backup that has been read and validated. */
@Composable
internal fun RestoreDialog(bundle: BackupBundle, onMerge: () -> Unit, onReplace: () -> Unit, onCancel: () -> Unit) {
    var confirmReplace by remember { mutableStateOf(false) }
    val s = bundle.summary()
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(if (confirmReplace) "Replace all data on this phone?" else "Restore backup") },
        text = {
            Text(
                if (confirmReplace) "Everything currently in the app will be replaced by the backup. A safety copy of your current data is kept so you can undo this."
                else "Backup from ${s.exportedAt?.let { formatDate(it) } ?: "an unknown date"} contains ${s.describe()}.\n\n" +
                    "Merge: keep everything on this phone and add records that are new.\nReplace: make the app match the backup exactly."
            )
        },
        confirmButton = {
            if (confirmReplace) TextButton(onClick = onReplace) { Text("Replace everything", color = DangerSoft) }
            else Row {
                TextButton(onClick = onMerge) { Text("Merge") }
                TextButton(onClick = { confirmReplace = true }) { Text("Replace…", color = DangerSoft) }
            }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } }
    )
}
