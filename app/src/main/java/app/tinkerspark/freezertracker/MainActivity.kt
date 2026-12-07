package app.tinkerspark.freezertracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.tinkerspark.freezertracker.data.ItemData
import app.tinkerspark.freezertracker.ui.about.AboutScreen
import app.tinkerspark.freezertracker.ui.backup.BackupScreen
import app.tinkerspark.freezertracker.ui.edit.EditItemScreen
import app.tinkerspark.freezertracker.ui.edit.EditItemViewModel
import app.tinkerspark.freezertracker.ui.list.ItemListScreen
import app.tinkerspark.freezertracker.ui.list.ItemListViewModel
import app.tinkerspark.freezertracker.ui.settings.SettingsScreen
import app.tinkerspark.freezertracker.ui.sheet.SheetScreen
import app.tinkerspark.freezertracker.ui.sheet.SheetViewModel
import app.tinkerspark.freezertracker.ui.theme.AppThemeId
import app.tinkerspark.freezertracker.ui.theme.FreezerTrackerTheme
import app.tinkerspark.freezertracker.ui.voice.VoiceScreen
import app.tinkerspark.freezertracker.ui.voice.VoiceViewModel

private const val PREFS_NAME = "settings"
private const val PREF_THEME = "theme"

/** Keeps the current [Screen] across rotation and process recreation. */
private val ScreenSaver = Saver<Screen, String>(
    save = { it.toSavedString() },
    restore = { screenFromSavedString(it) }
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as FreezerApp).container
        val listViewModel: ItemListViewModel by viewModels {
            viewModelFactory { initializer { ItemListViewModel(appContainer.repository) } }
        }
        val editViewModel: EditItemViewModel by viewModels {
            viewModelFactory { initializer { EditItemViewModel(appContainer.repository) } }
        }
        val sheetViewModel: SheetViewModel by viewModels {
            viewModelFactory { initializer { SheetViewModel(appContainer.repository, applicationContext) } }
        }

        val voiceViewModel: VoiceViewModel by viewModels {
            viewModelFactory { initializer { VoiceViewModel(appContainer.repository) } }
        }

        // The chosen theme is remembered in a small settings file; Farmhouse Pantry is the default.
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        var themeId by mutableStateOf(AppThemeId.fromSaved(prefs.getString(PREF_THEME, null)))

        setContent {
            FreezerTrackerTheme(themeId = themeId) {
                var currentScreen by rememberSaveable(stateSaver = ScreenSaver) {
                    mutableStateOf<Screen>(Screen.List)
                }
                // System Back returns to the list from every other screen, except About and Backup,
                // which return to Settings (where they are opened from).
                BackHandler(enabled = currentScreen !is Screen.List) {
                    currentScreen = if (currentScreen is Screen.About || currentScreen is Screen.Backup) Screen.Settings else Screen.List
                }

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    // Keep every screen clear of the gesture bar and the sides. Each screen's header draws
                    // its own colour under the status bar, so the top inset is not applied here.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                start = innerPadding.calculateStartPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
                                end = innerPadding.calculateEndPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
                                bottom = innerPadding.calculateBottomPadding()
                            )
                    ) {
                        when (val screen = currentScreen) {
                            is Screen.List -> {
                                val groupedItems by listViewModel.items.collectAsState()
                                ItemListScreen(
                                    groupedItems = groupedItems,
                                    onPlus = { listViewModel.plus(it) },
                                    onMinus = { listViewModel.minus(it) },
                                    onItemClick = { item -> currentScreen = Screen.Edit(item.id) },
                                    onAdd = { currentScreen = Screen.Edit(null) },
                                    onGenerateSheet = { currentScreen = Screen.Sheet },
                                    onDictate = { currentScreen = Screen.Voice },
                                    onSettings = { currentScreen = Screen.Settings }
                                )
                            }
                            is Screen.Edit -> {
                                val loaded = remember(screen.id) { mutableStateOf<ItemData?>(null) }
                                LaunchedEffect(screen.id) {
                                    loaded.value = editViewModel.load(screen.id)
                                }
                                val current = loaded.value
                                if (current == null) {
                                    Text(text = "Loading...", modifier = Modifier.statusBarsPadding())
                                } else {
                                    val editing = remember(current) { mutableStateOf(current) }
                                    EditItemScreen(
                                        itemState = editing,
                                        onSave = { item ->
                                            editViewModel.save(item)
                                            currentScreen = Screen.List
                                        },
                                        onDelete = { item ->
                                            editViewModel.delete(item)
                                            currentScreen = Screen.List
                                        },
                                        onCancel = { currentScreen = Screen.List }
                                    )
                                }
                            }
                            is Screen.Voice -> {
                                val groupedItems by listViewModel.items.collectAsState()
                                VoiceScreen(
                                    items = groupedItems.values.flatten(),
                                    onAdd = { voiceViewModel.add(it) },
                                    onBack = { currentScreen = Screen.List }
                                )
                            }
                            is Screen.Sheet -> {
                                SheetScreen(
                                    viewModel = sheetViewModel,
                                    onBack = { currentScreen = Screen.List }
                                )
                            }
                            is Screen.Backup -> {
                                BackupScreen(
                                    repository = appContainer.repository,
                                    onBack = { currentScreen = Screen.Settings }
                                )
                            }
                            is Screen.Settings -> {
                                SettingsScreen(
                                    selected = themeId,
                                    onSelect = { chosen ->
                                        themeId = chosen
                                        prefs.edit().putString(PREF_THEME, chosen.saved).apply()
                                    },
                                    onBackup = { currentScreen = Screen.Backup },
                                    onAbout = { currentScreen = Screen.About },
                                    onBack = { currentScreen = Screen.List }
                                )
                            }
                            is Screen.About -> {
                                val groupedItems by listViewModel.items.collectAsState()
                                val allItems = groupedItems.values.flatten()
                                AboutScreen(
                                    dishes = allItems.size,
                                    portions = allItems.sumOf { it.quantity },
                                    onBack = { currentScreen = Screen.Settings }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
