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
    private fun json(tag: String, url: String = "$RELEASES_PAGE/download/$tag/FreezerTracker.apk") =
        """{"tag_name": "$tag", "body": "say \"tag_name\": \"v9\"", "assets": [{"browser_download_url": "$url"}]}"""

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

    @Test
    fun theLinkIsOurApkOrTheReleasesPage() {
        assertEquals("1.3.0", githubRelease(json("v1.3.0")).version)
        assertEquals("$RELEASES_PAGE/download/v1.3.0/FreezerTracker.apk", githubRelease(json("v1.3.0")).downloadUrl)
        assertEquals(RELEASES_PAGE, githubRelease(json("v1.3.0", "https://example.com/bad.apk")).downloadUrl)
    }

    @Test
    fun aMissingReleaseAndAFailureAreToldApart() = runBlocking {
        val settings = Settings()
        assertEquals(UpdateResult.NoRelease, UpdateChecker(Source { null }, settings) { 0 }.check("1.2"))
        assertEquals(UpdateResult.Failed, UpdateChecker(Source { error("offline") }, settings) { 0 }.check("1.2"))
        assertEquals(UpdateResult.Failed, UpdateChecker(Source { githubRelease("<html>") }, settings) { 0 }.check("1.2"))
        assertEquals(UpdateResult.UpToDate, UpdateChecker(Source { release("1.2.0") }, settings) { 0 }.check("1.2"))
    }

    @Test
    fun onOpenItAsksOnceAWeekAndRetriesAfterAFailure() = runBlocking {
        var now = 1000L
        val source = Source { error("offline") }
        val checker = UpdateChecker(source, Settings()) { now }
        assertNull(checker.checkOnOpen("1.2"))
        source.answer = { release("1.3.0") }
        assertEquals("1.3.0", checker.checkOnOpen("1.2")?.version)
        assertNull(checker.checkOnOpen("1.2"))
        assertEquals(2, source.calls)
        now += UPDATE_CHECK_EVERY_MS
        assertEquals("1.3.0", checker.checkOnOpen("1.2")?.version)
    }

    @Test
    fun laterAndTheSwitchKeepItQuiet() = runBlocking {
        var now = 1000L
        val source = Source { release("1.3.0") }
        val checker = UpdateChecker(source, Settings()) { now }
        checker.later(checker.checkOnOpen("1.2")!!)
        now += UPDATE_CHECK_EVERY_MS
        assertNull(checker.checkOnOpen("1.2"))
        assertTrue(checker.check("1.2") is UpdateResult.Available)
        source.answer = { release("1.4.0") }
        now += UPDATE_CHECK_EVERY_MS
        assertEquals("1.4.0", checker.checkOnOpen("1.2")?.version)
        checker.weekly = false
        now += UPDATE_CHECK_EVERY_MS
        val before = source.calls
        assertNull(checker.checkOnOpen("1.2"))
        assertEquals(before, source.calls)
    }
}
