package com.sqftware.gamenight.games.slapjack

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.SlapGame
import com.sqftware.gamenight.cards.SlapGameTests
import com.sqftware.gamenight.cards.SlapTable
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.prompt
import com.sqftware.gamenight.table.seats
import kotlin.time.Duration.Companion.milliseconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SlapjackContractTest : CardGameContract<SlapTable>(Slapjack) {
    /** Nobody here is clocked. */
    override val statsBeyondRandomPlay = setOf("Fastest slap")

    override fun pack(players: Int, rules: Rules) = pack(rules[Slapjack.decks], rules[Slapjack.jokers])
}

class SlapjackTest : SlapGameTests<SlapTable>(Slapjack) {
    private fun game(vararg decks: String, pile: String = "") = SlapGame.deal(decks.map(::cards), cards(pile))

    @Test
    fun theWholePackIsDealtOutFaceDown() {
        val dealt = Slapjack.start(players = 5, Rules.DEFAULT, seed = 1)

        assertEquals(listOf(11, 11, 10, 10, 10), seats(5).map { dealt.table[SlapGame.deck(it)].size })
        assertTrue(seats(5).all { seat -> Slapjack.view(dealt, seat).piles.all { pile -> pile.pieces.all { it == null } } })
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
    fun theFirstToSlapAJackPutsThePileUnderItsDeckAndTheSeatAfterItTurnsNext() {
        val slapped = game("2C JC", "4C 5C", "6C 7C", pile = "8C 9C").flipping(a).slapping(c)

        slapped.assertPile("")
        slapped.assertDeck("JC 9C 8C 6C 7C", c)
        assertEquals(a, slapped.turn)
        assertEquals(Notice("slaps the jack", c), Slapjack.notice(slapped, a))
    }

    @Test
    fun aSlapBeatenToTheJackCostsNothing() {
        val slapped = game("2C JC", "4C 5C").flipping(a).slapping(b)

        assertEquals(slapped, slapped.slapping(a))
    }

    @Test
    fun aWrongSlapCostsTheTopCardWhichGoesToWhoeverTurnedTheOneSlapped() {
        val turned = game("2C 3C", "4C 5C", "6C 7C").flipping(a)
        val slapped = turned.slapping(c)

        slapped.assertPile("3C")
        slapped.assertDeck("6C", c)
        slapped.assertDeck("7C 2C", a)
        assertEquals(b, slapped.turn)
        assertEquals(Notice("slaps wrong and loses a card", c), Slapjack.notice(slapped, a))

        turned.slapping(a).assertPile("2C 3C")
    }

    @Test
    fun aSeatPaidForItsLastCardIsStillIn() {
        val paid = game("3C", "4C 5C", "6C JC").flipping(a).slapping(b).flipping(b).flipping(c).slapping(c)

        assertEquals(setOf(a, c), paid.contenders.stillIn)
        assertEquals(a, paid.turn)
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
        assertEquals(c, back.turn)
        assertEquals(setOf(a, b, c), back.contenders.stillIn)
    }

    @Test
    fun aSeatStillWithNoCardsWhenAJackIsSlappedIsOut() {
        val slapped = game("2C JC", "", "6C 7C").flipping(a).slapping(c)

        assertEquals(listOf(setOf(b)), slapped.contenders.out)
        assertEquals(emptyList<Move>(), Slapjack.legalMoves(slapped, b))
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

        assertEquals(outcomeOf(listOf(setOf(a), setOf(b, c))), Slapjack.outcome(over))
        assertEquals(Notice("wins the game", a), Slapjack.notice(over, b))
        assertEquals(emptyList<Move>(), seats(3).flatMap { Slapjack.legalMoves(over, it) })
        assertEquals(emptySet<Seat>(), over.waitingOn())
    }

    @Test
    fun theLastCardTurnedIsThereToSlapIfItIsAJackAndOtherwiseWinsItsSeatEveryCard() {
        val jack = game("JC", "", pile = "9C").flipping(a)
        assertNull(jack.turn)
        assertEquals("anyone may slap it", setOf(a, b), jack.waitingOn())
        assertEquals(outcomeOf(listOf(setOf(b), setOf(a))), Slapjack.outcome(jack.slapping(b)))

        for (spent in listOf(game("3C", "", pile = "JC 9C").flipping(a), game("3C", "", pile = "9C JC 4C").slapping(a))) {
            spent.assertPile("")
            assertEquals(outcomeOf(listOf(setOf(a), setOf(b))), Slapjack.outcome(spent))
        }
    }

    @Test
    fun aSlapStillCountsWhenAnotherSeatSlappedWrongFirstButNotOnceItsCardIsCovered() {
        val turned = Match.start(Slapjack, players = 3, Rules.DEFAULT, seed = 1).play(a, flip(a), seen = 0)!!

        assertNotNull(turned.play(b, slap(b), seen = 1)!!.play(a, slap(a), seen = 1))
        assertNull(turned.play(b, flip(b), seen = 1)!!.play(a, slap(a), seen = 1))
    }

    private fun SlapTable.assertTimes(vararg times: String) =
        assertEquals(times.mapIndexed { seat, time -> Fact("Slap", time, setOf(Seat(seat))) }, Slapjack.facts(this, a))

    @Test
    fun everyoneIsToldHowFastEachSeatSlappedUntilTheNextSlap() {
        val flips = generateSequence(Match.start(Slapjack, players = 3, Rules.DEFAULT, seed = 1)) { match ->
            match.state.turn!!.let { match.play(it, flip(it), match.version) }
        }
        val jack = flips.first { it.state.pile.lastOrNull()?.rank == Rank.JACK }
        val next = jack.state.turn!!
        val (first, idle) = jack.seats - next
        jack.state.assertTimes("–", "–", "–")

        // Beaten to it, and no longer in turn to flip either, which does not make its slap stale
        val slapped = jack.play(first, slap(first), jack.version, 420.milliseconds)!!.play(next, slap(next), jack.version, 515.milliseconds)!!
        val times = mapOf(first to "0.42s", next to "0.52s", idle to "–")

        assertEquals(Notice("slaps the jack in 0.42s", first), Slapjack.notice(slapped.state, a))
        slapped.state.assertTimes(*jack.seats.map(times::getValue).toTypedArray())

        val again = slapped.play(next, slap(next), slapped.version, 2_000.milliseconds)!!
        val after = again.state.turn!!
        val wrong = again.play(after, flip(after), again.version)!!.run { play(idle, slap(idle), version, 300.milliseconds)!! }
        assertEquals(slapped.state.times, wrong.state.times)
    }

    @Test
    fun aCardThatComesBackUpIsAnotherToSlap() {
        val jack = game("JC", "4C 5C").flipping(a)
        val back = jack.slapping(a).flipping(b).flipping(a)

        back.assertPile("5C JC")
        assertNotEquals(Slapjack.prompt(jack, b, slap(b)), Slapjack.prompt(back, b, slap(b)))
    }

    @Test
    fun seatsRaceFromACardThatMayBeSlappedToTheNextTurnedAfterIt() {
        val contested = listOf("", "JC 9C", "9C JC", "9C *H").map { Slapjack.isContested(game("2C", "4C", pile = it)) }
        val slapped = game("2C 3C", "4C 5C", pile = "JC").slapping(a)

        assertEquals(listOf(false, false, true, true), contested)
        assertTrue("the slaps it beat are timed", Slapjack.isContested(slapped))
        assertFalse(Slapjack.isContested(slapped.flipping(b)))
    }

    @Test
    fun aJokerIsSlappedToo() {
        val slapped = game("2C *H", "4C 5C").flipping(a).slapping(b)

        slapped.assertPile("")
        assertEquals(Notice("slaps the joker", b), Slapjack.notice(slapped, a))
    }

    @Test
    fun theFastestSlapOfEachSeatIsToldEvenOfOneThatIsAlwaysBeatenToIt() {
        fun Match<SlapTable>.slapping(seat: Seat, seen: Int, took: Int) = checkNotNull(play(seat, slap(seat), seen, took.milliseconds))

        var match = Match.start(Slapjack, players = 2, Rules.DEFAULT, seed = 1)
        var slaps = 0
        while (match.outcome == null) {
            val seen = match.version
            val turn = match.state.turn

            match = when {
                match.state.pile.lastOrNull()?.rank == Rank.JACK -> match.slapping(a, seen, took = 500 - ++slaps).run { if (outcome == null) slapping(b, seen, took = 600) else this }
                else -> checkNotNull(match.play(checkNotNull(turn), flip(turn), seen))
            }
        }
        val told = checkNotNull(match.results())

        assertEquals(listOf(slaps, 0), told.line("Slaps won"))
        assertNull(told.line("Wrong slaps"))
        assertEquals(listOf(500 - slaps, 600), told.line("Fastest slap"))
    }
}
