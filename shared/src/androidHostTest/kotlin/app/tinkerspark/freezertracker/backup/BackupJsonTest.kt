package app.tinkerspark.freezertracker.backup

import app.tinkerspark.freezertracker.data.Category
import app.tinkerspark.freezertracker.data.FreezerWithItems
import app.tinkerspark.freezertracker.data.ItemData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for the hand-written JSON backup codec. */
class BackupJsonTest {
    private fun dish(id: Long, name: String, category: Category, quantity: Int, frozenAt: Long? = null): ItemData =
        ItemData(id = id, name = name, category = category, quantity = quantity, updatedAt = 1234L, frozenAt = frozenAt)

    private fun one(vararg items: ItemData) = listOf(FreezerWithItems("Freezer", items.toList()))

    private fun failsWith(text: String, contains: String) {
        try {
            BackupJson.decode(text)
            throw AssertionError("Expected a failure for: $text")
        } catch (e: IllegalArgumentException) {
            assertTrue("'${e.message}' should mention '$contains'", e.message!!.contains(contains))
        }
    }

    @Test
    fun byteOrderMarkAtTheStartIsIgnored() {
        val data = one(dish(1, "Apple", Category.MEALS, 5))
        assertEquals(data, BackupJson.decode("\uFEFF" + BackupJson.encode(data)))
    }

    @Test
    fun severalFreezersRoundTripWithDatesAndOrder() {
        val data = listOf(
            FreezerWithItems("Kitchen", listOf(
                dish(1, "Apple", Category.MEALS, 5, frozenAt = 86_400_000L * 20_000),
                dish(2, "Soup \"Special\"", Category.SOUPS, 2),
                dish(3, "Path\\to\\file", Category.DESSERTS, 0, frozenAt = -86_400_000L)
            )),
            FreezerWithItems("Garage", emptyList()),
            FreezerWithItems("Crème brûlée shed", listOf(dish(4, "Line1\nLine2\tTabbed", Category.MEAT_ROASTS, 1)))
        )
        assertEquals(data, BackupJson.decode(BackupJson.encode(data)))
    }

    @Test
    fun encodedFileHasTheVersionAndOmitsAMissingDate() {
        val json = BackupJson.encode(one(dish(1, "A", Category.MEALS, 1)))
        assertEquals(
            """{"version":2,"freezers":[{"name":"Freezer","items":[{"id":1,"name":"A","category":"MEALS","quantity":1,"updatedAt":1234}]}]}""",
            json
        )
    }

    @Test
    fun anOldBareListLoadsAsOneFreezerWithNoDates() {
        val old = """[{"id":1,"name":"A","category":"MEALS","quantity":4,"updatedAt":5},{"id":2,"name":"B","category":"SOUPS","quantity":0,"updatedAt":6}]"""
        val freezers = BackupJson.decode(old)
        assertEquals(1, freezers.size)
        assertEquals("Freezer", freezers.single().name)
        assertEquals(listOf("A", "B"), freezers.single().items.map { it.name })
        assertNull(freezers.single().items[0].frozenAt)
        assertTrue(BackupJson.decode("  [ ]  \n").single().items.isEmpty())
    }

    @Test
    fun aNullDateMeansNoDate() {
        val text = """{"version":2,"freezers":[{"name":"F","items":[{"id":1,"name":"A","category":"MEALS","quantity":1,"updatedAt":0,"frozenAt":null}]}]}"""
        assertNull(BackupJson.decode(text).single().items.single().frozenAt)
    }

    @Test
    fun freezerNamesAreCleaned() {
        val text = """{"version":2,"freezers":[{"name":"  Lake   house ","items":[]}]}"""
        assertEquals("Lake house", BackupJson.decode(text).single().name)
    }

    @Test
    fun aNewerOrUnknownVersionIsRefusedWithAClearMessage() {
        failsWith("""{"version":3,"freezers":[{"name":"F","items":[]}]}""", "newer version")
        failsWith("""{"version":1,"freezers":[{"name":"F","items":[]}]}""", "Unknown backup version")
        failsWith("""{"freezers":[{"name":"F","items":[]}]}""", "no version")
    }

    @Test
    fun noFreezersOrABlankNameIsRefused() {
        failsWith("""{"version":2,"freezers":[]}""", "no freezers")
        failsWith("""{"version":2}""", "no freezers")
        failsWith("""{"version":2,"freezers":[{"name":"   ","items":[]}]}""", "no name")
        failsWith("""{"version":2,"freezers":[{"name":"F"}]}""", "Missing")
    }

    @Test
    fun malformedInputIsRefused() {
        failsWith("""{"version":2,"freezers":[{"name":"F","items":[{"id":1,"name":"Bad\"""", "")
        failsWith("""[{"id":1,"name":"A","category":"MEALS","quantity":-1,"updatedAt":0}]""", "Quantity")
        failsWith("[] junk", "after the end")
        failsWith("""[{"id":1,"name":"A","category":"PIZZA","quantity":1,"updatedAt":0}]""", "Unknown category")
        failsWith("""{"version":2,"freezers":[],"extra":1}""", "Unexpected key")
        failsWith("hello", "Expected a list or an object")
        // An empty object is not an empty list: there is nothing to restore from it.
        failsWith("{}", "")
        failsWith("[{}]", "")
        failsWith("""[{"id":1,"name":"A","category":"MEALS","quantity":1,"updatedAt":0},]""", "")
    }

    @Test
    fun oversizedValuesAreCutDownNotRefused() {
        val long = "a".repeat(500)
        val text = "[{\"id\":1,\"name\":\"$long\",\"category\":\"MEALS\",\"quantity\":2000000000,\"updatedAt\":1}," +
            "{\"id\":2,\"name\":\"  \",\"category\":\"MEALS\",\"quantity\":1,\"updatedAt\":1}]"
        val (big, blank) = BackupJson.decode(text).single().items
        assertEquals(200, big.name.length)
        assertEquals(9999, big.quantity)
        assertEquals("Unnamed", blank.name)
    }
}
