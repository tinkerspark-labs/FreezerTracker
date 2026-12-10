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

@RunWith(AndroidJUnit4::class)
class ItemDaoTest {
    private lateinit var db: AppDatabase
    private lateinit var dao: ItemDao

    @Before
    fun createDb() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = db.itemDao()
    }

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun insertAndReadItem() = runBlocking {
        val entity = ItemEntity(
            id = 0,
            name = "Test",
            category = Category.MEALS,
            quantity = 5,
            updatedAt = System.currentTimeMillis()
        )
        db.freezerDao().ensureOne()
        dao.insert(entity)
        val items = dao.observeAll().first()
        assertEquals(1, items.size)
        assertEquals("Test", items[0].name)
    }
}
