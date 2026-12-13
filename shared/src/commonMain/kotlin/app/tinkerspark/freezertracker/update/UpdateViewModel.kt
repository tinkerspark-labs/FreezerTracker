package app.tinkerspark.freezertracker.update

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

/** Holds what the update check found, so it survives rotation. */
class UpdateViewModel(private val checker: UpdateChecker) : ViewModel() {
    var weekly by mutableStateOf(checker.weekly)
        private set
    var checking by mutableStateOf(false)
        private set

    /** The answer to the last press of the button. */
    var result by mutableStateOf<UpdateResult?>(null)
        private set

    /** An update found on opening the app, waiting to be shown. */
    var prompt by mutableStateOf<AvailableUpdate?>(null)
        private set

    fun onOpen(installed: String) {
        viewModelScope.launch { checker.checkOnOpen(installed)?.let { prompt = it } }
    }

    fun checkNow(installed: String) {
        if (checking) return
        checking = true
        viewModelScope.launch {
            result = checker.check(installed)
            checking = false
        }
    }

    fun switchWeekly(on: Boolean) {
        checker.weekly = on
        weekly = on
    }

    /** Closes the dialog, for Download as well as Later. */
    fun closePrompt() {
        prompt?.let { checker.later(it) }
        prompt = null
    }
}
