package com.sqftware.gamenight.games.mancala

import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Orb
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.matchFrom
import com.sqftware.gamenight.table.mayResign
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MancalaTest : GameContract<MancalaState>(Mancala) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    /** Ann's turn, with so many stones in each of her pits and her store, and then in Bob's. */
    private fun turn(hers: String, his: String) = MancalaState("$hers $his".split(' ').map { count -> List(count.toInt()) { Orb(Dye.BLUE) } }, ann, said = null)

    private fun MancalaState.counts(seat: Seat) = (pits(seat) + store(seat)).joinToString(" ") { "${holes[it].size}" }

    private fun MancalaState.scoop(pit: Int, seat: Seat = turn) = Mancala.making(this, seat, Move.Take(pile(pits(seat).first + pit - 1), hand(seat)))

    /** Taps whatever has been won. */
    private fun MancalaState.store() = Mancala.making(this, turn, Mancala.legalMoves(this, turn).first())

    private fun MancalaState.assertCounts(hers: String, his: String) = assertEquals(hers to his, counts(ann) to counts(bob))

    @Test
    fun everyPitStartsWithAsManyStonesAndEitherSeatMayGoFirst() {
        val starts = (1L..20L).map { Mancala.start(2, Rules.DEFAULT, it) }

        starts.forEach { it.assertCounts("4 4 4 4 4 4 0", "4 4 4 4 4 4 0") }
        assertEquals(setOf(ann, bob), starts.mapTo(mutableSetOf()) { it.turn })

        Mancala.start(2, Rules.DEFAULT.with(Mancala.stonesOption, 6), seed = 1).assertCounts("6 6 6 6 6 6 0", "6 6 6 6 6 6 0")
    }

    @Test
    fun theStonesOfAPitAreSownOneAtATime() {
        val first = Mancala.play(turn("4 4 4 4 4 4 0", "4 4 4 4 4 4 0"), ann, Move.Take(pile(1), hand(ann)))
        val shown = generateSequence(first, Mancala::onward).map { state -> Mancala.view(state, ann).piles.run { take(7) + first { it.id == hand(ann) } }.map { it.pieces.size } }.toList()

        assertEquals(listOf("40444404", "40544403", "40554402", "40555401", "40555500").map { counts -> counts.map(Char::digitToInt) }, shown)
        assertEquals(setOf(ann), Mancala.waitingOn(first, emptySet()))
    }

    @Test
    fun sowingGoesOnIntoTheOtherSeatsPitsButPastItsStore() {
        val sown = turn("0 1 1 1 1 9 0", "1 1 1 1 1 1 5").scoop(6)

        sown.assertCounts("1 2 1 1 1 0 1", "2 2 2 2 2 2 5")
        assertEquals(bob, sown.turn)
    }

    @Test
    fun aLastStoneInItsOwnStoreGoesAgain() {
        val again = turn("4 4 4 4 4 4 0", "4 4 4 4 4 4 0").scoop(3)

        assertEquals(ann, again.turn)
        assertEquals(Notice("goes again", ann), again.said)
    }

    @Test
    fun aLastStoneInAnEmptyPitOfItsOwnCapturesItAndTheStonesAcross() {
        val caught = turn("1 0 4 4 4 4 2", "4 4 4 4 5 4 0").scoop(1)
        assertEquals(setOf(pile(1), pile(11)), Mancala.legalMoves(caught, ann).map { (it as Move.Take).from }.toSet())
        assertEquals(setOf(pile(1), pile(11)), Mancala.view(caught, bob).piles.filter { Glow.WON in it.glow.values }.map { it.id }.toSet())
        assertTrue(Mancala.legalMoves(caught, bob).isEmpty())

        val stored = caught.store()
        stored.assertCounts("0 0 4 4 4 4 8", "4 4 4 4 0 4 0")
        assertEquals(bob, stored.turn)
    }

    @Test
    fun nothingIsCapturedFromAnEmptyPitOrByAStoneOnTheOtherSide() {
        assertEquals(bob, turn("1 0 4 4 4 4 2", "4 4 4 4 0 4 0").scoop(1).turn)
        turn("4 4 4 4 4 2 0", "0 4 4 4 4 4 0").scoop(6).run {
            assertEquals(bob, turn)
            assertTrue(won.isEmpty())
        }
    }

    @Test
    fun inAnAvalancheALastStoneAmongOthersScoopsThemUpAndKeepsGoing() {
        val first = Mancala.play(turn("1 3 0 0 0 1 0", "1 1 0 1 1 1 0").copy(avalanche = true), ann, Move.Take(pile(0), hand(ann)))
        val steps = generateSequence(first, Mancala::onward).toList()

        // The last stone is seen to land before the pit is scooped up
        assertEquals(listOf(3 to 1, 4 to 0, 0 to 4, 0 to 3), steps.take(4).map { it.holes[1].size to it.hand.size })
        assertTrue(steps.dropLast(1).all { Mancala.waitingOn(it, emptySet()) == setOf(ann) })

        steps.last().assertCounts("0 0 1 1 1 0 1", "0 2 1 1 1 1 0")
        assertEquals(bob, steps.last().turn)
    }

    @Test
    fun anAvalancheCapturesNothingAndGoesAgainFromItsStore() {
        turn("1 0 4 4 4 4 2", "4 4 4 4 5 4 0").copy(avalanche = true).scoop(1).run {
            assertCounts("0 1 4 4 4 4 2", "4 4 4 4 5 4 0")
            assertEquals(bob, turn)
        }

        assertEquals(ann, turn("4 4 4 4 4 4 3", "4 4 4 4 4 4 0").copy(avalanche = true).scoop(3).turn)
    }

    @Test
    fun aLapAroundTheBoardCanCaptureInThePitItBeganIn() {
        val caught = turn("13 1 1 1 1 1 0", "1 1 1 1 1 1 0").scoop(1)

        assertEquals(setOf(0, 12), caught.won)
        caught.store().assertCounts("0 2 2 2 2 2 4", "2 2 2 2 2 0 0")
    }

    @Test
    fun onceASideIsEmptyTheOtherSeatKeepsWhatIsLeft() {
        val last = turn("0 0 0 0 0 1 24", "0 3 0 0 0 1 19").scoop(6)
        assertEquals(bob, last.turn)
        assertEquals(Notice("keeps the last 4 stones", bob), last.said)
        assertNull(Mancala.outcome(last))

        val over = last.store()
        over.assertCounts("0 0 0 0 0 0 25", "0 0 0 0 0 0 23")
        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bob))), Mancala.outcome(over))
        assertEquals(Notice("wins, 25 to 23", ann), over.said)
    }

    @Test
    fun asManyStonesEachIsATie() {
        val over = turn("0 0 0 0 0 1 23", "0 0 0 0 0 0 24").scoop(6)

        assertEquals(outcomeOf(listOf(setOf(ann, bob))), Mancala.outcome(over))
    }

    @Test
    fun eachSeatHasItsOwnPitsOnTheLeftAndItsStoreNearest() {
        val start = Mancala.start(2, Rules.DEFAULT, seed = 1)

        for (seat in listOf(ann, bob)) {
            val places = Mancala.view(start, seat).piles.associate { it.id to it.place }.mapValues { it.value as? PilePlace.Cell }

            assertEquals((1..6).map { 0 to it } + (0 to 7), (pits(seat) + store(seat)).map { checkNotNull(places[pile(it)]).run { column to row } })
            // So that what is captured lies across
            assertTrue(pits(seat).all { places[pile(it)]?.row == places[pile(12 - it)]?.row })
        }
    }

    @Test
    fun noStoneIsEverLost() = everyMatch { match, told ->
        val stones = match.state.run { holes.flatten() + hand }.groupingBy { it }.eachCount()

        assertEquals(told, 1, stones.values.distinct().size)
        assertEquals(told, stones.values.sum(), match.snapshot(ann).view.piles.sumOf { it.pieces.size })
    }

    @Test
    fun whatIsLeftAtTheEndIsNotCaptured() {
        fun storing(seat: Seat, pit: Int) = seat to Move.Take(pile(pit), pile(store(seat)))

        val last = turn("1 0 0 0 0 0 2", "0 0 0 0 5 1 0")
        val results = Mancala.results(last, players = 2, ann to Move.Take(pile(0), hand(ann)), storing(ann, 1), storing(bob, 12))

        assertEquals(listOf(6, 0), results.line("Stones captured"))
        assertEquals(listOf(6, null), results.line("Biggest capture"))
    }

    @Test
    fun aSeatMayResignInItsTurnButNotWhileItSows() {
        val start = turn(hers = "4 4 4 4 4 4 0", his = "4 4 4 4 4 4 0")
        val scooped = Mancala.play(start, ann, Move.Take(pile(pits(ann).first), hand(ann)))

        assertEquals(listOf(ann), Mancala.matchFrom(start, players = 2).mayResign)
        assertEquals(emptyList<Seat>(), Mancala.matchFrom(scooped, players = 2).mayResign)
    }
}
