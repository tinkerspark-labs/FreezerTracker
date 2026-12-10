package app.tinkerspark.freezertracker.backup

import app.tinkerspark.freezertracker.data.Category
import app.tinkerspark.freezertracker.data.DEFAULT_FREEZER_NAME
import app.tinkerspark.freezertracker.data.FreezerNames
import app.tinkerspark.freezertracker.data.FreezerWithItems
import app.tinkerspark.freezertracker.data.ItemData

/**
 * Hand-written JSON encoder/decoder for a backup: a list of freezers, each with its dishes.
 * No external JSON library is used; the implementation follows the JSON spec for the subset we need.
 *
 * The file (version 2) looks like `{"version":2,"freezers":[{"name":"Kitchen","items":[{...}]}]}`. Files made
 * before there could be several freezers are a bare list of dishes; they still load, as one freezer.
 */
object BackupJson {
    const val VERSION = 2

    /** Encode the freezers and their dishes to a JSON string. */
    fun encode(freezers: List<FreezerWithItems>): String {
        val sb = StringBuilder()
        sb.append("{\"version\":").append(VERSION).append(",\"freezers\":[")
        freezers.forEachIndexed { fi, freezer ->
            if (fi > 0) sb.append(',')
            sb.append("{\"name\":\"").append(escapeString(freezer.name)).append("\",\"items\":[")
            freezer.items.forEachIndexed { index, item ->
                if (index > 0) sb.append(',')
                sb.append('{')
                sb.append("\"id\":").append(item.id).append(',')
                sb.append("\"name\":\"").append(escapeString(item.name)).append('\"').append(',')
                sb.append("\"category\":\"").append(escapeString(item.category.name)).append('\"').append(',')
                sb.append("\"quantity\":").append(item.quantity).append(',')
                sb.append("\"updatedAt\":").append(item.updatedAt)
                if (item.frozenAt != null) sb.append(",\"frozenAt\":").append(item.frozenAt)
                sb.append('}')
            }
            sb.append("]}")
        }
        sb.append("]}")
        return sb.toString()
    }

    /**
     * Decode a JSON string produced by [encode] (or an older bare list of dishes) back into freezers with dishes.
     * Throws [IllegalArgumentException] with a clear message if the input is malformed.
     */
    fun decode(text: String): List<FreezerWithItems> {
        // Some editors save a file with an invisible byte-order mark first; it is not part of the JSON.
        val parser = JsonParser(text.removePrefix("\uFEFF"))
        val freezers = parser.parseBackup()
        parser.expectEnd()
        return freezers
    }

    /** Escape a string for JSON output. */
    private fun escapeString(value: String): String {
        val sb = StringBuilder()
        for (c in value) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f") // form feed
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (c < ' ') {
                        sb.append("\\u" + c.code.toString(16).padStart(4, '0'))
                    } else {
                        sb.append(c)
                    }
                }
            }
        }
        return sb.toString()
    }
}

/**
 * Very small JSON parser that understands the subset we generate: the backup object with its freezers, or an
 * older bare array of dish objects. A dish has the fields `id` (Long), `name` (String), `category` (String),
 * `quantity` (Int), `updatedAt` (Long) and optionally `frozenAt` (Long). It throws a descriptive exception on
 * any unexpected token or malformed input.
 */
private class JsonParser(private val text: String) {
    private var pos = 0
    private val length = text.length

    private fun skipWhitespace() {
        while (pos < length && text[pos].isWhitespace()) pos++
    }

    private fun expect(ch: Char) {
        skipWhitespace()
        if (pos >= length || text[pos] != ch) {
            throw IllegalArgumentException("Expected '$ch' at position $pos")
        }
        pos++
    }

    private fun peek(): Char? = if (pos < length) text[pos] else null

    fun expectEnd() {
        skipWhitespace()
        if (pos < length) {
            throw IllegalArgumentException("Unexpected content after the end of the list at position $pos")
        }
    }

    fun parseBackup(): List<FreezerWithItems> {
        skipWhitespace()
        return when (peek()) {
            '[' -> listOf(FreezerWithItems(DEFAULT_FREEZER_NAME, parseArray()))
            '{' -> parseFile()
            else -> throw IllegalArgumentException("Expected a list or an object at position $pos")
        }
    }

    private fun parseFile(): List<FreezerWithItems> {
        expect('{')
        var version: Int? = null
        var freezers: List<FreezerWithItems>? = null
        while (true) {
            skipWhitespace()
            when (val key = parseString()) {
                "version" -> { expect(':'); version = parseInt() }
                "freezers" -> { expect(':'); freezers = parseFreezers() }
                else -> throw IllegalArgumentException("Unexpected key '$key' at position $pos")
            }
            skipWhitespace()
            val next = peek()
            if (next == ',') { pos++; continue }
            if (next == '}') { pos++; break }
            throw IllegalArgumentException("Expected ',' or '}' at position $pos")
        }
        if (version == null) throw IllegalArgumentException("The file has no version number")
        if (version > BackupJson.VERSION) throw IllegalArgumentException("This backup was made by a newer version of the app")
        if (version != BackupJson.VERSION) throw IllegalArgumentException("Unknown backup version $version")
        if (freezers == null || freezers.isEmpty()) throw IllegalArgumentException("The file has no freezers")
        return freezers
    }

    private fun parseFreezers(): List<FreezerWithItems> {
        skipWhitespace()
        expect('[')
        val freezers = mutableListOf<FreezerWithItems>()
        skipWhitespace()
        if (peek() == ']') { pos++; return freezers }
        while (true) {
            freezers.add(parseFreezer())
            skipWhitespace()
            val next = peek()
            if (next == ',') { pos++; continue }
            if (next == ']') { pos++; break }
            throw IllegalArgumentException("Expected ',' or ']' at position $pos")
        }
        return freezers
    }

    private fun parseFreezer(): FreezerWithItems {
        skipWhitespace()
        expect('{')
        var name: String? = null
        var items: List<ItemData>? = null
        while (true) {
            skipWhitespace()
            when (val key = parseString()) {
                "name" -> { expect(':'); name = parseString() }
                "items" -> { expect(':'); items = parseArray() }
                else -> throw IllegalArgumentException("Unexpected key '$key' at position $pos")
            }
            skipWhitespace()
            val next = peek()
            if (next == ',') { pos++; continue }
            if (next == '}') { pos++; break }
            throw IllegalArgumentException("Expected ',' or '}' at position $pos")
        }
        if (name == null || items == null) throw IllegalArgumentException("Missing field(s) in a freezer at position $pos")
        val clean = FreezerNames.clean(name)
        if (clean.isEmpty()) throw IllegalArgumentException("A freezer in the file has no name")
        return FreezerWithItems(clean, items)
    }

    private fun parseArray(): List<ItemData> {
        skipWhitespace()
        expect('[')
        val items = mutableListOf<ItemData>()
        skipWhitespace()
        if (peek() == ']') {
            pos++
            return items // empty array
        }
        while (true) {
            items.add(parseObject())
            skipWhitespace()
            val next = peek()
            if (next == ',') {
                pos++
                continue
            } else if (next == ']') {
                pos++
                break
            } else {
                throw IllegalArgumentException("Expected ',' or ']' at position $pos")
            }
        }
        return items
    }

    private fun parseObject(): ItemData {
        skipWhitespace()
        expect('{')
        var id: Long? = null
        var name: String? = null
        var category: Category? = null
        var quantity: Int? = null
        var updatedAt: Long? = null
        var frozenAt: Long? = null
        while (true) {
            skipWhitespace()
            val key = parseString()
            skipWhitespace()
            expect(':')
            when (key) {
                "id" -> id = parseLong()
                "name" -> name = parseString()
                "category" -> {
                    val catStr = parseString()
                    try {
                        category = Category.valueOf(catStr)
                    } catch (e: IllegalArgumentException) {
                        throw IllegalArgumentException("Unknown category '$catStr' at position $pos")
                    }
                }
                "quantity" -> quantity = parseInt()
                "updatedAt" -> updatedAt = parseLong()
                "frozenAt" -> frozenAt = parseNullableLong()
                else -> throw IllegalArgumentException("Unexpected key '$key' at position $pos")
            }
            skipWhitespace()
            val next = peek()
            if (next == ',') {
                pos++
                continue
            } else if (next == '}') {
                pos++
                break
            } else {
                throw IllegalArgumentException("Expected ',' or '}' after object field at position $pos")
            }
        }
        // All fields must be present.
        if (id == null || name == null || category == null || quantity == null || updatedAt == null) {
            throw IllegalArgumentException("Missing field(s) in JSON object at position $pos")
        }
        if (quantity < 0) {
            throw IllegalArgumentException("Quantity must be 0 or more, got $quantity")
        }
        return ItemData(id = id, name = name, category = category, quantity = quantity, updatedAt = updatedAt, frozenAt = frozenAt)
    }

    private fun parseString(): String {
        skipWhitespace()
        expect('"')
        val sb = StringBuilder()
        while (pos < length) {
            val ch = text[pos++]
            when (ch) {
                '\\' -> {
                    if (pos >= length) throw IllegalArgumentException("Unterminated escape sequence at position $pos")
                    val esc = text[pos++]
                    when (esc) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C') // form feed
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 > length) throw IllegalArgumentException("Incomplete unicode escape at position $pos")
                            val hex = text.substring(pos, pos + 4)
                            try {
                                val code = hex.toInt(16)
                                sb.append(code.toChar())
                            } catch (e: NumberFormatException) {
                                throw IllegalArgumentException("Invalid unicode escape '\\u$hex' at position $pos")
                            }
                            pos += 4
                        }
                        else -> throw IllegalArgumentException("Invalid escape character '\\$esc' at position $pos")
                    }
                }
                '"' -> return sb.toString()
                else -> sb.append(ch)
            }
        }
        throw IllegalArgumentException("Unterminated string starting at position $pos")
    }

    private fun parseLong(): Long {
        val numStr = parseNumberString()
        return try {
            numStr.toLong()
        } catch (e: NumberFormatException) {
            throw IllegalArgumentException("Invalid long value '$numStr' at position $pos")
        }
    }

    /** A number, or the word null (which means no date). */
    private fun parseNullableLong(): Long? {
        skipWhitespace()
        if (text.startsWith("null", pos)) {
            pos += 4
            return null
        }
        return parseLong()
    }

    private fun parseInt(): Int {
        val numStr = parseNumberString()
        return try {
            numStr.toInt()
        } catch (e: NumberFormatException) {
            throw IllegalArgumentException("Invalid int value '$numStr' at position $pos")
        }
    }

    private fun parseNumberString(): String {
        skipWhitespace()
        val start = pos
        if (pos < length && text[pos] == '-') pos++
        val digitsStart = pos
        while (pos < length && text[pos].isDigit()) pos++
        if (pos == digitsStart) {
            throw IllegalArgumentException("Expected number at position $start")
        }
        return text.substring(start, pos)
    }
}
