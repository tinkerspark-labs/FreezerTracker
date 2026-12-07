package app.tinkerspark.freezertracker.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class AppThemeIdTest {
    @Test
    fun farmhouseIsTheDefault() {
        assertEquals(AppThemeId.FARMHOUSE, AppThemeId.DEFAULT)
        assertEquals(AppThemeId.FARMHOUSE, AppThemeId.fromSaved(null))
        assertEquals(AppThemeId.FARMHOUSE, AppThemeId.fromSaved(""))
        assertEquals(AppThemeId.FARMHOUSE, AppThemeId.fromSaved("neon"))
    }

    @Test
    fun everyThemeSurvivesASaveAndLoad() {
        for (id in AppThemeId.entries) {
            assertEquals(id, AppThemeId.fromSaved(id.saved))
        }
    }

    @Test
    fun savedIdsAreUnique() {
        assertEquals(AppThemeId.entries.size, AppThemeId.entries.map { it.saved }.toSet().size)
    }
}
