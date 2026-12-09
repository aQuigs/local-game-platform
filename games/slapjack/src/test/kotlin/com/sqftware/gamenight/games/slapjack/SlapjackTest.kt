package com.sqftware.gamenight.games.slapjack

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.SlapGame
import com.sqftware.gamenight.cards.SlapGameTests
import com.sqftware.gamenight.cards.SlapTable
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.platform.Match
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SlapjackContractTest : CardGameContract<SlapTable>(Slapjack) {
    override fun pack(players: Int, rules: Rules) = pack(jokers = rules[Slapjack.jokers])
}

class SlapjackTest : SlapGameTests<SlapTable>(Slapjack) {
    private fun game(vararg decks: String, pile: String = "") = SlapGame.deal(decks.map(::cards), cards(pile))

    @Test
    fun theWholePackIsDealtOutFaceDown() {
        val dealt = Slapjack.start(players = 5, Rules.DEFAULT, seed = 1)

        assertEquals(listOf(11, 11, 10, 10, 10), seats(5).map { dealt.table[SlapGame.deck(it)].size })
        assertTrue(seats(5).all { seat -> Slapjack.view(dealt, seat).piles.all { pile -> pile.cards.all { it == null } } })
    }

    @Test
    fun seatsTurnCardsInTurnAndAnySeatMaySlapAtAnyTime() {
        val dealt = game("2C 3C", "4C 5C", "6C 7C")
        assertEquals(listOf(flip(a), slap(a)), Slapjack.legalMoves(dealt, a))
        assertEquals(listOf(slap(b)), Slapjack.legalMoves(dealt, b))

        val turned = dealt.flipping(a).flipping(b)

        turned.assertPile("3C 5C")
        assertEquals(listOf(slap(a)), Slapjack.legalMoves(turned, a))
        assertEquals(setOf(c), turned.waitingOn())
        assertEquals(a, turned.flipping(c).turn)
    }

    @Test
    fun theFirstToSlapAJackPutsThePileUnderItsDeckAndTurnsNext() {
        val slapped = game("2C JC", "4C 5C", "6C 7C", pile = "8C 9C").flipping(a).slapping(c)

        slapped.assertPile("")
        slapped.assertDeck("JC 9C 8C 6C 7C", c)
        assertEquals(c, slapped.turn)
        assertEquals(Notice("slaps the jack", c), Slapjack.notice(slapped, a))
    }

    @Test
    fun aSlapBeatenToTheJackCostsNothing() {
        val slapped = game("2C JC", "4C 5C").flipping(a).slapping(b)

        assertEquals(slapped, slapped.slapping(a))
    }

    @Test
    fun aWrongSlapCostsTheTopCardWhichGoesUnderThePile() {
        val slapped = game("2C 3C", "4C 5C", pile = "JC 9C").slapping(b)

        slapped.assertPile("5C JC 9C")
        slapped.assertDeck("4C", b)
        assertEquals(a, slapped.turn)
        assertEquals(Notice("slaps wrong and loses a card", b), Slapjack.notice(slapped, a))
    }

    @Test
    fun aSeatThatLosesItsLastCardInItsTurnPassesIt() {
        assertEquals(b, game("2C", "4C 5C", pile = "9C").slapping(a).turn)
        assertEquals(a, game("2C 3C", "4C", pile = "9C").slapping(b).turn)
    }

    @Test
    fun aSeatWithNoCardsIsPassedOverButMaySlapBackIn() {
        val turned = game("2C JC 3C", "", "6C 7C").flipping(a)
        assertEquals(c, turned.turn)

        val back = turned.flipping(c).flipping(a).slapping(b)

        back.assertDeck("JC 7C 3C", b)
        assertEquals(b, back.turn)
        assertEquals(setOf(a, b, c), back.contenders.stillIn)
    }

    @Test
    fun aSeatStillWithNoCardsWhenAJackIsSlappedIsOut() {
        val slapped = game("2C JC", "", "6C 7C").flipping(a).slapping(c)

        assertEquals(listOf(setOf(b)), slapped.contenders.out)
        assertEquals(emptyList<CardMove>(), Slapjack.legalMoves(slapped, b))
        assertNull(Slapjack.outcome(slapped))
    }

    @Test
    fun aSeatWithNoCardsThatSlapsWrongIsOut() {
        val slapped = game("2C 3C", "", "6C 7C", pile = "9C").slapping(b)

        assertEquals(listOf(setOf(b)), slapped.contenders.out)
        assertEquals(Notice("slaps wrong with no cards and is out", b), Slapjack.notice(slapped, a))
    }

    @Test
    fun theSeatLeftWithEveryCardWins() {
        val over = game("2C JC", "", "").flipping(a).slapping(a)

        assertEquals(Outcome(listOf(setOf(a), setOf(b, c))), Slapjack.outcome(over))
        assertEquals(Notice("wins the game", a), Slapjack.notice(over, b))
        assertEquals(emptyList<CardMove>(), seats(3).flatMap { Slapjack.legalMoves(over, it) })
        assertEquals(emptySet<Seat>(), over.waitingOn())
    }

    @Test
    fun theLastCardTurnedIsThereToSlapIfItIsAJackAndOtherwiseWinsItsSeatEveryCard() {
        val jack = game("JC", "", pile = "9C").flipping(a)
        assertNull(jack.turn)
        assertEquals("anyone may slap it", setOf(a, b), jack.waitingOn())
        assertEquals(Outcome(listOf(setOf(b), setOf(a))), Slapjack.outcome(jack.slapping(b)))

        for (spent in listOf(game("3C", "", pile = "JC 9C").flipping(a), game("3C", "", pile = "9C JC 4C").slapping(a))) {
            spent.assertPile("")
            assertEquals(Outcome(listOf(setOf(a), setOf(b))), Slapjack.outcome(spent))
        }
    }

    @Test
    fun aSlapStillCountsWhenAnotherSeatSlappedWrongFirstButNotOnceItsCardIsCovered() {
        val turned = Match.start(Slapjack, players = 3, Rules.DEFAULT, seed = 1).play(a, flip(a), seen = 0)!!

        assertNotNull(turned.play(b, slap(b), seen = 1)!!.play(a, slap(a), seen = 1))
        assertNull(turned.play(b, flip(b), seen = 1)!!.play(a, slap(a), seen = 1))
    }

    @Test
    fun seatsRaceOnlyForACardThatMayBeSlapped() {
        val contested = listOf("", "JC 9C", "9C JC", "9C *H").map { Slapjack.isContested(game("2C", "4C", pile = it)) }

        assertEquals(listOf(false, false, true, true), contested)
    }

    @Test
    fun aJokerIsSlappedToo() {
        val slapped = game("2C *H", "4C 5C").flipping(a).slapping(b)

        slapped.assertPile("")
        assertEquals(Notice("slaps the joker", b), Slapjack.notice(slapped, a))
    }
}
