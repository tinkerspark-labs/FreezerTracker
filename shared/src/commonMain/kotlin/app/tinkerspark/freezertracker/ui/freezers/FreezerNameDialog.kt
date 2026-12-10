package app.tinkerspark.freezertracker.ui.freezers

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import app.tinkerspark.freezertracker.data.FreezerNames

/**
 * Asks for a freezer's name, for a new freezer or a rename. [otherNames] are the names of the other freezers,
 * so a duplicate is refused. The error only shows after the first attempt to save.
 */
@Composable
fun FreezerNameDialog(
    title: String,
    confirmText: String,
    initialName: String,
    otherNames: List<String>,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var triedToSave by remember { mutableStateOf(false) }
    val problem = FreezerNames.problem(name, otherNames)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("Name, for example Garage") },
                isError = triedToSave && problem != null,
                supportingText = { if (triedToSave && problem != null) Text(problem) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
            )
        },
        confirmButton = {
            Button(onClick = {
                triedToSave = true
                if (problem == null) onConfirm(FreezerNames.clean(name))
            }) { Text(confirmText) }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
