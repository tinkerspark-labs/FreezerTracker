package app.tinkerspark.freezertracker.backup

import app.tinkerspark.freezertracker.data.Category
import app.tinkerspark.freezertracker.data.ItemData
import org.junit.Test
import org.junit.Assert.*

/**
 * Unit tests for the hand‑written JSON backup codec.
 */
class BackupJsonTest {
    private fun makeItem(id: Long, name: String, category: Category, quantity: Int): ItemData =
        ItemData(id = id, name = name, category = category, quantity = quantity, updatedAt = System.currentTimeMillis())

    @Test
    fun byteOrderMarkAtTheStartIsIgnored() {
        val items = listOf(makeItem(1, "Apple", Category.MEALS, 5))
        assertEquals(items, BackupJson.decode("\uFEFF" + BackupJson.encode(items)))
    }

    @Test
    fun roundTrip() {
        val items = listOf(
            makeItem(1, "Apple", Category.MEALS, 5),
            makeItem(2, "Soup \"Special\"", Category.SOUPS, 2),
            makeItem(3, "Path\\to\\file", Category.DESSERTS, 0)
        )
        val json = BackupJson.encode(items)
        val decoded = BackupJson.decode(json)
        // Items with quantity 0 are still present in the JSON – the codec does not filter them.
        assertEquals(items, decoded)
    }

    @Test
    fun emptyList() {
        val json = BackupJson.encode(emptyList<ItemData>())
        assertEquals("[]", json)
        val decoded = BackupJson.decode(json)
        assertTrue(decoded.isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun malformedInputThrows() {
        // Missing closing bracket.
        val bad = "[{\"id\":1,\"name\":\"Bad\""
        BackupJson.decode(bad)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeQuantityRejected() {
        BackupJson.decode("""[{"id":1,"name":"A","category":"MEALS","quantity":-1,"updatedAt":0}]""")
    }

    @Test(expected = IllegalArgumentException::class)
    fun trailingContentRejected() {
        BackupJson.decode("[] junk")
    }

    @Test(expected = IllegalArgumentException::class)
    fun unknownCategoryRejected() {
        BackupJson.decode("""[{"id":1,"name":"A","category":"PIZZA","quantity":1,"updatedAt":0}]""")
    }

    @Test
    fun whitespaceAroundListAccepted() {
        assertTrue(BackupJson.decode("  [ ]  \n").isEmpty())
    }

    @Test
    fun awkwardNamesRoundTrip() {
        val items = listOf(
            makeItem(1, "Crème brûlée", Category.DESSERTS, 2),
            makeItem(2, "Line1\nLine2\tTabbed", Category.MEALS, 1),
            makeItem(3, "Ctrl\u0001char", Category.SOUPS, 3)
        )
        assertEquals(items, BackupJson.decode(BackupJson.encode(items)))
    }
}
