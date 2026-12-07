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
        repository = ItemRepository(db)
    }

    @After
    fun closeDb() {
        db.close()
    }

    private fun item(name: String, quantity: Int, id: Long = 0) =
        ItemData(id = id, name = name, category = Category.MEALS, quantity = quantity, updatedAt = 0L)

    @Test
    fun replaceAllSwapsTheWholeListAndIgnoresIds() = runBlocking {
        repository.add(item("Old", 1))
        repository.replaceAll(listOf(item("A", 2, id = 7), item("B", 3, id = 7)))
        val names = repository.items.first().map { it.name }.sorted()
        assertEquals(listOf("A", "B"), names)
    }

    @Test
    fun replaceAllWithAnEmptyListEmptiesTheTable() = runBlocking {
        repository.add(item("Old", 1))
        repository.replaceAll(emptyList())
        assertEquals(0, repository.items.first().size)
    }

    @Test
    fun incrementAndDecrementChangeOnlyTheQuantity() = runBlocking {
        repository.add(item("Soup", 2))
        val id = repository.items.first().single().id
        repository.increment(id)
        repository.increment(id)
        repository.decrement(id)
        val saved = repository.get(id)!!
        assertEquals(3, saved.quantity)
        assertEquals("Soup", saved.name)
    }

    @Test
    fun decrementNeverGoesBelowZero() = runBlocking {
        repository.add(item("Soup", 0))
        val id = repository.items.first().single().id
        repository.decrement(id)
        assertEquals(0, repository.get(id)!!.quantity)
    }
}
