package app.tinkerspark.freezertracker.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for [ItemEntity]. Provides reactive streams and basic CRUD operations.
 */
@Dao
abstract class ItemDao {
    /** Observe all items in the database as a Flow. */
    @Query("SELECT * FROM items")
    abstract fun observeAll(): Flow<List<ItemEntity>>

    /** Insert a new item and return its generated id. */
    @Insert
    abstract suspend fun insert(item: ItemEntity): Long

    /** Update an existing item. */
    @Update
    abstract suspend fun update(item: ItemEntity)

    /** Delete an item. */
    @Delete
    abstract suspend fun delete(item: ItemEntity)

    /** Delete several items at once (one statement, so all go or none). */
    @Query("DELETE FROM items WHERE id IN (:ids)")
    abstract suspend fun deleteByIds(ids: List<Long>)

    /** Get a single item by its id. */
    @Query("SELECT * FROM items WHERE id = :id")
    abstract suspend fun getById(id: Long): ItemEntity?

    /** Add one to an item's quantity in a single statement, so quick taps are never lost. */
    @Query("UPDATE items SET quantity = quantity + 1, updatedAt = :now WHERE id = :id")
    abstract suspend fun increment(id: Long, now: Long)

    /** Take one off an item's quantity, never going below 0. */
    @Query("UPDATE items SET quantity = MAX(quantity - 1, 0), updatedAt = :now WHERE id = :id")
    abstract suspend fun decrement(id: Long, now: Long)

}
