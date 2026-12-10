package app.tinkerspark.freezertracker.data

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull

class FreezerNamesTest {
    private val others = listOf("Kitchen", "Garage")

    @Test
    fun cleanTrimsAndSingleSpaces() {
        assertEquals("Lake house", FreezerNames.clean("  Lake    house \n"))
        assertEquals("", FreezerNames.clean("   "))
    }

    @Test
    fun blankNamesAreRefused() {
        assertNotNull(FreezerNames.problem("", others))
        assertNotNull(FreezerNames.problem("   ", others))
    }

    @Test
    fun longNamesAreRefusedAtTheLimit() {
        assertNull(FreezerNames.problem("a".repeat(FreezerNames.MAX_LENGTH), others))
        assertNotNull(FreezerNames.problem("a".repeat(FreezerNames.MAX_LENGTH + 1), others))
    }

    @Test
    fun duplicatesAreRefusedIgnoringCaseAndSpaces() {
        assertNotNull(FreezerNames.problem("kitchen", others))
        assertNotNull(FreezerNames.problem("  GARAGE ", others))
        assertNull(FreezerNames.problem("Cabin", others))
    }

    @Test
    fun currentIsTheRememberedFreezerOtherwiseTheFirst() {
        val list = listOf(FreezerData(3, "A", 0), FreezerData(7, "B", 1))
        assertEquals(7L, FreezerNames.current(list, 7)?.id)
        assertEquals(3L, FreezerNames.current(list, 99)?.id)
        assertEquals(3L, FreezerNames.current(list, null)?.id)
        assertNull(FreezerNames.current(emptyList(), 1))
    }
}
