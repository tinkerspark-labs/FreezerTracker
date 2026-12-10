package app.tinkerspark.freezertracker.data

/** Pure model of one freezer (no Room types), used by the UI. */
data class FreezerData(val id: Long, val name: String, val sortOrder: Int)

fun FreezerEntity.toData(): FreezerData = FreezerData(id = id, name = name, sortOrder = sortOrder)

/** Rules for freezer names and for choosing which freezer is open. Pure, so it is unit tested. */
object FreezerNames {
    const val MAX_LENGTH = 30

    /** The name as it will be saved: trimmed, with runs of spaces made single. */
    fun clean(raw: String): String = raw.trim().split(Regex("\\s+")).joinToString(" ")

    /** Why [raw] cannot be used as a freezer name next to [others] (names of the other freezers), or null if it can. */
    fun problem(raw: String, others: List<String>): String? {
        val name = clean(raw)
        return when {
            name.isEmpty() -> "Give the freezer a name."
            name.length > MAX_LENGTH -> "Keep the name to $MAX_LENGTH letters or fewer."
            others.any { it.equals(name, ignoreCase = true) } -> "You already have a freezer with that name."
            else -> null
        }
    }

    /** The freezer to show: the remembered one if it still exists, otherwise the first. Null when there are none. */
    fun current(freezers: List<FreezerData>, savedId: Long?): FreezerData? =
        freezers.firstOrNull { it.id == savedId } ?: freezers.firstOrNull()
}

/** A freezer's name with its dishes: one freezer's share of a backup file. */
data class FreezerWithItems(val name: String, val items: List<ItemData>)
