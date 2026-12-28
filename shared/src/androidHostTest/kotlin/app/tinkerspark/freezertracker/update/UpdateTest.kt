package app.tinkerspark.freezertracker.update

import app.tinkerspark.freezertracker.platform.SettingsStore
import app.tinkerspark.freezertracker.platform.UpdateSource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateTest {
    // The shape the release workflow writes.
    private fun json(url: String = "$RELEASES_PAGE/download/v1.3.0/FreezerTracker-1.3.0.apk") = """{
      "version": "1.3.0",
      "versionCode": 8,
      "apkUrl": "$url",
      "notes": "- say \\\"version\\\": \\\"9.9\\\"\\n- more\\n"
    }"""

    private class Settings : SettingsStore {
        private val values = mutableMapOf<String, String>()
        override fun getString(key: String) = values[key]
        override fun putString(key: String, value: String) { values[key] = value }
    }

    private fun release(version: String) = AvailableUpdate(version, "link")

    private class Source(var answer: () -> AvailableUpdate?) : UpdateSource {
        var calls = 0
        override suspend fun latestRelease(): AvailableUpdate? { calls++; return answer() }
    }

    @Test
    fun versionsCompareAsNumbers() {
        assertTrue(isNewerVersion("1.2.0", "1.1"))
        assertTrue(isNewerVersion("1.10.0", "1.9"))
        assertTrue(isNewerVersion("1.1.1", "1.1"))
        assertFalse(isNewerVersion("1.1.0", "1.1"))
        assertFalse(isNewerVersion("1.0.9", "1.1"))
        assertFalse(isNewerVersion("1.2.0-preview", "1.1"))
        assertFalse(isNewerVersion("latest", "1.1"))
    }

    private class Installer : UpdateInstaller {
        var allowed = true
        var failDownload = false
        var downloads = 0
        var installs = 0
        override suspend fun download(update: AvailableUpdate, onProgress: (Int) -> Unit) {
            downloads++
            if (failDownload) error("cut short")
        }
        override fun canInstall() = allowed
        override fun askToAllowInstalls() {}
        override suspend fun install(update: AvailableUpdate) { installs++ }
        override fun cleanUp() {}
    }

    private var now = 1_000L
    private val settings = Settings()
    private val installer = Installer()
    private val source = Source { release("1.3.0") }
    private fun updater() = AppUpdater(source, installer, settings, "1.2") { now }

    @Test
    fun onlyOurApkIsTaken() {
        assertEquals(
            AvailableUpdate("1.3.0", "$RELEASES_PAGE/download/v1.3.0/FreezerTracker-1.3.0.apk"), latestJson(json())
        )
        assertNull(latestJson(json("https://example.com/bad.apk")))
        assertNull(latestJson("<html>sign in to the network</html>"))
    }

    @Test
    fun aCheckTellsTheCasesApart() = runBlocking {
        val updater = updater()
        source.answer = { null }
        updater.check(manual = true)
        assertEquals(UpdateState.NoRelease, updater.state)
        source.answer = { release("1.2.0") }
        updater.check(manual = true)
        assertEquals(UpdateState.UpToDate, updater.state)
        source.answer = { error("offline") }
        updater.check(manual = false)
        assertEquals(UpdateState.UpToDate, updater.state)
        updater.check(manual = true)
        assertTrue(updater.state is UpdateState.Failed)
        assertEquals(0, installer.installs)
    }

    @Test
    fun automaticChecksAreSixHoursApartAcrossRestartsAndCountFailures() = runBlocking {
        source.answer = { error("offline") }
        updater().onForeground()
        updater().onForeground()
        updater().check(manual = false) // the background job
        assertEquals(1, source.calls)
        now += UPDATE_CHECK_GAP_MS - 1
        updater().onForeground()
        assertEquals(1, source.calls)
        now += 1
        updater().onForeground()
        assertEquals(2, source.calls)
        updater().check(manual = true)
        assertEquals(3, source.calls)
        now += UPDATE_CHECK_GAP_MS
        updater().apply { auto = false; onForeground() }
        assertEquals(3, source.calls)
        assertEquals(0, installer.downloads)
    }

    @Test
    fun theOfferOutlivesTheAppWithoutAskingAgain() = runBlocking {
        updater().onForeground()
        val restarted = updater()
        restarted.onForeground()
        assertEquals(UpdateState.Available(release("1.3.0")), restarted.state)
        assertEquals(1, source.calls)
        assertEquals(UpdateState.Idle, AppUpdater(source, installer, settings, "1.3") { now }.state)
    }

    @Test
    fun aReleaseWithoutTheFileIsQuiet() = runBlocking {
        val updater = updater()
        updater.onForeground()
        source.answer = { null }
        now += UPDATE_CHECK_GAP_MS
        updater.onForeground()
        assertEquals(UpdateState.Available(release("1.3.0")), updater.state)
        updater.check(manual = true)
        assertEquals(UpdateState.NoRelease, updater.state)
    }

    @Test
    fun aDismissedFailureDoesNotComeBack() = runBlocking {
        val updater = updater()
        updater.onForeground()
        installer.failDownload = true
        updater.install(release("1.3.0"))
        updater.postpone(release("1.3.0"))
        updater.onForeground()
        assertEquals(UpdateState.Available(release("1.3.0")), updater.state)
    }

    @Test
    fun laterLastsUntilNextOpenedAndSkipLasts() = runBlocking {
        val updater = updater()
        val found = release("1.3.0")
        updater.postpone(found)
        assertFalse(updater.shouldOffer(found))
        updater.onForeground()
        assertTrue(updater.shouldOffer(found))
        updater.skip(found)
        assertFalse(updater().shouldOffer(found))
        assertTrue(updater().shouldOffer(release("1.4.0")))
    }

    @Test
    fun theOldSwitchStaysOff() {
        settings.putString("updateWeekly", "off")
        assertFalse(updater().auto)
    }

    @Test
    fun backgroundDownloadNeverInstalls() = runBlocking {
        val updater = updater()
        updater.downloadInBackground = true
        updater.check(manual = false)
        assertEquals(UpdateState.Ready(release("1.3.0"), false), updater.state)
        assertEquals(1, installer.downloads)
        assertEquals(0, installer.installs)
    }

    @Test
    fun updateNowWaitsForPermissionThenInstalls() = runBlocking {
        val updater = updater()
        updater.onForeground()
        installer.allowed = false
        updater.install(release("1.3.0"))
        assertEquals(UpdateState.Ready(release("1.3.0"), true), updater.state)
        installer.allowed = true
        updater.onForeground() // back from the permission screen, within the gap
        assertEquals(UpdateState.Ready(release("1.3.0"), false), updater.state)
        updater.install(release("1.3.0"))
        assertEquals(UpdateState.Installing(release("1.3.0")), updater.state)
        updater.installCancelled()
        assertEquals(UpdateState.Ready(release("1.3.0"), false), updater.state)
        assertEquals(1, installer.installs)
    }

    @Test
    fun anInstallAskedForInTheBackgroundIsOfferedAgain() = runBlocking {
        val updater = updater()
        updater.onForeground()
        updater.onBackground()
        updater.install(release("1.3.0"))
        assertEquals(0, installer.installs)
        updater.onForeground()
        assertEquals(UpdateState.Ready(release("1.3.0"), false), updater.state)
    }

    @Test
    fun leavingTheConfirmScreenDoesNotLeaveItStuck() = runBlocking {
        val updater = updater()
        updater.onForeground()
        updater.install(release("1.3.0"))
        updater.onBackground()
        updater.onForeground()
        assertEquals(UpdateState.Ready(release("1.3.0"), false), updater.state)
        updater.installFailed("late")
        assertEquals(UpdateState.Failed("late", release("1.3.0"), true), updater.state)
    }

    @Test
    fun aBadDownloadIsReportedAndNotInstalled() = runBlocking {
        val updater = updater()
        updater.onForeground()
        installer.failDownload = true
        updater.install(release("1.3.0"))
        assertEquals(UpdateState.Failed("cut short", release("1.3.0"), true), updater.state)
        assertEquals(0, installer.installs)
    }
}
