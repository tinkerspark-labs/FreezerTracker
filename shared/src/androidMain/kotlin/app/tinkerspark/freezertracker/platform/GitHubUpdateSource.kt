package app.tinkerspark.freezertracker.platform

import app.tinkerspark.freezertracker.update.AvailableUpdate
import app.tinkerspark.freezertracker.update.RELEASES_PAGE
import app.tinkerspark.freezertracker.update.UpdateRefused
import app.tinkerspark.freezertracker.update.latestJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

// A plain release download, not api.github.com, whose 60 requests an hour are shared by everything at one address.
private const val LATEST_JSON = "$RELEASES_PAGE/latest/download/latest.json"

/**
 * The app's only use of the internet: an anonymous read of latest.json from the public repository's latest release, and the download of its APK (AndroidUpdateInstaller). The request
 * carries no version, id or token; GitHub sees the phone's address and the name "FreezerTracker".
 */
class GitHubUpdateSource : UpdateSource {
    override suspend fun latestRelease(): AvailableUpdate? = withContext(Dispatchers.IO) {
        val connection = URL(LATEST_JSON).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("User-Agent", "FreezerTracker")
            when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK -> latestJson(connection.inputStream.bufferedReader().use { it.readText() })
                HttpURLConnection.HTTP_NOT_FOUND -> null
                HttpURLConnection.HTTP_FORBIDDEN, 429 ->
                    throw UpdateRefused("GitHub is not taking more requests from this network just now. Try again in an hour.")
                else -> throw UpdateRefused("GitHub answered $code. Try again later.")
            }
        } finally {
            connection.disconnect()
        }
    }
}
