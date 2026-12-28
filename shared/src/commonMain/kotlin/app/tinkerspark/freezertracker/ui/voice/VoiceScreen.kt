package app.tinkerspark.freezertracker.ui.voice

import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.tinkerspark.freezertracker.data.ItemData
import app.tinkerspark.freezertracker.platform.OpenAiSetup
import app.tinkerspark.freezertracker.platform.rememberSpeechInput
import app.tinkerspark.freezertracker.ui.components.AppPrimaryButton
import app.tinkerspark.freezertracker.ui.components.AppScreen
import app.tinkerspark.freezertracker.ui.components.AppSecondaryButton
import app.tinkerspark.freezertracker.ui.components.NoticeCard
import app.tinkerspark.freezertracker.ui.components.SectionCard
import app.tinkerspark.freezertracker.voice.PlannedRow
import app.tinkerspark.freezertracker.voice.VoiceParser
import app.tinkerspark.freezertracker.voice.VoicePlan

/**
 * Say or type what went into the freezer, check what was understood, then add it.
 * The text box can be edited, so a misheard word is fixed by typing; the list below follows the text.
 */
@Composable
fun VoiceScreen(
    items: List<ItemData>,
    onAdd: (List<PlannedRow>) -> Unit,
    onBack: () -> Unit
) {
    var text by rememberSaveable { mutableStateOf("") }
    val speech = rememberSpeechInput { heard -> text = if (text.isBlank()) heard else "$text and $heard" }
    val rows = remember(text, items) { VoicePlan.plan(VoiceParser.parse(text), items) }

    AppScreen(title = "Dictate", subtitle = "Say what you put in the freezer", onBack = onBack) {
        SectionCard {
            AppPrimaryButton(
                text = if (speech.listening) "Listening... tap to stop" else "Tap and speak",
                onClick = { speech.start() },
                modifier = Modifier.fillMaxWidth()
            )
            speech.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("What was heard") },
                placeholder = { Text("14 butter chicken and 3 lentil soup") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (rows.isEmpty()) {
            if (text.isNotBlank()) NoticeCard("No dish found yet. Say or type a number and a name, like 14 butter chicken.")
        } else {
            SectionCard {
                Text("To add", style = MaterialTheme.typography.titleMedium)
                for (row in rows) RowSummary(row)
                AppPrimaryButton(
                    text = if (rows.size == 1) "Add 1 dish" else "Add ${rows.size} dishes",
                    onClick = { onAdd(rows); onBack() },
                    modifier = Modifier.fillMaxWidth()
                )
                AppSecondaryButton(text = "Clear", onClick = { text = "" }, modifier = Modifier.fillMaxWidth())
            }
        }
        speech.openAi?.let { OpenAiCard(it) }
    }
}

/** The optional switch for OpenAI dictation with the owner's own key (Android only). */
@Composable
private fun OpenAiCard(setup: OpenAiSetup) {
    SectionCard {
        Text("OpenAI dictation (optional)", style = MaterialTheme.typography.titleMedium)
        Text(
            "For more accurate listening, use your own OpenAI key. The app records while you speak and sends the recording, " +
                "then the words it heard, to OpenAI, which charges your OpenAI account. Your key stays on this phone and is not backed up. " +
                "Switched off, Android's own speech service is used.",
            style = MaterialTheme.typography.bodyMedium
        )
        // The whole row is the switch, so a screen reader says what it switches.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.toggleable(value = setup.enabled, role = Role.Switch) { setup.enabled = it }
        ) {
            Switch(checked = setup.enabled, onCheckedChange = null)
            Text("Use OpenAI", style = MaterialTheme.typography.bodyLarge)
        }
        if (setup.enabled) {
            OutlinedTextField(
                value = setup.key,
                onValueChange = { setup.key = it.trim() },
                label = { Text("OpenAI API key") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun RowSummary(row: PlannedRow) {
    val e = row.entry
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("${e.quantity} ×", style = MaterialTheme.typography.titleMedium)
            Text(e.name, style = MaterialTheme.typography.bodyLarge)
        }
        val detail = buildString {
            append(e.category.displayName)
            val existing = row.existing
            if (existing != null) append(" · adds to your ${existing.quantity}, making ${existing.quantity + e.quantity}")
            else append(" · new dish")
            if (!e.quantityHeard) append(" · no number heard, assumed 1")
        }
        Text(detail, style = MaterialTheme.typography.bodyMedium)
    }
}
