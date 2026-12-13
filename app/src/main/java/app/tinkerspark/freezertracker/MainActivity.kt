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
import app.tinkerspark.freezertracker.platform.GitHubUpdateSource
import app.tinkerspark.freezertracker.platform.canCheckForUpdates
import app.tinkerspark.freezertracker.ui.edit.EditItemViewModel
import app.tinkerspark.freezertracker.ui.list.ItemListViewModel
import app.tinkerspark.freezertracker.ui.sheet.SheetViewModel
import app.tinkerspark.freezertracker.ui.voice.VoiceViewModel
import app.tinkerspark.freezertracker.update.UpdateChecker
import app.tinkerspark.freezertracker.update.UpdateViewModel

private const val PREFS_NAME = "settings"

/** Android's door into the app: it makes the ViewModels and the phone-specific stores, then shows [FreezerTrackerApp]. */
class MainActivity : ComponentActivity() {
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
        val updateViewModel: UpdateViewModel by viewModels {
            viewModelFactory {
                initializer { UpdateViewModel(UpdateChecker(GitHubUpdateSource(), settings) { System.currentTimeMillis() }) }
            }
        }

        setContent {
            FreezerTrackerApp(
                repository = appContainer.repository,
                listViewModel = listViewModel,
                editViewModel = editViewModel,
                sheetViewModel = sheetViewModel,
                voiceViewModel = voiceViewModel,
                settings = settings,
                // A store updates the app itself, and Google Play does not allow a link to an outside download.
                updates = if (canCheckForUpdates(this)) updateViewModel else null
            )
        }
    }
}
