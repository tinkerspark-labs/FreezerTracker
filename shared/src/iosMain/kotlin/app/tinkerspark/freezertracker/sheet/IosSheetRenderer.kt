package app.tinkerspark.freezertracker.sheet

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.DoubleVar
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.set
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGPointMake
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSString
import platform.UIKit.NSFontAttributeName
import platform.UIKit.NSForegroundColorAttributeName
import platform.UIKit.UIBezierPath
import platform.UIKit.UIColor
import platform.UIKit.UIFont
import platform.UIKit.UIGraphicsPDFRenderer
import platform.UIKit.sizeWithAttributes
import platform.UIKit.drawAtPoint
import app.tinkerspark.freezertracker.platform.toByteArray

/**
 * Draws a [SheetPlan] onto a PDF with UIKit, one PDF page per plan page, in the look of a [SheetStyle].
 * It mirrors the Android renderer: all geometry comes from the plan and the spec, this class makes no layout
 * decisions. UIKit's PDF context has its origin at the top left, like Android's canvas, so the numbers carry over.
 * Not compiled on the Windows PC; the macOS build is the first check.
 */
@OptIn(ExperimentalForeignApi::class)
internal object IosSheetRenderer {
    private enum class Align { LEFT, CENTER, RIGHT }

    private fun color(argb: Long): UIColor = UIColor.colorWithRed(
        red = ((argb shr 16) and 0xFF) / 255.0,
        green = ((argb shr 8) and 0xFF) / 255.0,
        blue = (argb and 0xFF) / 255.0,
        alpha = 1.0
    )

    private fun font(font: SheetFont, size: Float, bold: Boolean): UIFont {
        val serif = if (font == SheetFont.SERIF) {
            UIFont.fontWithName(if (bold) "Georgia-Bold" else "Georgia", size.toDouble())
        } else null
        return serif ?: if (bold) UIFont.boldSystemFontOfSize(size.toDouble()) else UIFont.systemFontOfSize(size.toDouble())
    }

    private fun attributes(font: UIFont, color: UIColor): Map<Any?, Any?> =
        mapOf(NSFontAttributeName to font, NSForegroundColorAttributeName to color)

    private fun width(text: String, font: UIFont): Double =
        (text as NSString).sizeWithAttributes(attributes(font, UIColor.blackColor)).useContents { width }

    /** Draws [text] with its top edge at [top]. */
    private fun drawTop(text: String, x: Double, top: Double, font: UIFont, color: UIColor, align: Align) {
        val left = when (align) {
            Align.CENTER -> x - width(text, font) / 2
            Align.RIGHT -> x - width(text, font)
            Align.LEFT -> x
        }
        (text as NSString).drawAtPoint(CGPointMake(left, top), withAttributes = attributes(font, color))
    }

    private fun fillRect(x: Float, y: Float, w: Float, h: Float, fill: UIColor) {
        fill.setFill()
        UIBezierPath.bezierPathWithRect(CGRectMake(x.toDouble(), y.toDouble(), w.toDouble(), h.toDouble())).fill()
    }

    private fun line(x1: Float, y1: Float, x2: Float, y2: Float, strokeWidth: Double, stroke: UIColor, dashed: Boolean) {
        val path = UIBezierPath()
        path.moveToPoint(CGPointMake(x1.toDouble(), y1.toDouble()))
        path.addLineToPoint(CGPointMake(x2.toDouble(), y2.toDouble()))
        path.lineWidth = strokeWidth
        stroke.setStroke()
        if (dashed) {
            memScoped {
                val pattern = allocArray<DoubleVar>(2)
                pattern[0] = DASH_ON.toDouble()
                pattern[1] = DASH_OFF.toDouble()
                path.setLineDash(pattern, 2L, 0.0)
            }
        }
        path.stroke()
    }

    /** Cuts the text with an ellipsis so it never runs past [maxWidth]. */
    private fun fitToColumn(text: String, font: UIFont, maxWidth: Float): String {
        if (width(text, font) <= maxWidth) return text
        var cut = text
        while (cut.isNotEmpty() && width("$cut…", font) > maxWidth) cut = cut.dropLast(1)
        return "$cut…"
    }

    fun render(plan: SheetPlan, spec: SheetSpec, style: SheetStyle, freezerName: String = "", datesAsOf: Long? = null): ByteArray {
        val pageBounds = CGRectMake(0.0, 0.0, spec.pageWidth.toDouble(), spec.pageHeight.toDouble())
        val renderer = UIGraphicsPDFRenderer(bounds = pageBounds)

        val titleFont = font(style.titleFont, style.titleSize, bold = true)
        val headingFont = font(style.headingFont, style.headingSize, bold = true)
        val nameFont = font(style.nameFont, style.nameSize, bold = false)
        val numberFont = font(SheetFont.SANS, BUBBLE_NUMBER_SIZE, bold = false)
        val dateFont = font(style.nameFont, style.dateSize, bold = false)
        val headingAlign = if (style.centerHeadings) Align.CENTER else Align.LEFT
        val pageCount = plan.pages.size

        val data = renderer.PDFDataWithActions { context ->
            for ((index, sheetPage) in plan.pages.withIndex()) {
                context?.beginPage()

                // Title over a thin rule, centred vertically.
                val headerTop = spec.margin
                val headerBottom = spec.margin + spec.headerHeight
                val headerLeft = spec.margin
                val headerRight = spec.pageWidth - spec.margin
                style.headerFill?.let { fillRect(headerLeft, headerTop, headerRight - headerLeft, spec.headerHeight, color(it)) }
                val title = SheetTitle.text(freezerName, index + 1, pageCount)
                drawTop(
                    title, (spec.pageWidth / 2).toDouble(), ((headerTop + headerBottom) / 2).toDouble() - titleFont.lineHeight / 2,
                    titleFont, color(style.headerText), Align.CENTER
                )
                line(headerLeft, headerBottom, headerRight, headerBottom, TITLE_RULE_WIDTH.toDouble(), color(style.headerRule), dashed = false)

                // Category headings.
                for (banner in sheetPage.banners) {
                    val centerY = (banner.y + banner.height / 2).toDouble()
                    val textX = style.headingTextX(banner).toDouble()
                    style.headingFill?.let { fillRect(banner.x, banner.y, banner.width, banner.height, color(it)) }
                    if (style.headingBar) fillRect(banner.x, banner.y, HEADING_BAR_WIDTH, banner.height, color(style.headingColor))
                    val ruleY = banner.y + banner.height - 1f
                    line(banner.x, ruleY, banner.x + banner.width, ruleY, style.headingRuleWidth.toDouble(), color(style.headingColor), style.dashedHeadings)
                    drawTop(banner.label, textX, centerY - headingFont.lineHeight / 2 - 1.0, headingFont, color(style.headingText), headingAlign)
                }

                // Items: name (one line, clipped to the column) then bubbles.
                for (placed in sheetPage.items) {
                    val dateText = placed.dateText(datesAsOf)
                    val dateRoom = if (dateText == null) 0f else width(dateText, dateFont).toFloat() + DATE_GAP
                    if (dateText != null) {
                        drawTop(
                            dateText,
                            (placed.nameX + spec.columnWidth).toDouble(), placed.nameBaselineY.toDouble() - dateFont.ascender,
                            dateFont, color(DATE_COLOR), Align.RIGHT
                        )
                    }
                    drawTop(
                        fitToColumn(placed.item.name, nameFont, spec.columnWidth - dateRoom),
                        placed.nameX.toDouble(), placed.nameBaselineY.toDouble() - nameFont.ascender,
                        nameFont, color(style.nameColor), Align.LEFT
                    )
                    for (bubble in placed.bubbles) {
                        val oval = UIBezierPath.bezierPathWithOvalInRect(
                            CGRectMake(bubble.x.toDouble(), bubble.y.toDouble(), spec.bubbleDiameter.toDouble(), spec.bubbleDiameter.toDouble())
                        )
                        oval.lineWidth = style.bubbleStroke.toDouble()
                        color(style.bubbleColor).setStroke()
                        oval.stroke()
                        val cx = (bubble.x + spec.bubbleDiameter / 2).toDouble()
                        val cy = (bubble.y + spec.bubbleDiameter / 2).toDouble()
                        drawTop(bubble.number.toString(), cx, cy - numberFont.lineHeight / 2, numberFont, color(style.numberColor), Align.CENTER)
                    }
                }
            }
        }
        return data.toByteArray()
    }
}
