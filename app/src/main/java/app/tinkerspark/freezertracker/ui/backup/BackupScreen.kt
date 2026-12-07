package app.tinkerspark.freezertracker.ui.backup

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import app.tinkerspark.freezertracker.backup.BackupJson
import app.tinkerspark.freezertracker.data.ItemData
import app.tinkerspark.freezertracker.data.ItemRepository
import app.tinkerspark.freezertracker.ui.components.AppPrimaryButton
import app.tinkerspark.freezertracker.ui.components.AppScreen
import app.tinkerspark.freezertracker.ui.components.AppSecondaryButton
import app.tinkerspark.freezertracker.ui.components.NoticeCard
import app.tinkerspark.freezertracker.ui.components.SectionCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Backup screen: export the item list to a JSON file, or import one (replaces all items).
 * Uses the system file picker, so no storage permission is needed.
 */
@Composable
fun BackupScreen(repository: ItemRepository, onBack: () -> Unit) {
    val coroutineScope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    var messageIsError by remember { mutableStateOf(false) }
    // A file that was read and checked, waiting for the user to confirm it replaces the list.
    var pendingImport by remember { mutableStateOf<List<ItemData>?>(null) }
    var currentCount by remember { mutableStateOf(0) }
    val context = LocalContext.current

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val json = BackupJson.encode(repository.items.first())
                    withContext(Dispatchers.IO) {
                        val stream = context.contentResolver.openOutputStream(uri)
                            ?: throw IOException("Could not open the file for writing")
                        stream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                    }
                    message = "Exported your list."
                    messageIsError = false
                } catch (e: IOException) {
                    message = "Export failed: ${e.message}"
                    messageIsError = true
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val json = withContext(Dispatchers.IO) {
                        val stream = context.contentResolver.openInputStream(uri)
                            ?: throw IOException("Could not open the file for reading")
                        stream.use { it.readBytes().toString(Charsets.UTF_8) }
                    }
                    val items = BackupJson.decode(json)
                    currentCount = repository.items.first().size
                    pendingImport = items
                    message = ""
                } catch (e: IOException) {
                    message = "Import failed: ${e.message}"
                    messageIsError = true
                } catch (e: IllegalArgumentException) {
                    message = "Import failed, the file is not a valid backup: ${e.message}"
                    messageIsError = true
                }
            }
        }
    }

    AppScreen(title = "Backup", subtitle = "Keep a copy of your freezer list", onBack = onBack) {
        SectionCard {
            Text("Export", style = MaterialTheme.typography.titleMedium)
            Text(
                "Save every item to a file you can keep, email to yourself or move to a new phone.",
                style = MaterialTheme.typography.bodyMedium
            )
            AppPrimaryButton("Export to file", onClick = { exportLauncher.launch("freezer-backup.json") })
        }
        SectionCard {
            Text("Import", style = MaterialTheme.typography.titleMedium)
            Text(
                "Load a backup file. This replaces everything currently in the app.",
                style = MaterialTheme.typography.bodyMedium
            )
            AppSecondaryButton("Import from file", onClick = { importLauncher.launch(arrayOf("application/json")) })
        }
        if (message.isNotEmpty()) {
            NoticeCard(message, isError = messageIsError)
        }
    }

    pendingImport?.let { items ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Replace your list?") },
            text = {
                Text(
                    "This file has ${items.size} ${if (items.size == 1) "item" else "items"}. " +
                        "Your list has $currentCount now, and it will be replaced. This cannot be undone."
                )
            },
            confirmButton = {
                Button(onClick = {
                    pendingImport = null
                    coroutineScope.launch {
                        message = try {
                            repository.replaceAll(items)
                            messageIsError = false
                            "Imported ${items.size} items."
                        } catch (e: Exception) {
                            messageIsError = true
                            "Import failed: ${e.message}"
                        }
                    }
                }) { Text("Replace") }
            },
            dismissButton = {
                OutlinedButton(onClick = { pendingImport = null }) { Text("Keep my list") }
            }
        )
    }
}
