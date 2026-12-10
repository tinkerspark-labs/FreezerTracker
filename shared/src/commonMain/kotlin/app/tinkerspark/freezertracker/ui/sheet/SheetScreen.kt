package app.tinkerspark.freezertracker.ui.sheet

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.tinkerspark.freezertracker.data.ItemData
import app.tinkerspark.freezertracker.platform.SheetStorageException
import app.tinkerspark.freezertracker.sheet.SheetStyle
import app.tinkerspark.freezertracker.ui.theme.AppThemeId
import app.tinkerspark.freezertracker.ui.theme.LocalAppThemeId
import app.tinkerspark.freezertracker.platform.formatDateTime
import app.tinkerspark.freezertracker.platform.rememberSheetOpener
import app.tinkerspark.freezertracker.ui.components.AppPrimaryButton
import app.tinkerspark.freezertracker.ui.components.AppScreen
import app.tinkerspark.freezertracker.ui.components.AppSecondaryButton
import app.tinkerspark.freezertracker.ui.components.NoticeCard
import app.tinkerspark.freezertracker.ui.components.SectionCard
import kotlinx.coroutines.launch

/**
 * The Sheet screen: make a new sheet, and manage the saved ones. Each saved sheet shows whether
 * it is up to date with the list, and can be opened, shared, updated with the latest data, or deleted.
 */
@Composable
fun SheetScreen(viewModel: SheetViewModel, openFreezerId: Long?, onBack: () -> Unit) {
    // Start on the freezer that is open on the list.
    LaunchedEffect(openFreezerId) { viewModel.select(openFreezerId) }
    val freezers by viewModel.freezers.collectAsState()
    val selected by viewModel.selected.collectAsState()
    val themeIdForSheet = LocalAppThemeId.current
    val sheets by viewModel.sheets.collectAsState()
    var message by remember { mutableStateOf("") }
    var omitted by remember { mutableStateOf<List<ItemData>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<SheetViewModel.SavedSheet?>(null) }
    val coroutineScope = rememberCoroutineScope()
    val opener = rememberSheetOpener()
    // The look of the sheet starts as the look of the app theme, and can be changed here for any sheet.
    var styleTheme by remember { mutableStateOf(themeIdForSheet) }
    val sheetStyle = SheetStyle.forTheme(styleTheme)

    fun runGeneration(action: suspend () -> SheetViewModel.GenerationResult) {
        coroutineScope.launch {
            busy = true
            try {
                omitted = action().omitted
                message = ""
            } catch (e: SheetStorageException) {
                message = "Could not make the sheet: ${e.message}"
            } finally {
                busy = false
            }
        }
    }

    AppScreen(title = "Sheet", subtitle = "Your printable freezer sheets", onBack = onBack) {
        if (freezers.size > 1) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (f in freezers) {
                    FilterChip(
                        selected = f.id == selected?.id,
                        onClick = { viewModel.select(f.id) },
                        label = { Text(f.name) }
                    )
                }
            }
        }
        SectionCard {
            Text("Make a new sheet", style = MaterialTheme.typography.titleMedium)
            Text(
                "Builds a PDF from the dishes in ${selected?.name ?: "your freezer"} as they are now, ready to print on white paper.",
                style = MaterialTheme.typography.bodyMedium
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (id in AppThemeId.entries) {
                    FilterChip(
                        selected = styleTheme == id,
                        onClick = { styleTheme = id },
                        label = { Text(SheetStyle.forTheme(id).name) }
                    )
                }
            }
            Text(styleBlurb(sheetStyle), style = MaterialTheme.typography.bodyMedium)
            AppPrimaryButton(
                "Generate new sheet",
                enabled = !busy,
                onClick = { runGeneration { viewModel.generate(sheetStyle) } }
            )
        }

        if (message.isNotEmpty()) {
            NoticeCard(message, isError = true)
        }
        if (omitted.isNotEmpty()) {
            NoticeCard(
                "Too many bubbles for one page, left off the sheet: " + omitted.joinToString { it.name } + ".",
                isError = true
            )
        }

        if (sheets.isEmpty()) {
            NoticeCard("No sheets for ${selected?.name ?: "this freezer"} yet. Tap Generate new sheet to make the first one.")
        } else {
            Text("Saved sheets", style = MaterialTheme.typography.titleMedium)
            sheets.forEach { sheet ->
                SavedSheetCard(
                    viewModel = viewModel,
                    sheet = sheet,
                    busy = busy,
                    onOpen = {
                        if (!opener.open(sheet.name)) message = "No PDF viewer is installed. Use Share instead."
                    },
                    onShare = { opener.share(sheet.name) },
                    onUpdate = { runGeneration { viewModel.update(sheet, sheetStyle) } },
                    onDelete = { pendingDelete = sheet }
                )
            }
        }
    }

    pendingDelete?.let { sheet ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete this sheet?") },
            text = { Text("The sheet from ${formatWhen(sheet)} will be removed from this phone. Your list is not affected.") },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDelete = null
                        coroutineScope.launch { viewModel.delete(sheet) }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) { Text("Delete") }
            },
            dismissButton = {
                OutlinedButton(onClick = { pendingDelete = null }) { Text("Keep it") }
            }
        )
    }
}

@Composable
private fun SavedSheetCard(
    viewModel: SheetViewModel,
    sheet: SheetViewModel.SavedSheet,
    busy: Boolean,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onUpdate: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val thumbnail by produceState<ImageBitmap?>(initialValue = null, sheet.name) { value = viewModel.thumbnail(sheet.name) }
    SectionCard {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // A picture of the real sheet, so you can see what you are about to print.
            val pageShape = RoundedCornerShape(4.dp)
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .aspectRatio(420f / 595f)
                    .clip(pageShape)
                    .background(Color.White)
                    .border(BorderStroke(1.dp, colors.outlineVariant), pageShape)
            ) {
                thumbnail?.let {
                    Image(
                        bitmap = it,
                        contentDescription = "Preview of the sheet from ${formatWhen(sheet)}",
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(formatWhen(sheet), style = MaterialTheme.typography.titleMedium)
                val pages = if (sheet.info.pages == 1) "1 page" else "${sheet.info.pages} pages"
                Text("$pages, A5", style = MaterialTheme.typography.bodyMedium)
                if (sheet.isStale) {
                    Text(
                        "Out of date: this freezer has changed since the sheet was made.",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = colors.tertiary
                    )
                } else {
                    Text(
                        "Up to date with this freezer.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.secondary
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppPrimaryButton("Open PDF", modifier = Modifier.weight(1f), onClick = onOpen)
            AppSecondaryButton("Share", modifier = Modifier.weight(1f), onClick = onShare)
        }
        if (sheet.isStale) {
            AppSecondaryButton("Update with latest data", enabled = !busy, onClick = onUpdate)
        }
        TextButton(
            onClick = onDelete,
            colors = ButtonDefaults.textButtonColors(contentColor = colors.error),
            modifier = Modifier.align(Alignment.End)
        ) { Text("Delete sheet") }
    }
}

private fun formatWhen(sheet: SheetViewModel.SavedSheet): String =
    formatDateTime(sheet.info.createdAtMillis)

/** One line saying what a sheet style looks like. All of them use thin rules only, so they are light on ink. */
private fun styleBlurb(style: SheetStyle): String = when (style) {
    SheetStyle.Frost -> "Blue sans type, a pale heading tint and a blue edge bar."
    SheetStyle.Chalk -> "Dark ink, green dashed headings and a faint grey title panel."
    else -> "Serif type, pale blue title panel and pale green headings. The classic sheet."
}
