package com.sqftware.gamenight.ui

import com.sqftware.gamenight.platform.TestStore
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named
import org.junit.Assert.assertEquals
import org.junit.Test

class WordingTest {
    private val censored = Wording(censored = true)

    @Test
    fun theWordingChosenIsTheOneKept() {
        val store = TestStore()
        assertEquals(Wording(censored = false), SavedWording(store).current)

        SavedWording(store).current = censored

        assertEquals(censored, SavedWording(store).current)
    }

    @Test
    fun onlyCensoredWordsChange() {
        assertEquals("is the Shithead", Wording().of("is the Shithead"))
        assertEquals("is the Poophead", censored.of("is the Shithead"))
        assertEquals("Liar", censored.of("BS"))
        assertEquals("calls Liar on A\u2660 and takes the pile", censored.of("calls BS on A\u2660 and takes the pile"))
        assertEquals("ABSENT", censored.of("ABSENT"))
        assertEquals("Oh Heck", censored.of("Oh Hell"))
        assertEquals("Oh heck! Nobody makes their bid", censored.of("Oh hell! Nobody makes their bid"))
    }

    @Test
    fun aSeatIsSpokenOfByName() {
        val named = Wording(names = listOf("Ann", "{0}"))

        assertEquals("Block {0}, then Ann", named.of("Block ${Seat(1).named}, then ${Seat(0).named}"))
        assertEquals("Block ", named.of("Block ${Seat(2).named}"))
    }
}
