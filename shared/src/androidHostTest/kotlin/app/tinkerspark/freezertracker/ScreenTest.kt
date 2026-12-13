package app.tinkerspark.freezertracker

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenTest {
    private fun roundTrip(s: Screen) = screenFromSavedString(s.toSavedString())

    @Test
    fun everyScreenSurvivesARoundTrip() {
        assertEquals(Screen.List, roundTrip(Screen.List))
        assertEquals(Screen.Sheet, roundTrip(Screen.Sheet))
        assertEquals(Screen.Backup, roundTrip(Screen.Backup))
        assertEquals(Screen.Settings, roundTrip(Screen.Settings))
        assertEquals(Screen.About, roundTrip(Screen.About))
        assertEquals(Screen.Voice, roundTrip(Screen.Voice))
        assertEquals(Screen.Edit(null), roundTrip(Screen.Edit(null)))
        assertEquals(Screen.Edit(42L), roundTrip(Screen.Edit(42L)))
    }

    @Test
    fun backGoesToSettingsFromItsScreensAndToTheListOtherwise() {
        for (screen in listOf(Screen.About, Screen.Backup, Screen.Freezers)) assertEquals(Screen.Settings, screen.parent)
        for (screen in listOf(Screen.Settings, Screen.Sheet, Screen.Voice, Screen.Edit(3L))) assertEquals(Screen.List, screen.parent)
    }

    @Test
    fun garbageFallsBackToList() {
        assertEquals(Screen.List, screenFromSavedString("edit:abc"))
        assertEquals(Screen.List, screenFromSavedString(""))
        assertEquals(Screen.List, screenFromSavedString("nonsense"))
    }
}