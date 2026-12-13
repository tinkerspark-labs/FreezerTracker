package app.tinkerspark.freezertracker.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemGroupingTest {
    private fun item(id: Long, name: String, category: Category, q: Int = 1) =
        ItemData(id = id, name = name, category = category, quantity = q, updatedAt = 0L)

    @Test
    fun categoriesAreInTheirFixedOrder() {
        val result = groupForList(
            listOf(
                item(1, "Cake", Category.DESSERTS),
                item(2, "Roast", Category.MEAT_ROASTS),
                item(3, "Stew", Category.MEALS),
                item(4, "Leek", Category.SOUPS)
            )
        )
        assertEquals(
            listOf(Category.MEALS, Category.SOUPS, Category.MEAT_ROASTS, Category.DESSERTS),
            result.keys.toList()
        )
    }

    @Test
    fun itemsSortedByNameIgnoringCase() {
        val result = groupForList(
            listOf(
                item(1, "zucchini bake", Category.MEALS),
                item(2, "Apple pie", Category.MEALS),
                item(3, "banana bread", Category.MEALS)
            )
        )
        assertEquals(listOf("Apple pie", "banana bread", "zucchini bake"), result[Category.MEALS]!!.map { it.name })
    }

    @Test
    fun emptyCategoriesLeftOutAndZeroQuantityStillListed() {
        val result = groupForList(listOf(item(1, "Empty tub", Category.SOUPS, q = 0)))
        assertEquals(listOf(Category.SOUPS), result.keys.toList())
        assertTrue(groupForList(emptyList()).isEmpty())
    }
}