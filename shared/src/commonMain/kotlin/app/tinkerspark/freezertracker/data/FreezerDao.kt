package app.tinkerspark.freezertracker.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class FreezerDao {
    @Query("SELECT * FROM freezers ORDER BY sortOrder, id")
    abstract fun observeAll(): Flow<List<FreezerEntity>>

    @Insert
    abstract suspend fun insert(freezer: FreezerEntity): Long

    @Insert
    abstract suspend fun insertItem(item: ItemEntity): Long

    @Query("DELETE FROM items")
    abstract suspend fun deleteAllItems()

    @Query("DELETE FROM freezers")
    abstract suspend fun deleteAllFreezers()

    @Query("UPDATE freezers SET name = :name WHERE id = :id")
    abstract suspend fun rename(id: Long, name: String)

    /** Deleting a freezer deletes its dishes too (the foreign key cascades). */
    @Query("DELETE FROM freezers WHERE id = :id")
    abstract suspend fun delete(id: Long)

    /** A fresh install has no freezer: add the first one. Does nothing when there is at least one. */
    @Query("INSERT INTO freezers (name, sortOrder) SELECT '$DEFAULT_FREEZER_NAME', 0 WHERE NOT EXISTS (SELECT 1 FROM freezers)")
    abstract suspend fun ensureOne()

    @Query("SELECT COUNT(*) FROM freezers")
    abstract suspend fun count(): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM freezers")
    abstract suspend fun maxSortOrder(): Int

    /** The id of the first freezer in the row, or null when there are none. */
    @Query("SELECT id FROM freezers ORDER BY sortOrder, id LIMIT 1")
    abstract suspend fun firstId(): Long?

    /**
     * Replace every freezer and every dish with [freezers] in ONE transaction: either all of it happens or none of
     * it. Ids in the new data are ignored (fresh ones are made), so clashing ids cannot make a restore fail.
     */
    @Transaction
    open suspend fun restoreAll(freezers: List<FreezerWithItems>) {
        deleteAllItems()
        deleteAllFreezers()
        freezers.forEachIndexed { index, freezer ->
            val freezerId = insert(FreezerEntity(name = freezer.name, sortOrder = index))
            freezer.items.forEach { insertItem(it.copy(id = 0, freezerId = freezerId).toEntity()) }
        }
    }
}
