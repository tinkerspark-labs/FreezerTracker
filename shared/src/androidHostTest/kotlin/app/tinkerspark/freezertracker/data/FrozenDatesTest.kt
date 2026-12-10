package app.tinkerspark.freezertracker.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrozenDatesTest {
    private val day = 86_400_000L

    /** Start of a UTC day, written as a date. */
    private fun date(y: Int, m: Int, d: Int): Long {
        // Days from 1970-01-01 (Howard Hinnant's days-from-civil), kept separate from the code under test.
        val yy = if (m <= 2) y - 1 else y
        val era = yy.floorDiv(400)
        val yoe = yy - era * 400
        val doy = (153 * (if (m > 2) m - 3 else m + 9) + 2) / 5 + d - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return (era * 146097L + doe - 719468) * day
    }

    @Test
    fun civilDatesAreRight() {
        assertEquals(Triple(1970, 1, 1), FrozenDates.civil(0))
        assertEquals(Triple(2000, 2, 29), FrozenDates.civil(date(2000, 2, 29) / day))
        assertEquals(Triple(2026, 12, 9), FrozenDates.civil(date(2026, 12, 9) / day))
        assertEquals(Triple(2024, 3, 1), FrozenDates.civil(date(2024, 3, 1) / day))
        assertEquals(Triple(1969, 12, 31), FrozenDates.civil(-1))
    }

    @Test
    fun dayStartUsesTheLocalDate() {
        val lateEveningUtc = date(2026, 12, 9) + 23 * 3_600_000L
        // In UTC it is still the 9th; 2 hours ahead (for example Europe in summer) it is already the 10th.
        assertEquals(date(2026, 12, 9), FrozenDates.dayStart(lateEveningUtc, 0))
        assertEquals(date(2026, 12, 10), FrozenDates.dayStart(lateEveningUtc, 2 * 3_600_000L))
        // 5 hours behind UTC, early in the UTC day: still the day before.
        assertEquals(date(2026, 12, 8), FrozenDates.dayStart(date(2026, 12, 9) + 3_600_000L, -5 * 3_600_000L))
    }

    @Test
    fun dateTextHidesTheYearOnlyForThisYear() {
        val today = date(2026, 12, 9)
        assertEquals("3 Nov", FrozenDates.dateText(date(2026, 11, 3), today))
        assertEquals("1 Jan", FrozenDates.dateText(date(2026, 1, 1), today))
        assertEquals("28 Dec 2025", FrozenDates.dateText(date(2025, 12, 28), today))
    }

    @Test
    fun ageTextBoundaries() {
        assertEquals("today", FrozenDates.ageText(0))
        assertEquals("1 day", FrozenDates.ageText(1))
        assertEquals("13 days", FrozenDates.ageText(13))
        assertEquals("2 wks", FrozenDates.ageText(14))
        assertEquals("8 wks", FrozenDates.ageText(59))
        assertEquals("2 mths", FrozenDates.ageText(60))
        assertEquals("6 mths", FrozenDates.ageText(180))
        assertEquals("24 mths", FrozenDates.ageText(729))
        assertEquals("2 yrs", FrozenDates.ageText(730))
    }

    @Test
    fun labelJoinsDateAndAgeAndSkipsAgeForTheFuture() {
        val today = date(2026, 12, 9)
        assertEquals("Frozen 3 Nov · 5 wks", FrozenDates.label(date(2026, 11, 3), today))
        assertEquals("Frozen 9 Dec · today", FrozenDates.label(today, today))
        assertEquals("Frozen 20 Dec", FrozenDates.label(date(2026, 12, 20), today))
    }

    @Test
    fun oldNeedsADateAndALimit() {
        val today = date(2026, 12, 9)
        assertTrue(FrozenDates.isOld(today - 180 * day, today, 180))
        assertFalse(FrozenDates.isOld(today - 179 * day, today, 180))
        assertFalse(FrozenDates.isOld(null, today, 180))
        assertFalse(FrozenDates.isOld(today - 999 * day, today, null))
    }

    @Test
    fun savedSettingsFallBackToTheDefaults() {
        assertEquals(ItemSort.NAME, ItemSort.fromSaved(null))
        assertEquals(ItemSort.OLDEST, ItemSort.fromSaved("oldest"))
        assertEquals(OldLimit.MONTHS_6, OldLimit.fromSaved("nonsense"))
        assertEquals(null, OldLimit.fromSaved("off").days)
    }

    private fun dish(id: Long, name: String, frozenAt: Long?) =
        ItemData(id = id, name = name, category = Category.MEALS, quantity = 1, updatedAt = 0, frozenAt = frozenAt)

    @Test
    fun sortingByDateKeepsDishesWithoutADateLast() {
        val list = listOf(dish(1, "B", null), dish(2, "A", 20L * day), dish(3, "C", 10L * day), dish(4, "D", 10L * day))
        fun names(sort: ItemSort) = groupForList(list, sort).values.single().map { it.name }
        assertEquals(listOf("A", "B", "C", "D"), names(ItemSort.NAME))
        assertEquals(listOf("C", "D", "A", "B"), names(ItemSort.OLDEST))
        assertEquals(listOf("A", "C", "D", "B"), names(ItemSort.NEWEST))
    }
}
