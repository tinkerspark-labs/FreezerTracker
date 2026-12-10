package app.tinkerspark.freezertracker.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** One freezer. Its dishes are the [ItemEntity] rows whose `freezerId` is this id. */
@Entity(tableName = "freezers")
data class FreezerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Position in the row of freezers, smallest first. */
    val sortOrder: Int
)
