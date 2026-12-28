package app.tinkerspark.freezertracker.voice

import app.tinkerspark.freezertracker.data.ItemData
import app.tinkerspark.freezertracker.data.MAX_NAME_LENGTH
import app.tinkerspark.freezertracker.data.MAX_QUANTITY

/** One dish ready to add: what was heard, and the dish already on the list with the same name, if any. */
data class PlannedRow(val entry: ParsedEntry, val existing: ItemData?)

/**
 * Matches dictated dishes to the existing list and works out what to save.
 */
object VoicePlan {
    /** Lower-case letters and digits only, with a trailing plural "s" removed, so "Lentil soups" matches "lentil soup". */
    fun key(name: String): String {
        val letters = name.lowercase().filter { it.isLetterOrDigit() }
        return if (letters.length > 3 && letters.endsWith("s") && !letters.endsWith("ss")) letters.dropLast(1) else letters
    }

    /** Joins dishes that were said twice, then pairs each with the matching dish already in [items]. */
    fun plan(entries: List<ParsedEntry>, items: List<ItemData>): List<PlannedRow> {
        val merged = LinkedHashMap<String, ParsedEntry>()
        for (e in entries) {
            val k = key(e.name)
            val old = merged[k]
            merged[k] = if (old == null) e else old.copy(
                quantity = (old.quantity + e.quantity).coerceAtMost(9999),
                quantityHeard = old.quantityHeard || e.quantityHeard
            )
        }
        return merged.map { (k, e) -> PlannedRow(e, items.firstOrNull { key(it.name) == k }) }
    }

    /**
     * The items to write: an existing dish gets the heard number added to its count, a new dish is created.
     * Rows with a quantity of 0 are skipped.
     */
    fun writes(rows: List<PlannedRow>, now: Long, today: Long): List<ItemData> =
        rows.filter { it.entry.quantity > 0 }.map { row ->
            val existing = row.existing
            if (existing != null) {
                existing.copy(
                    quantity = (existing.quantity + row.entry.quantity).coerceAtMost(MAX_QUANTITY),
                    frozenAt = if (existing.quantity == 0) today else existing.frozenAt,
                    updatedAt = now
                )
            } else {
                ItemData(name = row.entry.name.take(MAX_NAME_LENGTH), category = row.entry.category, quantity = row.entry.quantity, updatedAt = now, frozenAt = today)
            }
        }
}
