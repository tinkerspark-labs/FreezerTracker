package app.tinkerspark.freezertracker.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room entity representing an item stored in the database.
 */
@Entity(
    tableName = "items",
    foreignKeys = [
        ForeignKey(
            entity = FreezerEntity::class,
            parentColumns = ["id"],
            childColumns = ["freezerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("freezerId")]
)
data class ItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: Category,
    val quantity: Int,
    val updatedAt: Long,
    val freezerId: Long = DEFAULT_FREEZER_ID,
    val frozenAt: Long? = null
) {
    /** Convert this entity to the pure data model used throughout the app. */
    fun toData(): ItemData = ItemData(
        id = id,
        name = name,
        category = category,
        quantity = quantity,
        updatedAt = updatedAt,
        freezerId = freezerId,
        frozenAt = frozenAt
    )
}

/** Convert the pure data model to the Room entity for persistence. */
fun ItemData.toEntity(): ItemEntity = ItemEntity(
    id = id,
    name = name,
    category = category,
    quantity = quantity,
    updatedAt = updatedAt,
    freezerId = freezerId,
    frozenAt = frozenAt
)
