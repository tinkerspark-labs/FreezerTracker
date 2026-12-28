package app.tinkerspark.freezertracker.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

/** Runs the screens' requests to the [updater], so a rotation does not cancel a download. */
class UpdateViewModel(val updater: AppUpdater) : ViewModel() {
    fun onForeground() {
        viewModelScope.launch { updater.onForeground() }
    }

    fun checkNow() {
        viewModelScope.launch { updater.check(manual = true) }
    }

    fun install(update: AvailableUpdate) {
        viewModelScope.launch { updater.install(update) }
    }
}
