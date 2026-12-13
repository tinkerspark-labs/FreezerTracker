package app.tinkerspark.freezertracker.sheet

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import app.tinkerspark.freezertracker.data.Category
import app.tinkerspark.freezertracker.data.ItemData
import app.tinkerspark.freezertracker.util.todayDayStart
import java.io.File
import org.junit.Test

/** Draws a sheet with printed dates and saves page 1 as a PNG so it can be looked at (no assertions: judged by eye). */
class SheetPdfTest {
    @Test
    fun drawSheetWithDates() {
        val day = 86_400_000L
        val today = todayDayStart()
        val items = listOf(
            ItemData(1, "Chilli", Category.MEALS, 6, 0L, frozenAt = today - 40 * day),
            ItemData(2, "Butter chicken with rice and a very long extra name", Category.MEALS, 3, 0L, frozenAt = today - 400 * day),
            ItemData(3, "Apple crumble", Category.DESSERTS, 2, 0L),
            ItemData(4, "Leek and Potato", Category.SOUPS, 4, 0L, frozenAt = today - 3 * day),
            ItemData(5, "Roast lamb", Category.MEAT_ROASTS, 1, 0L, frozenAt = today)
        )
        val plan = SheetPlacement.plan(items)
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        for ((label, dates) in listOf("dates" to today, "plain" to null)) {
            val bytes = PdfSheetRenderer.render(plan, style = SheetStyle.Farmhouse, freezerName = "Garage", datesAsOf = dates)
            val pdf = File(dir, "sheet-$label.pdf").apply { writeBytes(bytes) }
            ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { r ->
                    r.openPage(0).use { page ->
                        val bmp = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        File(dir, "sheet-$label.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    }
                }
            }
        }
    }
}
