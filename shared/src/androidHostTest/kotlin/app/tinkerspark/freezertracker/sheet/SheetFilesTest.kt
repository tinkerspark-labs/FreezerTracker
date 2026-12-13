package app.tinkerspark.freezertracker.sheet

import app.tinkerspark.freezertracker.data.Category
import app.tinkerspark.freezertracker.data.ItemData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetFilesTest {
    private fun item(id: Long, name: String, category: Category, q: Int, updatedAt: Long = 0L) =
        ItemData(id = id, name = name, category = category, quantity = q, updatedAt = updatedAt)

    private val base = listOf(
        item(1, "Chilli", Category.MEALS, 6),
        item(2, "Leek and Potato", Category.SOUPS, 1)
    )

    @Test
    fun fingerprintIsEightHexCharacters() {
        assertTrue(Regex("[0-9a-f]{8}").matches(sheetFingerprint(base)))
        assertTrue(Regex("[0-9a-f]{8}").matches(sheetFingerprint(emptyList())))
    }

    @Test
    fun fingerprintIgnoresOrderIdsAndTimestamps() {
        val shuffled = listOf(
            item(99, "Leek and Potato", Category.SOUPS, 1, updatedAt = 5L),
            item(98, "Chilli", Category.MEALS, 6, updatedAt = 7L)
        )
        assertEquals(sheetFingerprint(base), sheetFingerprint(shuffled))
    }

    @Test
    fun fingerprintIgnoresZeroQuantityItems() {
        val withEmpty = base + item(3, "Empty tub", Category.DESSERTS, 0)
        assertEquals(sheetFingerprint(base), sheetFingerprint(withEmpty))
    }

    @Test
    fun fingerprintChangesWhenTheSheetWouldChange() {
        val original = sheetFingerprint(base)
        // quantity changed
        assertNotEquals(original, sheetFingerprint(listOf(item(1, "Chilli", Category.MEALS, 5), base[1])))
        // renamed
        assertNotEquals(original, sheetFingerprint(listOf(item(1, "Chili", Category.MEALS, 6), base[1])))
        // moved to another category
        assertNotEquals(original, sheetFingerprint(listOf(item(1, "Chilli", Category.SOUPS, 6), base[1])))
        // an item added
        assertNotEquals(original, sheetFingerprint(base + item(3, "Pie", Category.DESSERTS, 2)))
        // an item deleted
        assertNotEquals(original, sheetFingerprint(listOf(base[0])))
        // an item run down to zero (it leaves the sheet)
        assertNotEquals(original, sheetFingerprint(listOf(base[0], item(2, "Leek and Potato", Category.SOUPS, 0))))
    }

    @Test
    fun fileNameRoundTrips() {
        val info = SheetFileInfo(createdAtMillis = 1795324600123L, pages = 2, fingerprint = sheetFingerprint(base))
        assertEquals(info, SheetFileName.parse(SheetFileName.build(info)))
    }

    @Test
    fun fileNameCarriesTheFreezer() {
        val info = SheetFileInfo(1795324600123L, 2, sheetFingerprint(base), freezerId = 7L)
        assertEquals("freezer-sheet-f7-1795324600123-2p-${info.fingerprint}.pdf", SheetFileName.build(info))
        assertEquals(info, SheetFileName.parse(SheetFileName.build(info)))
    }

    @Test
    fun oldFileNamesBelongToTheFirstFreezer() {
        val parsed = SheetFileName.parse("freezer-sheet-1795324600123-2p-0123abcd.pdf")
        assertEquals(1795324600123L, parsed?.createdAtMillis)
        assertEquals(2, parsed?.pages)
        assertEquals(1L, parsed?.freezerId)
    }

    @Test
    fun fingerprintChangesWhenTheFreezerIsRenamed() {
        assertNotEquals(sheetFingerprint(base, "Kitchen"), sheetFingerprint(base, "Garage"))
        assertNotEquals(sheetFingerprint(base), sheetFingerprint(base, "Kitchen"))
    }

    @Test
    fun titleUsesTheFreezerName() {
        assertEquals("Freezer Sheet", SheetTitle.text("Freezer", 1, 1))
        assertEquals("Freezer Sheet", SheetTitle.text("", 1, 1))
        assertEquals("Garage Sheet", SheetTitle.text("Garage", 1, 1))
        assertEquals("Garage Sheet  2 / 3", SheetTitle.text("  Garage ", 2, 3))
        assertEquals("Freezer Sheet  1 / 2", SheetTitle.text("Freezer", 1, 2))
    }

    @Test
    fun longNamesAreShortenedInTheTitle() {
        assertEquals("A very long freezer nam… Sheet", SheetTitle.text("A very long freezer name of thirty", 1, 1))
    }

    @Test
    fun fileNameRemembersPrintedDates() {
        val info = SheetFileInfo(1795324600123L, 1, "0123abcd", freezerId = 2L, showDates = true)
        assertEquals("freezer-sheet-f2-1795324600123-1p-0123abcd-d.pdf", SheetFileName.build(info))
        assertEquals(info, SheetFileName.parse(SheetFileName.build(info)))
        assertEquals(false, SheetFileName.parse("freezer-sheet-f2-1795324600123-1p-0123abcd.pdf")?.showDates)
    }

    @Test
    fun datesOnlyMatterToTheFingerprintWhenPrinted() {
        val dated = base.map { it.copy(frozenAt = 86_400_000L) }
        val redated = base.map { it.copy(frozenAt = 2 * 86_400_000L) }
        assertEquals(sheetFingerprint(dated), sheetFingerprint(redated))
        assertNotEquals(sheetFingerprint(dated, showDates = true), sheetFingerprint(redated, showDates = true))
        assertNotEquals(sheetFingerprint(base, showDates = true), sheetFingerprint(dated, showDates = true))
    }

    @Test
    fun parseRejectsNamesThatAreNotOurs() {
        assertNull(SheetFileName.parse("freezer-sheet.pdf"))
        assertNull(SheetFileName.parse("freezer-sheet-1795324600123.pdf"))
        assertNull(SheetFileName.parse("freezer-sheet-1-2p-XYZ12345.pdf"))
        assertNull(SheetFileName.parse("notes.txt"))
        assertNull(SheetFileName.parse(""))
    }
}
