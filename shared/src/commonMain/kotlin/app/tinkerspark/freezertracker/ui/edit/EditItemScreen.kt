package app.tinkerspark.freezertracker.ui.edit

import app.tinkerspark.freezertracker.util.currentTimeMillis
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.tinkerspark.freezertracker.data.Category
import app.tinkerspark.freezertracker.data.FrozenDates
import app.tinkerspark.freezertracker.data.ItemData
import app.tinkerspark.freezertracker.ui.components.AppPrimaryButton
import app.tinkerspark.freezertracker.ui.components.AppScreen
import app.tinkerspark.freezertracker.ui.components.SectionCard

/**
 * UI for adding or editing an item.
 *
 * @param itemState mutable state holding the item being edited.
 * @param today today's date in the form [FrozenDates] uses, for showing and choosing the date frozen.
 * @param onSave called with the final item when Save is pressed (name trimmed, updatedAt refreshed).
 * @param onDelete called when Delete is confirmed (only shown for existing items).
 * @param onCancel called to go back without saving (the header's back arrow).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditItemScreen(
    itemState: MutableState<ItemData>,
    today: Long,
    onSave: (ItemData) -> Unit,
    onDelete: (ItemData) -> Unit,
    onCancel: () -> Unit
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var categoryMenuOpen by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var quantityText by remember { mutableStateOf(itemState.value.quantity.toString()) }
    val item = itemState.value
    val isNew = item.id == 0L

    AppScreen(
        title = if (isNew) "Add item" else "Edit item",
        subtitle = if (isNew) "What are you putting in the freezer?" else item.name.ifBlank { null },
        onBack = onCancel
    ) {
        SectionCard {
            OutlinedTextField(
                value = item.name,
                onValueChange = { itemState.value = itemState.value.copy(name = it) },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Box {
                OutlinedButton(
                    onClick = { categoryMenuOpen = true },
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    Text("Category: ${item.category.displayName}")
                }
                DropdownMenu(
                    expanded = categoryMenuOpen,
                    onDismissRequest = { categoryMenuOpen = false }
                ) {
                    Category.entries.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat.displayName) },
                            onClick = {
                                itemState.value = itemState.value.copy(category = cat)
                                categoryMenuOpen = false
                            }
                        )
                    }
                }
            }
            OutlinedTextField(
                value = quantityText,
                onValueChange = { raw ->
                    // Digits only, at most 4 of them (so it can never overflow an Int).
                    val digits = raw.filter { it.isDigit() }.take(4)
                    quantityText = digits
                    itemState.value = itemState.value.copy(quantity = digits.toIntOrNull() ?: 0)
                },
                label = { Text("Quantity") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            val frozenAt = item.frozenAt
            Text("Date frozen", style = MaterialTheme.typography.labelLarge)
            Text(
                if (frozenAt == null) "Not set" else FrozenDates.label(frozenAt, today),
                style = MaterialTheme.typography.bodyLarge
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text(if (frozenAt == null) "Set date" else "Change date")
                }
                if (frozenAt != today) {
                    OutlinedButton(
                        onClick = { itemState.value = itemState.value.copy(frozenAt = today) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Today") }
                }
                if (frozenAt != null) {
                    OutlinedButton(
                        onClick = { itemState.value = itemState.value.copy(frozenAt = null) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Clear") }
                }
            }
        }

        AppPrimaryButton(
            text = "Save",
            enabled = item.name.isNotBlank(),
            onClick = {
                onSave(
                    itemState.value.copy(
                        name = itemState.value.name.trim(),
                        updatedAt = currentTimeMillis()
                    )
                )
            }
        )

        if (!isNew) {
            OutlinedButton(
                onClick = { showDeleteConfirm = true },
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) { Text("Delete item") }
        }
    }

    if (showDatePicker) {
        // The picker works in UTC dates, which is exactly how the date frozen is kept.
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = item.frozenAt ?: today)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { itemState.value = itemState.value.copy(frozenAt = it) }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = pickerState) }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete this item?") },
            text = { Text("\"${item.name}\" will be removed from your list.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete(itemState.value)
                        showDeleteConfirm = false
                    },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) { Text("Delete") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeleteConfirm = false }) { Text("Keep it") }
            }
        )
    }
}
