package com.sqftware.gamenight.games.chutesandladders

import com.sqftware.gamenight.games.chutesandladders.ChutesAndLadders.number
import com.sqftware.gamenight.games.chutesandladders.ChutesAndLadders.spin
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ChutesAndLaddersTest : GameContract<ChutesAndLaddersState>(ChutesAndLadders) {
    private val ann = Seat(0)
    private val bea = Seat(1)
    private val anyNumber = Rules.DEFAULT.with(ChutesAndLadders.exact, false)

    /** With Ann to spin, and the players on these squares. */
    private fun at(vararg squares: Int, rules: Rules = Rules.DEFAULT) =
        ChutesAndLadders.start(squares.size, rules, seed = 7).copy(turn = ann, squares = squares.toList())

    /** Every state from where the arrow stops on [number] to where the next player is to spin. */
    private fun ChutesAndLaddersState.spinning(number: Int) =
        generateSequence(ChutesAndLadders.play(this, turn, spin).copy(degrees = ChutesAndLadders.SPINS.entries.first { it.value == number }.key)) { ChutesAndLadders.onward(it) }.toList()

    private fun ChutesAndLaddersState.spins(number: Int) = spinning(number).last()

    @Test
    fun aPawnGoesOneSquareAtATimeAndThenItIsTheNextPlayersTurn() {
        val states = at(0, 10).spinning(5)

        assertEquals(listOf(0, 0, 1, 2, 3, 4, 5), states.map { it.squares[0] })
        assertEquals(Triple(bea, listOf(5, 10), "spins 5"), states.last().run { Triple(turn, squares, said.text) })
    }

    @Test
    fun aPawnThatStopsAtALadderClimbsIt() {
        val climbed = at(3, 0).spins(6)

        assertEquals(listOf(31, 0), climbed.squares)
        assertEquals("mows the lawn and climbs to 31", climbed.said.text)
        assertEquals(bea, climbed.turn)
    }

    @Test
    fun aPawnThatStopsAtAChuteGlidesDownAlongItsBendsAllAtOnce() {
        val states = at(84, 0).spinning(3)
        val slid = states.last()
        val gliding = states.flatMap { state -> ChutesAndLadders.view(state, bea).piles.filter { it.via.isNotEmpty() } }.single()

        assertEquals(listOf(24, 0) to "takes from the cookie jar and slides down to 24", slid.squares to slid.said.text)
        assertEquals(middle(24).place to RIDES.getValue(87).between.map { it.place }, gliding.place to gliding.via)
    }

    @Test
    fun nothingHappensToAPawnThatPassesALadderOrAChuteOrStopsAtItsOtherEnd() {
        assertEquals(10, at(7, 0).spins(3).squares[0])
        assertEquals(50, at(46, 0).spins(4).squares[0])
        for (end in RIDES.values.map { it.to }.filter { it < GOAL }) {
            assertEquals(end, at(end - 1, 0).spins(1).squares[0])
        }
    }

    @Test
    fun aHundredTakesAnExactSpinUnlessTheHouseRuleSaysOtherwise() {
        val over = at(97, 0).spins(4)
        assertEquals(Triple(listOf(97, 0), bea, "spins 4, too many to land on 100"), Triple(over.squares, over.turn, over.said.text))
        assertNull(ChutesAndLadders.outcome(over))

        for (won in listOf(at(97, 0).spins(3), at(97, 0, rules = anyNumber).spins(4), at(76, 0).spins(4))) {
            assertEquals(listOf(100, 0), won.squares)
            assertEquals(listOf(setOf(ann), setOf(bea)), ChutesAndLadders.outcome(won)?.places)
        }
    }

    @Test
    fun theStatsTellWhoClimbedAndWhoSlid() {
        val start = (0L..5000).map { at(97, 79).copy(seed = it) }.first { start ->
            val slid = ChutesAndLadders.making(start, ann, spin)

            slid.squares[0] == 78 && ChutesAndLadders.making(slid, bea, spin).squares[1] == GOAL
        }
        val results = ChutesAndLadders.results(start, players = 2, ann to spin, bea to spin)

        assertEquals(listOf(0, 1) to listOf(null, 20), results.line("Ladders climbed") to results.line("Biggest climb"))
        assertEquals(listOf(1, 0) to listOf(20, null), results.line("Chutes slid down") to results.line("Longest slide"))
    }

    @Test
    fun everyPawnStandsOnItsOwnSquareHoweverManyShareIt() {
        for (square in 1..GOAL) {
            for (place in (1..4).flatMap { sharing -> PAWNS.places(List(sharing) { middle(square).foot }) }) {
                val (across, up) = ((place.column + place.columns / 2.0 - 1.8) / 11.67).toInt() to ((121.2 - place.row - place.rows) / 11.68).toInt()

                assertEquals("$square at $place", middle(square).run { x.toInt() to y.toInt() }, across to up)
            }
        }
    }

    @Test
    fun aPawnAloneStandsInTheMiddleOfItsSquareAsInAnyOther() {
        for (square in 1..GOAL) {
            val place = middle(square).place
            val (across, down) = middle(square).foot

            assertTrue("$square at $place", abs(place.column + place.columns / 2.0 - across) <= 0.5 && abs(place.row + place.rows - down) <= 0.5)
        }
    }

    @Test
    fun theArrowStopsOnEveryNumberAndNeverNearALine() {
        val stops = generateSequence(at(0, 0)) { ChutesAndLadders.play(it.copy(isSpinning = false, left = 0), ann, spin) }.drop(1).take(600).toList()

        assertEquals((1..6).toSet(), stops.map { it.number }.toSet())
        assertTrue(ChutesAndLadders.SPINS.keys.none { (it + 30) % 60 in listOf(0, 1, 2, 3, 57, 58, 59) })
    }

    /** Read off a photo of the board of 1979. */
    @Test
    fun theLaddersAndChutesAreThoseOfTheRealBoard() {
        val (ladders, chutes) = RIDES.mapValues { it.value.to }.toList().partition { (from, to) -> to > from }

        assertEquals(listOf(1 to 38, 4 to 14, 9 to 31, 21 to 42, 28 to 84, 36 to 44, 51 to 67, 71 to 91, 80 to 100), ladders)
        assertEquals(listOf(16 to 6, 47 to 26, 49 to 11, 56 to 53, 62 to 19, 64 to 60, 87 to 24, 93 to 73, 95 to 75, 98 to 78), chutes)
    }
}
