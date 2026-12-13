package app.tinkerspark.freezertracker.data


/**
 * The dish as the UI, sheet and backup see it (no Room types).
 */
data class ItemData(
    val id: Long = 0,
    val name: String,
    val category: Category,
    val quantity: Int,
    val updatedAt: Long,
    /** Which freezer the dish is in. */
    val freezerId: Long = DEFAULT_FREEZER_ID,
    /** The date it went into the freezer, as the start of that day in UTC (see [FrozenDates]), or null when not known. */
    val frozenAt: Long? = null
)
