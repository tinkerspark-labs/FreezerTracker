package app.tinkerspark.freezertracker.platform

import app.tinkerspark.freezertracker.update.AvailableUpdate
import app.tinkerspark.freezertracker.update.githubRelease
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private const val LATEST_RELEASE_API = "https://api.github.com/repos/tinkerspark-labs/FreezerTracker/releases/latest"

/**
 * The app's only use of the internet: one anonymous read of the public repository's latest release. The request
 * carries no version, id or token; GitHub sees the phone's address and the name "FreezerTracker".
 */
class GitHubUpdateSource : UpdateSource {
    override suspend fun latestRelease(): AvailableUpdate? = withContext(Dispatchers.IO) {
        val connection = URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("User-Agent", "FreezerTracker")
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK -> githubRelease(connection.inputStream.bufferedReader().use { it.readText() })
                HttpURLConnection.HTTP_NOT_FOUND -> null
                else -> throw IOException("GitHub answered $code")
            }
        } finally {
            connection.disconnect()
        }
    }
}
