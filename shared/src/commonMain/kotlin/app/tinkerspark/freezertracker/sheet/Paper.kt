package app.tinkerspark.freezertracker.sheet

/**
 * The paper the sheet will be printed on. The PDF has no background, so this changes only the preview and the
 * wording, never the file. Colours are 0xAARRGGBB.
 */
enum class Paper(val saved: String, val label: String, val color: Long) {
    WHITE("white", "White paper", 0xFFFFFFFF),
    YELLOW("yellow", "Yellow paper", 0xFFFFF3A8);

    companion object {
        fun fromSaved(saved: String?): Paper = entries.firstOrNull { it.saved == saved } ?: WHITE
    }
}
