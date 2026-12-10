package app.tinkerspark.freezertracker.ui.theme

/**
 * The selectable app themes. Pure Kotlin (no Android imports) so the saved-id logic can be unit tested.
 * `saved` is the text stored in the settings file.
 */
enum class AppThemeId(val saved: String, val label: String, val blurb: String) {
    FARMHOUSE(
        "farmhouse",
        "Farmhouse Pantry",
        "Matches the printed sheet: navy header, green headings and a rust accent."
    ),
    FROST(
        "frost",
        "Frost Dashboard",
        "Totals up top, a stock bar per dish and a count of last portions."
    ),
    CHALK(
        "chalk",
        "Chalkboard Larder",
        "Dark slate with chalk-white type, easy on the eyes in a dim shed."
    );

    companion object {
        val DEFAULT = FARMHOUSE

        /** Returns the theme saved as [saved], or [DEFAULT] when it is missing or unknown. */
        fun fromSaved(saved: String?): AppThemeId = entries.firstOrNull { it.saved == saved } ?: DEFAULT
    }
}
