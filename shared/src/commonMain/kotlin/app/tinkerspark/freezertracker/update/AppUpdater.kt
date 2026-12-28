package app.tinkerspark.freezertracker.update

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.tinkerspark.freezertracker.platform.SettingsStore
import app.tinkerspark.freezertracker.platform.UpdateSource
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.cancellation.CancellationException

/** Automatic checks, on open or in the background, are at least this far apart. A tap on Check is not held back. */
const val UPDATE_CHECK_GAP_MS = 6 * 60 * 60 * 1000L

private const val PREF_AUTO = "updateAuto"
private const val PREF_OLD_WEEKLY = "updateWeekly" // the switch in 1.2.4 and earlier; "off" is still honoured
private const val PREF_BACKGROUND = "updateBackground"
private const val PREF_LAST_CHECK = "updateLastCheck"
private const val PREF_LAST_TRY = "updateLastTry" // counts failures too, unlike the "Last checked" time
private const val PREF_SKIPPED = "updateSkipVersion"
private const val PREF_FOUND = "updateFound" // "version link", so the offer outlives the app without asking again

/** GitHub answered, but not with the file; [message] is shown to the person. */
class UpdateRefused(message: String) : Exception(message)

/** Where the updater has got to. */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data object NoRelease : UpdateState
    data class Available(val update: AvailableUpdate) : UpdateState

    /** [byUser] is false for a quiet download ahead of time, which shows no progress dialog. */
    data class Downloading(val update: AvailableUpdate, val percent: Int, val byUser: Boolean) : UpdateState

    /** Downloaded, waiting for a tap or for permission to install. */
    data class Ready(val update: AvailableUpdate, val needsPermission: Boolean) : UpdateState
    data class Installing(val update: AvailableUpdate) : UpdateState
    data class Failed(val message: String, val update: AvailableUpdate?, val byUser: Boolean) : UpdateState
}

/**
 * Finds, downloads and installs newer releases. One per app, so the screens, the background job and the install result
 * all see the same state. Nothing is installed unless [install] is called, which only a tap does.
 */
class AppUpdater(
    private val source: UpdateSource,
    private val installer: UpdateInstaller,
    private val settings: SettingsStore,
    val installed: String,
    private val now: () -> Long
) {
    private val mutex = Mutex()

    var state by mutableStateOf<UpdateState>(savedOffer() ?: UpdateState.Idle)
        private set

    /** True while the app is on screen. */
    var visible = false
        private set

    /** When a check last got an answer, or null if never. */
    var lastChecked by mutableStateOf(settings.getString(PREF_LAST_CHECK)?.toLongOrNull())
        private set

    /** The update last handed to the phone, so a late result can still name it. */
    private var handedOver: AvailableUpdate? = null

    /** The version put off until the app is next opened. */
    private var later by mutableStateOf<String?>(null)
    private var skipped by mutableStateOf(settings.getString(PREF_SKIPPED))

    private var autoState by mutableStateOf(
        (settings.getString(PREF_AUTO) ?: settings.getString(PREF_OLD_WEEKLY)) != "off"
    )
    var auto: Boolean
        get() = autoState
        set(on) {
            autoState = on
            settings.putString(PREF_AUTO, if (on) "on" else "off")
        }

    private var backgroundState by mutableStateOf(settings.getString(PREF_BACKGROUND) == "on")
    var downloadInBackground: Boolean
        get() = backgroundState
        set(on) {
            backgroundState = on
            settings.putString(PREF_BACKGROUND, if (on) "on" else "off")
        }

    /** The newer version an earlier check found, unless automatic checks are off. */
    private fun savedOffer(): UpdateState.Available? {
        if ((settings.getString(PREF_AUTO) ?: settings.getString(PREF_OLD_WEEKLY)) == "off") return null
        val (version, link) = settings.getString(PREF_FOUND)?.split(' ', limit = 2)?.takeIf { it.size == 2 } ?: return null
        return if (isNewerVersion(version, installed)) UpdateState.Available(AvailableUpdate(version, link)) else null
    }

    fun shouldOffer(update: AvailableUpdate) = update.version != later && update.version != skipped
    fun putOff(update: AvailableUpdate) = update.version == later

    fun postpone(update: AvailableUpdate) {
        later = update.version
    }

    fun skip(update: AvailableUpdate) {
        skipped = update.version
        settings.putString(PREF_SKIPPED, update.version)
    }

    /** The app came to the front. */
    suspend fun onForeground() {
        visible = true
        // A failure already dismissed, or one nobody asked for, must not pop up again on every return.
        (state as? UpdateState.Failed)?.let {
            if (!it.byUser || it.update == null || it.update.version == later) state = savedOffer() ?: UpdateState.Idle
        }
        later = null
        // Coming back with no result means the confirm screen was left; offer it again.
        (state as? UpdateState.Installing)?.let { state = UpdateState.Ready(it.update, needsPermission = false) }
        val current = state
        if (current is UpdateState.Ready && current.needsPermission && installer.canInstall()) {
            state = current.copy(needsPermission = false)
        }
        check(manual = false)
    }

    fun onBackground() {
        visible = false
    }

    /**
     * An automatic check does nothing within [UPDATE_CHECK_GAP_MS] of the last attempt, or when switched off. When it
     * fails or finds nothing published, it changes nothing on screen.
     */
    suspend fun check(manual: Boolean) = mutex.withLock {
        val before = state
        if (before is UpdateState.Installing) return@withLock
        if (!manual) {
            val last = settings.getString(PREF_LAST_TRY)?.toLongOrNull()
            if (!auto || (last != null && now() - last in 0 until UPDATE_CHECK_GAP_MS)) return@withLock
        }
        settings.putString(PREF_LAST_TRY, now().toString())
        state = UpdateState.Checking
        val latest = try {
            source.latestRelease()
        } catch (e: Exception) {
            state = before
            if (e is CancellationException) throw e
            val message = (e as? UpdateRefused)?.message ?: "Could not reach GitHub. Check your connection and try again."
            if (manual) state = UpdateState.Failed(message, null, true)
            return@withLock
        }
        lastChecked = now()
        settings.putString(PREF_LAST_CHECK, lastChecked.toString())
        if (latest == null) {
            state = if (manual) UpdateState.NoRelease else before
        } else if (!isNewerVersion(latest.version, installed)) {
            settings.putString(PREF_FOUND, "")
            installer.cleanUp()
            state = UpdateState.UpToDate
        } else {
            settings.putString(PREF_FOUND, "${latest.version} ${latest.downloadUrl}")
            if (downloadInBackground && !manual && latest.version != skipped) {
                if (download(latest, byUser = false)) state = UpdateState.Ready(latest, !installer.canInstall())
            } else state = UpdateState.Available(latest)
        }
    }

    /** The "Update now" tap: download, then ask the phone to install. */
    suspend fun install(update: AvailableUpdate) = mutex.withLock {
        if (state is UpdateState.Installing) return@withLock
        later = null
        if (!download(update, byUser = true)) return@withLock
        if (!installer.canInstall()) {
            state = UpdateState.Ready(update, needsPermission = true)
        } else if (!visible) {
            // Android will not show its confirm screen over another app.
            state = UpdateState.Ready(update, needsPermission = false)
        } else {
            handedOver = update
            state = UpdateState.Installing(update)
            try {
                installer.install(update)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                fail(e, update, byUser = true)
            }
        }
    }

    private suspend fun download(update: AvailableUpdate, byUser: Boolean): Boolean {
        state = UpdateState.Downloading(update, 0, byUser)
        return try {
            installer.download(update) { state = UpdateState.Downloading(update, it, byUser) }
            true
        } catch (e: Exception) {
            if (e is CancellationException) {
                state = UpdateState.Available(update)
                throw e
            }
            fail(e, update, byUser)
            false
        }
    }

    private fun fail(e: Exception, update: AvailableUpdate, byUser: Boolean) {
        state = UpdateState.Failed(e.message ?: "The update did not work.", update, byUser)
    }

    fun askToAllowInstalls() = installer.askToAllowInstalls()

    private val installing get() = (state as? UpdateState.Installing)?.update

    /** The phone wants to ask the person, but the app is not on screen. */
    fun installBlocked() {
        installCancelled()
    }

    fun installCancelled() {
        installing?.let { state = UpdateState.Ready(it, needsPermission = false) }
    }

    fun installFailed(message: String) {
        state = UpdateState.Failed(message, handedOver, byUser = true)
    }
}
