package app.tinkerspark.freezertracker.sheet

import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream

/**
 * Draws a [SheetPlan] onto a PDF, one PDF page per plan page, in the look given by a [SheetStyle]. All
 * geometry comes from the plan and the spec; this class makes no layout decisions. No page background is
 * drawn (the sheet is printed on white paper).
 */
object PdfSheetRenderer {
    private fun typeface(font: SheetFont, bold: Boolean): Typeface = Typeface.create(
        if (font == SheetFont.SERIF) Typeface.SERIF else Typeface.SANS_SERIF,
        if (bold) Typeface.BOLD else Typeface.NORMAL
    )

    private fun fill(argb: Long) = Paint().apply { style = Paint.Style.FILL; color = argb.toInt() }

    private fun text(argb: Long, size: Float, font: Typeface, align: Paint.Align) = Paint().apply {
        color = argb.toInt()
        textSize = size
        typeface = font
        textAlign = align
        isAntiAlias = true
    }

    fun render(plan: SheetPlan, spec: SheetSpec = SheetSpec(), style: SheetStyle = SheetStyle.Farmhouse, freezerName: String = "", datesAsOf: Long? = null): ByteArray {
        val document = PdfDocument()

        val headerTextPaint = text(style.headerText, style.titleSize, typeface(style.titleFont, bold = true), Paint.Align.CENTER)
        val headerFillPaint = style.headerFill?.let { fill(it) }
        val headingFillPaint = style.headingFill?.let { fill(it) }
        val barPaint = fill(style.headingColor)
        val headerRulePaint = Paint().apply {
            this.style = Paint.Style.STROKE; strokeWidth = TITLE_RULE_WIDTH; color = style.headerRule.toInt(); isAntiAlias = true
        }
        val headingAlign = if (style.centerHeadings) Paint.Align.CENTER else Paint.Align.LEFT
        val headingTextPaint = text(style.headingText, style.headingSize, typeface(style.headingFont, bold = true), headingAlign)
        val headingRulePaint = Paint().apply {
            this.style = Paint.Style.STROKE
            strokeWidth = style.headingRuleWidth
            color = style.headingColor.toInt()
            isAntiAlias = true
            if (style.dashedHeadings) pathEffect = DashPathEffect(floatArrayOf(DASH_ON, DASH_OFF), 0f)
        }
        val namePaint = text(style.nameColor, style.nameSize, typeface(style.nameFont, bold = false), Paint.Align.LEFT)
        val datePaint = text(DATE_COLOR, style.dateSize, typeface(style.nameFont, bold = false), Paint.Align.RIGHT)
        val bubblePaint = Paint().apply {
            this.style = Paint.Style.STROKE
            strokeWidth = style.bubbleStroke
            color = style.bubbleColor.toInt()
            isAntiAlias = true
        }
        val bubbleNumberPaint = text(style.numberColor, BUBBLE_NUMBER_SIZE, typeface(SheetFont.SANS, bold = false), Paint.Align.CENTER)

        val pageCount = plan.pages.size
        for ((index, sheetPage) in plan.pages.withIndex()) {
            val pageInfo = PdfDocument.PageInfo.Builder(
                spec.pageWidth.toInt(), spec.pageHeight.toInt(), index + 1
            ).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            // Title over a thin rule, vertically centred with the font metrics.
            val headerLeft = spec.margin
            val headerTop = spec.margin
            val headerRight = spec.pageWidth - spec.margin
            val headerBottom = spec.margin + spec.headerHeight
            if (headerFillPaint != null) canvas.drawRect(headerLeft, headerTop, headerRight, headerBottom, headerFillPaint)
            val title = SheetTitle.text(freezerName, index + 1, pageCount)
            val headerCenterY = (headerTop + headerBottom) / 2
            // A long freezer name gets smaller type rather than running off the page.
            headerTextPaint.textSize = style.titleSize
            val titleRoom = headerRight - headerLeft - 8f
            val titleWidth = headerTextPaint.measureText(title)
            if (titleWidth > titleRoom) headerTextPaint.textSize = style.titleSize * titleRoom / titleWidth
            canvas.drawText(
                title,
                spec.pageWidth / 2,
                headerCenterY - (headerTextPaint.ascent() + headerTextPaint.descent()) / 2,
                headerTextPaint
            )
            canvas.drawLine(headerLeft, headerBottom, headerRight, headerBottom, headerRulePaint)

            // Category headings.
            for (banner in sheetPage.banners) {
                val centerY = banner.y + banner.height / 2
                val textX = style.headingTextX(banner)
                if (headingFillPaint != null) canvas.drawRect(banner.x, banner.y, banner.x + banner.width, banner.y + banner.height, headingFillPaint)
                if (style.headingBar) canvas.drawRect(banner.x, banner.y, banner.x + HEADING_BAR_WIDTH, banner.y + banner.height, barPaint)
                val ruleY = banner.y + banner.height - 1f
                canvas.drawLine(banner.x, ruleY, banner.x + banner.width, ruleY, headingRulePaint)
                canvas.drawText(banner.label, textX, centerY - (headingTextPaint.ascent() + headingTextPaint.descent()) / 2 - 1f, headingTextPaint)
            }

            // Items: name (clipped to the column, one line) then bubbles.
            for (placed in sheetPage.items) {
                val dateText = placed.dateText(datesAsOf)
                val dateRoom = if (dateText == null) 0f else datePaint.measureText(dateText) + DATE_GAP
                if (dateText != null) canvas.drawText(dateText, placed.nameX + spec.columnWidth, placed.nameBaselineY, datePaint)
                canvas.drawText(
                    fitToColumn(placed.item.name, namePaint, spec.columnWidth - dateRoom),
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
