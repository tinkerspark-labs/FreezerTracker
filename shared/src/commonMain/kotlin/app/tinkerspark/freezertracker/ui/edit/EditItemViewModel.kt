package app.tinkerspark.freezertracker.ui.edit

import app.tinkerspark.freezertracker.util.currentTimeMillis
import app.tinkerspark.freezertracker.util.todayDayStart
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tinkerspark.freezertracker.data.Category
import app.tinkerspark.freezertracker.data.ItemData
import app.tinkerspark.freezertracker.data.ItemRepository
import kotlinx.coroutines.launch

/**
 * ViewModel for the edit screen. Loads an item by id (or a blank one), saves
 * (insert when id == 0, otherwise update) and deletes.
 */
class EditItemViewModel(private val repository: ItemRepository) : ViewModel() {
    /** Load an item by id, or a blank item (in [freezerId]) when id is null or not found. */
    suspend fun load(id: Long?, freezerId: Long): ItemData {
        return if (id != null) repository.get(id) ?: blankItem(freezerId) else blankItem(freezerId)
    }

    fun save(item: ItemData) {
        viewModelScope.launch {
            if (item.id == 0L) repository.add(item) else repository.update(item)
        }
    }

    fun delete(item: ItemData) {
        viewModelScope.launch { repository.delete(item) }
    }

    private fun blankItem(freezerId: Long): ItemData = ItemData(
        id = 0,
        name = "",
        category = Category.MEALS,
        quantity = 0,
        updatedAt = currentTimeMillis(),
        freezerId = freezerId,
        frozenAt = todayDayStart()
    )
}
