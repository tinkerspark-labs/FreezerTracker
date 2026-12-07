package app.tinkerspark.freezertracker.sheet

import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream

/**
 * Draws a [SheetPlan] onto a PDF, one PDF page per plan page. All geometry comes from the plan
 * and the spec; this class makes no layout decisions. No page background is drawn (the sheet is
 * printed on yellow paper).
 */
object PdfSheetRenderer {
    private val NAVY = Color.parseColor("#1F4E79")
    private val GREEN = Color.parseColor("#2F6B3F")
    private val CHARCOAL = Color.parseColor("#333333")

    fun render(plan: SheetPlan, spec: SheetSpec = SheetSpec()): ByteArray {
        val document = PdfDocument()

        val headerPaint = Paint().apply { style = Paint.Style.FILL; color = NAVY }
        val headerTextPaint = Paint().apply {
            color = Color.WHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val bannerPaint = Paint().apply { style = Paint.Style.FILL; color = GREEN }
        val bannerTextPaint = Paint().apply {
            color = Color.WHITE
            textSize = 14f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val namePaint = Paint().apply {
            color = CHARCOAL
            textSize = 12f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            isAntiAlias = true
        }
        val bubblePaint = Paint().apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
            color = CHARCOAL
            isAntiAlias = true
        }
        val bubbleNumberPaint = Paint().apply {
            color = CHARCOAL
            textSize = 7f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }

        val pageCount = plan.pages.size
        for ((index, sheetPage) in plan.pages.withIndex()) {
            val pageInfo = PdfDocument.PageInfo.Builder(
                spec.pageWidth.toInt(), spec.pageHeight.toInt(), index + 1
            ).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            // Header band + title, vertically centred with the font metrics.
            val headerLeft = spec.margin
            val headerTop = spec.margin
            val headerRight = spec.pageWidth - spec.margin
            val headerBottom = spec.margin + spec.headerHeight
            canvas.drawRect(headerLeft, headerTop, headerRight, headerBottom, headerPaint)
            val title = if (pageCount > 1) "Freezer Sheet  ${index + 1} / $pageCount" else "Freezer Sheet"
            val headerCenterY = (headerTop + headerBottom) / 2
            canvas.drawText(
                title,
                spec.pageWidth / 2,
                headerCenterY - (headerTextPaint.ascent() + headerTextPaint.descent()) / 2,
                headerTextPaint
            )

            // Banners.
            for (banner in sheetPage.banners) {
                canvas.drawRect(banner.x, banner.y, banner.x + banner.width, banner.y + banner.height, bannerPaint)
                val centerY = banner.y + banner.height / 2
                val label = banner.category.displayName + if (banner.continued) " (cont.)" else ""
                canvas.drawText(
                    label,
                    banner.x + banner.width / 2,
                    centerY - (bannerTextPaint.ascent() + bannerTextPaint.descent()) / 2,
                    bannerTextPaint
                )
            }

            // Items: name (clipped to the column, one line) then bubbles.
            for (placed in sheetPage.items) {
                canvas.drawText(
                    fitToColumn(placed.item.name, namePaint, spec.columnWidth),
                    placed.nameX,
                    placed.nameBaselineY,
                    namePaint
                )
                for (bubble in placed.bubbles) {
                    canvas.drawOval(
                        RectF(bubble.x, bubble.y, bubble.x + spec.bubbleDiameter, bubble.y + spec.bubbleDiameter),
                        bubblePaint
                    )
                    val cx = bubble.x + spec.bubbleDiameter / 2
                    val cy = bubble.y + spec.bubbleDiameter / 2
                    val baseline = cy - (bubbleNumberPaint.ascent() + bubbleNumberPaint.descent()) / 2
                    canvas.drawText(bubble.number.toString(), cx, baseline, bubbleNumberPaint)
                }
            }

            document.finishPage(page)
        }

        val output = ByteArrayOutputStream()
        document.writeTo(output)
        document.close()
        return output.toByteArray()
    }

    /** Cuts the text with an ellipsis so it never runs past [maxWidth]. */
    private fun fitToColumn(text: String, paint: Paint, maxWidth: Float): String {
        val fits = paint.breakText(text, true, maxWidth, null)
        if (fits >= text.length) return text
        return text.take((fits - 1).coerceAtLeast(0)) + "…"
    }
}
