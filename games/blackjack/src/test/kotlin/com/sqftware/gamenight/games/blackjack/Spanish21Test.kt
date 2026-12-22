package com.sqftware.gamenight.games.blackjack

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.games.blackjack.Spanish21.bet
import com.sqftware.gamenight.games.blackjack.Spanish21.double
import com.sqftware.gamenight.games.blackjack.Spanish21.hand
import com.sqftware.gamenight.games.blackjack.Spanish21.hit
import com.sqftware.gamenight.games.blackjack.Spanish21.match
import com.sqftware.gamenight.games.blackjack.Spanish21.noMatch
import com.sqftware.gamenight.games.blackjack.Spanish21.rescue
import com.sqftware.gamenight.games.blackjack.Spanish21.split
import com.sqftware.gamenight.games.blackjack.Spanish21.stand
import com.sqftware.gamenight.games.blackjack.Spanish21.surrender
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.clearBets
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.lowStakes
import com.sqftware.gamenight.table.play
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Spanish21ContractTest : TwentyOneContract(Spanish21) {
    override fun pack(players: Int, rules: Rules) = pack(rules[Spanish21.decksOption]).filter { it.rank != Rank.TEN }

    /** Few hands leave the dealer a soft 17 with one still to beat, none in the games of these seeds. `BlackjackTest` shows the rule, which Spanish 21 shares. */
    override val beyondRandomPlay = setOf("spanish21.soft=true")
}

/** What differs from [BlackjackTest], where cards are written likewise: here one to the only seat, the one the dealer shows, another to the seat and the hidden one, then those drawn. */
class Spanish21Test {
    private val low = Spanish21.limits.lowStakes
    private val a = Seat(0)
    private val noSides = listOf(Spanish21.matchOption, Spanish21.insuranceOption).fold(low) { rules, option -> rules.with(option, false) }

    private fun game(cards: String, rules: Rules = noSides) = Spanish21.laidOut(players = 1, cards(cards).reversed(), rules)

    private fun hand(cards: String) = game(cards).saying(bet(10))

    private fun TwentyOneState.after(word: Move): List<TwentyOneState> {
        assertTrue("$word, of ${offered()}", word in offered())

        return generateSequence(Spanish21.play(this, a, word), Spanish21::onward).toList()
    }

    private fun TwentyOneState.saying(vararg words: Move) = words.fold(this) { state, word -> state.after(word).last() }

    private fun TwentyOneState.offered() = Spanish21.legalMoves(this, a)

    private val TwentyOneState.won get() = stakes.worth(a) - brought.getValue(a)

    private fun TwentyOneState.said() = Spanish21.notice(this, a)?.text

    @Test
    fun aTwentyOneAlwaysWinsAndSomePayMore() {
        val drawn = mapOf(
            "KC KS 4D QH 7H" to 10,
            "6C KS 8D QH 7H" to 15,
            "6C KS 8C QH 7C" to 20,
            "6S KC 8S QH 7S" to 30,
            "7C KS 7D QH 7H" to 15,
            "7C KS 7C QH 7C" to 20,
            "7S KC 7S QH 7S" to 30,
            "2C KS 3D QH 4H 5S 7C" to 15,
            "2C KS 2D QH 2H 3S 5C 7D" to 20,
            "2C KS 2D QH 2H 2S 3C 3D 7D" to 30,
            "KC 7S 4D 7H 7C 7D" to 10,
        )

        for ((cards, won) in drawn) {
            val over = generateSequence(hand(cards)) { if (hit in it.offered()) it.saying(hit) else null }.last()

            assertEquals(cards, won, over.won)
        }
    }

    @Test
    fun aBlackjackIsPaidThoughTheDealerHasOneToo() {
        assertEquals(15, hand("AC AS KC KH").won)
        assertEquals("any other hand", -10, hand("AC AS 9C KH").won)
    }

    @Test
    fun aDoubledHandMayBeRescuedAndItsTwentyOnePaysNoBonus() {
        val doubled = hand("5C KS 6D QH 2H").saying(double)

        assertEquals(listOf(rescue, stand), doubled.offered())
        assertEquals(-10, doubled.saying(rescue).won)
        assertTrue(Spanish21.facts(doubled.saying(rescue), a).any { it.label == "Rescued" })
        assertEquals(-20, doubled.saying(stand).won)
        assertEquals(20, hand("6C KS 7D QH 8H").saying(double).won)
    }

    @Test
    fun anyNumberOfCardsMayBeDoubledButOnlyTheFirstTwoGivenUp() {
        assertEquals(listOf(double, stand, hit), hand("2C KS 3D QH 4H 2S").saying(hit).offered())
        assertEquals(-5, hand("KC KS 6D QH").saying(surrender).won)
    }

    @Test
    fun aHandIsSplitUntilThereAreFourAndSplitAcesPlayOn() {
        val twice = hand("8C KS 8D 7H 8H 2C 8S 3C 8C 4C").saying(split, split)
        assertEquals(listOf("8C 2C", "8D", "8H").map(::cards), (1..3).map { twice.table[hand(a, it)] })

        val third = twice.saying(stand, split, stand)
        assertEquals(cards("8H 8C"), third.table[hand(a, 3)])
        assertFalse("with no more hands", split in third.offered())
        assertEquals(-40, third.saying(stand, stand).won)

        assertEquals(listOf(double, stand, hit), hand("AC KS AD 7H 2C").saying(split).offered())
    }

    @Test
    fun aBetOnAMatchIsSettledBeforeAnyonePlaysForEachCardWithTheDealersRank() {
        fun dealt(cards: String, rules: Rules = low) = game(cards, rules).saying(bet(10), match(10))

        val both = dealt("9C 9C 9D KD")
        assertEquals(90 + 40, both.won)
        assertEquals("A match with the dealer pays", both.said())
        assertEquals(90 + 40 - 10, both.saying(stand).won)

        assertEquals("its bet back too", 120, dealt("9C 9C 8D KD", low.with(Spanish21.decksOption, 8)).won)
        assertEquals(-10, dealt("9C KC 9D 8D").won)
        assertEquals(0, game("9C 9C 9D KD", low).saying(bet(10), noMatch).won)
    }

    @Test
    fun aBetOnAMatchIsOfferedOnlyToASeatThatCanAffordIt() {
        val start = game("9C 9C 9D KD", low)
        fun offered(chips: Int) = start.run { copy(stakes = stakes.copy(chips = mapOf(a to chips))) }.saying(bet(10)).offered()

        assertEquals(listOf(noMatch, match(10), clearBets), offered(chips = 20))
        assertFalse(noMatch in offered(chips = 19))
        assertEquals("taken back with the main bet", start, start.saying(bet(10), clearBets))
    }
}
