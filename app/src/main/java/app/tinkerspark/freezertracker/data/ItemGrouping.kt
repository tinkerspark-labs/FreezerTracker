package app.tinkerspark.freezertracker.data

/**
 * Groups items by category in enum order (Meals, Soups, Meat & Roasts, Desserts),
 * items sorted by name (case-insensitive, then id). Empty categories are left out.
 * Pure Kotlin, no Android imports.
 */
fun groupForList(items: List<ItemData>): Map<Category, List<ItemData>> =
    Category.entries
        .associateWith { category ->
            items.filter { it.category == category }
                .sortedWith(compareBy({ it.name.lowercase() }, { it.id }))
        }
        .filterValues { it.isNotEmpty() }