package app.tinkerspark.freezertracker.platform

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import app.tinkerspark.freezertracker.update.AvailableUpdate
import app.tinkerspark.freezertracker.update.UpdateInstaller
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Downloads a release's APK to the cache and installs it with Android's PackageInstaller. */
class AndroidUpdateInstaller(
    private val context: Context,
    private val resultReceiver: Class<out BroadcastReceiver>
) : UpdateInstaller {
    private val folder get() = File(context.cacheDir, "updates")
    private fun apk(update: AvailableUpdate) = File(folder, "FreezerTracker-${update.version}.apk")

    override suspend fun download(update: AvailableUpdate, onProgress: (percent: Int) -> Unit) = withContext(Dispatchers.IO) {
        val file = apk(update)
        if (isNewer(file)) return@withContext
        folder.deleteRecursively()
        if (!folder.mkdirs()) throw IOException("The phone could not make room for the download.")
        val part = File(folder, file.name + ".part")
        val connection = URL(update.downloadUrl).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("User-Agent", "FreezerTracker")
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) throw IOException("The download failed: GitHub answered $code.")
            val total = connection.contentLengthLong
            var done = 0L
            var shown = 0
            connection.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        val percent = if (total > 0) (done * 100 / total).toInt() else 0
                        if (percent != shown) {
                            shown = percent
                            onProgress(percent)
                        }
                    }
                }
            }
            if (total > 0 && done != total) throw IOException("The download was cut short. Try again.")
        } finally {
            connection.disconnect()
        }
        if (!part.renameTo(file) || !isNewer(file)) {
            folder.deleteRecursively()
            throw IOException("The downloaded file is not a newer version of this app.")
        }
    }

    /** True for an APK of this app with a higher version code. The phone checks the signature when it installs. */
    private fun isNewer(file: File): Boolean {
        if (!file.isFile) return false
        val manager = context.packageManager
        val found = manager.getPackageArchiveInfo(file.path, 0) ?: return false
        return found.packageName == context.packageName && code(found) > code(manager.getPackageInfo(context.packageName, 0))
    }

    @Suppress("DEPRECATION")
    private fun code(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()

    override fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    override fun askToAllowInstalls() {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    override suspend fun install(update: AvailableUpdate) = withContext(Dispatchers.IO) {
        val file = apk(update)
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            setInstallReason(PackageManager.INSTALL_REASON_USER)
        }
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                file.inputStream().use { input ->
                    session.openWrite("app.apk", 0, file.length()).use { output ->
                        input.copyTo(output)
                        session.fsync(output)
                    }
                }
                // Mutable: the system adds the result to the intent.
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
                val result = PendingIntent.getBroadcast(context, id, Intent(context, resultReceiver), flags)
                session.commit(result.intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }

    override fun cleanUp() {
        folder.listFiles()?.filterNot { isNewer(it) }?.forEach { it.delete() }
        // Sessions left over from abandoned attempts. Only done while nothing is being installed.
        val installer = context.packageManager.packageInstaller
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
    }
}
