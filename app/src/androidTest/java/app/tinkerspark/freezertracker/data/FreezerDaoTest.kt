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

/** A fresh (version 2) database: the first freezer, renaming, ordering. Needs a device or emulator. */
@RunWith(AndroidJUnit4::class)
class FreezerDaoTest {
    private lateinit var db: AppDatabase

    @Before
    fun createDb() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun closeDb() = db.close()

    @Test
    fun ensureOneAddsTheFirstFreezerOnlyWhenThereIsNone() = runBlocking {
        db.freezerDao().ensureOne()
        db.freezerDao().ensureOne()
        val freezers = db.freezerDao().observeAll().first()
        assertEquals(listOf(DEFAULT_FREEZER_ID), freezers.map { it.id })
    }

    @Test
    fun freezersComeBackInSortOrderAndCanBeRenamed() = runBlocking {
        val dao = db.freezerDao()
        dao.ensureOne()
        val cabin = dao.insert(FreezerEntity(name = "Cabin", sortOrder = 2))
        dao.insert(FreezerEntity(name = "Garage", sortOrder = 1))
        dao.rename(cabin, "Lake house")
        assertEquals(listOf("Freezer", "Garage", "Lake house"), dao.observeAll().first().map { it.name })
    }

    @Test
    fun addingADishToAFreshDatabaseCreatesTheFirstFreezer() = runBlocking {
        val repository = ItemRepository(db) { 0L }
        repository.add(ItemData(name = "Soup", category = Category.SOUPS, quantity = 2, updatedAt = 0))
        assertEquals(1, repository.items.first().size)
    }

    @Test
    fun ensureOneDoesNothingWhenAnyFreezerExists() = runBlocking {
        val dao = db.freezerDao()
        dao.insert(FreezerEntity(name = "Garage", sortOrder = 0))
        dao.ensureOne()
        assertEquals(listOf("Garage"), dao.observeAll().first().map { it.name })
    }

    @Test
    fun theLastFreezerCannotBeDeletedButOthersCan() = runBlocking {
        val repository = ItemRepository(db) { 0L }
        repository.ensureAtLeastOneFreezer()
        val first = repository.freezers.first().single().id
        assertEquals(false, repository.deleteFreezer(first))
        val garage = repository.addFreezer("Garage")
        assertEquals(listOf("Freezer", "Garage"), repository.freezers.first().map { it.name })
        assertEquals(true, repository.deleteFreezer(first))
        assertEquals(listOf(garage), repository.freezers.first().map { it.id })
    }

    @Test
    fun savingADishKeepsItsFreezerAndDateFrozen() = runBlocking {
        val repository = ItemRepository(db) { 0L }
        repository.ensureAtLeastOneFreezer()
        val garage = repository.addFreezer("Garage")
        repository.add(ItemData(name = "Peas", category = Category.MEALS, quantity = 2, updatedAt = 0, freezerId = garage, frozenAt = 123L))
        val saved = repository.items.first().single()
        repository.update(saved.copy(quantity = 5))
        val after = repository.items.first().single()
        assertEquals(garage, after.freezerId)
        assertEquals(123L, after.frozenAt)
        assertEquals(5, after.quantity)
    }
}
