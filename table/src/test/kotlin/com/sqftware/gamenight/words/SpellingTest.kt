package com.sqftware.gamenight.words

import org.junit.Assert.assertEquals
import org.junit.Test

class SpellingTest {
    private fun spelled(letters: String, most: Int = 9): List<String> = letters.split(' ').let { cards -> spelling(cards, most).map { word -> word.joinToString("") { cards[it] } } }

    @Test
    fun theLongestWordComesFirstAndThenTheLongestOfTheRest() {
        assertEquals(listOf("QUIZ"), spelled("Z U I Q"))
        assertEquals("each card once", listOf("QUIZ", "HI"), spelled("I Z H U I Q V"))
        assertEquals(emptyList<String>(), spelled("V X Z"))
    }

    @Test
    fun aCardOfTwoLettersIsOneOfAWord() {
        assertEquals(listOf("QUIET"), spelled("T E QU I"))
        assertEquals("none is of one card alone", emptyList<String>(), spelled("ER"))
    }

    @Test
    fun soManyAreLeftOver() = assertEquals(2, spelled("T A C", most = 2).single().length)
}
