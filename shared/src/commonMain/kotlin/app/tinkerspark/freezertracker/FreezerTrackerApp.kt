package app.tinkerspark.freezertracker

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.LayoutDirection
import app.tinkerspark.freezertracker.data.DEFAULT_FREEZER_ID
import app.tinkerspark.freezertracker.data.ItemData
import app.tinkerspark.freezertracker.data.ItemSort
import app.tinkerspark.freezertracker.data.OldLimit
import app.tinkerspark.freezertracker.util.todayDayStart
import app.tinkerspark.freezertracker.data.ItemRepository
import app.tinkerspark.freezertracker.platform.PlatformBackHandler
import app.tinkerspark.freezertracker.platform.SettingsStore
import app.tinkerspark.freezertracker.ui.about.AboutScreen
import app.tinkerspark.freezertracker.ui.backup.BackupScreen
import app.tinkerspark.freezertracker.ui.edit.EditItemScreen
import app.tinkerspark.freezertracker.ui.edit.EditItemViewModel
import app.tinkerspark.freezertracker.ui.freezers.FreezersScreen
import app.tinkerspark.freezertracker.ui.list.ItemListScreen
import app.tinkerspark.freezertracker.ui.list.ItemListViewModel
import app.tinkerspark.freezertracker.ui.settings.SettingsScreen
import app.tinkerspark.freezertracker.ui.sheet.SheetScreen
import app.tinkerspark.freezertracker.ui.sheet.SheetViewModel
import app.tinkerspark.freezertracker.ui.theme.AppThemeId
import app.tinkerspark.freezertracker.ui.theme.FreezerTrackerTheme
import app.tinkerspark.freezertracker.ui.voice.VoiceScreen
import app.tinkerspark.freezertracker.ui.voice.VoiceViewModel

private const val PREF_THEME = "theme"
private const val PREF_FREEZER = "freezer"
private const val PREF_SORT = "sort"
private const val PREF_OLD_LIMIT = "oldLimit"

/** Keeps the current [Screen] across rotation and process recreation. */
private val ScreenSaver = Saver<Screen, String>(
    save = { it.toSavedString() },
    restore = { screenFromSavedString(it) }
)

/**
 * The whole app: the chosen theme and the screen switcher. Android and iOS both call this; the phone-specific
 * pieces arrive through the ViewModels (which hold the platform stores) and [settings].
 */
@Composable
fun FreezerTrackerApp(
    repository: ItemRepository,
    listViewModel: ItemListViewModel,
    editViewModel: EditItemViewModel,
    sheetViewModel: SheetViewModel,
    voiceViewModel: VoiceViewModel,
    settings: SettingsStore
) {
    // The chosen theme is remembered in the settings store; Farmhouse Pantry is the default.
    var themeId by remember { mutableStateOf(AppThemeId.fromSaved(settings.getString(PREF_THEME))) }

    var sort by remember { mutableStateOf(ItemSort.fromSaved(settings.getString(PREF_SORT))) }
    var oldLimit by remember { mutableStateOf(OldLimit.fromSaved(settings.getString(PREF_OLD_LIMIT))) }
    remember { listViewModel.setSort(sort) }

    // Open the freezer that was open last time, and remember each change.
    remember { listViewModel.restore(settings.getString(PREF_FREEZER)?.toLongOrNull()) }
    val freezers by listViewModel.freezers.collectAsState()
    val currentFreezer by listViewModel.current.collectAsState()
    LaunchedEffect(currentFreezer?.id) {
        currentFreezer?.let { settings.putString(PREF_FREEZER, it.id.toString()) }
    }

    FreezerTrackerTheme(themeId = themeId) {
        var currentScreen by rememberSaveable(stateSaver = ScreenSaver) {
            mutableStateOf<Screen>(Screen.List)
        }
        // System Back returns to the list from every other screen, except About and Backup,
        // which return to Settings (where they are opened from).
        PlatformBackHandler(enabled = currentScreen !is Screen.List) {
            currentScreen = if (currentScreen is Screen.About || currentScreen is Screen.Backup || currentScreen is Screen.Freezers) Screen.Settings else Screen.List
        }

        Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
            // Keep every screen clear of the gesture bar and the sides. Each screen's header draws
            // its own colour under the status bar, so the top inset is not applied here.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = innerPadding.calculateStartPadding(LayoutDirection.Ltr),
                        end = innerPadding.calculateEndPadding(LayoutDirection.Ltr),
                        bottom = innerPadding.calculateBottomPadding()
                    )
            ) {
                when (val screen = currentScreen) {
                    is Screen.List -> {
                        val groupedItems by listViewModel.items.collectAsState()
                        ItemListScreen(
                            freezers = freezers,
                            currentFreezerId = currentFreezer?.id,
                            onSelectFreezer = { listViewModel.select(it) },
                            onAddFreezer = { listViewModel.addFreezer(it) },
                            groupedItems = groupedItems,
                            today = remember { todayDayStart() },
                            oldAfterDays = oldLimit.days,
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
                            loaded.value = editViewModel.load(screen.id, currentFreezer?.id ?: DEFAULT_FREEZER_ID)
                        }
                        val current = loaded.value
                        if (current == null) {
                            Text(text = "Loading...", modifier = Modifier.statusBarsPadding())
                        } else {
                            val editing = remember(current) { mutableStateOf(current) }
                            EditItemScreen(
                                itemState = editing,
                                today = remember { todayDayStart() },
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
                            onAdd = { voiceViewModel.add(it, currentFreezer?.id ?: DEFAULT_FREEZER_ID) },
                            onBack = { currentScreen = Screen.List }
                        )
                    }
                    is Screen.Sheet -> {
                        SheetScreen(
                            viewModel = sheetViewModel,
                            openFreezerId = currentFreezer?.id,
                            onBack = { currentScreen = Screen.List }
                        )
                    }
                    is Screen.Backup -> {
                        BackupScreen(
                            repository = repository,
                            onBack = { currentScreen = Screen.Settings }
                        )
                    }
                    is Screen.Settings -> {
                        SettingsScreen(
                            selected = themeId,
                            onSelect = { chosen ->
                                themeId = chosen
                                settings.putString(PREF_THEME, chosen.saved)
                            },
                            sort = sort,
                            onSort = { chosen ->
                                sort = chosen
                                listViewModel.setSort(chosen)
                                settings.putString(PREF_SORT, chosen.saved)
                            },
                            oldLimit = oldLimit,
                            onOldLimit = { chosen ->
                                oldLimit = chosen
                                settings.putString(PREF_OLD_LIMIT, chosen.saved)
                            },
                            onFreezers = { currentScreen = Screen.Freezers },
                            onBackup = { currentScreen = Screen.Backup },
                            onAbout = { currentScreen = Screen.About },
                            onBack = { currentScreen = Screen.List }
                        )
                    }
                    is Screen.Freezers -> {
                        val everything by listViewModel.allItems.collectAsState()
                        FreezersScreen(
                            freezers = freezers,
                            allItems = everything,
                            onAdd = { listViewModel.addFreezer(it) },
                            onRename = { id, name -> listViewModel.renameFreezer(id, name) },
                            onDelete = { listViewModel.deleteFreezer(it) },
                            onBack = { currentScreen = Screen.Settings }
                        )
                    }
                    is Screen.About -> {
                        val allItems by listViewModel.allItems.collectAsState()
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
