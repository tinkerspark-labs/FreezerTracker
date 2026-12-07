package app.tinkerspark.freezertracker.ui.voice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tinkerspark.freezertracker.data.ItemRepository
import app.tinkerspark.freezertracker.voice.PlannedRow
import app.tinkerspark.freezertracker.voice.VoicePlan
import kotlinx.coroutines.launch

/** Saves dictated dishes: new ones are added, ones already on the list get the heard number added. */
class VoiceViewModel(private val repository: ItemRepository) : ViewModel() {
    fun add(rows: List<PlannedRow>) {
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            for (item in VoicePlan.writes(rows, now)) {
                if (item.id != 0L) repository.update(item) else repository.add(item)
            }
        }
    }
}
