package app.tinkerspark.freezertracker.platform

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import app.tinkerspark.freezertracker.sheet.PdfSheetRenderer
import app.tinkerspark.freezertracker.sheet.SheetPlan
import app.tinkerspark.freezertracker.sheet.SheetStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A backup of thousands of dishes is well under this; anything bigger is not one of ours. */
private const val MAX_BACKUP_BYTES = 5 * 1024 * 1024

private fun readLimited(stream: InputStream): String {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val read = stream.read(buffer)
        if (read < 0) return out.toString("UTF-8")
        out.write(buffer, 0, read)
        if (out.size() > MAX_BACKUP_BYTES) throw IOException("The file is too big to be a backup")
    }
}

actual fun formatDateTime(millis: Long): String =
    SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(millis))

/** False in a store build, which drops the permission (see app/src/store). That also switches the update check off. */
fun canCheckForUpdates(context: Context): Boolean =
    context.checkSelfPermission(Manifest.permission.INTERNET) == PackageManager.PERMISSION_GRANTED

private fun internetNote(context: Context): String = if (canCheckForUpdates(context)) {
    "It uses the internet to ask GitHub for a newer release and to download it: when you open the app or, if you switch " +
        "on background downloads, while it is closed, at most once every 6 hours (Check for updates automatically switches " +
        "this off), and when you tap Check for updates or Update now. " +
        "A release is installed only when you tap Update now. Nothing about your list is sent. "
} else {
    "It has no internet access. "
}

private fun dictationNote(context: Context): String = if (canCheckForUpdates(context)) {
    "On the Dictate screen you can instead switch on OpenAI dictation with your own key: then the app records while you speak and " +
        "sends the recording, and the words it heard, to OpenAI. Your key stays on this phone and is not backed up."
} else {
    "This app has no microphone permission and never records."
}

@Composable
actual fun rememberAppInfo(): AppInfo {
    val context = LocalContext.current
    return remember {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        AppInfo(
            versionName = info.versionName ?: "unknown",
            buildNumber = PackageInfoCompat.getLongVersionCode(info),
            isDebugBuild = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0,
            installedAtMillis = info.lastUpdateTime,
            privacyNote = "This app has no account and no tracking. " + internetNote(context) + "If your phone has Google backup turned on, " +
                "Android may also save your list (not the PDF sheets) to your Google account and restore it on a new phone. " +
                "Dictate opens Android's own speech service when you tap the microphone, and that service may send your voice to Google. " +
                dictationNote(context)
        )
    }
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}

/** Settings kept in a SharedPreferences file. */
class AndroidSettingsStore(private val prefs: SharedPreferences) : SettingsStore {
    override fun getString(key: String): String? = prefs.getString(key, null)
    override fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }
}

private const val SHEETS_DIR = "sheets"

/** Saved sheets as PDF files in the app's private `files/sheets/` folder. Holds only the application context. */
class AndroidSheetStore(private val appContext: Context) : SheetStore {
    private fun dir(): File = File(appContext.filesDir, SHEETS_DIR).also { it.mkdirs() }

    override suspend fun list(): List<String> = withContext(Dispatchers.IO) {
        dir().listFiles().orEmpty().map { it.name }
    }

    override suspend fun render(plan: SheetPlan, style: SheetStyle, freezerName: String, datesAsOf: Long?): ByteArray = withContext(Dispatchers.Default) {
        PdfSheetRenderer.render(plan, style = style, freezerName = freezerName, datesAsOf = datesAsOf)
    }

    override suspend fun save(name: String, bytes: ByteArray) = withContext(Dispatchers.IO) {
        try {
            val target = File(dir(), name)
            // Write to a temporary name first, so a crash half way never leaves a broken sheet in the list.
            // (A leftover `.tmp` file is tidied away the next time the list is read.)
            val temp = File(dir(), "$name.tmp")
            temp.writeBytes(bytes)
            if (!temp.renameTo(target)) {
                temp.delete()
                throw SheetStorageException("Could not save the sheet")
            }
        } catch (e: IOException) {
            throw SheetStorageException(e.message ?: "Could not save the sheet")
        }
    }

    override suspend fun delete(name: String) {
        withContext(Dispatchers.IO) { File(dir(), name).delete() }
    }

    override suspend fun thumbnail(name: String, widthPx: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        try {
            ParcelFileDescriptor.open(File(dir(), name), ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    renderer.openPage(0).use { page ->
                        val height = (widthPx.toFloat() * page.height / page.width).toInt()
                        val bitmap = Bitmap.createBitmap(widthPx, height, Bitmap.Config.ARGB_8888)
                        // The PDF has no background (it is printed on white paper), so the thumbnail shows paper.
                        bitmap.eraseColor(PAPER_COLOR)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap.asImageBitmap()
                    }
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    private companion object {
        const val PAPER_COLOR = 0xFFFFFFFF.toInt()
    }
}

@Composable
actual fun rememberSheetOpener(): SheetOpener {
    val context = LocalContext.current
    return remember(context) {
        object : SheetOpener {
            private fun uri(name: String) = FileProvider.getUriForFile(
                context,
                context.packageName + ".fileprovider",
                File(File(context.filesDir, SHEETS_DIR), name)
            )

            override fun open(name: String): Boolean {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri(name), "application/pdf")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                return try {
                    context.startActivity(intent)
                    true
                } catch (e: ActivityNotFoundException) {
                    false
                }
            }

            override fun share(name: String) {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri(name))
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(send, "Share freezer sheet"))
            }
        }
    }
}

@Composable
actual fun rememberBackupFiles(
    onExported: (error: String?) -> Unit,
    onImported: (text: String?, error: String?) -> Unit
): BackupFiles {
    val context = LocalContext.current
    val exported by rememberUpdatedState(onExported)
    val imported by rememberUpdatedState(onImported)
    // The text waiting for the user to choose where to save it. A file, so it survives Android closing the app
    // while the file picker is open.
    val pendingExport = remember { File(context.cacheDir, "pending-backup.json") }
    val scope = rememberCoroutineScope()

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                val bytes = pendingExport.readBytes()
                // "wt" empties an existing file first; plain "w" can leave the tail of a longer old backup.
                val stream = context.contentResolver.openOutputStream(uri, "wt")
                    ?: throw IOException("Could not open the file for writing")
                stream.use { it.write(bytes) }
                exported(null)
            } catch (e: IOException) {
                exported(e.message ?: "Could not write the file")
            }
        }
        pendingExport.delete()
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val text = withContext(Dispatchers.IO) {
                        val stream = context.contentResolver.openInputStream(uri)
                            ?: throw IOException("Could not open the file for reading")
                        stream.use { readLimited(it) }
                    }
                    imported(text, null)
                } catch (e: IOException) {
                    imported(null, e.message ?: "Could not read the file")
                }
            }
        }
    }

    return remember(exportLauncher, importLauncher) {
        object : BackupFiles {
            override fun export(fileName: String, text: String) {
                try {
                    pendingExport.writeText(text)
                } catch (e: IOException) {
                    exported(e.message ?: "Could not prepare the file")
                    return
                }
                exportLauncher.launch(fileName)
            }

            override fun import() {
                // Some mail and cloud apps label a .json file as something else.
                importLauncher.launch(arrayOf("application/json", "text/json", "text/plain", "application/octet-stream"))
            }
        }
    }
}
