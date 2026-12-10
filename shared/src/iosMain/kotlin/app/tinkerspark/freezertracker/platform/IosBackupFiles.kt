@file:OptIn(ExperimentalForeignApi::class)

package app.tinkerspark.freezertracker.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.stringWithContentsOfURL
import platform.Foundation.writeToFile
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UniformTypeIdentifiers.UTTypeJSON
import platform.darwin.NSObject

/** Listens for the file picker's answer. UIKit only keeps a weak reference, so [IosBackupFiles] holds it. */
private class PickerDelegate(private val onPicked: (NSURL?) -> Unit) : NSObject(), UIDocumentPickerDelegateProtocol {
    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
        onPicked(didPickDocumentsAtURLs.firstOrNull() as? NSURL)
    }

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
        onPicked(null)
    }
}

/**
 * Backup export and import through the iOS file picker. Export writes the text to a temporary file and lets
 * the person choose where to keep a copy (Files, iCloud Drive, AirDrop); import copies the chosen file and reads it.
 */
private class IosBackupFiles : BackupFiles {
    var onExported: (error: String?) -> Unit = {}
    var onImported: (text: String?, error: String?) -> Unit = { _, _ -> }
    private var delegate: PickerDelegate? = null

    override fun export(fileName: String, text: String) {
        val top = topViewController() ?: return onExported("Nothing on screen to show the file picker from.")
        val path = NSTemporaryDirectory() + fileName
        if (!(text as NSString).writeToFile(path, atomically = true, encoding = NSUTF8StringEncoding, error = null)) {
            return onExported("Could not prepare the backup file.")
        }
        val picker = UIDocumentPickerViewController(forExportingURLs = listOf(NSURL.fileURLWithPath(path)), asCopy = true)
        delegate = PickerDelegate { url ->
            delegate = null
            // Cancelling is not an error: stay quiet, like Android.
            if (url != null) onExported(null)
        }
        picker.delegate = delegate
        top.presentViewController(picker, animated = true, completion = null)
    }

    override fun import() {
        val top = topViewController() ?: return onImported(null, "Nothing on screen to show the file picker from.")
        val picker = UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeJSON), asCopy = true)
        delegate = PickerDelegate { url ->
            delegate = null
            if (url != null) {
                val text = NSString.stringWithContentsOfURL(url, encoding = NSUTF8StringEncoding, error = null)
                if (text != null) onImported(text, null) else onImported(null, "Could not read the file.")
            }
        }
        picker.delegate = delegate
        top.presentViewController(picker, animated = true, completion = null)
    }
}

@Composable
internal fun rememberIosBackupFiles(
    onExported: (error: String?) -> Unit,
    onImported: (text: String?, error: String?) -> Unit
): BackupFiles {
    val files = remember { IosBackupFiles() }
    files.onExported = onExported
    files.onImported = onImported
    return files
}
