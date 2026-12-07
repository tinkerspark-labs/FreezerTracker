package app.tinkerspark.freezertracker.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tinkerspark.freezertracker.data.Category
import app.tinkerspark.freezertracker.data.ItemData
import app.tinkerspark.freezertracker.data.ItemRepository
import app.tinkerspark.freezertracker.data.groupForList
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel for the list screen: items grouped by category (see [groupForList]) plus
 * plus/minus operations (done in the database, so quick taps are never lost).
 */
class ItemListViewModel(private val repository: ItemRepository) : ViewModel() {
    val items: StateFlow<Map<Category, List<ItemData>>> = repository.items
        .map { list -> groupForList(list) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyMap()
        )

    fun plus(item: ItemData) {
        viewModelScope.launch { repository.increment(item.id) }
    }

    fun minus(item: ItemData) {
        viewModelScope.launch { repository.decrement(item.id) }
    }
}
