package com.sqftware.gamenight.games.snap

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.prompt
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.tables
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SnapContractTest : CardGameContract<SnapState>(Snap) {
    /** Nobody here is clocked. */
    override val statsBeyondRandomPlay = setOf("Fastest snap")

    override fun pack(players: Int, rules: Rules) = pack(rules[Snap.decks], rules[Snap.jokers])
}

/** A seat's cards are written as its deck and then its face-up pile, as in "2C 3C | 4C", each bottom card first. */
class SnapTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)
    private val d = Seat(3)

    private fun game(vararg seats: String, rules: Rules = Rules.DEFAULT): SnapState {
        val piles = seats.map { it.split("|").map(String::trim).map(::cards) }

        return Snap.deal(piles.map { it[0] }, piles.map { it.getOrElse(1) { emptyList() } }, rules)
    }

    private fun flip(seat: Seat) = Move.Flip(Snap.deck(seat), Snap.faceUp(seat))

    private fun SnapState.making(seat: Seat, move: Move) = Snap.making(this, seat, move)

    private fun SnapState.flipping(seat: Seat) = making(seat, flip(seat))

    private fun SnapState.snapping(seat: Seat) = making(seat, Snap.call)

    private fun SnapState.assertPile(expected: String, pile: PileId) = assertEquals(cards(expected), table[pile])

    @Test
    fun theWholePackIsDealtOutFaceDown() {
        val dealt = Snap.start(players = 3, Rules.DEFAULT, seed = 1)

        assertEquals(listOf(18, 17, 17), seats(3).map { dealt.table[Snap.deck(it)].size })
        assertTrue(Snap.view(dealt, a).piles.all { pile -> pile.pieces.all { it == null } })
    }

    @Test
    fun seatsTurnCardsInTurnOntoTheirOwnPilesAndAnySeatMaySnapAtAnyTime() {
        val dealt = game("2C 3C", "4C 5C", "6C 7C")
        assertEquals(listOf(flip(a), Snap.call), Snap.legalMoves(dealt, a))
        assertEquals(listOf(Snap.call), Snap.legalMoves(dealt, b))

        val turned = dealt.flipping(a).flipping(b)

        turned.assertPile("3C", Snap.faceUp(a))
        turned.assertPile("5C", Snap.faceUp(b))
        assertEquals(setOf(c), Snap.waitingOn(turned, able = seats(3).toSet()))
        assertEquals(a, turned.flipping(c).turn)
    }

    @Test
    fun seatsRaceFromAMatchToTheNextCardTurnedAfterIt() {
        assertFalse(Snap.isContested(game("2C | 3C", "4C | 9D")))
        assertFalse("a wrong snap wins no race", Snap.isContested(game("2C | 3C", "4C | 9D").snapping(a)))

        val matched = game("2C | 9C", "4C | 9D")
        assertTrue(Snap.isContested(matched))
        assertTrue("the snaps it beat are timed", Snap.isContested(matched.snapping(b)))
        assertFalse(Snap.isContested(matched.snapping(b).flipping(a)))
    }

    @Test
    fun theFirstToSnapAMatchPutsBothPilesUnderItsDeck() {
        val snapped = game("2C | 3C 9C", "4C | 9D", "6C 7C | 8C").snapping(c)

        snapped.assertPile("9D 9C 3C 6C 7C", Snap.deck(c))
        snapped.assertPile("", Snap.faceUp(a))
        snapped.assertPile("", Snap.faceUp(b))
        snapped.assertPile("8C", Snap.faceUp(c))
        assertEquals(a, snapped.turn)
        assertEquals(Notice("snaps first and takes the cards", c), Snap.notice(snapped, a))
    }

    @Test
    fun aSnapIsTimedFromTheMatchWhateverIsTurnedBesideIt() {
        val matched = game("2C 3C | 9C", "4C | 9D", "6C 7C | 8C")

        assertEquals(cards("9C 9D"), Snap.prompt(matched, a, Snap.call))
        assertEquals(cards("9C 9D"), Snap.prompt(matched.copy(turn = c).flipping(c), a, Snap.call))
        assertEquals("with nothing to call, each card turned is another", cards("3C 9D 8C"), Snap.prompt(matched.flipping(a), a, Snap.call))
    }

    private fun SnapState.assertTimes(vararg times: String) = assertEquals(times.mapIndexed { seat, time -> Fact("Snap", time, setOf(Seat(seat))) }, Snap.facts(this, a))

    private fun Match<SnapState>.snapping(seat: Seat, seen: Int, took: Int) = checkNotNull(play(seat, Snap.call, seen, took.milliseconds))

    private fun Match<SnapState>.flipping() = checkNotNull(play(state.turn, flip(state.turn), version))

    @Test
    fun everyoneIsToldHowFastEachSeatSnappedUntilTheNextSnap() {
        val matched = generateSequence(Match.start(Snap, players = 3, Rules.DEFAULT, seed = 1)) { it.flipping() }.first { Snap.isContested(it.state) }
        val seen = matched.version
        matched.state.assertTimes("–", "–", "–")

        val snapped = matched.snapping(b, seen, took = 420)
        assertEquals(Notice("snaps first in 0.42s", b), Snap.notice(snapped.state, a))

        // Beaten to it, before the match was seen to be gone and after
        val beaten = snapped.snapping(a, seen, took = 515).snapping(a, snapped.version + 1, took = 2_000).snapping(c, seen, took = 700)
        beaten.state.assertTimes("0.52s", "0.42s", "0.70s")
        assertEquals("a snap beaten to it costs nothing", snapped.state.table, beaten.state.table)
        assertEquals(Notice("snaps first in 0.42s", b), Snap.notice(beaten.state, a))

        assertNull("too late once another card is turned", snapped.flipping().play(c, Snap.call, seen, 900.milliseconds))

        val wrong = beaten.flipping().run { snapping(b, version, took = 300) }
        wrong.state.assertTimes("0.52s", "0.42s", "0.70s")
        assertEquals(Notice("snaps wrong and pays a card to everyone", b), Snap.notice(wrong.state, a))
    }

    @Test
    fun theFastestSnapOfEachSeatIsToldEvenOfOneThatIsAlwaysBeatenToIt() {
        var match = Match.start(Snap, players = 2, Rules.DEFAULT, seed = 1)
        var snaps = 0

        while (match.outcome == null) {
            val seen = match.version

            match = if (Snap.isContested(match.state) && !match.state.called) {
                match.snapping(a, seen, took = 500 - ++snaps).run { if (outcome == null) snapping(b, seen, took = 600) else this }
            } else {
                match.flipping()
            }
        }

        assertEquals(listOf(500 - snaps, 600), checkNotNull(match.results()).line("Fastest snap"))
    }

    @Test
    fun aStateReadsAsItDidBeforeSnapsWereTimedSoSavedGamesResume() {
        val snapped = game("2C | 9C", "4C | 9D").snapping(b)
        val timed = Snap.clocked(snapped, b, 420.milliseconds)

        assertEquals("SnapState(table=${timed.table}, contenders=${timed.contenders}, turn=$a, seed=0, called=true, notice=${snapped.notice})", timed.toString())
    }

    @Test
    fun oneSnapTakesEveryPileThatMatchesAnother() {
        game("2C | 9C", "3C | 8C", "4C | 9D", "5C | 8D").snapping(d).assertPile("8D 8C 9D 9C 5C", Snap.deck(d))
    }

    @Test
    fun aSnapBeatenToAMatchCostsNothingUntilTheNextCardIsTurned() {
        val snapped = game("2C 3C | 9C", "4C 5C | 9D").snapping(a)
        assertEquals(snapped, snapped.snapping(b))

        val next = snapped.flipping(a).snapping(b)

        next.assertPile("4C", Snap.deck(b))
    }

    @Test
    fun aWrongSnapPaysEveryOtherSeatACard() {
        val snapped = game("2C 3C 4C", "5C | 9D", "6C | 8C").snapping(a)

        snapped.assertPile("2C", Snap.deck(a))
        snapped.assertPile("4C 5C", Snap.deck(b))
        snapped.assertPile("3C 6C", Snap.deck(c))
        assertEquals(Notice("snaps wrong and pays a card to everyone", a), Snap.notice(snapped, b))
    }

    @Test
    fun aSeatPaysFromItsFaceUpPileWhenItsDeckRunsOutAndIsOutOnceItHasNothing() {
        val paid = game("2C | 3C", "5C", "6C").snapping(a)
        paid.assertPile("2C 5C", Snap.deck(b))
        paid.assertPile("3C 6C", Snap.deck(c))
        assertEquals(listOf(setOf(a)), paid.contenders.out)
        assertEquals(b, paid.turn)
        assertEquals(emptyList<Move>(), Snap.legalMoves(paid, a))

        val short = game("2C", "5C", "6C").snapping(a)
        short.assertPile("6C", Snap.deck(c))
    }

    @Test
    fun aSeatWhoseDeckHasRunOutShufflesItsFaceUpPileIntoItBeforeItTurnsACard() {
        val spent = game("4C | 2C 3C", "5C 2D").flipping(a)
        spent.assertPile("", Snap.deck(a))

        val shuffled = spent.flipping(b).flipping(a)

        shuffled.assertPile("", Snap.faceUp(a))
        assertEquals(cards("2C 3C 4C").toSet(), shuffled.table[Snap.deck(a)].toSet())
        assertEquals(a, shuffled.turn)

        val turned = shuffled.flipping(a)

        assertEquals(listOf(2, 1), listOf(Snap.deck(a), Snap.faceUp(a)).map { turned.table[it].size })
        assertEquals(b, turned.turn)
    }

    @Test
    fun aSnapBeatenToAMatchStillCostsNothingOnceAPileIsShuffled() {
        val shuffled = game("| 3C 4C", "3D | 9C", "6C | 9D").snapping(b).flipping(a)

        assertTrue(Snap.isContested(shuffled))
        assertEquals(shuffled, shuffled.snapping(c))
    }

    @Test
    fun aSeatWhoseLastCardsAreSnappedIsOutAndTheLastSeatInWins() {
        val one = game("| 9C", "4C | 9D", "6C | 8C").snapping(c)
        assertEquals(listOf(setOf(a)), one.contenders.out)
        assertEquals(b, one.turn)
        assertNull(Snap.outcome(one))

        val over = game("| 9C", "| 9D", "6C | 8C").snapping(c)
        assertEquals(outcomeOf(listOf(setOf(c), setOf(a, b))), Snap.outcome(over))
        assertEquals(Notice("wins the game", c), Snap.notice(over, a))
        assertEquals(emptySet<Seat>(), Snap.waitingOn(over, able = emptySet()))
    }

    @Test
    fun onceNoTwoSeatsHoldARankInCommonNothingCanMatchAndTheMostCardsWin() {
        val over = game("| 2C", "KC | KD", "QC QD | 3C").flipping(a)
        assertEquals(outcomeOf(listOf(setOf(c), setOf(b), setOf(a))), Snap.outcome(over))
        assertEquals(emptyList<Move>(), seats(3).flatMap { Snap.legalMoves(over, it) })

        assertEquals(outcomeOf(listOf(setOf(a, b), setOf(c))), Snap.outcome(game("| 2C 2D", "KC KD", "QC").flipping(a)))
        assertNull(Snap.outcome(game("| 2C", "2D | KD", "QC | 3C").flipping(a)))
    }

    /** The contract's players mostly snap wrong, which soon ends any game. */
    @Test
    fun playersWhoOnlySnapMatchesFinishTheGame() {
        for (players in Snap.tables) {
            for (seed in 1L..20L) {
                assertTrue("$players players, seed $seed", finishes(players, Random(seed)))
            }
        }
    }

    private fun finishes(players: Int, random: Random): Boolean {
        var state = Snap.start(players, Rules.DEFAULT, random.nextLong())

        repeat(20_000) {
            if (Snap.outcome(state) != null) {
                return true
            }

            val tops = seats(players).mapNotNull { state.table[Snap.faceUp(it)].lastOrNull()?.rank }
            val matched = tops.distinct().size < tops.size
            state = if (matched && random.nextInt(4) > 0) state.snapping(state.contenders.stillIn.random(random)) else state.flipping(state.turn)
        }

        return false
    }

    private fun pooled(vararg seats: String) = game(*seats, rules = Rules.DEFAULT.with(Snap.poolOption, true))

    @Test
    fun aWrongSnapPutsAFaceUpPileOnThePoolWhereThatIsTheRule() {
        val once = pooled("2C 5C | 3C 4C", "6C 7C | 8C", "JC | QC").snapping(a)

        once.assertPile("3C 4C", Snap.pool)
        once.assertPile("", Snap.faceUp(a))
        assertEquals(Notice("snaps wrong and pays the pool", a), Snap.notice(once, b))

        once.snapping(a).assertPile("3C 4C 5C", Snap.pool)
        once.snapping(b).assertPile("3C 4C 8C", Snap.pool)
    }

    @Test
    fun thePoolIsWonWithACardThatMatchesIt() {
        val turned = pooled("2C 4H | 4C", "6C 7C | 8C").snapping(a).flipping(a)
        assertTrue(Snap.isContested(turned))

        val won = turned.snapping(b)
        won.assertPile("", Snap.pool)
        assertEquals(cards("4C 4H 6C 7C").toSet(), won.table[Snap.deck(b)].toSet())
    }

    @Test
    fun aSeatThatPaysThePoolItsLastCardIsOut() {
        assertEquals(setOf(b, c), pooled("| 3C", "6C | 8C", "JC | QC").snapping(a).contenders.stillIn)
    }

    @Test
    fun aSnapBeatenToAMatchIsNotToldAsAWrongOne() {
        val told = Snap.results(game("2C | 9C", "2D | 9D"), players = 2, a to Snap.call, b to Snap.call, a to flip(a), b to flip(b), a to Snap.call)

        assertEquals(listOf(2, 0), told.line("Snaps won"))
        assertNull(told.line("Wrong snaps"))
        assertEquals(listOf(2, null), told.line("Most won at once"))
        assertEquals(listOf("2 snaps"), told.totals.map { "$it" })
    }
}
