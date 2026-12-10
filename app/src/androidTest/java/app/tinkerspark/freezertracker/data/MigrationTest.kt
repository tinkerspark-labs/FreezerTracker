package app.tinkerspark.freezertracker.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Builds a real version 1 database file (the exact tables Room made in version 1, with some dishes) and opens it
 * with the current code. Needs a device or emulator.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val name = "migration-test-db"
    private var db: AppDatabase? = null

    @Before
    fun createVersion1File() {
        context.deleteDatabase(name)
        val raw = SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name), null)
        raw.execSQL("CREATE TABLE IF NOT EXISTS `items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `quantity` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
        raw.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        raw.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '8b995eadbde51d29a90a9e515074d8ac')")
        raw.execSQL("INSERT INTO items (id, name, category, quantity, updatedAt) VALUES (1, 'Butter chicken', 'MEALS', 14, 111)")
        raw.execSQL("INSERT INTO items (id, name, category, quantity, updatedAt) VALUES (5, 'Pumpkin', 'SOUPS', 6, 222)")
        raw.execSQL("INSERT INTO items (id, name, category, quantity, updatedAt) VALUES (9, 'Apple crumble', 'DESSERTS', 0, 333)")
        raw.version = 1
        raw.close()
    }

    @After
    fun cleanUp() {
        db?.close()
        context.deleteDatabase(name)
    }

    private fun open(): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(MIGRATION_1_2)
            .allowMainThreadQueries()
            .build().also { db = it }

    @Test
    fun everyDishSurvivesIntoTheFirstFreezer() = runBlocking {
        val items = open().itemDao().observeAll().first().sortedBy { it.id }
        assertEquals(listOf(1L, 5L, 9L), items.map { it.id })
        assertEquals(listOf("Butter chicken", "Pumpkin", "Apple crumble"), items.map { it.name })
        assertEquals(listOf(Category.MEALS, Category.SOUPS, Category.DESSERTS), items.map { it.category })
        assertEquals(listOf(14, 6, 0), items.map { it.quantity })
        assertEquals(listOf(111L, 222L, 333L), items.map { it.updatedAt })
        assertTrue(items.all { it.freezerId == DEFAULT_FREEZER_ID })
        assertTrue(items.all { it.frozenAt == null })
        val freezers = db!!.freezerDao().observeAll().first()
        assertEquals(listOf(DEFAULT_FREEZER_NAME), freezers.map { it.name })
    }

    @Test
    fun newDishesKeepCountingUpAndDeletingTheFreezerRemovesItsDishes() = runBlocking {
        val database = open()
        val newId = database.itemDao().insert(
            ItemEntity(name = "Chilli", category = Category.MEALS, quantity = 1, updatedAt = 1, frozenAt = 5L)
        )
        assertTrue("ids must go on after the old ones", newId > 9)
        assertEquals(5L, database.itemDao().getById(newId)?.frozenAt)
        val second = database.freezerDao().insert(FreezerEntity(name = "Garage", sortOrder = 1))
        database.itemDao().insert(
            ItemEntity(name = "Peas", category = Category.MEALS, quantity = 2, updatedAt = 1, freezerId = second)
        )
        database.freezerDao().delete(second)
        assertNull(database.itemDao().observeAll().first().firstOrNull { it.name == "Peas" })
        database.freezerDao().delete(DEFAULT_FREEZER_ID)
        assertEquals(emptyList<ItemEntity>(), database.itemDao().observeAll().first())
    }
}
