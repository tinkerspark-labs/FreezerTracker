package app.tinkerspark.freezertracker.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.tinkerspark.freezertracker.data.ItemSort
import app.tinkerspark.freezertracker.data.OldLimit
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import app.tinkerspark.freezertracker.ui.components.AppScreen
import app.tinkerspark.freezertracker.ui.components.AppSecondaryButton
import app.tinkerspark.freezertracker.ui.theme.AppThemeId
import app.tinkerspark.freezertracker.ui.theme.extrasFor
import app.tinkerspark.freezertracker.ui.theme.schemeFor

/**
 * A small picture of a theme, drawn with that theme's own colours: page, header band, a category
 * heading and two rows with a circled number each.
 */
@Composable
private fun ThemePreview(id: AppThemeId, modifier: Modifier = Modifier) {
    val scheme = schemeFor(id)
    val extras = extrasFor(id)
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(scheme.background)
            .border(BorderStroke(1.dp, scheme.outlineVariant), shape)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(16.dp)
                .background(extras.headerBackground)
        )
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                Modifier
                    .width(28.dp)
                    .height(4.dp)
                    .background(extras.banner, CircleShape)
            )
            repeat(2) { row ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(4.dp)
                            .background(scheme.onBackground.copy(alpha = 0.35f), CircleShape)
                    )
                    Box(
                        Modifier
                            .size(12.dp)
                            .then(
                                if (row == 1) Modifier.background(scheme.tertiary, CircleShape)
                                else Modifier.border(1.dp, scheme.outline, CircleShape)
                            )
                    )
                }
            }
        }
    }
}

/** Settings: choose one of the three themes, open Backup, or read About. The theme is applied at once and remembered. */
@Composable
fun SettingsScreen(
    selected: AppThemeId,
    onSelect: (AppThemeId) -> Unit,
    sort: ItemSort,
    onSort: (ItemSort) -> Unit,
    oldLimit: OldLimit,
    onOldLimit: (OldLimit) -> Unit,
    onFreezers: () -> Unit,
    onBackup: () -> Unit,
    onAbout: () -> Unit,
    onBack: () -> Unit
) {
    AppScreen(title = "Settings", subtitle = "Theme, dishes, freezers, backup and about", onBack = onBack) {
        Text("Theme", style = MaterialTheme.typography.titleMedium)

        AppThemeId.entries.forEach { id ->
            val isSelected = id == selected
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(id) })
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ThemePreview(id, Modifier.width(88.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(id.label, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(id.blurb, style = MaterialTheme.typography.bodyMedium)
                    }
                    RadioButton(selected = isSelected, onClick = null)
                }
            }
        }

        Text("Dishes", style = MaterialTheme.typography.titleMedium)
        Text("Sort dishes by", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            ItemSort.entries.forEach { option ->
                FilterChip(selected = option == sort, onClick = { onSort(option) }, label = { Text(option.label) })
            }
        }
        Text("Mark a dish as old after", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            OldLimit.entries.forEach { option ->
                FilterChip(selected = option == oldLimit, onClick = { onOldLimit(option) }, label = { Text(option.label) })
            }
        }

        Text("Freezers", style = MaterialTheme.typography.titleMedium)
        AppSecondaryButton("Add, rename or remove", onClick = onFreezers)

        Text("Your list", style = MaterialTheme.typography.titleMedium)
        AppSecondaryButton("Back up or restore", onClick = onBackup)

        Text("About", style = MaterialTheme.typography.titleMedium)
        AppSecondaryButton("Version and what's new", onClick = onAbout)
    }
}
