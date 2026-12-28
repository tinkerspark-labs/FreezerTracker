package app.tinkerspark.freezertracker.ui.backup

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import app.tinkerspark.freezertracker.ui.components.counted
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import app.tinkerspark.freezertracker.backup.BackupJson
import app.tinkerspark.freezertracker.data.FreezerWithItems
import app.tinkerspark.freezertracker.data.ItemRepository
import app.tinkerspark.freezertracker.platform.rememberBackupFiles
import app.tinkerspark.freezertracker.ui.components.AppPrimaryButton
import app.tinkerspark.freezertracker.ui.components.AppScreen
import app.tinkerspark.freezertracker.ui.components.AppSecondaryButton
import app.tinkerspark.freezertracker.ui.components.NoticeCard
import app.tinkerspark.freezertracker.ui.components.SectionCard
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Backup screen: export every freezer and its dishes to a JSON file, or import one (replaces everything).
 * Uses the system file picker, so no storage permission is needed.
 */
@Composable
fun BackupScreen(repository: ItemRepository, onBack: () -> Unit) {
    val coroutineScope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    var messageIsError by remember { mutableStateOf(false) }
    // A file that was read and checked, waiting for the user to confirm it replaces everything.
    var pendingImport by remember { mutableStateOf<List<FreezerWithItems>?>(null) }
    var currentFreezers by remember { mutableStateOf(0) }
    var currentDishes by remember { mutableStateOf(0) }
    val files = rememberBackupFiles(
        onExported = { error ->
            if (error == null) {
                message = "Exported your list."
                messageIsError = false
            } else {
                message = "Export failed: $error"
                messageIsError = true
            }
        },
        onImported = { text, error ->
            if (text == null) {
                message = "Import failed: $error"
                messageIsError = true
            } else {
                coroutineScope.launch {
                    try {
                        val freezers = withContext(Dispatchers.Default) { BackupJson.decode(text) }
                        currentFreezers = repository.freezers.first().size
                        currentDishes = repository.items.first().size
                        pendingImport = freezers
                        message = ""
                    } catch (e: IllegalArgumentException) {
                        message = "Import failed, the file is not a valid backup: ${e.message}"
                        messageIsError = true
                    }
                }
            }
        }
    )

    AppScreen(title = "Backup", subtitle = "Keep a copy of your freezer list", onBack = onBack) {
        SectionCard {
            Text("Export", style = MaterialTheme.typography.titleMedium)
            Text(
                "Save every freezer and its dishes to a file you can keep, email to yourself or move to a new phone.",
                style = MaterialTheme.typography.bodyMedium
            )
            AppPrimaryButton("Export to file", onClick = {
                coroutineScope.launch {
                    val items = repository.items.first()
                    val freezers = repository.freezers.first().map { f -> FreezerWithItems(f.name, items.filter { it.freezerId == f.id }) }
                    files.export("freezer-backup.json", BackupJson.encode(freezers))
                }
            })
        }
        SectionCard {
            Text("Import", style = MaterialTheme.typography.titleMedium)
            Text(
                "Load a backup file. This replaces every freezer and dish currently in the app.",
                style = MaterialTheme.typography.bodyMedium
            )
            AppSecondaryButton("Import from file", onClick = { files.import() })
        }
        if (message.isNotEmpty()) {
            NoticeCard(message, isError = messageIsError)
        }
    }

    pendingImport?.let { freezers ->
        val dishes = freezers.sumOf { it.items.size }
        val inFile = "${counted(freezers.size, "freezer", "freezers")} with ${counted(dishes, "dish", "dishes")}"
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Replace everything?") },
            text = {
                Text(
                    "This file has $inFile. " +
                        "The app has ${counted(currentFreezers, "freezer", "freezers")} with " +
                        "${counted(currentDishes, "dish", "dishes")} now, and they will all be replaced. " +
                        "Your saved PDF sheets will be removed too; you can make them again. This cannot be undone."
                )
            },
            confirmButton = {
                Button(onClick = {
                    pendingImport = null
                    coroutineScope.launch {
                        message = try {
                            repository.restore(freezers)
                            messageIsError = false
                            "Imported $inFile."
                        } catch (e: Exception) {
                            messageIsError = true
                            "Import failed: ${e.message}"
                        }
                    }
                }) { Text("Replace") }
            },
            dismissButton = {
                OutlinedButton(onClick = { pendingImport = null }) { Text("Keep what I have") }
            }
        )
    }
}
