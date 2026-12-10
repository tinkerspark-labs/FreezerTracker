package app.tinkerspark.freezertracker.ui.freezers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.tinkerspark.freezertracker.data.FreezerData
import app.tinkerspark.freezertracker.data.ItemData
import app.tinkerspark.freezertracker.ui.components.AppScreen
import app.tinkerspark.freezertracker.ui.components.AppSecondaryButton
import app.tinkerspark.freezertracker.ui.components.SectionCard

/** Settings > Freezers: add, rename and delete freezers. Deleting one removes its dishes, so it asks first. */
@Composable
fun FreezersScreen(
    freezers: List<FreezerData>,
    allItems: List<ItemData>,
    onAdd: (String) -> Unit,
    onRename: (Long, String) -> Unit,
    onDelete: (Long) -> Unit,
    onBack: () -> Unit
) {
    var adding by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<FreezerData?>(null) }
    var deleting by remember { mutableStateOf<FreezerData?>(null) }

    AppScreen(title = "Freezers", subtitle = "Add, rename or remove", onBack = onBack) {
        freezers.forEach { freezer ->
            val dishes = allItems.filter { it.freezerId == freezer.id }
            SectionCard {
                Text(freezer.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${dishes.size} ${if (dishes.size == 1) "dish" else "dishes"} · " +
                        "${dishes.sumOf { it.quantity }} ${if (dishes.sumOf { it.quantity } == 1) "portion" else "portions"}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AppSecondaryButton("Rename", onClick = { renaming = freezer }, modifier = Modifier.weight(1f))
                    AppSecondaryButton(
                        "Delete",
                        onClick = { deleting = freezer },
                        enabled = freezers.size > 1,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (freezers.size == 1) {
                    Text("Keep at least one freezer.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        AppSecondaryButton("Add a freezer", onClick = { adding = true })
    }

    if (adding) {
        FreezerNameDialog(
            title = "New freezer",
            confirmText = "Add",
            initialName = "",
            otherNames = freezers.map { it.name },
            onConfirm = { onAdd(it); adding = false },
            onDismiss = { adding = false }
        )
    }
    renaming?.let { target ->
        FreezerNameDialog(
            title = "Rename freezer",
            confirmText = "Save",
            initialName = target.name,
            otherNames = freezers.filter { it.id != target.id }.map { it.name },
            onConfirm = { onRename(target.id, it); renaming = null },
            onDismiss = { renaming = null }
        )
    }
    deleting?.let { target ->
        val count = allItems.count { it.freezerId == target.id }
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${target.name}?") },
            text = {
                Text(
                    if (count == 0) "This freezer is empty."
                    else "Its $count ${if (count == 1) "dish" else "dishes"} will be deleted with it. This cannot be undone, so make a backup first if you are unsure."
                )
            },
            confirmButton = {
                Button(
                    onClick = { onDelete(target.id); deleting = null },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) { Text("Delete") }
            },
            dismissButton = { OutlinedButton(onClick = { deleting = null }) { Text("Keep it") } }
        )
    }
}
