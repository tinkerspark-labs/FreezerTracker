package app.tinkerspark.freezertracker.ui.about

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsNewTest {
    @Test
    fun thereIsAtLeastOneRelease() {
        assertTrue(RELEASE_NOTES.isNotEmpty())
    }

    @Test
    fun everyReleaseHasAVersionTitleAndItems() {
        for (release in RELEASE_NOTES) {
            assertTrue("version", release.version.isNotBlank())
            assertTrue("title", release.title.isNotBlank())
            assertTrue("items for ${release.version}", release.items.isNotEmpty())
            assertTrue("blank item in ${release.version}", release.items.none { it.isBlank() })
        }
    }

    @Test
    fun versionsAreUnique() {
        assertEquals(RELEASE_NOTES.size, RELEASE_NOTES.map { it.version }.toSet().size)
    }
}
