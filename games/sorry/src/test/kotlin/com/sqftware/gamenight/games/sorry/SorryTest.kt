package com.sqftware.gamenight.games.sorry

import com.sqftware.gamenight.games.sorry.Sorry.draw
import com.sqftware.gamenight.games.sorry.Sorry.isSliding
import com.sqftware.gamenight.games.sorry.Sorry.pass
import com.sqftware.gamenight.games.sorry.Sorry.pile
import com.sqftware.gamenight.games.sorry.Sorry.steps
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SorryTest : GameContract<SorryState>(Sorry) {
    private val ann = Seat(0)
    private val bea = Seat(1)

    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))

    /** The rest are in Start. */
    private fun at(vararg spots: Int) = spots.toList() + List(4 - spots.size) { START }

    /** Ann, who is yellow, has just drawn [card] against Bea, who is red. Their circles are half the track apart. */
    private fun drawn(card: Print, ann: List<Int>, bea: List<Int> = at()) =
        Sorry.deal(listOf(Print.PACE_3, card).map(::PrintedCard), listOf(ann, bea), this.ann).let { Sorry.play(it, this.ann, draw) }

    private val SorryState.next get() = checkNotNull(Sorry.onward(this))
    private val SorryState.moves get() = Sorry.legalMoves(this, turn)

    /** Where the mover's pawns can go, from where. */
    private val SorryState.ways get() = steps().map { spots[turn.index][it.index] to it.to }.toSet()

    private fun SorryState.goes(from: Int, to: Int): SorryState {
        val move = moves.filterIsInstance<Move.Play>().single { it.from == pile(turn, from) && it.to == pile(turn, to) }

        return Sorry.play(this, turn, move.copy(positions = move.positions.take(1)))
    }

    /** What Bea's red pawn counts a spot of Ann's as, half the track away. */
    private fun across(spot: Int) = Side.RED.spot(Side.YELLOW.square(spot))

    @Test
    fun thePackHasFiveOnesFourOfEachOtherAndNoSixOrNine() {
        assertEquals(45, Sorry.cards.size)
        assertEquals(5, Sorry.cards.count { it.print == Print.PACE_1 })
        assertEquals(setOf("1", "2", "3", "4", "5", "7", "8", "10", "11", "12", "Sorry!"), Sorry.cards.map { it.print.word }.toSet())
    }

    @Test
    fun onlyAOneOrATwoStartsAPawn() {
        val inStart = at()

        for (card in Print.entries.filter { it.word in listOf("1", "2") }) assertEquals(setOf(START to 0), drawn(card, inStart).ways)
        for (card in listOf(Print.PACE_3, Print.PACE_4, Print.PACE_7, Print.PACE_10, Print.PACE_11, Print.PACE_SORRY)) {
            val stuck = drawn(card, inStart)

            assertEquals("$card", emptyList<Move>(), stuck.moves)
            assertEquals("$card", bea, stuck.next.turn)
        }
        assertEquals("with one of one's own on the circle", setOf(0 to 1), drawn(Print.PACE_1, listOf(START, START, START, 0)).ways)
    }

    @Test
    fun afterATwoItsPlayerDrawsAgainEvenWithoutAMove() {
        val started = drawn(Print.PACE_2, at()).goes(START, 0)
        assertEquals(ann to listOf(draw), started.turn to started.moves)

        val stuck = drawn(Print.PACE_2, listOf(HOME, HOME, HOME, HOME - 1))
        assertEquals(ann to listOf(draw), stuck.next.run { turn to moves })
    }

    @Test
    fun theStatsTellWhoSentWhomBack() {
        val start = Sorry.deal(listOf(Print.PACE_8, Print.PACE_5, Print.PACE_3).map(::PrintedCard), listOf(listOf(53, HOME, HOME, HOME), at(across(56))), ann)
        fun going(from: Int, to: Int) = ann to Move.Play(start.pile(ann, from), listOf(0), start.pile(ann, to), most = 1)

        val results = Sorry.results(start, players = 2, ann to draw, going(53, 56), bea to draw, ann to draw, going(56, HOME))

        assertEquals(listOf(4, 0), results.line("Pawns home"))
        assertEquals(listOf(1, 0), results.line("Sent others back"))
        assertEquals(listOf(0, 1), results.line("Sent back to Start"))
        assertEquals(listOf(0, 1), results.line("Nowhere to go"))
    }

    @Test
    fun whoeverIsLandedOnGoesBackToStartAndOnesOwnCannotBe() {
        val bumped = drawn(Print.PACE_3, at(10), at(across(13), 20)).goes(10, 13)

        assertEquals(listOf(at(13), listOf(START, 20, START, START)), bumped.spots)
        assertEquals("goes 3 and sends {1} back to Start", bumped.said.text)
        assertEquals(setOf(13 to 16), drawn(Print.PACE_3, at(10, 13)).ways)
    }

    @Test
    fun aPawnGetsHomeByTheExactNumberOnly() {
        assertEquals(setOf(61 to HOME), drawn(Print.PACE_3, listOf(61, 62, START, HOME)).ways)
        assertEquals(setOf(ENTRY to 61), drawn(Print.PACE_3, at(ENTRY)).ways)
    }

    @Test
    fun aPawnThatBacksUpPastItsCircleCanGoIntoTheSafetyZone() {
        assertEquals(setOf(0 to 56, 2 to ENTRY), drawn(Print.PACE_4, at(0, 2)).ways)
        assertEquals("out of the safety zone", setOf(60 to 56), drawn(Print.PACE_4, at(60)).ways)
        // One back from its circle it has yet to go around, and two back it has not
        assertEquals(setOf(0 to BEHIND, 0 to 10), drawn(Print.PACE_10, at(0)).ways)
        assertEquals(setOf(BEHIND to ENTRY, BEHIND to 9), drawn(Print.PACE_10, at(BEHIND)).ways)
    }

    /** The long one of green's starts 20 spaces on from yellow's circle, and the short one 12. */
    @Test
    fun aPawnSlidesOnOtherColorsAndSendsBackAllInTheWay() {
        val landed = drawn(Print.PACE_5, at(15, 22), at(across(21), across(24), across(25))).goes(15, 20)
        assertEquals(at(20, 22), landed.spots.first())
        assertEquals(emptyList<Move>(), landed.moves)

        val slid = landed.next
        assertEquals(listOf(at(24), listOf(START, START, across(25), START)), slid.spots)
        assertEquals("goes 5, then slides and sends their own pawn and {1} back to Start", slid.said.text)
        assertEquals(bea, slid.turn)

        assertEquals(listOf(15), drawn(Print.PACE_3, at(9)).goes(9, 12).next.spots.first().take(1))
    }

    @Test
    fun aPawnStaysPutOnASlideOfItsOwnColor() {
        // Past its circle, and behind it
        for ((from, to) in listOf(0 to 5, 52 to 57)) {
            val stayed = drawn(Print.PACE_5, listOf(from, START, START, START)).goes(from, to)

            assertFalse(stayed.isSliding)
            assertEquals(bea, stayed.turn)
        }
    }

    @Test
    fun aSevenIsSplitBetweenTwoPawnsThatUseAllOfIt() {
        assertEquals("one pawn goes all of it", setOf(30 to 37), drawn(Print.PACE_7, at(30)).ways)

        val card = drawn(Print.PACE_7, at(60, 30))
        assertEquals((3..6).map { 30 to 30 + it }.toSet() + (30 to 37) + (1..4).map { 60 to 60 + it }, card.ways)

        val home = card.goes(60, HOME)
        assertEquals(ann to 3, home.turn to home.left)
        assertEquals("the same pawn can't go twice", setOf(30 to 33), home.ways)
        assertEquals(at(HOME, 33) to bea, home.goes(30, 33).run { spots.first() to turn })
    }

    @Test
    fun aSevenIsNotSplitWhereItsFirstPartSendsBackThePawnForTheRest() {
        // By sliding from 20 to 24
        val card = drawn(Print.PACE_7, at(19, 23))

        assertTrue(19 to 20 !in card.ways)
        assertTrue(19 to 21 in card.ways)
    }

    @Test
    fun anElevenTradesPlacesOnTheTrackAlone() {
        val card = drawn(Print.PACE_11, at(30, 60), listOf(across(44), 61, START, HOME))
        assertEquals(setOf(30 to 41, 30 to 44), card.ways)
        assertFalse("it can go forward", pass in card.moves)

        val traded = card.goes(30, 44)
        assertEquals(listOf(at(44, 60), listOf(across(30), 61, START, HOME)), traded.spots)
        assertEquals("trades places with {1}", traded.said.text)
    }

    @Test
    fun anElevenCanBePassedOnlyWhereNoPawnCanGoForward() {
        val card = drawn(Print.PACE_11, at(56), at(across(40)))

        assertEquals(setOf(56 to 40), card.ways)
        assertEquals(bea, Sorry.play(card, ann, pass).turn)
    }

    @Test
    fun aTradeOntoASlideSlides() {
        val traded = drawn(Print.PACE_11, at(22), at(across(20))).goes(22, 20)
        assertTrue(traded.isSliding)

        // Over whoever it traded with
        assertEquals(listOf(at(24), at()), traded.next.spots)
    }

    @Test
    fun aSorryCardTakesTheSpaceOfAnyOpponentOnTheTrack() {
        val card = drawn(Print.PACE_SORRY, at(30), listOf(across(44), 61, 3, HOME))
        assertEquals(setOf(START to 44, START to 33), card.ways)

        val bumped = card.goes(START, 44)
        assertEquals(listOf(at(30, 44), listOf(START, 61, 3, HOME)), bumped.spots)
        assertEquals("says Sorry! to {1}", bumped.said.text)

        assertEquals("with none left in Start", emptyList<Move>(), drawn(Print.PACE_SORRY, listOf(30, 31, 32, HOME), listOf(3, 4, 5, 6)).moves)
    }

    @Test
    fun theFirstWithEveryPawnHomeWinsAndTheOthersPlaceByHowFarTheyCame() {
        val before = Sorry.start(3, Rules.DEFAULT, seed = 1)
        val won = before.copy(spots = listOf(listOf(HOME, HOME, HOME, HOME), at(HOME), at(HOME, 20)))

        assertNull(Sorry.outcome(before))
        assertEquals(outcomeOf(listOf(setOf(ann), setOf(Seat(2)), setOf(bea)), mapOf(1 to "pawns farther along")), Sorry.outcome(won))
    }

    @Test
    fun theDiscardsMakeANewPackOnceItRunsOut() {
        val empty = Sorry.deal(emptyList(), listOf(at(), at()), ann, discarded = Sorry.cards)
        val shuffled = empty.next

        assertEquals(Sorry.cards.toSet() to 45, shuffled.table[Sorry.pack].run { toSet() to size })
        assertEquals(ann to emptyList<PrintedCard>(), shuffled.turn to shuffled.table[Sorry.discards])
    }

    @Test
    fun nobodySeesWhatIsNextInThePack() {
        val view = Sorry.view(Sorry.start(2, Rules.DEFAULT, seed = 1), ann)

        assertTrue(view.piles.single { it.id == Sorry.pack }.pieces.run { size == 45 && all { it == null } })
        assertEquals(listOf(PrintedCard(Print.PACE_8)), Sorry.view(drawn(Print.PACE_8, at()), bea).piles.single { it.id == Sorry.card }.pieces)
    }

    @Test
    fun theSpacesGoAroundTheBoardFromItsUpperLeftCorner() {
        fun Side.at(spot: Int) = place(spot, isTaken = false).run { (column - 2) / 4 to (row - 2) / 4 }

        assertEquals("each color's circle", listOf(4 to 0, 15 to 4, 11 to 15, 0 to 11), Side.entries.map { it.at(0) })
        assertEquals("where its safety zone starts", listOf(2 to 1, 14 to 2, 13 to 14, 1 to 13), Side.entries.map { it.at(SAFETY.first) })
        for (side in Side.entries) assertEquals(TRACK.toList(), TRACK.map { side.spot(side.square(it)) })
    }
}
