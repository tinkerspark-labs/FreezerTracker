package app.tinkerspark.freezertracker.voice

import app.tinkerspark.freezertracker.data.Category
import app.tinkerspark.freezertracker.data.ItemData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoicePlanTest {
    private val stew = ItemData(id = 7, name = "Beef stew", category = Category.MEALS, quantity = 3, updatedAt = 1)

    @Test
    fun matchesExistingDishIgnoringCaseAndPlural() {
        val rows = VoicePlan.plan(VoiceParser.parse("2 beef stews"), listOf(stew))
        assertEquals(stew, rows.single().existing)
    }

    @Test
    fun existingGetsTheNumberAddedNewIsCreated() {
        val rows = VoicePlan.plan(VoiceParser.parse("2 beef stew and 14 butter chicken"), listOf(stew))
        val out = VoicePlan.writes(rows, now = 99, today = 0)
        assertEquals(7L, out[0].id); assertEquals(5, out[0].quantity); assertEquals(99L, out[0].updatedAt)
        assertEquals(0L, out[1].id); assertEquals("Butter chicken", out[1].name); assertEquals(14, out[1].quantity)
    }

    @Test
    fun sameDishSaidTwiceIsJoined() {
        val rows = VoicePlan.plan(VoiceParser.parse("2 lentil soup and 3 lentil soups"), emptyList())
        assertEquals(1, rows.size)
        assertEquals(5, rows[0].entry.quantity)
        assertNull(rows[0].existing)
    }

    @Test
    fun zeroQuantityIsSkipped() {
        assertEquals(0, VoicePlan.writes(VoicePlan.plan(VoiceParser.parse("0 chilli"), emptyList()), 1, 0).size)
    }

    @Test
    fun aDishRestockedFromZeroIsFrozenToday() {
        fun frozen(had: Int): Long? {
            val old = ItemData(id = 1, name = "Lentil soup", category = Category.SOUPS, quantity = had, updatedAt = 1, frozenAt = 5)
            return VoicePlan.writes(VoicePlan.plan(VoiceParser.parse("6 lentil soup"), listOf(old)), now = 9, today = 100).single().frozenAt
        }
        assertEquals(100L, frozen(0))
        assertEquals(5L, frozen(2))
    }

    @Test
    fun accentedNamesAreKept() {
        assertEquals("Crème brûlée", VoiceParser.parse("3 crème brûlée").single().name)
        assertEquals("Jalapeño soup", VoiceParser.parse("2 jalapeño soup").single().name)
    }
}
