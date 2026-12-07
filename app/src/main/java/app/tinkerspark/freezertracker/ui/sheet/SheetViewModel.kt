package app.tinkerspark.freezertracker.ui.sheet

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tinkerspark.freezertracker.data.ItemData
import app.tinkerspark.freezertracker.data.ItemRepository
import app.tinkerspark.freezertracker.sheet.PdfSheetRenderer
import app.tinkerspark.freezertracker.sheet.SheetFileInfo
import app.tinkerspark.freezertracker.sheet.SheetFileName
import app.tinkerspark.freezertracker.sheet.SheetPlacement
import app.tinkerspark.freezertracker.sheet.sheetFingerprint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Keeps the app's saved sheets: PDFs under the app's private `sheets/` folder. Each one is named
 * after when it was made, how many pages it has and a fingerprint of the list it was made from
 * (see [SheetFileName]), so the app can show which sheets are out of date without any database.
 * Holds only the application context (never an Activity).
 */
class SheetViewModel(
    private val repository: ItemRepository,
    private val appContext: Context
) : ViewModel() {

    /** A sheet on disk. `isStale` is true when the list has changed since it was made. */
    data class SavedSheet(val file: File, val info: SheetFileInfo, val isStale: Boolean)

    /** `omitted` are items too big for any page; `pageCount` is the number of pages written. */
    data class GenerationResult(val file: File, val omitted: List<ItemData>, val pageCount: Int)

    private val files = MutableStateFlow<List<Pair<File, SheetFileInfo>>>(emptyList())

    /** Saved sheets, newest first, each marked stale or up to date against the live list. */
    val sheets: StateFlow<List<SavedSheet>> = combine(files, repository.items) { saved, items ->
        val current = sheetFingerprint(items)
        saved.map { (file, info) -> SavedSheet(file, info, isStale = info.fingerprint != current) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch { refresh() }
    }

    private fun sheetsDir(): File = File(appContext.filesDir, "sheets").also { it.mkdirs() }

    private suspend fun refresh() {
        files.value = withContext(Dispatchers.IO) {
            val all = sheetsDir().listFiles().orEmpty()
            // Sheets from older versions of the app have a name we cannot read, so they could never
            // be listed or deleted. They are the app's own files, so tidy them away.
            all.filter { it.name.startsWith("freezer-sheet") && SheetFileName.parse(it.name) == null }
                .forEach { it.delete() }
            all.mapNotNull { file -> SheetFileName.parse(file.name)?.let { file to it } }
                .sortedByDescending { it.second.createdAtMillis }
        }
    }

    /** Makes a new sheet from the current list and saves it. Throws IOException if it cannot be written. */
    suspend fun generate(): GenerationResult {
        val result = withContext(Dispatchers.IO) {
            val items = repository.items.first()
            val plan = SheetPlacement.plan(items)
            val pdfBytes = PdfSheetRenderer.render(plan)
            val info = SheetFileInfo(
                createdAtMillis = System.currentTimeMillis(),
                pages = plan.pages.size,
                fingerprint = sheetFingerprint(items)
            )
            val file = File(sheetsDir(), SheetFileName.build(info))
            // Write to a temporary name first, so a crash half way never leaves a broken sheet in the list.
            // (A leftover `.tmp` file starts with "freezer-sheet" and is tidied away by refresh().)
            val temp = File(file.parentFile, file.name + ".tmp")
            temp.writeBytes(pdfBytes)
            if (!temp.renameTo(file)) {
                temp.delete()
                throw IOException("Could not save the sheet")
            }
            GenerationResult(file = file, omitted = plan.omitted, pageCount = plan.pages.size)
        }
        refresh()
        return result
    }

    /** Re-makes [sheet] from the current list: a fresh sheet is saved and the old one is removed. */
    suspend fun update(sheet: SavedSheet): GenerationResult {
        val result = generate()
        withContext(Dispatchers.IO) { sheet.file.delete() }
        refresh()
        return result
    }

    /** Removes [sheet] from the phone. */
    suspend fun delete(sheet: SavedSheet) {
        withContext(Dispatchers.IO) { sheet.file.delete() }
        refresh()
    }
}
