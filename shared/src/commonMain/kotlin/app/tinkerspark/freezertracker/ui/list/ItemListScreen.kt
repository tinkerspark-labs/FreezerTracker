package app.tinkerspark.freezertracker.ui.list

import app.tinkerspark.freezertracker.ui.components.counted
import app.tinkerspark.freezertracker.ui.components.headerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tinkerspark.freezertracker.data.Category
import app.tinkerspark.freezertracker.data.FreezerData
import app.tinkerspark.freezertracker.data.FrozenDates
import app.tinkerspark.freezertracker.data.ItemData
import app.tinkerspark.freezertracker.platform.PlatformBackHandler
import app.tinkerspark.freezertracker.ui.components.ConfirmDeleteDialog
import app.tinkerspark.freezertracker.ui.freezers.FreezerChips
import app.tinkerspark.freezertracker.ui.components.MinusIcon
import app.tinkerspark.freezertracker.ui.components.PlusIcon
import app.tinkerspark.freezertracker.ui.components.accentButtonColors
import app.tinkerspark.freezertracker.ui.components.accentColor
import app.tinkerspark.freezertracker.ui.theme.AppThemeId
import app.tinkerspark.freezertracker.ui.theme.LocalAppExtras
import app.tinkerspark.freezertracker.ui.theme.LocalAppThemeId

/** Largest quantity the Frost stock bar treats as "full". */
private const val STOCK_BAR_FULL = 20f

/**
 * The item list. Pure UI: it receives the grouped items and callbacks, and takes its look from
 * the active theme (see FreezerTrackerTheme). Layout: header, scrolling list, action bar.
 *
 * Each dish shows its quantity as a circled number, like the countdown numbers on the printed sheet.
 * The circle is filled when only one portion is left.
 *
 * Select mode (long-press a dish, or tap Select): [selection] holds the ticked ids, null when it is off. Tapping a
 * dish ticks it, the steppers give way to tick boxes, and the bottom bar deletes the ticked dishes after asking.
 */
@Composable
fun ItemListScreen(
    freezers: List<FreezerData>,
    currentFreezerId: Long?,
    onSelectFreezer: (Long) -> Unit,
    onAddFreezer: (String) -> Unit,
    groupedItems: Map<Category, List<ItemData>>,
    today: Long,
    oldAfterDays: Int?,
    onPlus: (ItemData) -> Unit,
    onMinus: (ItemData) -> Unit,
    selection: Set<Long>?,
    onStartSelecting: (ItemData?) -> Unit,
    onToggleSelected: (ItemData) -> Unit,
    onSelectAll: () -> Unit,
    onStopSelecting: () -> Unit,
    onDeleteSelected: () -> Unit,
    onItemClick: (ItemData) -> Unit,
    onAdd: () -> Unit,
    onGenerateSheet: () -> Unit,
    onDictate: () -> Unit,
    onSettings: () -> Unit
) {
    val themeId = LocalAppThemeId.current
    val allItems = groupedItems.values.flatten()
    val portions = allItems.sumOf { it.quantity }
    val lastOnes = allItems.count { it.quantity == 1 }

    var confirming by remember { mutableStateOf(false) }
    PlatformBackHandler(enabled = selection != null, onBack = onStopSelecting)

    Column(modifier = Modifier.fillMaxSize()) {
        ListHeader(themeId, allItems.size, portions, lastOnes, selecting = selection != null, onSelect = { onStartSelecting(null) }, onSettings = onSettings)
        FreezerChips(freezers, currentFreezerId, onSelectFreezer, onAddFreezer)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            if (allItems.isEmpty()) {
                Text(
                    "Nothing in the freezer yet. Tap Add item to start.",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }
            groupedItems.forEach { (category, items) ->
                CategorySection(themeId, category, items, today, oldAfterDays, onPlus, onMinus, selection, onToggleSelected, onStartSelecting, onItemClick)
            }
        }
        if (selection == null) BottomActions(onGenerateSheet, onAdd, onDictate)
        else SelectionActions(selection.size, onStopSelecting, onSelectAll) { confirming = true }
    }
    if (confirming && selection != null) {
        ConfirmDeleteDialog(
            title = "Delete ${counted(selection.size, "dish", "dishes")}?",
            text = "They will be removed from the list. This cannot be undone.",
            onConfirm = { confirming = false; onDeleteSelected() },
            onDismiss = { confirming = false }
        )
    }
}

@Composable
private fun ListHeader(
    themeId: AppThemeId,
    dishes: Int,
    portions: Int,
    lastOnes: Int,
    selecting: Boolean,
    onSelect: () -> Unit,
    onSettings: () -> Unit
) {
    val extras = LocalAppExtras.current
    val shape = headerShape()
    // The header colour runs under the status bar; the title sits below it.
    Surface(color = extras.headerBackground, contentColor = extras.onHeader, shape = shape) {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Freezer Tracker", style = MaterialTheme.typography.titleLarge)
                    if (themeId != AppThemeId.FROST) {
                        Text(
                            "${counted(dishes, "dish", "dishes")} · ${counted(portions, "portion", "portions")}",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                if (!selecting) TextButton(
                    onClick = onSelect,
                    colors = ButtonDefaults.textButtonColors(contentColor = extras.onHeader)
                ) { Text("Select") }
                TextButton(
                    onClick = onSettings,
                    colors = ButtonDefaults.textButtonColors(contentColor = extras.onHeader)
                ) { Text("Settings") }
            }
            if (themeId == AppThemeId.FROST) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatTile(portions.toString(), "Portions", warn = false, modifier = Modifier.weight(1f))
                    StatTile(dishes.toString(), "Dishes", warn = false, modifier = Modifier.weight(1f))
                    StatTile(lastOnes.toString(), "Last one", warn = true, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun StatTile(value: String, label: String, warn: Boolean, modifier: Modifier = Modifier) {
    Surface(
        color = if (warn) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.14f),
        contentColor = Color.White,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge)
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun CategorySection(
    themeId: AppThemeId,
    category: Category,
    items: List<ItemData>,
    today: Long,
    oldAfterDays: Int?,
    onPlus: (ItemData) -> Unit,
    onMinus: (ItemData) -> Unit,
    selection: Set<Long>?,
    onToggleSelected: (ItemData) -> Unit,
    onStartSelecting: (ItemData?) -> Unit,
    onItemClick: (ItemData) -> Unit
) {
    val extras = LocalAppExtras.current
    val colors = MaterialTheme.colorScheme
    when (themeId) {
        // Farmhouse and Chalk share one quiet style: the category name in the accent colour over a
        // hairline, with the dishes in plain rows.
        AppThemeId.FARMHOUSE, AppThemeId.CHALK -> {
            Text(
                category.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = extras.banner,
                modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
            )
            HorizontalDivider(color = extras.banner.copy(alpha = 0.6f), thickness = 2.dp)
            items.forEach { item ->
                ItemRow(themeId, item, today, oldAfterDays, onPlus, onMinus, selection, onToggleSelected, onStartSelecting, onItemClick)
                HorizontalDivider(color = colors.outlineVariant)
            }
        }

        AppThemeId.FROST -> {
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(extras.cardRadius),
                shadowElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp)) {
                    Text(
                        category.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primary,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    items.forEachIndexed { index, item ->
                        if (index > 0) HorizontalDivider(color = colors.outlineVariant)
                        ItemRow(themeId, item, today, oldAfterDays, onPlus, onMinus, selection, onToggleSelected, onStartSelecting, onItemClick)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ItemRow(
    themeId: AppThemeId,
    item: ItemData,
    today: Long,
    oldAfterDays: Int?,
    onPlus: (ItemData) -> Unit,
    onMinus: (ItemData) -> Unit,
    selection: Set<Long>?,
    onToggleSelected: (ItemData) -> Unit,
    onStartSelecting: (ItemData?) -> Unit,
    onItemClick: (ItemData) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isLastOne = item.quantity == 1
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { if (selection != null) onToggleSelected(item) else onItemClick(item) },
                onLongClick = { if (selection == null) onStartSelecting(item) else onToggleSelected(item) }
            )
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(item.name, style = MaterialTheme.typography.bodyLarge)
            val frozenAt = item.frozenAt
            if (frozenAt != null) {
                val old = FrozenDates.isOld(frozenAt, today, oldAfterDays)
                Text(
                    FrozenDates.label(frozenAt, today) + if (old) " · old" else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (old) colors.error else colors.onSurfaceVariant
                )
            }
            if (themeId == AppThemeId.FROST) {
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { (item.quantity / STOCK_BAR_FULL).coerceIn(0f, 1f) },
                    color = if (isLastOne) colors.tertiary else colors.primary,
                    trackColor = colors.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                )
            }
        }
        CountdownNumber(item.quantity)
        if (selection == null) Stepper(item, onPlus, onMinus)
        else Checkbox(
            checked = item.id in selection,
            onCheckedChange = { onToggleSelected(item) },
            modifier = Modifier.semantics { contentDescription = "Select ${item.name}" }
        )
    }
}

/**
 * The quantity as a circled number, like the countdown numbers on the printed sheet. A single
 * portion left fills the circle with the accent colour. Numbers of three or more digits turn the
 * circle into a pill and use smaller type.
 */
@Composable
private fun CountdownNumber(quantity: Int) {
    val colors = MaterialTheme.colorScheme
    val last = quantity == 1
    val long = quantity >= 100
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 36.dp)
            .widthIn(min = 36.dp)
            .then(
                if (last) Modifier.background(colors.tertiary, CircleShape)
                else Modifier.border(1.5.dp, colors.outline, CircleShape)
            )
            .padding(horizontal = if (long) 8.dp else 0.dp)
            .semantics { contentDescription = if (last) "$quantity, last one" else "$quantity" }
    ) {
        Text(
            quantity.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontSize = if (long) 12.sp else 16.sp,
            color = if (last) colors.surface else colors.onSurface,
            textAlign = TextAlign.Center
        )
    }
}

/** Minus and plus in one rounded control, so they read as a pair. */
@Composable
private fun Stepper(item: ItemData, onPlus: (ItemData) -> Unit, onMinus: (ItemData) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(LocalAppExtras.current.controlRadius)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .height(44.dp)
            .border(BorderStroke(1.dp, colors.outline), shape)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(44.dp)
                .height(44.dp)
                .clickable(role = Role.Button) { onMinus(item) }
                .semantics { contentDescription = "Decrease ${item.name}" }
        ) { MinusIcon(tint = colors.onSurface) }
        Box(Modifier.width(1.dp).height(24.dp).background(colors.outlineVariant))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(44.dp)
                .height(44.dp)
                .clickable(role = Role.Button) { onPlus(item) }
                .semantics { contentDescription = "Increase ${item.name}" }
        ) { PlusIcon(tint = accentColor()) }
    }
}

@Composable
private fun SelectionActions(count: Int, onCancel: () -> Unit, onSelectAll: () -> Unit, onDelete: () -> Unit) {
    val shape = RoundedCornerShape(LocalAppExtras.current.controlRadius)
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onCancel, shape = shape,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) { Text("Cancel", maxLines = 1) }
            OutlinedButton(
                onClick = onSelectAll, shape = shape,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) { Text("All", maxLines = 1) }
            Button(
                onClick = onDelete, enabled = count > 0, shape = shape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.weight(1.4f).heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) { Text(if (count > 0) "Delete $count" else "Delete", maxLines = 1) }
        }
    }
}

@Composable
private fun BottomActions(onGenerateSheet: () -> Unit, onAdd: () -> Unit, onDictate: () -> Unit) {
    val shape = RoundedCornerShape(LocalAppExtras.current.controlRadius)
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onGenerateSheet,
                shape = shape,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) { Text("Sheet", maxLines = 1) }
            OutlinedButton(
                onClick = onAdd,
                shape = shape,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) { Text("Add item", maxLines = 1) }
            Button(
                onClick = onDictate,
                shape = shape,
                colors = accentButtonColors(),
                modifier = Modifier
                    .weight(1.2f)
                    .heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) { Text("Dictate", maxLines = 1) }
        }
    }
}
