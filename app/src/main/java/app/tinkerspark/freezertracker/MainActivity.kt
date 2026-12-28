package app.tinkerspark.freezertracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.tinkerspark.freezertracker.platform.AndroidSettingsStore
import app.tinkerspark.freezertracker.platform.AndroidSheetStore
import app.tinkerspark.freezertracker.ui.edit.EditItemViewModel
import app.tinkerspark.freezertracker.ui.list.ItemListViewModel
import app.tinkerspark.freezertracker.ui.sheet.SheetViewModel
import app.tinkerspark.freezertracker.ui.voice.VoiceViewModel
import app.tinkerspark.freezertracker.update.UpdateViewModel

/** Android's door into the app: it makes the ViewModels and the phone-specific stores, then shows [FreezerTrackerApp]. */
class MainActivity : ComponentActivity() {
    // Null in a store build.
    private var updateViewModel: UpdateViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as FreezerApp).container
        val listViewModel: ItemListViewModel by viewModels {
            viewModelFactory { initializer { ItemListViewModel(appContainer.repository) } }
        }
        val editViewModel: EditItemViewModel by viewModels {
            viewModelFactory { initializer { EditItemViewModel(appContainer.repository) } }
        }
        val sheetViewModel: SheetViewModel by viewModels {
            viewModelFactory {
                initializer {
                    SheetViewModel(appContainer.repository, AndroidSheetStore(applicationContext)) { System.currentTimeMillis() }
                }
            }
        }
        val voiceViewModel: VoiceViewModel by viewModels {
            viewModelFactory { initializer { VoiceViewModel(appContainer.repository) } }
        }
        val settings = AndroidSettingsStore(getSharedPreferences(PREFS_NAME, MODE_PRIVATE))
        updateViewModel = (application as FreezerApp).updater?.let { updater ->
            val model: UpdateViewModel by viewModels { viewModelFactory { initializer { UpdateViewModel(updater) } } }
            model
        }

        setContent {
            FreezerTrackerApp(
                repository = appContainer.repository,
                listViewModel = listViewModel,
                editViewModel = editViewModel,
                sheetViewModel = sheetViewModel,
                voiceViewModel = voiceViewModel,
                settings = settings,
                updates = updateViewModel
            )
        }
    }

    override fun onStart() {
        super.onStart()
        // Already visible after a rotation, which is not "coming back to the app".
        updateViewModel?.let { if (!it.updater.visible) it.onForeground() }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) updateViewModel?.updater?.onBackground()
    }
}
