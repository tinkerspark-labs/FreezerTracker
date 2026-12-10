package app.tinkerspark.freezertracker.data


/**
 * Pure data model used throughout the app. No Android imports.
 */
data class ItemData(
    val id: Long = 0,
    val name: String,
    val category: Category,
    val quantity: Int,
    val updatedAt: Long,
    /** Which freezer the dish is in. */
    val freezerId: Long = DEFAULT_FREEZER_ID,
    /** When it went into the freezer (milliseconds since 1970), or null when not known. */
    val frozenAt: Long? = null
)
