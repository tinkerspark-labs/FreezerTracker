package app.tinkerspark.freezertracker.data

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Version 1 -> 2: adds the `freezers` table and puts every existing dish into one freezer (id 1), with no
 * date frozen. The `items` table is rebuilt because SQLite cannot add a foreign key to an existing table.
 * The SQL must match what Room expects for the version 2 entities exactly, or Room refuses to open the file.
 */
val MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("CREATE TABLE IF NOT EXISTS `freezers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL)")
        connection.execSQL("INSERT INTO `freezers` (`id`, `name`, `sortOrder`) VALUES ($DEFAULT_FREEZER_ID, '$DEFAULT_FREEZER_NAME', 0)")
        connection.execSQL("CREATE TABLE `items_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `quantity` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `freezerId` INTEGER NOT NULL, `frozenAt` INTEGER, FOREIGN KEY(`freezerId`) REFERENCES `freezers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        connection.execSQL("INSERT INTO `items_new` (`id`, `name`, `category`, `quantity`, `updatedAt`, `freezerId`, `frozenAt`) SELECT `id`, `name`, `category`, `quantity`, `updatedAt`, $DEFAULT_FREEZER_ID, NULL FROM `items`")
        connection.execSQL("DROP TABLE `items`")
        connection.execSQL("ALTER TABLE `items_new` RENAME TO `items`")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_items_freezerId` ON `items` (`freezerId`)")
    }
}
