package app.tinkerspark.freezertracker

import androidx.compose.ui.window.ComposeUIViewController
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.tinkerspark.freezertracker.data.AppDatabase
import app.tinkerspark.freezertracker.data.AppDatabaseConstructor
import app.tinkerspark.freezertracker.data.ItemRepository
import app.tinkerspark.freezertracker.data.MIGRATION_1_2
import app.tinkerspark.freezertracker.platform.IosSettingsStore
import app.tinkerspark.freezertracker.platform.IosSheetStore
import app.tinkerspark.freezertracker.platform.documentsPath
import app.tinkerspark.freezertracker.ui.edit.EditItemViewModel
import app.tinkerspark.freezertracker.ui.list.ItemListViewModel
import app.tinkerspark.freezertracker.ui.sheet.SheetViewModel
import app.tinkerspark.freezertracker.ui.voice.VoiceViewModel
import app.tinkerspark.freezertracker.util.currentTimeMillis
import kotlinx.coroutines.Dispatchers
import platform.UIKit.UIViewController

/**
 * Everything the iOS app builds once and keeps for as long as the app runs: the database (bundled SQLite, so
 * it behaves the same on every iOS version), the repository and the ViewModels.
 */
private object IosApp {
    private val database: AppDatabase by lazy {
        Room.databaseBuilder<AppDatabase>(
            name = documentsPath() + "/freezer-db",
            factory = { AppDatabaseConstructor.initialize() }
        )
            .addMigrations(MIGRATION_1_2)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.Default)
            .build()
    }
    val repository: ItemRepository by lazy { ItemRepository(database) { currentTimeMillis() } }
    val settings = IosSettingsStore()
    val list: ItemListViewModel by lazy { ItemListViewModel(repository) }
    val edit: EditItemViewModel by lazy { EditItemViewModel(repository) }
    val sheet: SheetViewModel by lazy { SheetViewModel(repository, IosSheetStore()) { currentTimeMillis() } }
    val voice: VoiceViewModel by lazy { VoiceViewModel(repository) }
}

/** iOS's door into the app: the Swift side shows this view controller full screen. */
fun MainViewController(): UIViewController = ComposeUIViewController {
    FreezerTrackerApp(
        repository = IosApp.repository,
        listViewModel = IosApp.list,
        editViewModel = IosApp.edit,
        sheetViewModel = IosApp.sheet,
        voiceViewModel = IosApp.voice,
        settings = IosApp.settings
    )
}
