package app.tinkerspark.freezertracker.ui.about

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalUriHandler
import app.tinkerspark.freezertracker.ui.components.AppPrimaryButton
import app.tinkerspark.freezertracker.ui.components.AppSecondaryButton
import app.tinkerspark.freezertracker.ui.components.SectionCard
import app.tinkerspark.freezertracker.update.UpdateResult
import app.tinkerspark.freezertracker.update.UpdateViewModel

/** A link opener that does nothing, rather than crash, when the phone has no browser. */
@Composable
private fun rememberOpenLink(): (String) -> Unit {
    val uris = LocalUriHandler.current
    return { url -> runCatching { uris.openUri(url) } }
}

/** The About screen's card: check now, download what was found, and the weekly switch. */
@Composable
fun UpdateSection(updates: UpdateViewModel, installed: String) {
    val open = rememberOpenLink()
    SectionCard {
        Text("Updates", style = MaterialTheme.typography.titleMedium)
        when (val result = updates.result) {
            is UpdateResult.Available -> {
                Text("Version ${result.update.version} is available.", style = MaterialTheme.typography.bodyLarge)
                AppPrimaryButton("Download version ${result.update.version}", onClick = { open(result.update.downloadUrl) })
            }
            UpdateResult.UpToDate -> Text("You have the newest version.", style = MaterialTheme.typography.bodyLarge)
            UpdateResult.NoRelease -> Text("No download has been published yet.", style = MaterialTheme.typography.bodyLarge)
            UpdateResult.Failed -> Text("Could not reach GitHub. Check your connection and try again.", style = MaterialTheme.typography.bodyLarge)
            null -> {}
        }
        AppSecondaryButton(
            if (updates.checking) "Checking..." else "Check for updates",
            onClick = { updates.checkNow(installed) },
            enabled = !updates.checking
        )
        FilterChip(
            selected = updates.weekly,
            onClick = { updates.switchWeekly(!updates.weekly) },
            label = { Text("Also check once a week") }
        )
    }
}

/** Shown over any screen when the weekly check finds a newer version. */
@Composable
fun UpdateDialog(updates: UpdateViewModel, installed: String) {
    val update = updates.prompt ?: return
    val open = rememberOpenLink()
    AlertDialog(
        onDismissRequest = { updates.closePrompt() },
        title = { Text("Version ${update.version} is available") },
        text = { Text("You have $installed. Download opens the file in your browser; tap it there to install over this one.") },
        confirmButton = {
            Button(onClick = { open(update.downloadUrl); updates.closePrompt() }) { Text("Download") }
        },
        dismissButton = { OutlinedButton(onClick = { updates.closePrompt() }) { Text("Later") } }
    )
}
