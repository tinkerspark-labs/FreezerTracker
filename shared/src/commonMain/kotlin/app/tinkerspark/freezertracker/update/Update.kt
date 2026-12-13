package app.tinkerspark.freezertracker.update

import app.tinkerspark.freezertracker.platform.SettingsStore
import app.tinkerspark.freezertracker.platform.UpdateSource
import kotlin.coroutines.cancellation.CancellationException

const val RELEASES_PAGE = "https://github.com/tinkerspark-labs/FreezerTracker/releases"

/** The check on opening the app runs at most this often. */
const val UPDATE_CHECK_EVERY_MS = 7L * 24 * 60 * 60 * 1000

private const val PREF_WEEKLY = "updateWeekly"
private const val PREF_LAST_CHECK = "updateLastCheck"
private const val PREF_SKIPPED = "updateSkipped"

/** A release newer than the installed app, and the link the Download button opens. */
data class AvailableUpdate(val version: String, val downloadUrl: String)

/** What a check found. */
sealed interface UpdateResult {
    data object UpToDate : UpdateResult
    data class Available(val update: AvailableUpdate) : UpdateResult
    data object NoRelease : UpdateResult
    data object Failed : UpdateResult
}

private fun versionParts(version: String): List<Int>? {
    val parts = version.split('.').map { it.toIntOrNull() ?: return null }
    return parts + List(maxOf(0, 3 - parts.size)) { 0 }
}

/** Compares numbers, so 1.10 is newer than 1.9 and 1.2.0 equals 1.2. A version it cannot read is never newer. */
fun isNewerVersion(candidate: String, installed: String): Boolean {
    val new = versionParts(candidate) ?: return false
    val old = versionParts(installed.substringBefore('-')) ?: return false
    return new.zip(old).firstOrNull { it.first != it.second }?.let { it.first > it.second } ?: false
}

private val TAG_NAME = Regex("\"tag_name\"\\s*:\\s*\"([^\"\\\\]*)\"")
private val APK_URL = Regex("\"browser_download_url\"\\s*:\\s*\"(${Regex.escape("$RELEASES_PAGE/download/")}[^\"\\\\]*\\.apk)\"")

/**
 * The update in GitHub's answer about the latest release, or null when it is not newer than [installed]. The link is
 * the release's APK when it is in our own releases, otherwise the releases page: nothing else in the answer is opened.
 */
fun updateFrom(json: String, installed: String): AvailableUpdate? {
    val tag = TAG_NAME.find(json)?.groupValues?.get(1) ?: throw IllegalArgumentException("Not a release")
    val version = tag.removePrefix("v")
    if (!isNewerVersion(version, installed)) return null
    return AvailableUpdate(version, APK_URL.find(json)?.groupValues?.get(1) ?: RELEASES_PAGE)
}

/** True when never checked, a week or more ago, or the clock went backwards. */
fun updateDue(lastCheck: Long?, now: Long): Boolean =
    lastCheck == null || now < lastCheck || now - lastCheck >= UPDATE_CHECK_EVERY_MS

/** Looks for a newer release: when asked, and once a week on opening the app unless that is switched off. */
class UpdateChecker(private val source: UpdateSource, private val settings: SettingsStore, private val now: () -> Long) {
    var weekly: Boolean
        get() = settings.getString(PREF_WEEKLY) != "off"
        set(on) = settings.putString(PREF_WEEKLY, if (on) "on" else "off")

    /** A failed check is not counted, so the next start tries again. */
    suspend fun check(installed: String): UpdateResult {
        val result = try {
            val json = source.latestRelease()
            if (json == null) UpdateResult.NoRelease
            else updateFrom(json, installed)?.let { UpdateResult.Available(it) } ?: UpdateResult.UpToDate
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            return UpdateResult.Failed
        }
        settings.putString(PREF_LAST_CHECK, now().toString())
        return result
    }

    /** The update to tell the person about on opening the app: nothing if not due, switched off, or already put off. */
    suspend fun checkOnOpen(installed: String): AvailableUpdate? {
        if (!weekly || !updateDue(settings.getString(PREF_LAST_CHECK)?.toLongOrNull(), now())) return null
        val found = (check(installed) as? UpdateResult.Available)?.update ?: return null
        return found.takeIf { it.version != settings.getString(PREF_SKIPPED) }
    }

    /** "Later": the weekly check stays quiet about this version. The button still reports it. */
    fun later(update: AvailableUpdate) = settings.putString(PREF_SKIPPED, update.version)
}
