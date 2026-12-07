package app.tinkerspark.freezertracker.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room entity representing an item stored in the database.
 */
@Entity(tableName = "items")
data class ItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: Category,
    val quantity: Int,
    val updatedAt: Long = System.currentTimeMillis()
) {
    /** Convert this entity to the pure data model used throughout the app. */
    fun toData(): ItemData = ItemData(
        id = id,
        name = name,
        category = category,
        quantity = quantity,
        updatedAt = updatedAt
    )
}
