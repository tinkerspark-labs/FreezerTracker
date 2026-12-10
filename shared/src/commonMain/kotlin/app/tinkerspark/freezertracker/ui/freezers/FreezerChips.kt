package app.tinkerspark.freezertracker.ui.freezers

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        freezers.forEach { freezer ->
            FilterChip(
                selected = freezer.id == currentId,
                onClick = { onSelect(freezer.id) },
                label = { Text(freezer.name) }
            )
        }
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
