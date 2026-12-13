@file:OptIn(ExperimentalForeignApi::class)

package app.tinkerspark.freezertracker.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import app.tinkerspark.freezertracker.sheet.SheetPlan
import app.tinkerspark.freezertracker.sheet.IosSheetRenderer
import app.tinkerspark.freezertracker.sheet.SheetSpec
import app.tinkerspark.freezertracker.sheet.SheetStyle
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.refTo
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import platform.CoreGraphics.CGPointMake
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSUserDomainMask
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.create
import platform.Foundation.writeToFile
import platform.PDFKit.PDFDocument
import platform.PDFKit.kPDFDisplayBoxMediaBox
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIImagePNGRepresentation
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController
import platform.posix.memcpy

/** Bytes of an [NSData], copied. */
@OptIn(ExperimentalForeignApi::class)
internal fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    if (size == 0) return ByteArray(0)
    val out = ByteArray(size)
    memcpy(out.refTo(0), bytes, length)
    return out
}

@OptIn(ExperimentalForeignApi::class)
private fun ByteArray.toNSData(): NSData {
    if (isEmpty()) return NSData()
    return usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }
}

/** The app's private Documents folder (backed up by iCloud and iTunes, not shown in the Files app). */
internal fun documentsPath(): String =
    NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).first() as String

@OptIn(ExperimentalForeignApi::class)
internal fun sheetsPath(): String {
    val path = documentsPath() + "/sheets"
    NSFileManager.defaultManager.createDirectoryAtPath(path, withIntermediateDirectories = true, attributes = null, error = null)
    return path
}

/** Settings kept in NSUserDefaults. */
class IosSettingsStore : SettingsStore {
    private val defaults = NSUserDefaults.standardUserDefaults
    override fun getString(key: String): String? = defaults.stringForKey(key)
    override fun putString(key: String, value: String) = defaults.setObject(value, forKey = key)
}

/** Saved sheet PDFs in Documents/sheets, drawn by [IosSheetRenderer], thumbnails by PDFKit. */
class IosSheetStore : SheetStore {
    override suspend fun list(): List<String> = withContext(Dispatchers.Default) {
        NSFileManager.defaultManager.contentsOfDirectoryAtPath(sheetsPath(), error = null)
            ?.filterIsInstance<String>() ?: emptyList()
    }

    override suspend fun render(plan: SheetPlan, style: SheetStyle, freezerName: String, datesAsOf: Long?): ByteArray = withContext(Dispatchers.Default) {
        IosSheetRenderer.render(plan, SheetSpec(), style, freezerName, datesAsOf)
    }

    override suspend fun save(name: String, bytes: ByteArray) = withContext(Dispatchers.Default) {
        // atomically = true writes a temporary file and renames it, so a failed save never leaves half a sheet.
        if (!bytes.toNSData().writeToFile(sheetsPath() + "/" + name, atomically = true)) {
            throw SheetStorageException("The sheet could not be saved. Is the phone full?")
        }
    }

    override suspend fun delete(name: String) = withContext(Dispatchers.Default) {
        NSFileManager.defaultManager.removeItemAtPath(sheetsPath() + "/" + name, error = null)
        Unit
    }

    @OptIn(ExperimentalForeignApi::class)
    override suspend fun thumbnail(name: String, widthPx: Int): ImageBitmap? = withContext(Dispatchers.Default) {
        val document = PDFDocument(uRL = NSURL.fileURLWithPath(sheetsPath() + "/" + name))
        val page = document.pageAtIndex(0u) ?: return@withContext null
        val ratio = page.boundsForBox(kPDFDisplayBoxMediaBox).useContents { size.height / size.width }
        val image = page.thumbnailOfSize(CGSizeMake(widthPx.toDouble(), widthPx * ratio), forBox = kPDFDisplayBoxMediaBox)
        val png = UIImagePNGRepresentation(image) ?: return@withContext null
        Image.makeFromEncoded(png.toByteArray()).toComposeImageBitmap()
    }
}

internal fun topViewController(): UIViewController? {
    var controller = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (controller?.presentedViewController != null) controller = controller.presentedViewController
    return controller
}

/**
 * Opens the iOS share sheet for a sheet. It offers Print, Save to Files, AirDrop and any PDF app, which is what
 * both "open" and "share" are for on iOS, so they do the same thing.
 */
@OptIn(ExperimentalForeignApi::class)
private class IosSheetOpener : SheetOpener {
    override fun open(name: String): Boolean {
        val top = topViewController() ?: return false
        val url = NSURL.fileURLWithPath(sheetsPath() + "/" + name)
        val sheet = UIActivityViewController(activityItems = listOf(url), applicationActivities = null)
        // On iPad the share sheet is a popover and needs somewhere to point at.
        sheet.popoverPresentationController?.sourceView = top.view
        top.view.bounds.useContents {
            sheet.popoverPresentationController?.sourceRect = CGRectMake(size.width / 2, size.height / 2, 0.0, 0.0)
        }
        top.presentViewController(sheet, animated = true, completion = null)
        return true
    }

    override fun share(name: String) {
        open(name)
    }
}

@Composable
actual fun rememberSheetOpener(): SheetOpener = remember { IosSheetOpener() }
