package app.tinkerspark.freezertracker.data

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.TypeConverters

/**
 * The Room database for the app. Holds the ItemEntity table and provides the DAO.
 */
@Database(entities = [FreezerEntity::class, ItemEntity::class], version = 2, exportSchema = false)
@TypeConverters(Converters::class)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun itemDao(): ItemDao
    abstract fun freezerDao(): FreezerDao
}

// Room generates the platform versions of this (one per target).
@Suppress("KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}
