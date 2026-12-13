package app.tinkerspark.freezertracker.sheet

import app.tinkerspark.freezertracker.ui.theme.AppThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class SheetStyleTest {
    private val all = listOf(SheetStyle.Farmhouse, SheetStyle.Frost, SheetStyle.Chalk)

    private fun channel(c: Long, shift: Int): Double {
        val v = ((c shr shift) and 0xFF) / 255.0
        return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(c: Long) = 0.2126 * channel(c, 16) + 0.7152 * channel(c, 8) + 0.0722 * channel(c, 0)

    private fun contrast(a: Long, b: Long): Double {
        val l1 = luminance(a); val l2 = luminance(b)
        return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
    }

    private val paper = 0xFFFFFFFF

    @Test
    fun everyThemeHasItsOwnStyle() {
        assertEquals(SheetStyle.Farmhouse, SheetStyle.forTheme(AppThemeId.FARMHOUSE))
        assertEquals(SheetStyle.Frost, SheetStyle.forTheme(AppThemeId.FROST))
        assertEquals(SheetStyle.Chalk, SheetStyle.forTheme(AppThemeId.CHALK))
    }

    @Test
    fun theDefaultThemeKeepsTheClassicSheet() {
        assertEquals(SheetStyle.Farmhouse, SheetStyle.forTheme(AppThemeId.DEFAULT))
    }

    @Test
    fun textStaysReadableOnWhitePaper() {
        for (style in all) {
            assertTrue("${style.name} names", contrast(style.nameColor, paper) >= 7.0)
            assertTrue("${style.name} numbers", contrast(style.numberColor, paper) >= 7.0)
            assertTrue("${style.name} bubbles", contrast(style.bubbleColor, paper) >= 7.0)
        }
    }

    @Test
    fun titlesAndHeadingsAreReadableOnWhite() {
        for (style in all) {
            assertTrue("${style.name} heading", contrast(style.headingText, paper) >= 4.5)
            assertTrue("${style.name} title", contrast(style.headerText, paper) >= 4.5)
            assertTrue("${style.name} rules", contrast(style.headingColor, paper) >= 3.0)
            assertTrue("${style.name} title rule", contrast(style.headerRule, paper) >= 3.0)
        }
    }

    @Test
    fun tintsAreVeryPaleAndKeepTextReadable() {
        for (style in all) {
            style.headerFill?.let {
                assertTrue("${style.name} title tint pale", luminance(it) >= 0.8)
                assertTrue("${style.name} title on tint", contrast(style.headerText, it) >= 4.5)
            }
            style.headingFill?.let {
                assertTrue("${style.name} heading tint pale", luminance(it) >= 0.8)
                assertTrue("${style.name} heading on tint", contrast(style.headingText, it) >= 4.5)
            }
        }
    }

    @Test
    fun whiteIsTheDefaultPaperAndTheChoiceSurvivesSaving() {
        assertEquals(Paper.WHITE, Paper.fromSaved(null))
        assertEquals(Paper.WHITE, Paper.fromSaved("green"))
        for (p in Paper.entries) assertEquals(p, Paper.fromSaved(p.saved))
    }

    @Test
    fun everythingStaysReadableOnYellowPaper() {
        val yellow = Paper.YELLOW.color
        for (style in all) {
            for (text in listOf(style.nameColor, style.numberColor, style.bubbleColor, style.headingText, style.headerText, DATE_COLOR)) {
                assertTrue("${style.name} 0x${text.toString(16)}", contrast(text, yellow) >= 4.5)
            }
        }
    }

    @Test
    fun allColoursAreFullyOpaque() {
        for (style in all) {
            val colours = listOf(
                style.headerText, style.headerRule, style.headingColor, style.headingText,
                style.headerFill ?: 0xFFFFFFFF, style.headingFill ?: 0xFFFFFFFF,
                style.nameColor, style.bubbleColor, style.numberColor
            )
            for (c in colours) assertEquals("${style.name} 0x${c.toString(16)}", 0xFFL, (c shr 24) and 0xFF)
        }
    }
}
