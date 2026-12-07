package app.tinkerspark.freezertracker.data


/**
 * Pure data model used throughout the app. No Android imports.
 */
data class ItemData(
    val id: Long = 0,
    val name: String,
    val category: Category,
    val quantity: Int,
    val updatedAt: Long
) {
    /** Convert this pure data object to the Room entity for persistence. */
    fun toEntity(): ItemEntity = ItemEntity(
        id = id,
        name = name,
        category = category,
        quantity = quantity,
        updatedAt = updatedAt
    )
}
