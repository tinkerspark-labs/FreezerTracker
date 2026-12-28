package app.tinkerspark.freezertracker.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Runs the repository against a real (in-memory) Room database. Needs a device or emulator. */
@RunWith(AndroidJUnit4::class)
class ItemRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repository: ItemRepository

    @Before
    fun createDb() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        repository = ItemRepository(db) { System.currentTimeMillis() }
    }

    @After
    fun closeDb() {
        db.close()
    }

    private fun item(name: String, quantity: Int, id: Long = 0) =
        ItemData(id = id, name = name, category = Category.MEALS, quantity = quantity, updatedAt = 0L)

    @Test
    fun restoreSwapsEverythingAndIgnoresIds() = runBlocking {
        repository.add(item("Old", 1))
        repository.restore(
            listOf(
                FreezerWithItems("Kitchen", listOf(item("A", 2, id = 7), item("B", 3, id = 7))),
                FreezerWithItems("Garage", listOf(item("C", 1, id = 7).copy(frozenAt = 99L)))
            )
        )
        val freezers = repository.freezers.first()
        assertEquals(listOf("Kitchen", "Garage"), freezers.map { it.name })
        val items = repository.items.first()
        assertEquals(listOf("A", "B"), items.filter { it.freezerId == freezers[0].id }.map { it.name }.sorted())
        val garage = items.single { it.freezerId == freezers[1].id }
        assertEquals("C", garage.name)
        assertEquals(99L, garage.frozenAt)
        assertEquals(3, items.size)
    }

    @Test
    fun deleteManyRemovesOnlyThoseDishes() = runBlocking {
        repository.ensureAtLeastOneFreezer()
        val freezer = repository.freezers.first().first().id
        listOf("A", "B", "C").forEach { repository.add(item(it, 1).copy(freezerId = freezer)) }
        val all = repository.items.first()
        repository.deleteMany(setOf(all[0].id, all[2].id))
        repository.deleteMany(emptySet())
        assertEquals(listOf(all[1].name), repository.items.first().map { it.name })
    }

    @Test
    fun restoreWithNothingLeavesOneEmptyFreezer() = runBlocking {
        repository.add(item("Old", 1))
        repository.restore(emptyList())
        assertEquals(0, repository.items.first().size)
        assertEquals(1, repository.freezers.first().size)
    }

    @Test
    fun incrementAndDecrementChangeOnlyTheQuantity() = runBlocking {
        repository.add(item("Soup", 2))
        val id = repository.items.first().single().id
        repository.increment(id, 100L)
        repository.increment(id, 100L)
        repository.decrement(id)
        val saved = repository.get(id)!!
        assertEquals(3, saved.quantity)
        assertEquals("Soup", saved.name)
    }

    @Test
    fun restockingFromZeroDatesTheDishAndTheCountStopsAtTheLimit() = runBlocking {
        repository.add(item("Soup", 0))
        val id = repository.items.first().single().id
        repository.increment(id, 500L)
        assertEquals(500L, repository.get(id)!!.frozenAt)
        repository.increment(id, 900L)
        assertEquals(500L, repository.get(id)!!.frozenAt)
        repository.update(repository.get(id)!!.copy(quantity = 9999))
        repository.increment(id, 900L)
        assertEquals(9999, repository.get(id)!!.quantity)
    }

    @Test
    fun decrementNeverGoesBelowZero() = runBlocking {
        repository.add(item("Soup", 0))
        val id = repository.items.first().single().id
        repository.decrement(id)
        assertEquals(0, repository.get(id)!!.quantity)
    }
}
