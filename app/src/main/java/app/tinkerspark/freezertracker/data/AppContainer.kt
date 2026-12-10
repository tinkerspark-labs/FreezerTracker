package app.tinkerspark.freezertracker.data

import android.content.Context
import androidx.room.Room

/**
 * Simple DI container for the app. Provides a singleton Room database and repository.
 */
class AppContainer(context: Context) {
    // Lazy Room database instance.
    val database: AppDatabase by lazy {
        Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "freezer-db"
        ).addMigrations(MIGRATION_1_2).build()
    }

    // Repository that abstracts the DAO.
    val repository: ItemRepository by lazy { ItemRepository(database) { System.currentTimeMillis() } }
}
