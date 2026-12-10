package app.tinkerspark.freezertracker.voice

import app.tinkerspark.freezertracker.data.Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceParserTest {
    private fun one(text: String): ParsedEntry {
        val result = VoiceParser.parse(text)
        assertEquals("entries for '$text': $result", 1, result.size)
        return result[0]
    }

    @Test
    fun theExampleFromTheOwner() {
        val e = one("I have 14 butter. Chickens")
        assertEquals("Butter chicken", e.name)
        assertEquals(14, e.quantity)
        assertEquals(Category.MEALS, e.category)
        assertTrue(e.quantityHeard)
    }

    @Test
    fun numberWordsAndPlurals() {
        val e = one("fourteen lentil soups")
        assertEquals("Lentil soup", e.name)
        assertEquals(14, e.quantity)
        assertEquals(Category.SOUPS, e.category)
    }

    @Test
    fun severalDishesInOneSentence() {
        val result = VoiceParser.parse("14 butter chicken and 3 lentil soup, and two apple crumbles")
        assertEquals(listOf("Butter chicken", "Lentil soup", "Apple crumble"), result.map { it.name })
        assertEquals(listOf(14, 3, 2), result.map { it.quantity })
        assertEquals(listOf(Category.MEALS, Category.SOUPS, Category.DESSERTS), result.map { it.category })
    }

    @Test
    fun andInsideANameIsKept() {
        val e = one("add 4 mac and cheese")
        assertEquals("Mac and cheese", e.name)
        assertEquals(4, e.quantity)
    }

    @Test
    fun numberAfterTheName() {
        val result = VoiceParser.parse("beef stew 6 lasagne 12")
        assertEquals(listOf("Beef stew", "Lasagne"), result.map { it.name })
        assertEquals(listOf(6, 12), result.map { it.quantity })
    }

    @Test
    fun compoundNumbers() {
        assertEquals(25, one("twenty five chilli").quantity)
        assertEquals(25, one("twenty-five chilli").quantity)
        assertEquals(105, one("one hundred and five chilli").quantity)
    }

    @Test
    fun dozensAndCouples() {
        assertEquals(12, one("a dozen sausage rolls").quantity)
        assertEquals(6, one("half a dozen sausage rolls").quantity)
        assertEquals(2, one("a couple of pork loin joints").quantity)
    }

    @Test
    fun unitsAndTrailingTalkAreDropped() {
        val e = one("I've got 3 tubs of beef stew in the freezer please")
        assertEquals("Beef stew", e.name)
        assertEquals(3, e.quantity)
    }

    @Test
    fun noNumberAssumesOneAndSaysSo() {
        val e = one("roast lamb leg")
        assertEquals("Roast lamb leg", e.name)
        assertEquals(1, e.quantity)
        assertFalse(e.quantityHeard)
        assertEquals(Category.MEAT_ROASTS, e.category)
    }

    @Test
    fun categoriesAreGuessedFromTheWords() {
        assertEquals(Category.DESSERTS, one("2 apple pie").category)
        assertEquals(Category.MEALS, one("2 shepherd's pie").category)
        assertEquals(Category.DESSERTS, one("3 sticky toffee pudding").category)
        assertEquals(Category.MEAT_ROASTS, one("1 whole chicken").category)
        assertEquals(Category.SOUPS, one("5 chicken and vegetable soup").category)
        assertEquals(Category.MEALS, one("5 something unusual").category)
    }

    @Test
    fun emptyOrFillerOnlyGivesNothing() {
        assertTrue(VoiceParser.parse("").isEmpty())
        assertTrue(VoiceParser.parse("   ").isEmpty())
        assertTrue(VoiceParser.parse("I have").isEmpty())
        assertTrue(VoiceParser.parse("...").isEmpty())
    }

    @Test
    fun quantityIsKeptInRange() {
        assertEquals(9999, one("99999 chilli").quantity)
    }
}
