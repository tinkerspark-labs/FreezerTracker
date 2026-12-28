package app.tinkerspark.freezertracker

import android.app.Application
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import app.tinkerspark.freezertracker.data.AppContainer
import app.tinkerspark.freezertracker.platform.AndroidSettingsStore
import app.tinkerspark.freezertracker.platform.AndroidUpdateInstaller
import app.tinkerspark.freezertracker.platform.GitHubUpdateSource
import app.tinkerspark.freezertracker.platform.canCheckForUpdates
import app.tinkerspark.freezertracker.update.AppUpdater

internal const val PREFS_NAME = "settings"

private const val UPDATE_JOB_ID = 1
private const val UPDATE_JOB_EVERY_MS = 12L * 60 * 60 * 1000

/**
 * Application subclass that creates the DI container for the app.
 */
class FreezerApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    private val installer by lazy { AndroidUpdateInstaller(this, InstallResultReceiver::class.java) }

    /** Null in a store build: a store updates the app itself, and Google Play forbids doing it any other way. */
    val updater: AppUpdater? by lazy {
        if (!canCheckForUpdates(this)) return@lazy null
        val settings = AndroidSettingsStore(getSharedPreferences(PREFS_NAME, MODE_PRIVATE))
        val installed = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        AppUpdater(GitHubUpdateSource(), installer, settings, installed) { System.currentTimeMillis() }
    }

    override fun onCreate() {
        super.onCreate()
        if (updater == null) return
        installer.cleanUp()
        val jobs = getSystemService(JobScheduler::class.java)
        // Scheduling again would restart the 12 hours; only an old job that allowed mobile data is replaced.
        @Suppress("DEPRECATION")
        val network = jobs.getPendingJob(UPDATE_JOB_ID)?.networkType
        if (network != JobInfo.NETWORK_TYPE_UNMETERED) {
            jobs.schedule(
                JobInfo.Builder(UPDATE_JOB_ID, ComponentName(this, UpdateJobService::class.java))
                    .setPeriodic(UPDATE_JOB_EVERY_MS)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED)
                    .setPersisted(true)
                    .build()
            )
        }
    }
}
