package com.sqftware.gamenight.games.netrunner

import com.sqftware.gamenight.table.CardSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardsTest {
    @Test
    fun theWholeBoxIsThere() {
        assertEquals(113, allCards.size)
        assertEquals(248, allCards.sumOf { it.copies })
        assertEquals(mapOf(Side.CORP to 134, Side.RUNNER to 114), allCards.groupBy { it.side }.mapValues { (_, cards) -> cards.sumOf { it.copies } })
    }

    @Test
    fun everyCardAndBothBacksHaveAPicture() {
        val pictures = allCards.map { it.id } + listOf("back_corp", "back_runner")

        assertEquals(emptyList<String>(), pictures.filter { javaClass.getResource("/${CardSet.NETRUNNER.picture(it)}") == null })
    }

    @Test
    fun everyCardHasATestOfItsOwn() {
        val tests = listOf(RunnerCardsTest::class, CorpCardsTest::class).flatMap { it.java.methods.toList() }.map { it.name.lowercase() }.toSet()

        assertEquals(emptyList<String>(), allCards.map { it.id }.filter { it.replace("_", "") !in tests })
    }

    @Test
    fun aCardHasTheNumbersOfItsKind() {
        fun lacking(vararg kinds: Kind, has: (Card) -> Boolean) = allCards.filter { it.kind in kinds && !has(it) }.map { it.id }

        assertEquals(listOf("psychographics"), lacking(*(Kind.entries - Kind.IDENTITY - Kind.AGENDA).toTypedArray()) { it.cost != null })
        assertEquals(emptyList<String>(), lacking(Kind.AGENDA) { it.advance > 0 && it.points > 0 })
        assertEquals(emptyList<String>(), lacking(Kind.ASSET, Kind.UPGRADE) { it.trash != null })
        assertEquals(emptyList<String>(), lacking(Kind.PROGRAM) { it.memory > 0 && (it.strength != null) == ("icebreaker" in it.words) })
        assertEquals(emptyList<String>(), lacking(Kind.ICE) { it.strength != null && it.subroutines.isNotEmpty() })
        assertEquals(emptyList<String>(), lacking(Kind.IDENTITY) { it.deck == 45 })
    }

    @Test
    fun aLineIsReadWhole() = with(card("ichi_1_0")) {
        assertEquals(Triple(5, 4, setOf("sentry", "bioroid", "tracer", "destroyer")), Triple(cost, strength, words))
        assertEquals(listOf("Trash 1 program.", "Trash 1 program.", "Trace 1 - If successful, give the Runner 1 tag and do 1 brain damage."), subroutines)
        assertNull(trash)
    }
}
