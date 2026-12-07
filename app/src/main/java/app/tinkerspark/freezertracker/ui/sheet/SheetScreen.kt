package app.tinkerspark.freezertracker.ui.sheet

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import app.tinkerspark.freezertracker.data.ItemData
import app.tinkerspark.freezertracker.ui.components.AppPrimaryButton
import app.tinkerspark.freezertracker.ui.components.AppScreen
import app.tinkerspark.freezertracker.ui.components.AppSecondaryButton
import app.tinkerspark.freezertracker.ui.components.NoticeCard
import app.tinkerspark.freezertracker.ui.components.SectionCard
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The Sheet screen: make a new sheet, and manage the saved ones. Each saved sheet shows whether
 * it is up to date with the list, and can be opened, shared, updated with the latest data, or deleted.
 */
@Composable
fun SheetScreen(viewModel: SheetViewModel, onBack: () -> Unit) {
    val sheets by viewModel.sheets.collectAsState()
    var message by remember { mutableStateOf("") }
    var omitted by remember { mutableStateOf<List<ItemData>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<SheetViewModel.SavedSheet?>(null) }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    fun runGeneration(action: suspend () -> SheetViewModel.GenerationResult) {
        coroutineScope.launch {
            busy = true
            try {
                omitted = action().omitted
                message = ""
            } catch (e: IOException) {
                message = "Could not make the sheet: ${e.message}"
            } finally {
                busy = false
            }
        }
    }

    AppScreen(title = "Sheet", subtitle = "Your printable freezer sheets", onBack = onBack) {
        SectionCard {
            Text("Make a new sheet", style = MaterialTheme.typography.titleMedium)
            Text(
                "Builds a PDF from your list as it is now, ready to print on yellow paper.",
                style = MaterialTheme.typography.bodyMedium
            )
            AppPrimaryButton(
                "Generate new sheet",
                enabled = !busy,
                onClick = { runGeneration { viewModel.generate() } }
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
            NoticeCard("No sheets yet. Tap Generate new sheet to make your first one.")
        } else {
            Text("Saved sheets", style = MaterialTheme.typography.titleMedium)
            sheets.forEach { sheet ->
                SavedSheetCard(
                    sheet = sheet,
                    busy = busy,
                    onOpen = {
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(pdfUri(context, sheet.file), "application/pdf")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        try {
                            context.startActivity(intent)
                        } catch (e: ActivityNotFoundException) {
                            message = "No PDF viewer is installed. Use Share instead."
                        }
                    },
                    onShare = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, pdfUri(context, sheet.file))
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(send, "Share freezer sheet"))
                    },
                    onUpdate = { runGeneration { viewModel.update(sheet) } },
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
    sheet: SheetViewModel.SavedSheet,
    busy: Boolean,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onUpdate: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val thumbnail by rememberSheetThumbnail(sheet.file)
    SectionCard {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // A picture of the real sheet, so you can see what you are about to print.
            val pageShape = RoundedCornerShape(4.dp)
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .aspectRatio(420f / 595f)
                    .clip(pageShape)
                    .background(Color(0xFFFBF1B6))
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
                        "Out of date: your list has changed since this was made.",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = colors.tertiary
                    )
                } else {
                    Text(
                        "Up to date with your list.",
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

private fun pdfUri(context: Context, file: File): Uri = FileProvider.getUriForFile(
    context,
    "app.tinkerspark.freezertracker.fileprovider",
    file
)

private fun formatWhen(sheet: SheetViewModel.SavedSheet): String =
    SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(sheet.info.createdAtMillis))
