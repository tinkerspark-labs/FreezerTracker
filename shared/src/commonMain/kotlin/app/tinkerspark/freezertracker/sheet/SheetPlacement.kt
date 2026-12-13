package app.tinkerspark.freezertracker.sheet

import app.tinkerspark.freezertracker.data.Category
import app.tinkerspark.freezertracker.data.ItemData
import app.tinkerspark.freezertracker.data.groupForList
import kotlin.math.ceil

/** A category banner rectangle. `continued` is true when the category started on an earlier page. */
data class PlacedBanner(
    val category: Category,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val continued: Boolean = false
)

/** One circled number. (x, y) is the top-left corner of the bubble's square. */
data class PlacedBubble(val number: Int, val x: Float, val y: Float)

/** An item name (left edge x, text baseline y) and its bubbles. */
data class PlacedItem(val item: ItemData, val nameX: Float, val nameBaselineY: Float, val bubbles: List<PlacedBubble>)

/** Everything drawn on one page. */
data class SheetPage(val banners: List<PlacedBanner>, val items: List<PlacedItem>)

/**
 * Everything the renderer needs. There is always at least one page.
 * `omitted` holds only items too big to fit even on an empty page.
 */
data class SheetPlan(val pages: List<SheetPage>, val omitted: List<ItemData>) {
    /** All banners on all pages (convenience for tests and summaries). */
    val banners: List<PlacedBanner> get() = pages.flatMap { it.banners }

    /** All placed items on all pages (convenience for tests and summaries). */
    val items: List<PlacedItem> get() = pages.flatMap { it.items }
}

/**
 * Pure function that places the whole sheet.
 *
 * Rules:
 *  - quantity 0 items are left off; a category with no items gets no banner
 *  - left column: Meals then Desserts; right column: Soups then Meat & Roasts
 *  - items sorted by name (case-insensitive, then id)
 *  - bubbles count down from quantity to 1, [SheetSpec.bubblesPerRow] per row, extra rows wrap
 *  - when the next item does not fit above [SheetSpec.contentBottom], the column continues at the
 *    top of the next page (the category banner is drawn again, marked `continued`). Fonts never shrink.
 *  - an item that cannot fit even on an empty page is omitted and reported in `omitted`
 */
object SheetPlacement {
    private val leftCategories = listOf(Category.MEALS, Category.DESSERTS)
    private val rightCategories = listOf(Category.SOUPS, Category.MEAT_ROASTS)

    fun plan(items: List<ItemData>, spec: SheetSpec = SheetSpec()): SheetPlan {
        // Grouped and sorted by name, the same way as the list.
        val visible = groupForList(items.filter { it.quantity > 0 })
        val omitted = mutableListOf<ItemData>()
        val rightX = spec.margin + spec.columnWidth + spec.gutter
        val left = planColumn(leftCategories, spec.margin, visible, spec, omitted)
        val right = planColumn(rightCategories, rightX, visible, spec, omitted)
        val pageCount = maxOf(1, left.size, right.size)
        val pages = (0 until pageCount).map { index ->
            val l = left.getOrNull(index)
            val r = right.getOrNull(index)
            SheetPage(
                banners = l?.banners.orEmpty() + r?.banners.orEmpty(),
                items = l?.items.orEmpty() + r?.items.orEmpty()
            )
        }
        return SheetPlan(pages, omitted)
    }

    private fun planColumn(
        categories: List<Category>,
        columnX: Float,
        visible: Map<Category, List<ItemData>>,
        spec: SheetSpec,
        omitted: MutableList<ItemData>
    ): List<SheetPage> {
        val pages = mutableListOf<SheetPage>()
        var banners = mutableListOf<PlacedBanner>()
        var placed = mutableListOf<PlacedItem>()
        var y = spec.contentTop
        val bannerBlock = spec.bannerHeight + spec.bannerGap
        val emptyPageRoom = spec.contentBottom - spec.contentTop

        for (category in categories) {
            val inCategory = visible[category].orEmpty()
            var bannerOnThisPage = false
            var categoryHasItems = false
            for (item in inCategory) {
                val rows = ceil(item.quantity.toDouble() / spec.bubblesPerRow).toInt()
                val itemHeight = spec.nameHeight + rows * spec.rowPitch + spec.itemGap
                if (bannerBlock + itemHeight > emptyPageRoom) {
                    omitted.add(item)
                    continue
                }
                val needed = (if (bannerOnThisPage) 0f else bannerBlock) + itemHeight
                if (y + needed > spec.contentBottom) {
                    pages.add(SheetPage(banners, placed))
                    banners = mutableListOf()
                    placed = mutableListOf()
                    y = spec.contentTop
                    bannerOnThisPage = false
                }
                if (!bannerOnThisPage) {
                    banners.add(
                        PlacedBanner(category, columnX, y, spec.columnWidth, spec.bannerHeight, continued = categoryHasItems)
                    )
                    y += bannerBlock
                    bannerOnThisPage = true
                }
                val bubbleTop = y + spec.nameHeight
                val bubbles = (item.quantity downTo 1).mapIndexed { index, number ->
                    val row = index / spec.bubblesPerRow
                    val col = index % spec.bubblesPerRow
                    PlacedBubble(
                        number = number,
                        x = columnX + col * (spec.bubbleDiameter + spec.bubbleGap),
                        y = bubbleTop + row * spec.rowPitch
                    )
                }
                placed.add(PlacedItem(item, columnX, y + spec.nameBaseline, bubbles))
                y += itemHeight
                categoryHasItems = true
            }
            if (bannerOnThisPage) y += spec.categoryGap
        }
        pages.add(SheetPage(banners, placed))
        return pages
    }
}
