package app.tinkerspark.freezertracker.ui.sheet

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** The sheets are printed on yellow paper and the PDF has no background, so the thumbnail shows paper. */
private const val PAPER_COLOR = 0xFFFBF1B6.toInt()

/** Draws page 1 of [file] with Android's own PdfRenderer, or returns null if it cannot be read. */
private fun renderFirstPage(file: File, widthPx: Int): Bitmap? = try {
    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
        PdfRenderer(descriptor).use { renderer ->
            renderer.openPage(0).use { page ->
                val height = (widthPx.toFloat() * page.height / page.width).toInt()
                val bitmap = Bitmap.createBitmap(widthPx, height, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(PAPER_COLOR)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap
            }
        }
    }
} catch (e: Exception) {
    null
}

/** A picture of the first page of a saved sheet; null while it loads or if it cannot be drawn. */
@Composable
fun rememberSheetThumbnail(file: File, widthPx: Int = 420): State<ImageBitmap?> =
    produceState<ImageBitmap?>(initialValue = null, file.path) {
        value = withContext(Dispatchers.IO) { renderFirstPage(file, widthPx)?.asImageBitmap() }
    }
