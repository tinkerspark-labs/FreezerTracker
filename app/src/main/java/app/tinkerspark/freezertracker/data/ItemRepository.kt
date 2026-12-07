package app.tinkerspark.freezertracker.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Repository that provides a clean API for the rest of the app. It maps the Room [ItemEntity]
 * to the pure [ItemData] model used throughout the code base.
 */
class ItemRepository(private val database: AppDatabase) {
    private val dao = database.itemDao()

    /** Stream of all items as pure data objects. */
    val items: Flow<List<ItemData>> = dao.observeAll().map { entities ->
        entities.map { it.toData() }
    }

    /** Insert a new item. */
    suspend fun add(item: ItemData) {
        dao.insert(item.toEntity())
    }

    /** Update an existing item. */
    suspend fun update(item: ItemData) {
        dao.update(item.toEntity())
    }

    /** Add one to the item's quantity. */
    suspend fun increment(id: Long) {
        dao.increment(id, System.currentTimeMillis())
    }

    /** Take one off the item's quantity (never below 0). */
    suspend fun decrement(id: Long) {
        dao.decrement(id, System.currentTimeMillis())
    }

    /** Get a single item by its id, or null if not found. */
    suspend fun get(id: Long): ItemData? {
        return dao.getById(id)?.toData()
    }


    /** Delete an item. */
    suspend fun delete(item: ItemData) {
        dao.delete(item.toEntity())
    }

    /**
     * Replace all items with the given list in ONE transaction: either everything
     * is replaced or nothing changes. Ids from the file are ignored (fresh ids are
     * generated) so duplicate or clashing ids cannot make the import fail.
     */
    suspend fun replaceAll(items: List<ItemData>) {
        database.withTransaction {
            dao.deleteAll()
            items.forEach { dao.insert(it.copy(id = 0).toEntity()) }
        }
    }
}
