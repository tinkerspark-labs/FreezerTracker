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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.LayoutDirection
import app.tinkerspark.freezertracker.data.ItemData
import app.tinkerspark.freezertracker.data.ItemSort
import app.tinkerspark.freezertracker.data.OldLimit
import app.tinkerspark.freezertracker.util.todayDayStart
import app.tinkerspark.freezertracker.data.ItemRepository
import app.tinkerspark.freezertracker.platform.PlatformBackHandler
import app.tinkerspark.freezertracker.platform.SettingsStore
import app.tinkerspark.freezertracker.sheet.Paper
import app.tinkerspark.freezertracker.ui.about.AboutScreen
import app.tinkerspark.freezertracker.ui.about.UpdateDialog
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
import app.tinkerspark.freezertracker.update.UpdateViewModel
import kotlinx.coroutines.delay

private const val PREF_THEME = "theme"
private const val PREF_FREEZER = "freezer"
private const val PREF_SORT = "sort"
private const val PREF_OLD_LIMIT = "oldLimit"
private const val PREF_PAPER = "paper"

/** Keeps the current [Screen] across rotation and process recreation. */
private val ScreenSaver = Saver<Screen, String>(
    save = { it.toSavedString() },
    restore = { screenFromSavedString(it) }
)

/** A setting held as Compose state and written to the store whenever it changes. */
private class Saved<T>(
    private val settings: SettingsStore,
    private val key: String,
    read: (String?) -> T,
    private val write: (T) -> String
) {
    private var state by mutableStateOf(read(settings.getString(key)))
    var value: T
        get() = state
        set(new) {
            state = new
            settings.putString(key, write(new))
        }
}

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
    settings: SettingsStore,
    /** Null where the app does not check for updates (iOS). */
    updates: UpdateViewModel? = null
) {
    val theme = remember { Saved(settings, PREF_THEME, AppThemeId::fromSaved) { it.saved } }
    val sort = remember { Saved(settings, PREF_SORT, ItemSort::fromSaved) { it.saved } }
    val oldLimit = remember { Saved(settings, PREF_OLD_LIMIT, OldLimit::fromSaved) { it.saved } }
    val paper = remember { Saved(settings, PREF_PAPER, Paper::fromSaved) { it.saved } }

    // Both are done while composing, not in an effect, so the list never shows the wrong order or freezer first.
    remember { listViewModel.setSort(sort.value) }
    // Open the freezer that was open last time, and remember each change.
    remember { listViewModel.restore(settings.getString(PREF_FREEZER)?.toLongOrNull()) }
    val freezers by listViewModel.freezers.collectAsState()
    val currentFreezer by listViewModel.current.collectAsState()
    LaunchedEffect(currentFreezer?.id) {
        currentFreezer?.let { settings.putString(PREF_FREEZER, it.id.toString()) }
    }

    FreezerTrackerTheme(themeId = theme.value) {
        if (updates != null) {
            UpdateDialog(updates)
        }
        var currentScreen by rememberSaveable(stateSaver = ScreenSaver) {
            mutableStateOf<Screen>(Screen.List)
        }
        // System Back and each header arrow go to the screen's parent.
        val goBack = { currentScreen = currentScreen.parent }
        PlatformBackHandler(enabled = currentScreen !is Screen.List, onBack = goBack)
        // Checked every minute, so ages are right after the app sat open (or in the background) past midnight.
        val today by produceState(todayDayStart()) {
            while (true) {
                delay(60_000)
                value = todayDayStart()
            }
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
                        val selection by listViewModel.selection.collectAsState()
                        ItemListScreen(
                            freezers = freezers,
                            currentFreezerId = currentFreezer?.id,
                            onSelectFreezer = { listViewModel.select(it) },
                            onAddFreezer = { listViewModel.addFreezer(it) },
                            groupedItems = groupedItems,
                            today = today,
                            oldAfterDays = oldLimit.value.days,
                            onPlus = { listViewModel.plus(it) },
                            onMinus = { listViewModel.minus(it) },
                            selection = selection,
                            onStartSelecting = { listViewModel.startSelecting(it) },
                            onToggleSelected = { listViewModel.toggleSelected(it) },
                            onSelectAll = { listViewModel.selectAll() },
                            onStopSelecting = { listViewModel.stopSelecting() },
                            onDeleteSelected = { listViewModel.deleteSelected() },
                            onItemClick = { item -> currentScreen = Screen.Edit(item.id) },
                            onAdd = { currentScreen = Screen.Edit(null) },
                            onGenerateSheet = { currentScreen = Screen.Sheet },
                            onDictate = { currentScreen = Screen.Voice },
                            onSettings = { currentScreen = Screen.Settings }
                        )
                    }
                    is Screen.Edit -> {
                        val loaded = remember(screen.id) { mutableStateOf<ItemData?>(null) }
                        val freezerId = currentFreezer?.id
                        // Waits for the freezer (not there yet right after Android restarted the app), and loads
                        // only once so typed text is never overwritten.
                        LaunchedEffect(screen.id, freezerId) {
                            if (freezerId != null && loaded.value == null) {
                                loaded.value = editViewModel.load(screen.id, freezerId)
                            }
                        }
                        val current = loaded.value
                        if (current == null) {
                            Text(text = "Loading...", modifier = Modifier.statusBarsPadding())
                        } else {
                            val editing = remember(current) { mutableStateOf(current) }
                            EditItemScreen(
                                itemState = editing,
                                today = today,
                                onSave = { item ->
                                    editViewModel.save(item)
                                    currentScreen = Screen.List
                                },
                                onDelete = { item ->
                                    editViewModel.delete(item)
                                    currentScreen = Screen.List
                                },
                                onCancel = goBack
                            )
                        }
                    }
                    is Screen.Voice -> {
                        val groupedItems by listViewModel.items.collectAsState()
                        val freezerId = currentFreezer?.id
                        if (freezerId == null) {
                            Text(text = "Loading...", modifier = Modifier.statusBarsPadding())
                        } else {
                            VoiceScreen(
                                items = groupedItems.values.flatten(),
                                onAdd = { voiceViewModel.add(it, freezerId) },
                                onBack = goBack
                            )
                        }
                    }
                    is Screen.Sheet -> {
                        SheetScreen(
                            viewModel = sheetViewModel,
                            openFreezerId = currentFreezer?.id,
                            paper = paper.value,
                            onPaper = { paper.value = it },
                            onBack = goBack
                        )
                    }
                    is Screen.Backup -> {
                        BackupScreen(
                            repository = repository,
                            onBack = goBack
                        )
                    }
                    is Screen.Settings -> {
                        SettingsScreen(
                            selected = theme.value,
                            onSelect = { theme.value = it },
                            sort = sort.value,
                            onSort = {
                                sort.value = it
                                listViewModel.setSort(it)
                            },
                            oldLimit = oldLimit.value,
                            onOldLimit = { oldLimit.value = it },
                            onFreezers = { currentScreen = Screen.Freezers },
                            onBackup = { currentScreen = Screen.Backup },
                            onAbout = { currentScreen = Screen.About },
                            onBack = goBack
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
                            onBack = goBack
                        )
                    }
                    is Screen.About -> {
                        val allItems by listViewModel.allItems.collectAsState()
                        AboutScreen(
                            dishes = allItems.size,
                            portions = allItems.sumOf { it.quantity },
                            updates = updates,
                            onBack = goBack
                        )
                    }
                }
            }
        }
    }
}
