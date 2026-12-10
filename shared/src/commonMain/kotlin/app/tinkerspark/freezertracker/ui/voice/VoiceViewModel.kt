package app.tinkerspark.freezertracker.ui.voice

import app.tinkerspark.freezertracker.util.currentTimeMillis
import app.tinkerspark.freezertracker.util.todayDayStart
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tinkerspark.freezertracker.data.ItemRepository
import app.tinkerspark.freezertracker.voice.PlannedRow
import app.tinkerspark.freezertracker.voice.VoicePlan
import kotlinx.coroutines.launch

/** Saves dictated dishes: new ones are added, ones already on the list get the heard number added. */
class VoiceViewModel(private val repository: ItemRepository) : ViewModel() {
    /** New dishes go into [freezerId]; dishes already on the list stay where they are. */
    fun add(rows: List<PlannedRow>, freezerId: Long) {
        val now = currentTimeMillis()
        val today = todayDayStart()
        viewModelScope.launch {
            for (item in VoicePlan.writes(rows, now)) {
                if (item.id != 0L) repository.update(item) else repository.add(item.copy(freezerId = freezerId, frozenAt = today))
            }
        }
    }
}
