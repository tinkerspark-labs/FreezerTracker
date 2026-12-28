package app.tinkerspark.freezertracker.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Repository that provides a clean API for the rest of the app. It maps the Room [ItemEntity]
 * to the pure [ItemData] model used throughout the code base.
 */
class ItemRepository(
    database: AppDatabase,
    /** The clock, as milliseconds since 1970. Passed in because shared code has no platform clock. */
    private val now: () -> Long
) {
    private val dao = database.itemDao()
    private val freezerDao = database.freezerDao()

    /** Stream of all items as pure data objects. */
    val items: Flow<List<ItemData>> = dao.observeAll().map { entities ->
        entities.map { it.toData() }
    }

    /** The freezers in the order they are shown. */
    val freezers: Flow<List<FreezerData>> = freezerDao.observeAll().map { list -> list.map { it.toData() } }

    /** Make sure there is at least one freezer (a fresh install has none). */
    suspend fun ensureAtLeastOneFreezer() {
        freezerDao.ensureOne()
    }

    /** Add a freezer at the end of the row and return its id. [name] must already be cleaned. */
    suspend fun addFreezer(name: String): Long =
        freezerDao.insert(FreezerEntity(name = name, sortOrder = freezerDao.maxSortOrder() + 1))

    suspend fun renameFreezer(id: Long, name: String) {
        freezerDao.rename(id, name)
    }

    /** Delete a freezer and its dishes. The last freezer cannot be deleted; returns false then. */
    suspend fun deleteFreezer(id: Long): Boolean {
        if (freezerDao.count() <= 1) return false
        freezerDao.delete(id)
        return true
    }

    /** Insert a new item. */
    suspend fun add(item: ItemData) {
        freezerDao.ensureOne()
        dao.insert(item.toEntity())
    }

    /** Update an existing item. */
    suspend fun update(item: ItemData) {
        dao.update(item.toEntity())
    }

    /** Add one to the item's quantity. [today] is the date frozen if the dish was at 0. */
    suspend fun increment(id: Long, today: Long) {
        dao.increment(id, today, now())
    }

    /** Take one off the item's quantity (never below 0). */
    suspend fun decrement(id: Long) {
        dao.decrement(id, now())
    }

    /** Get a single item by its id, or null if not found. */
    suspend fun get(id: Long): ItemData? {
        return dao.getById(id)?.toData()
    }


    /** Delete an item. */
    suspend fun delete(item: ItemData) {
        dao.delete(item.toEntity())
    }

    /** Delete the dishes with these ids. */
    suspend fun deleteMany(ids: Set<Long>) {
        if (ids.isNotEmpty()) dao.deleteByIds(ids.toList())
    }

    /**
     * Replace everything (every freezer and dish) with [freezers] in ONE transaction: either all of it is replaced
     * or nothing changes. Ids from the file are ignored. Always leaves at least one freezer.
     */
    suspend fun restore(freezers: List<FreezerWithItems>) {
        freezerDao.restoreAll(freezers)
        freezerDao.ensureOne()
    }
}
