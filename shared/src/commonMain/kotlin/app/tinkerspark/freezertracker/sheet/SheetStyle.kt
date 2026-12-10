package app.tinkerspark.freezertracker.sheet

import app.tinkerspark.freezertracker.ui.theme.AppThemeId

/** The type family of a piece of sheet text. Each platform maps it to its own built-in font. */
enum class SheetFont { SERIF, SANS }

/** How a category heading is drawn. Never a solid fill: the sheet is always printed on white paper. */
enum class HeadingLook {
    /** Coloured text over a thin solid rule, on a pale tint if the style has one. */
    RULE,

    /** Coloured text over a dashed rule, like chalk on a slate. */
    DASHED_RULE
}

/**
 * How a sheet looks: colours, fonts and the look of the headings. Pure data, no Android imports, so the
 * Android and iOS renderers draw the same sheet. Colours are 0xAARRGGBB.
 *
 * The sheet is always printed on white paper at home, so every style is made to use little ink: dark text,
 * strong contrast that stays readable in greyscale, thin rules, and at most a very pale tint behind titles and
 * headings (never a solid or dark fill), so inkjets do not streak and lasers do not waste toner. The layout (where things go) never changes; only the drawing does.
 */
data class SheetStyle(
    val name: String,
    val headerText: Long,
    /** The thin rule under the title. */
    val headerRule: Long,
    val titleFont: SheetFont,
    val titleSize: Float,
    val headingLook: HeadingLook,
    /** Colour of the rule under a heading. */
    val headingColor: Long,
    val headingText: Long,
    val headingFont: SheetFont,
    val headingSize: Float,
    val centerHeadings: Boolean,
    val nameColor: Long,
    val nameFont: SheetFont,
    val nameSize: Float,
    val bubbleColor: Long,
    val bubbleStroke: Float,
    val numberColor: Long,
    /** Pale tint behind the title, or null. Light enough to use very little ink. */
    val headerFill: Long? = null,
    /** Pale tint behind each category heading, or null. */
    val headingFill: Long? = null,
    /** A short solid bar at the left end of each heading. */
    val headingBar: Boolean = false
) {
    companion object {
        /** The classic sheet: serif type, navy title, green headings, charcoal text. The default. */
        val Farmhouse = SheetStyle(
            name = "Farmhouse",
            headerText = 0xFF1F4E79, headerRule = 0xFF1F4E79,
            titleFont = SheetFont.SERIF, titleSize = 22f,
            headingLook = HeadingLook.RULE, headingColor = 0xFF2F6B3F, headingText = 0xFF2F6B3F,
            headingFont = SheetFont.SERIF, headingSize = 14f, centerHeadings = true,
            nameColor = 0xFF333333, nameFont = SheetFont.SERIF, nameSize = 12f,
            bubbleColor = 0xFF333333, bubbleStroke = 0.8f, numberColor = 0xFF333333,
            headerFill = 0xFFE3ECF5, headingFill = 0xFFE2EFE5
        )

        /** Cool and clean: blue sans type and thin rules. */
        val Frost = SheetStyle(
            name = "Frost",
            headerText = 0xFF1F4E79, headerRule = 0xFF1F4E79,
            titleFont = SheetFont.SANS, titleSize = 22f,
            headingLook = HeadingLook.RULE, headingColor = 0xFF1F4E79, headingText = 0xFF1F4E79,
            headingFont = SheetFont.SANS, headingSize = 13f, centerHeadings = false,
            nameColor = 0xFF263238, nameFont = SheetFont.SANS, nameSize = 11.5f,
            bubbleColor = 0xFF1F4E79, bubbleStroke = 0.9f, numberColor = 0xFF1F4E79,
            headingFill = 0xFFE8F0F8, headingBar = true
        )

        /** A printer-friendly take on the chalkboard: dark ink, green dashed headings. */
        val Chalk = SheetStyle(
            name = "Chalk",
            headerText = 0xFF222B26, headerRule = 0xFF2E6B45,
            titleFont = SheetFont.SANS, titleSize = 22f,
            headingLook = HeadingLook.DASHED_RULE, headingColor = 0xFF2E6B45, headingText = 0xFF2E6B45,
            headingFont = SheetFont.SANS, headingSize = 13f, centerHeadings = false,
            nameColor = 0xFF222B26, nameFont = SheetFont.SANS, nameSize = 12f,
            bubbleColor = 0xFF222B26, bubbleStroke = 1.1f, numberColor = 0xFF222B26,
            headerFill = 0xFFEEF2EE
        )

        /** The sheet style that goes with an app theme. */
        fun forTheme(id: AppThemeId): SheetStyle = when (id) {
            AppThemeId.FARMHOUSE -> Farmhouse
            AppThemeId.FROST -> Frost
            AppThemeId.CHALK -> Chalk
        }
    }
}
