package app.tinkerspark.freezertracker.ui.about

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import app.tinkerspark.freezertracker.platform.formatDateTime
import app.tinkerspark.freezertracker.ui.components.AppPrimaryButton
import app.tinkerspark.freezertracker.ui.components.AppSecondaryButton
import app.tinkerspark.freezertracker.ui.components.SectionCard
import app.tinkerspark.freezertracker.update.AvailableUpdate
import app.tinkerspark.freezertracker.update.UpdateState
import app.tinkerspark.freezertracker.update.UpdateViewModel

private const val ALLOW_HELP = "To install it, tap Allow, switch on \"Allow from this source\", then come back and tap Update now."

/** A link opener that does nothing, rather than crash, when the phone has no browser. */
@Composable
private fun rememberOpenLink(): (String) -> Unit {
    val uris = LocalUriHandler.current
    return { url -> runCatching { uris.openUri(url) } }
}

/** The About screen's card: where the update has got to, check or install, and the two switches. */
@Composable
fun UpdateSection(updates: UpdateViewModel) {
    val updater = updates.updater
    val state = updater.state
    val open = rememberOpenLink()
    SectionCard {
        Text("App updates", style = MaterialTheme.typography.titleMedium)
        val status = when (state) {
            UpdateState.Idle -> null
            UpdateState.Checking -> "Checking..."
            UpdateState.UpToDate -> "You have the newest version."
            UpdateState.NoRelease -> "No update information is published yet."
            is UpdateState.Available -> "Version ${state.update.version} is available."
            is UpdateState.Downloading -> "Downloading ${state.update.version}... ${state.percent}%"
            is UpdateState.Ready -> "Version ${state.update.version} is downloaded." + if (state.needsPermission) " $ALLOW_HELP" else ""
            is UpdateState.Installing -> "Installing ${state.update.version}..."
            is UpdateState.Failed -> state.message
        }
        if (status != null) Text(status, style = MaterialTheme.typography.bodyLarge)
        updater.lastChecked?.let { Text("Last checked ${formatDateTime(it)}", style = MaterialTheme.typography.bodyMedium) }
        if (state is UpdateState.Downloading) LinearProgressIndicator(progress = { state.percent / 100f })
        when {
            state is UpdateState.Available -> AppPrimaryButton("Update now", onClick = { updates.install(state.update) })
            state is UpdateState.Ready && state.needsPermission ->
                AppPrimaryButton("Allow installs", onClick = { updater.askToAllowInstalls() })
            state is UpdateState.Ready -> AppPrimaryButton("Update now", onClick = { updates.install(state.update) })
            state is UpdateState.Failed && state.update != null -> {
                AppPrimaryButton("Try again", onClick = { updates.install(state.update) })
                AppSecondaryButton("Download in browser", onClick = { open(state.update.downloadUrl) })
            }
        }
        val busy = state is UpdateState.Checking || state is UpdateState.Downloading || state is UpdateState.Installing
        AppSecondaryButton("Check for updates", onClick = { updates.checkNow() }, enabled = !busy)
        FilterChip(
            selected = updater.auto,
            onClick = { updater.auto = !updater.auto },
            label = { Text("Check for updates automatically") }
        )
        FilterChip(
            selected = updater.downloadInBackground,
            onClick = { updater.downloadInBackground = !updater.downloadInBackground },
            label = { Text("Download updates in the background on Wi-Fi") }
        )
    }
}

/** Shown over any screen: the offer of an update, its progress, or why it did not work. */
@Composable
fun UpdateDialog(updates: UpdateViewModel) {
    val updater = updates.updater
    val open = rememberOpenLink()
    when (val state = updater.state) {
        is UpdateState.Available -> if (updater.shouldOffer(state.update)) Offer(updates, state.update, needsPermission = false)
        is UpdateState.Ready -> if (updater.shouldOffer(state.update)) Offer(updates, state.update, state.needsPermission)
        is UpdateState.Downloading -> if (state.byUser && !updater.putOff(state.update)) {
            Progress("Downloading ${state.update.version}... ${state.percent}%", state.percent) { updater.postpone(state.update) }
        }
        is UpdateState.Installing -> if (!updater.putOff(state.update)) {
            Progress("Installing ${state.update.version}...", null) { updater.postpone(state.update) }
        }
        is UpdateState.Failed -> {
            val update = state.update
            if (state.byUser && update != null && !updater.putOff(update)) {
                AlertDialog(
                    onDismissRequest = { updater.postpone(update) },
                    title = { Text("The update did not work") },
                    text = { Text(state.message) },
                    confirmButton = {
                        Button(onClick = { open(update.downloadUrl); updater.postpone(update) }) { Text("Download in browser") }
                    },
                    dismissButton = { OutlinedButton(onClick = { updater.postpone(update) }) { Text("Close") } }
                )
            }
        }
        else -> {}
    }
}

@Composable
private fun Offer(updates: UpdateViewModel, update: AvailableUpdate, needsPermission: Boolean) {
    val updater = updates.updater
    AlertDialog(
        onDismissRequest = { updater.postpone(update) },
        title = { Text("Version ${update.version} is available") },
        text = { Text("You have ${updater.installed}." + if (needsPermission) " $ALLOW_HELP" else "") },
        confirmButton = {
            if (needsPermission) Button(onClick = { updater.askToAllowInstalls() }) { Text("Allow") }
            else Button(onClick = { updates.install(update) }) { Text("Update now") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { updater.skip(update) }) { Text("Skip") }
                OutlinedButton(onClick = { updater.postpone(update) }) { Text("Later") }
            }
        }
    )
}

@Composable
private fun Progress(message: String, percent: Int?, onHide: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Updating") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(message)
                if (percent == null) LinearProgressIndicator() else LinearProgressIndicator(progress = { percent / 100f })
            }
        },
        confirmButton = { OutlinedButton(onClick = onHide) { Text("Hide") } }
    )
}
