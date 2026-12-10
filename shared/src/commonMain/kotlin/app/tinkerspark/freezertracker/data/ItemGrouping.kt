package app.tinkerspark.freezertracker.data

/**
 * Groups items by category in enum order (Meals, Soups, Meat & Roasts, Desserts), items sorted by [sort]:
 * by name (case-insensitive, then id), or by date frozen with dishes that have no date last, then by name. Empty categories are left out.
 * Pure Kotlin, no Android imports.
 */
fun groupForList(items: List<ItemData>, sort: ItemSort = ItemSort.NAME): Map<Category, List<ItemData>> =
    Category.entries
        .associateWith { category ->
            items.filter { it.category == category }.sortedWith(comparatorFor(sort))
        }
        .filterValues { it.isNotEmpty() }

private fun comparatorFor(sort: ItemSort): Comparator<ItemData> {
    val byName = compareBy<ItemData>({ it.name.lowercase() }, { it.id })
    return when (sort) {
        ItemSort.NAME -> byName
        ItemSort.OLDEST -> compareBy<ItemData> { it.frozenAt == null }.thenBy { it.frozenAt }.then(byName)
        ItemSort.NEWEST -> compareBy<ItemData> { it.frozenAt == null }.thenByDescending { it.frozenAt }.then(byName)
    }
}
