package app.tinkerspark.freezertracker.sheet

import app.tinkerspark.freezertracker.data.ItemData

/**
 * What the app remembers about a saved sheet. It is stored in the PDF's file name, so no extra
 * database is needed. Pure Kotlin (no Android imports) so it can be unit tested.
 */
data class SheetFileInfo(
    val createdAtMillis: Long,
    val pages: Int,
    /** Fingerprint of the list the sheet was made from; see [sheetFingerprint]. */
    val fingerprint: String
)

object SheetFileName {
    private val pattern = Regex("""^freezer-sheet-(\d+)-(\d+)p-([0-9a-f]{8})\.pdf$""")

    /** `freezer-sheet-<millis>-<pages>p-<fingerprint>.pdf` */
    fun build(info: SheetFileInfo): String =
        "freezer-sheet-${info.createdAtMillis}-${info.pages}p-${info.fingerprint}.pdf"

    /** Reads the info back from a file name, or returns null if it is not one of ours. */
    fun parse(fileName: String): SheetFileInfo? {
        val match = pattern.matchEntire(fileName) ?: return null
        val millis = match.groupValues[1].toLongOrNull() ?: return null
        val pages = match.groupValues[2].toIntOrNull() ?: return null
        return SheetFileInfo(millis, pages, match.groupValues[3])
    }
}

/**
 * An 8-character fingerprint of everything that appears on the sheet: each item's category, name
 * and quantity, ignoring order, ids, timestamps and items with quantity 0. Two lists that would
 * print the same sheet have the same fingerprint, so comparing it tells us if a saved sheet is
 * out of date. (FNV-1a, 32 bit.)
 */
fun sheetFingerprint(items: List<ItemData>): String {
    val text = items
        .filter { it.quantity > 0 }
        .map { "${it.category.name}|${it.name}|${it.quantity}" }
        .sorted()
        .joinToString("\n")
    var hash = 0x811c9dc5.toInt()
    for (b in text.toByteArray(Charsets.UTF_8)) {
        hash = (hash xor (b.toInt() and 0xff)) * 16777619
    }
    return "%08x".format(hash)
}
