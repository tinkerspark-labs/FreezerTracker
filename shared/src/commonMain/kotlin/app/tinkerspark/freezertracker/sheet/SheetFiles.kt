package app.tinkerspark.freezertracker.sheet

import app.tinkerspark.freezertracker.data.DEFAULT_FREEZER_ID
import app.tinkerspark.freezertracker.data.ItemData

/**
 * What the app remembers about a saved sheet. It is stored in the PDF's file name, so no extra
 * database is needed.
 */
data class SheetFileInfo(
    val createdAtMillis: Long,
    val pages: Int,
    /** Fingerprint of the list the sheet was made from; see [sheetFingerprint]. */
    val fingerprint: String,
    /** The freezer the sheet was made for. Sheets made before freezers existed belong to the first one. */
    val freezerId: Long = DEFAULT_FREEZER_ID,
    /** True when the sheet prints each dish's date frozen. */
    val showDates: Boolean = false
)

object SheetFileName {
    // Files without the freezer part (`f<id>-`) come from before there could be several; they belong to the first one.
    private val pattern = Regex("""^freezer-sheet-(?:f(\d+)-)?(\d+)-(\d+)p-([0-9a-f]{8})(-d)?\.pdf$""")

    /** `freezer-sheet-f<freezerId>-<millis>-<pages>p-<fingerprint>[-d].pdf` (`-d`: dates printed) */
    fun build(info: SheetFileInfo): String =
        "freezer-sheet-f${info.freezerId}-${info.createdAtMillis}-${info.pages}p-${info.fingerprint}" +
            (if (info.showDates) "-d" else "") + ".pdf"

    /** Reads the info back from a file name, or returns null if it is not one of ours. */
    fun parse(fileName: String): SheetFileInfo? {
        val match = pattern.matchEntire(fileName) ?: return null
        val freezerId = match.groupValues[1].ifEmpty { null }?.let { it.toLongOrNull() ?: return null } ?: DEFAULT_FREEZER_ID
        val millis = match.groupValues[2].toLongOrNull() ?: return null
        val pages = match.groupValues[3].toIntOrNull() ?: return null
        return SheetFileInfo(millis, pages, match.groupValues[4], freezerId, showDates = match.groupValues[5].isNotEmpty())
    }
}

/** The title printed at the top of each page. The default freezer name keeps the old "Freezer Sheet". */
object SheetTitle {
    private const val MAX_NAME = 24

    fun text(freezerName: String, page: Int, pageCount: Int): String {
        val name = freezerName.trim()
        val shown = if (name.length > MAX_NAME) name.take(MAX_NAME - 1).trimEnd() + "…" else name
        val base = if (shown.isEmpty() || shown == "Freezer") "Freezer Sheet" else "$shown Sheet"
        return if (pageCount > 1) "$base  $page / $pageCount" else base
    }
}

/**
 * An 8-character fingerprint of everything that appears on the sheet: each item's category, name
 * and quantity, ignoring order, ids, timestamps and items with quantity 0. Two lists that would
 * print the same sheet have the same fingerprint, so comparing it tells us if a saved sheet is
 * out of date. (FNV-1a, 32 bit.)
 */
fun sheetFingerprint(items: List<ItemData>, freezerName: String = "", showDates: Boolean = false): String {
    val lines = items
        .filter { it.quantity > 0 }
        .map { "${it.category.name}|${it.name}|${it.quantity}" + if (showDates) "|${it.frozenAt ?: ""}" else "" }
        .sorted()
    // The freezer's name is printed in the title, so renaming the freezer also makes a sheet out of date.
    val text = (if (freezerName.isEmpty()) lines else listOf("freezer|$freezerName") + lines).joinToString("\n")
    var hash = 0x811c9dc5.toInt()
    for (b in text.encodeToByteArray()) {
        hash = (hash xor (b.toInt() and 0xff)) * 16777619
    }
    return hash.toUInt().toString(16).padStart(8, '0')
}
