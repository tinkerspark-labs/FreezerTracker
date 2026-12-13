package app.tinkerspark.freezertracker.ui.freezers

import app.tinkerspark.freezertracker.ui.components.ChoiceChips
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import app.tinkerspark.freezertracker.data.FreezerData

/** The row of freezer names under the list header: tap one to open it, "+ Add" makes a new one. Scrolls sideways. */
@Composable
fun FreezerChips(
    freezers: List<FreezerData>,
    currentId: Long?,
    onSelect: (Long) -> Unit,
    onAdd: (String) -> Unit
) {
    var adding by remember { mutableStateOf(false) }
    ChoiceChips(
        options = freezers,
        selected = freezers.firstOrNull { it.id == currentId },
        label = { it.name },
        onSelect = { onSelect(it.id) },
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
    ) {
        AssistChip(onClick = { adding = true }, label = { Text("+ Add") })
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
}
