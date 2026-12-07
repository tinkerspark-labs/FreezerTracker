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
interface ItemDao {
    /** Observe all items in the database as a Flow. */
    @Query("SELECT * FROM items")
    fun observeAll(): Flow<List<ItemEntity>>

    /** Insert a new item and return its generated id. */
    @Insert
    suspend fun insert(item: ItemEntity): Long

    /** Update an existing item. */
    @Update
    suspend fun update(item: ItemEntity)

    /** Delete an item. */
    @Delete
    suspend fun delete(item: ItemEntity)

    /** Get a single item by its id. */
    @Query("SELECT * FROM items WHERE id = :id")
    suspend fun getById(id: Long): ItemEntity?

    /** Add one to an item's quantity in a single statement, so quick taps are never lost. */
    @Query("UPDATE items SET quantity = quantity + 1, updatedAt = :now WHERE id = :id")
    suspend fun increment(id: Long, now: Long)

    /** Take one off an item's quantity, never going below 0. */
    @Query("UPDATE items SET quantity = MAX(quantity - 1, 0), updatedAt = :now WHERE id = :id")
    suspend fun decrement(id: Long, now: Long)

    /** Delete all items from the table. */
    @Query("DELETE FROM items")
    suspend fun deleteAll()
}
