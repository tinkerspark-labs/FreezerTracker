package app.tinkerspark.freezertracker.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tinkerspark.freezertracker.data.Category
import app.tinkerspark.freezertracker.data.FreezerData
import app.tinkerspark.freezertracker.data.FreezerNames
import app.tinkerspark.freezertracker.data.ItemData
import app.tinkerspark.freezertracker.data.ItemRepository
import app.tinkerspark.freezertracker.data.ItemSort
import app.tinkerspark.freezertracker.data.groupForList
import app.tinkerspark.freezertracker.util.todayDayStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel for the list screen: the freezers, which one is open, and its items grouped by category
 * (see [groupForList]) plus plus/minus operations (done in the database, so quick taps are never lost).
 */
class ItemListViewModel(private val repository: ItemRepository) : ViewModel() {
    private val whileSubscribed = SharingStarted.WhileSubscribed(5_000)
    private val chosenId = MutableStateFlow<Long?>(null)
    private val sort = MutableStateFlow(ItemSort.NAME)

    init {
        viewModelScope.launch { repository.ensureAtLeastOneFreezer() }
    }

    val freezers: StateFlow<List<FreezerData>> = repository.freezers
        .stateIn(viewModelScope, whileSubscribed, emptyList())

    /** The open freezer: the chosen one if it exists, otherwise the first. Null only while loading. */
    val current: StateFlow<FreezerData?> = combine(freezers, chosenId) { list, id -> FreezerNames.current(list, id) }
        .stateIn(viewModelScope, whileSubscribed, null)

    /** Every dish in every freezer (for counts on the Freezers and About screens). */
    val allItems: StateFlow<List<ItemData>> = repository.items
        .stateIn(viewModelScope, whileSubscribed, emptyList())

    /** The open freezer's dishes, grouped for the list. */
    val items: StateFlow<Map<Category, List<ItemData>>> = combine(allItems, current, sort) { list, freezer, order ->
        groupForList(list.filter { it.freezerId == freezer?.id }, order)
    }.stateIn(viewModelScope, whileSubscribed, emptyMap())

    /** Use the freezer remembered from last time, unless the user has already picked one. */
    fun restore(savedId: Long?) {
        if (chosenId.value == null) chosenId.value = savedId
    }

    fun setSort(order: ItemSort) {
        sort.value = order
    }

    fun select(id: Long) {
        chosenId.value = id
        _selection.value = null
    }

    private val _selection = MutableStateFlow<Set<Long>?>(null)

    /** Ids ticked for deleting, or null when the list is not in select mode. */
    val selection: StateFlow<Set<Long>?> = _selection

    fun startSelecting(first: ItemData? = null) {
        _selection.value = setOfNotNull(first?.id)
    }

    fun toggleSelected(item: ItemData) {
        val now = _selection.value ?: return
        _selection.value = if (item.id in now) now - item.id else now + item.id
    }

    fun selectAll() {
        _selection.value = items.value.values.flatten().map { it.id }.toSet()
    }

    fun stopSelecting() {
        _selection.value = null
    }

    fun deleteSelected() {
        val ids = _selection.value.orEmpty()
        _selection.value = null
        viewModelScope.launch { repository.deleteMany(ids) }
    }

    /** Add a freezer and open it. [name] is cleaned here; the screen has already checked it with [FreezerNames.problem]. */
    fun addFreezer(name: String) {
        _selection.value = null
        viewModelScope.launch { chosenId.value = repository.addFreezer(FreezerNames.clean(name)) }
    }

    fun renameFreezer(id: Long, name: String) {
        viewModelScope.launch { repository.renameFreezer(id, FreezerNames.clean(name)) }
    }

    fun deleteFreezer(id: Long) {
        viewModelScope.launch { repository.deleteFreezer(id) }
    }

    fun plus(item: ItemData) {
        viewModelScope.launch { repository.increment(item.id, todayDayStart()) }
    }

    fun minus(item: ItemData) {
        viewModelScope.launch { repository.decrement(item.id) }
    }
}
