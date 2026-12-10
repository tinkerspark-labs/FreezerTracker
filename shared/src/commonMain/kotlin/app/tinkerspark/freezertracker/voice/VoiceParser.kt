package app.tinkerspark.freezertracker.voice

import app.tinkerspark.freezertracker.data.Category

/** One dish found in what was said or typed. [quantityHeard] is false when no number was found and 1 was assumed. */
data class ParsedEntry(
    val name: String,
    val quantity: Int,
    val category: Category,
    val quantityHeard: Boolean = true
)

/**
 * Turns a spoken or typed sentence into dishes, for example
 * "I have 14 butter. Chickens and three lentil soups" into Butter chicken x14 and Lentil soup x3.
 * Pure Kotlin (no Android imports) so it can be unit tested.
 *
 * Rules, in short:
 *  - a number (digits or words up to 999, "a dozen", "half a dozen", "a couple of") starts or ends a dish
 *  - a sentence that starts with a number lists "number name" pairs; otherwise it lists "name number" pairs
 *  - full stops and commas inside a dish name are speech-recogniser noise and are ignored
 *  - lead-ins ("I have", "add"), units ("tubs of") and trailing talk ("in the freezer") are dropped
 *  - a dish with no number gets 1, marked as not heard
 *  - the category is guessed from the words in the name (soup, crumble, roast and so on), Meals by default
 */
object VoiceParser {
    private val units = mapOf(
        "zero" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6,
        "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12,
        "thirteen" to 13, "fourteen" to 14, "fifteen" to 15, "sixteen" to 16, "seventeen" to 17,
        "eighteen" to 18, "nineteen" to 19
    )
    private val tens = mapOf(
        "twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50,
        "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90
    )
    private val leadIns = listOf(
        listOf("i", "have", "got"), listOf("i", "have"), listOf("i've", "got"), listOf("i've"), listOf("i", "got"),
        listOf("we", "have"), listOf("we've", "got"), listOf("we've"), listOf("there", "are"), listOf("there's"),
        listOf("put", "in"), listOf("add"), listOf("adding"), listOf("got"), listOf("and")
    )
    private val unitWords = setOf(
        "x", "of", "portions", "portion", "tubs", "tub", "bags", "bag", "packs", "pack", "boxes", "box",
        "containers", "container", "servings", "serving", "lots", "bowls", "bowl"
    )
    private val trailingTalk = listOf(
        listOf("in", "the", "freezer"), listOf("to", "the", "list"), listOf("please"), listOf("thanks"),
        listOf("in", "total"), listOf("left")
    )

    private val soupWords = setOf("soup", "soups", "broth", "chowder", "bisque", "consomme")
    private val dessertWords = setOf(
        "crumble", "pudding", "cake", "cheesecake", "brownie", "brownies", "trifle", "sponge", "cobbler",
        "mousse", "flan", "tart", "sorbet", "custard", "cookie", "cookies", "muffin", "muffins"
    )
    private val fruitWords = setOf("apple", "cherry", "lemon", "rhubarb", "blackberry", "berry", "peach", "plum", "pear")
    private val fruitBakes = setOf("pie", "pies", "tart", "tarts", "crumble")
    private val mealWords = setOf(
        "curry", "stew", "casserole", "pie", "pies", "lasagne", "lasagna", "chilli", "chili", "bolognese",
        "pasta", "risotto", "pizza", "korma", "tikka", "masala", "bake", "hotpot", "cottage", "shepherd's",
        "shepherds", "burger", "burgers", "meatballs", "dhal", "dal", "stroganoff", "enchiladas", "fajitas",
        "pasty", "pasties", "quiche", "mac", "cheese", "fish", "cakes", "rolls", "balls", "ragu", "ragout"
    )
    private val meatWords = setOf(
        "roast", "joint", "leg", "loin", "steak", "steaks", "chicken", "beef", "lamb", "pork", "gammon",
        "brisket", "ribs", "chops", "mince", "sausages", "sausage", "bacon", "turkey", "duck", "ham"
    )

    /** Dish words that are safe to turn from plural to singular when they end the name ("chickens" to "chicken"). */
    private val singularisable = setOf(
        "soup", "stew", "pie", "curry", "chicken", "roast", "crumble", "pudding", "lasagne", "chilli",
        "casserole", "burger", "sausage", "joint", "steak", "chop", "cake", "tart", "bake", "pasty", "quiche"
    )

    /** Finds every dish in [text]. Returns an empty list when there is nothing to add. */
    fun parse(text: String): List<ParsedEntry> {
        val tokens = tokenize(text)
        if (tokens.isEmpty()) return emptyList()
        val items = mutableListOf<Item>()
        var i = 0
        // Collect "number" and "word" items in order.
        while (i < tokens.size) {
            val number = readNumber(tokens, i)
            if (number != null) {
                items.add(Item.Number(number.first))
                i = number.second
            } else {
                items.add(Item.Word(tokens[i]))
                i++
            }
        }
        val firstIsNumber = items.firstOrNull { it !is Item.Word || it.text !in skippable } is Item.Number
        return if (firstIsNumber) leadingNumbers(items) else trailingNumbers(items)
    }

    private val skippable = setOf("i", "have", "got", "i've", "we", "we've", "there", "are", "there's", "put", "in", "add", "adding", "and")

    private sealed class Item {
        data class Number(val value: Int) : Item()
        data class Word(val text: String) : Item()
    }

    /** "14 butter chicken 3 lentil soup": each number is followed by its name. */
    private fun leadingNumbers(items: List<Item>): List<ParsedEntry> {
        val result = mutableListOf<ParsedEntry>()
        var number: Int? = null
        var words = mutableListOf<String>()
        fun flush() {
            entry(words, number)?.let { result.add(it) }
            words = mutableListOf()
        }
        for (item in items) {
            when (item) {
                is Item.Number -> {
                    if (number == null) {
                        // Anything before the first number is a lead-in such as "I have".
                        words = mutableListOf()
                    } else if (words.isNotEmpty()) {
                        flush()
                    }
                    // Two numbers in a row ("14 2") keep the later one.
                    number = item.value
                }
                is Item.Word -> words.add(item.text)
            }
        }
        flush()
        return result
    }

    /** "butter chicken 14 lentil soup 3": each name is followed by its number. */
    private fun trailingNumbers(items: List<Item>): List<ParsedEntry> {
        val result = mutableListOf<ParsedEntry>()
        var words = mutableListOf<String>()
        for (item in items) {
            when (item) {
                is Item.Word -> words.add(item.text)
                is Item.Number -> {
                    entry(words, item.value)?.let { result.add(it) }
                    words = mutableListOf()
                }
            }
        }
        // Words left over with no number after them are one more dish with an unknown count.
        entry(words, null)?.let { result.add(it) }
        return result
    }

    private fun entry(rawWords: List<String>, number: Int?): ParsedEntry? {
        val words = cleanWords(rawWords)
        if (words.isEmpty()) return null
        val name = displayName(words)
        return ParsedEntry(
            name = name,
            quantity = number?.coerceIn(0, 9999) ?: 1,
            category = guessCategory(name.lowercase().split(" ")),
            quantityHeard = number != null
        )
    }

    /** Drops lead-ins, units and trailing talk around the dish name. */
    private fun cleanWords(input: List<String>): List<String> {
        var words = input
        var changed = true
        while (changed) {
            changed = false
            for (phrase in leadIns) {
                if (words.size > phrase.size && words.take(phrase.size) == phrase) {
                    words = words.drop(phrase.size); changed = true
                }
            }
            if (words.size > 1 && words.first() in unitWords) { words = words.drop(1); changed = true }
            for (phrase in trailingTalk) {
                if (words.size > phrase.size && words.takeLast(phrase.size) == phrase) {
                    words = words.dropLast(phrase.size); changed = true
                }
            }
            if (words.size > 1 && words.last() == "and") { words = words.dropLast(1); changed = true }
        }
        return words.filter { it.isNotBlank() }.let { w ->
            // Filler words alone ("I have", "and") are not a dish.
            if (w.all { it in skippable || it in unitWords }) emptyList() else w
        }
    }

    private fun displayName(words: List<String>): String {
        val fixed = words.toMutableList()
        val last = fixed.last()
        if (fixed.size > 1 && last.endsWith("s") && !last.endsWith("ss") && last.dropLast(1) in singularisable) {
            fixed[fixed.lastIndex] = last.dropLast(1)
        } else if (fixed.size == 1 && last.endsWith("s") && last.dropLast(1) in singularisable) {
            fixed[0] = last.dropLast(1)
        }
        val text = fixed.joinToString(" ")
        return text.replaceFirstChar { it.uppercase() }
    }

    /** Guesses the category from the words of a dish name. Meals when nothing matches. */
    fun guessCategory(words: List<String>): Category {
        val set = words.toSet()
        val text = words.joinToString(" ")
        return when {
            set.any { it in soupWords } -> Category.SOUPS
            set.any { it in dessertWords } || "ice cream" in text -> Category.DESSERTS
            set.any { it in fruitWords } && set.any { it in fruitBakes } -> Category.DESSERTS
            "butter chicken" in text || set.any { it in mealWords } -> Category.MEALS
            set.any { it in meatWords } -> Category.MEAT_ROASTS
            else -> Category.MEALS
        }
    }

    /** Splits text into lowercase words, dropping punctuation noise but keeping apostrophes and hyphens inside words. */
    private fun tokenize(text: String): List<String> =
        text.lowercase()
            .replace(Regex("(?<=\\d)[.,](?=\\d)"), "\u0000")
            .replace(Regex("[^a-z0-9'’\\- \u0000]"), " ")
            .replace('\u0000', '.')
            .replace('’', '\'')
            .split(Regex("\\s+"))
            .flatMap { if ('-' in it && !it.all { c -> c == '-' }) it.split('-') else listOf(it) }
            .filter { it.isNotBlank() && it != "-" }

    /**
     * Reads a number starting at [start]. Returns the value and the index after it, or null.
     * Understands digits ("14", "14x"), number words ("fourteen", "twenty five", "one hundred and five"),
     * "a dozen", "half a dozen" and "a couple of".
     */
    private fun readNumber(tokens: List<String>, start: Int): Pair<Int, Int>? {
        val t = tokens[start]
        t.removeSuffix("x").toIntOrNull()?.let { return it to start + 1 }
        if (t == "half" && tokens.getOrNull(start + 1) == "a" && tokens.getOrNull(start + 2) == "dozen") return 6 to start + 3
        if (t == "a" && tokens.getOrNull(start + 1) == "dozen") return 12 to start + 2
        if (t == "dozen") return 12 to start + 1
        if (t == "a" && tokens.getOrNull(start + 1) == "couple" ) {
            val next = if (tokens.getOrNull(start + 2) == "of") start + 3 else start + 2
            return 2 to next
        }
        if (t == "couple" && tokens.getOrNull(start + 1) == "of") return 2 to start + 2
        return readWordNumber(tokens, start)
    }

    private fun readWordNumber(tokens: List<String>, start: Int): Pair<Int, Int>? {
        var i = start
        var total = 0
        var any = false
        var current = tokens.getOrNull(i) ?: return null
        // Hundreds: "one hundred", "two hundred and five"
        val firstUnit = units[current]
        if (firstUnit != null && firstUnit in 1..9 && tokens.getOrNull(i + 1) == "hundred") {
            total += firstUnit * 100; i += 2; any = true
            if (tokens.getOrNull(i) == "and" && (tokens.getOrNull(i + 1)?.let { it in units || it in tens } == true)) i++
        } else if (current == "hundred") {
            total += 100; i += 1; any = true
            if (tokens.getOrNull(i) == "and" && (tokens.getOrNull(i + 1)?.let { it in units || it in tens } == true)) i++
        }
        current = tokens.getOrNull(i) ?: return if (any) total to i else null
        val tenValue = tens[current]
        if (tenValue != null) {
            total += tenValue; i++; any = true
            val unit = tokens.getOrNull(i)?.let { units[it] }
            if (unit != null && unit in 1..9) { total += unit; i++ }
        } else {
            val unit = units[current]
            if (unit != null && !(any && unit == 0)) { total += unit; i++; any = true }
        }
        return if (any) total to i else null
    }
}
