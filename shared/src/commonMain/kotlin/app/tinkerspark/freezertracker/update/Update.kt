package app.tinkerspark.freezertracker.update

const val RELEASES_PAGE = "https://github.com/tinkerspark-labs/FreezerTracker/releases"

/** A published version, and the link to its APK. */
data class AvailableUpdate(val version: String, val downloadUrl: String)

/** Downloading and installing an APK on this phone. */
interface UpdateInstaller {
    /** Fetches the APK, or reuses a good copy, and checks it. Throws with a message to show. */
    suspend fun download(update: AvailableUpdate, onProgress: (percent: Int) -> Unit)

    /** False until the person allows this app to install apps. */
    fun canInstall(): Boolean
    fun askToAllowInstalls()

    /** Hands the downloaded APK to the phone. The result arrives later, through [AppUpdater]. */
    suspend fun install(update: AvailableUpdate)

    /** Deletes downloaded files that are no longer newer than this app. */
    fun cleanUp()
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

private fun field(json: String, name: String) =
    Regex("\"$name\"\\s*:\\s*\"([^\"\\\\ ]*)\"").find(json)?.groupValues?.get(1)

/**
 * Reads the latest.json that the release workflow attaches to every release, or null when it is not one: nothing outside
 * our own releases is ever downloaded.
 */
fun latestJson(json: String): AvailableUpdate? {
    val version = field(json, "version") ?: return null
    val apk = field(json, "apkUrl") ?: return null
    if (!apk.startsWith("$RELEASES_PAGE/download/") || !apk.endsWith(".apk")) return null
    return AvailableUpdate(version, apk)
}
