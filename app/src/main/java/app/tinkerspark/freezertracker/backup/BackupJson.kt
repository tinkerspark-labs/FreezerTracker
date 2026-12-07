package app.tinkerspark.freezertracker.backup

import app.tinkerspark.freezertracker.data.Category
import app.tinkerspark.freezertracker.data.ItemData

/**
 * Hand‑written JSON encoder/decoder for a list of [ItemData].
 * No external JSON library is used – the implementation follows the JSON spec for the
 * subset we need (objects with primitive fields and string escaping).
 */
object BackupJson {
    /** Encode a list of [ItemData] to a JSON string. */
    fun encode(items: List<ItemData>): String {
        val sb = StringBuilder()
        sb.append('[')
        items.forEachIndexed { index, item ->
            if (index > 0) sb.append(',')
            sb.append('{')
            sb.append("\"id\":").append(item.id).append(',')
            sb.append("\"name\":\"").append(escapeString(item.name)).append('\"').append(',')
            sb.append("\"category\":\"").append(escapeString(item.category.name)).append('\"').append(',')
            sb.append("\"quantity\":").append(item.quantity).append(',')
            sb.append("\"updatedAt\":").append(item.updatedAt)
            sb.append('}')
        }
        sb.append(']')
        return sb.toString()
    }

    /** Decode a JSON string produced by [encode] back into a list of [ItemData].
     * Throws [IllegalArgumentException] with a clear message if the input is malformed.
     */
    fun decode(text: String): List<ItemData> {
        // Some editors save a file with an invisible byte-order mark first; it is not part of the JSON.
        val parser = JsonParser(text.removePrefix("\uFEFF"))
        val items = parser.parseArray()
        parser.expectEnd()
        return items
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
                        sb.append(String.format("\\u%04x", c.code))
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
 * Very small JSON parser that understands the subset we generate: an array of objects,
 * each object containing the fields `id` (Long), `name` (String), `category` (String),
 * `quantity` (Int) and `updatedAt` (Long). It throws a descriptive exception on any
 * unexpected token or malformed input.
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

    fun parseArray(): List<ItemData> {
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
        return ItemData(id, name, category, quantity, updatedAt)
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
