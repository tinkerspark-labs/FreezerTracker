package app.tinkerspark.freezertracker.sheet

import app.tinkerspark.freezertracker.data.Category
import app.tinkerspark.freezertracker.data.ItemData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetPlacementTest {
    private val spec = SheetSpec()

    private fun item(id: Long, name: String, category: Category, q: Int) =
        ItemData(id = id, name = name, category = category, quantity = q, updatedAt = 0L)

    private fun placedOf(plan: SheetPlan, id: Long) = plan.items.first { it.item.id == id }

    @Test
    fun emptyListGivesEmptyPlan() {
        val plan = SheetPlacement.plan(emptyList())
        assertTrue(plan.items.isEmpty() && plan.banners.isEmpty() && plan.omitted.isEmpty())
    }

    @Test
    fun zeroQuantityLeftOffAndNoBanner() {
        val plan = SheetPlacement.plan(listOf(item(1, "Empty", Category.MEALS, 0)))
        assertTrue(plan.items.isEmpty())
        assertTrue(plan.banners.isEmpty())
        assertTrue(plan.omitted.isEmpty())
    }

    @Test
    fun emptyCategoryGetsNoBanner() {
        val plan = SheetPlacement.plan(listOf(item(1, "Stew", Category.MEALS, 1)))
        assertEquals(listOf(Category.MEALS), plan.banners.map { it.category })
    }

    @Test
    fun quantityOneAndSixCountDownToOne() {
        val plan = SheetPlacement.plan(
            listOf(item(1, "One", Category.MEALS, 1), item(2, "Six", Category.MEALS, 6))
        )
        assertEquals(listOf(1), placedOf(plan, 1).bubbles.map { it.number })
        assertEquals(listOf(6, 5, 4, 3, 2, 1), placedOf(plan, 2).bubbles.map { it.number })
    }

    @Test
    fun quantityFourteenWrapsTenThenFour() {
        val plan = SheetPlacement.plan(listOf(item(1, "Big", Category.MEALS, 14)))
        val bubbles = placedOf(plan, 1).bubbles
        assertEquals(14, bubbles.size)
        val firstRowY = bubbles[0].y
        assertTrue(bubbles.take(10).all { it.y == firstRowY })
        assertTrue(bubbles.drop(10).all { it.y == firstRowY + spec.rowPitch })
        assertEquals(bubbles[0].x, bubbles[10].x, 0.001f)
        assertEquals(14, bubbles.first().number)
        assertEquals(1, bubbles.last().number)
    }

    @Test
    fun quantityTenIsOneRowWithNoBlankRowAfter() {
        val plan = SheetPlacement.plan(
            listOf(item(1, "Ten", Category.MEALS, 10), item(2, "Zed", Category.MEALS, 1))
        )
        val ten = placedOf(plan, 1)
        val zed = placedOf(plan, 2)
        assertEquals(1, ten.bubbles.map { it.y }.distinct().size)
        // next item starts exactly one item-height later: name + 1 row + itemGap
        assertEquals(
            ten.nameBaselineY + spec.nameHeight + spec.rowPitch + spec.itemGap,
            zed.nameBaselineY,
            0.001f
        )
    }

    @Test
    fun sortedByNameIgnoringCaseWithinCategory() {
        val plan = SheetPlacement.plan(
            listOf(
                item(1, "zucchini", Category.MEALS, 1),
                item(2, "Apple", Category.MEALS, 1),
                item(3, "banana", Category.MEALS, 1)
            )
        )
        assertEquals(listOf("Apple", "banana", "zucchini"), plan.items.map { it.item.name })
    }

    @Test
    fun columnsAndCategoryOrder() {
        val rightX = spec.margin + spec.columnWidth + spec.gutter
        val plan = SheetPlacement.plan(
            listOf(
                item(1, "Cake", Category.DESSERTS, 1),
                item(2, "Stew", Category.MEALS, 1),
                item(3, "Leek", Category.SOUPS, 1),
                item(4, "Roast", Category.MEAT_ROASTS, 1)
            )
        )
        val banner = plan.banners.associateBy { it.category }
        assertEquals(spec.margin, banner.getValue(Category.MEALS).x, 0.001f)
        assertEquals(spec.margin, banner.getValue(Category.DESSERTS).x, 0.001f)
        assertEquals(rightX, banner.getValue(Category.SOUPS).x, 0.001f)
        assertEquals(rightX, banner.getValue(Category.MEAT_ROASTS).x, 0.001f)
        assertTrue(banner.getValue(Category.MEALS).y < banner.getValue(Category.DESSERTS).y)
        assertTrue(banner.getValue(Category.SOUPS).y < banner.getValue(Category.MEAT_ROASTS).y)
    }

    @Test
    fun smallListIsOnePage() {
        val plan = SheetPlacement.plan(listOf(item(1, "Stew", Category.MEALS, 3)))
        assertEquals(1, plan.pages.size)
        assertTrue(SheetPlacement.plan(emptyList()).pages.size == 1)
    }

    @Test
    fun overflowContinuesOnASecondPageAndNothingIsDropped() {
        // 40 single-bubble Meals items cannot fit in one column.
        val items = (1..40).map { item(it.toLong(), "Item %02d".format(it), Category.MEALS, 1) }
        val plan = SheetPlacement.plan(items)
        assertTrue(plan.pages.size >= 2)
        assertTrue(plan.omitted.isEmpty())
        assertEquals(40, plan.items.size)
        // every placed bubble on every page stays above the bottom margin
        for (page in plan.pages) {
            assertTrue(page.items.flatMap { it.bubbles }.all { it.y + spec.bubbleDiameter <= spec.contentBottom })
        }
        // order is kept: everything on page 1 sorts before everything on page 2
        val firstPage = plan.pages[0].items.map { it.item.name }
        val secondPage = plan.pages[1].items.map { it.item.name }
        assertTrue(firstPage.max() < secondPage.min())
    }

    @Test
    fun secondPageRepeatsTheBannerAsContinued() {
        val items = (1..40).map { item(it.toLong(), "Item %02d".format(it), Category.MEALS, 1) }
        val plan = SheetPlacement.plan(items)
        val firstBanner = plan.pages[0].banners.first()
        val secondBanner = plan.pages[1].banners.first()
        assertEquals(Category.MEALS, secondBanner.category)
        assertTrue(!firstBanner.continued)
        assertTrue(secondBanner.continued)
        assertEquals(spec.contentTop, secondBanner.y, 0.001f)
    }

    @Test
    fun theOtherColumnStaysOnPageOneWhenItFits() {
        val items = (1..40).map { item(it.toLong(), "Item %02d".format(it), Category.MEALS, 1) } +
            item(100, "Leek", Category.SOUPS, 2)
        val plan = SheetPlacement.plan(items)
        assertTrue(plan.pages[0].items.any { it.item.id == 100L })
        assertTrue(plan.pages.drop(1).none { page -> page.items.any { it.item.id == 100L } })
    }

    @Test
    fun oneHugeItemIsOmittedNotDrawnOffPage() {
        val plan = SheetPlacement.plan(listOf(item(1, "Huge", Category.MEALS, 500)))
        assertTrue(plan.items.isEmpty())
        assertEquals(1, plan.omitted.size)
        assertTrue(plan.banners.isEmpty())
        assertEquals(1, plan.pages.size)
    }

    @Test
    fun everythingStaysInsideTheColumnWidth() {
        val rightX = spec.margin + spec.columnWidth + spec.gutter
        val plan = SheetPlacement.plan(
            listOf(item(1, "Soup", Category.SOUPS, 10), item(2, "Stew", Category.MEALS, 10))
        )
        for (placedItem in plan.items) {
            val colX = placedItem.nameX
            assertTrue(colX == spec.margin || colX == rightX)
            assertTrue(placedItem.bubbles.all { it.x + spec.bubbleDiameter <= colX + spec.columnWidth })
        }
    }
}