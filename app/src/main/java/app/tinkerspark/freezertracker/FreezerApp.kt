package app.tinkerspark.freezertracker

import android.app.Application
import app.tinkerspark.freezertracker.data.AppContainer

/**
 * Application subclass that creates the DI container for the app.
 */
class FreezerApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
