package app.tinkerspark.freezertracker.ui.sheet

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tinkerspark.freezertracker.data.FreezerData
import app.tinkerspark.freezertracker.data.FreezerNames
import app.tinkerspark.freezertracker.data.ItemData
import app.tinkerspark.freezertracker.data.ItemRepository
import app.tinkerspark.freezertracker.platform.SheetStorageException
import app.tinkerspark.freezertracker.platform.SheetStore
import app.tinkerspark.freezertracker.sheet.SheetFileInfo
import app.tinkerspark.freezertracker.sheet.SheetFileName
import app.tinkerspark.freezertracker.sheet.SheetPlacement
import app.tinkerspark.freezertracker.sheet.SheetStyle
import app.tinkerspark.freezertracker.sheet.sheetFingerprint
import app.tinkerspark.freezertracker.util.todayDayStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Keeps the app's saved sheets: PDFs in the app's private sheets folder (see [SheetStore]). Each one is
 * named after when it was made, how many pages it has and a fingerprint of the list it was made from
 * (see [SheetFileName]), so the app can show which sheets are out of date without any database.
 */
class SheetViewModel(
    private val repository: ItemRepository,
    private val store: SheetStore,
    private val now: () -> Long
) : ViewModel() {

    /** A sheet on disk, by file name. `isStale` is true when the list has changed since it was made. */
    data class SavedSheet(val name: String, val info: SheetFileInfo, val isStale: Boolean)

    /** `omitted` are items too big for any page; `pageCount` is the number of pages written. */
    data class GenerationResult(val name: String, val omitted: List<ItemData>, val pageCount: Int)

    private val files = MutableStateFlow<List<Pair<String, SheetFileInfo>>>(emptyList())
    private val chosenId = MutableStateFlow<Long?>(null)

    /** Every freezer, in the order they are shown. */
    val freezers: StateFlow<List<FreezerData>> = repository.freezers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The freezer the screen is showing: the one picked, or the first if none was picked or it is gone. */
    val selected: StateFlow<FreezerData?> = combine(freezers, chosenId) { all, id -> FreezerNames.current(all, id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Picks which freezer's sheets are shown and made. */
    fun select(freezerId: Long?) {
        chosenId.value = freezerId
    }

    /** Saved sheets of the selected freezer, newest first, each marked stale or up to date against its live list. */
    val sheets: StateFlow<List<SavedSheet>> = combine(files, repository.items, selected) { saved, items, freezer ->
        if (freezer == null) emptyList() else {
            val mine = items.filter { it.freezerId == freezer.id }
            saved.filter { (_, info) -> info.freezerId == freezer.id }
                .map { (name, info) ->
                    SavedSheet(name, info, isStale = info.fingerprint != sheetFingerprint(mine, freezer.name, info.showDates))
                }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch { refresh() }
    }

    private suspend fun refresh() {
        val all = store.list()
        // Sheets from older versions of the app (and half-written temporary files) have a name we cannot
        // read, so they could never be listed or deleted. They are the app's own files, so tidy them away.
        all.filter { it.startsWith("freezer-sheet") && SheetFileName.parse(it) == null }
            .forEach { store.delete(it) }
        val known = all.mapNotNull { name -> SheetFileName.parse(name)?.let { name to it } }
        // A sheet for a freezer that has been deleted can never be shown again, so remove it too.
        val freezerIds = repository.freezers.first().map { it.id }.toSet()
        val (kept, orphans) = if (freezerIds.isEmpty()) known to emptyList() else known.partition { it.second.freezerId in freezerIds }
        orphans.forEach { store.delete(it.first) }
        files.value = kept.sortedByDescending { it.second.createdAtMillis }
    }

    /** A picture of page 1 of a saved sheet. */
    suspend fun thumbnail(name: String, widthPx: Int = 420): ImageBitmap? = store.thumbnail(name, widthPx)

    /** Makes a new sheet from the selected freezer's dishes in the look of [style] and saves it. Throws [SheetStorageException] if it cannot be written. */
    suspend fun generate(style: SheetStyle = SheetStyle.Farmhouse, showDates: Boolean = false): GenerationResult {
        val freezer = selected.value ?: repository.freezers.first().firstOrNull()
            ?: throw SheetStorageException("There is no freezer to make a sheet for.")
        val items = repository.items.first().filter { it.freezerId == freezer.id }
        val plan = SheetPlacement.plan(items)
        val pdfBytes = store.render(plan, style, freezer.name, if (showDates) todayDayStart() else null)
        val info = SheetFileInfo(
            createdAtMillis = now(),
            pages = plan.pages.size,
            fingerprint = sheetFingerprint(items, freezer.name, showDates),
            freezerId = freezer.id,
            showDates = showDates
        )
        val name = SheetFileName.build(info)
        store.save(name, pdfBytes)
        refresh()
        return GenerationResult(name = name, omitted = plan.omitted, pageCount = plan.pages.size)
    }

    /** Re-makes [sheet] from the current list: a fresh sheet is saved and the old one is removed. */
    suspend fun update(sheet: SavedSheet, style: SheetStyle = SheetStyle.Farmhouse, showDates: Boolean = sheet.info.showDates): GenerationResult {
        val result = generate(style, showDates)
        store.delete(sheet.name)
        refresh()
        return result
    }

    /** Removes [sheet] from the phone. */
    suspend fun delete(sheet: SavedSheet) {
        store.delete(sheet.name)
        refresh()
    }
}
