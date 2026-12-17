package com.sqftware.gamenight.games.abalone

import com.sqftware.gamenight.table.EarlyEnd
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AbaloneTest : GameContract<AbaloneState>(Abalone) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val byPile = holes.associateBy { it.pile }

    /**
     * Marbles that go forward pass each other by, and those that push at random push each other back and forth: it always pushes one off if it can,
     * and otherwise mostly pushes, or moves up to theirs.
     */
    override fun choose(snapshot: Snapshot, random: Random): Move {
        val seen = holes.associateWith { snapshot.view.pile(it.pile)?.pieces?.singleOrNull() }
        val plays = snapshot.moves.filterIsInstance<Move.Play>().map { play -> listOf(play.from, play.to).map(byPile::getValue) }
        val theirs = seen.filterValues { it != null && it != plays.firstOrNull()?.let { (from) -> seen[from] } }.keys
        val (pushes, steps) = plays.partition { (_, to) -> to in theirs }
        val off = pushes.filter { (from, to) -> !to.line(Hex.ways.single { to in from.line(it).take(3) }).first { it !in theirs }.isOnBoard }
        val chosen = when {
            off.isNotEmpty() -> off.random(random)
            pushes.isNotEmpty() && random.nextBoolean() -> pushes.random(random)
            steps.isNotEmpty() && random.nextInt(4) > 0 -> steps.minBy { (_, to) -> theirs.minOf { (it - to).distance } + random.nextDouble() }
            else -> return checkNotNull(snapshot.sensibleMove(random))
        }

        return play(chosen[0], chosen[1])
    }

    /** Ann's turn, as black, with so many of his marbles [off] already. */
    private fun turn(hers: List<Hex>, his: List<Hex> = emptyList(), off: Int = 0) =
        AbaloneState(ann, hers.associateWith { ann } + his.associateWith { bob }, gutters = List(SIDES) { side -> List((off - side * PLACES).coerceIn(0, PLACES)) { bob } }, said = null)

    /** These holes along the middle row, by how far each is right of its center. */
    private fun row(vararg rights: Int) = rights.map { Hex(it, 0) }

    private fun done(at: Hex) = Move.Say("Done", at = listOf(at.pile))

    private fun AbaloneState.make(move: Move, seat: Seat = turn) = Abalone.making(this, seat, move)

    private fun AbaloneState.shove(from: Int, to: Int) = make(play(Hex(from, 0), Hex(to, 0)))

    /** How far right of the center each of hers is, and each of his. */
    private val AbaloneState.rights get() = listOf(ann, bob).map { seat -> marblesOf(seat).map { it.right }.sorted() }.let { (hers, his) -> hers to his }

    private fun AbaloneState.goes(from: Hex) = Abalone.legalMoves(this, turn).filterIsInstance<Move.Play>().filter { it.from == from.pile }.mapTo(mutableSetOf()) { byPile.getValue(it.to) }

    private fun AbaloneState.told(from: Hex, to: Hex) = play(from, to).let { move -> Abalone.tries(this, turn).single { it.move == move }.refusal(move) }

    @Test
    fun eachStartHas14MarblesEachInRowsAsTheOthersAreAndTheStandardOneIsNearestItsOwnSeat() {
        val rows = listOf(mapOf(4 to 5, 3 to 6, 2 to 3), mapOf(-4 to 2, -3 to 3, -2 to 2, 2 to 2, 3 to 3, 4 to 2), mapOf(-3 to 2, -2 to 3, -1 to 2, 1 to 2, 2 to 3, 3 to 2))

        for ((start, blackRows) in rows.withIndex()) {
            val state = Abalone.start(2, Rules.DEFAULT.with(Abalone.startOption, start), seed = 1)
            fun rowsOf(seat: Seat) = state.marblesOf(seat).groupingBy { it.down }.eachCount()

            assertEquals(61, Abalone.view(state, ann).piles.size)
            assertEquals("start $start", blackRows, rowsOf(state.black))
            assertEquals("start $start", blackRows.mapKeys { -it.key }, rowsOf(state.black.other))

            for (seat in listOf(ann, bob).takeIf { start == 0 }.orEmpty()) {
                val rows = Abalone.view(state, seat).piles.associate { it.id to (it.place as PilePlace.Cell).row }
                assertTrue("$seat", state.marblesOf(seat).all { rows.getValue(it.pile) > rows.getValue(Hex(0, 0).pile) })
            }
        }
    }

    @Test
    fun twoPushOneAndThreePushOneOrTwo() {
        assertEquals(listOf(-1, 0) to listOf(1), turn(row(-2, -1), row(0)).shove(-2, 0).rights)
        assertEquals(listOf(-2, -1, 0) to listOf(1), turn(row(-3, -2, -1), row(0)).shove(-3, 0).rights)
        assertEquals(listOf(-2, -1, 0) to listOf(1, 2), turn(row(-3, -2, -1), row(0, 1)).shove(-3, 0).rights)
    }

    @Test
    fun onlyTheHolesThatMarblesMovedIntoGlowAndEachSeatComesToHowManyItHasPushedOff() {
        val view = Abalone.view(turn(row(-3, -2, -1), row(0), off = 2).shove(-3, 0), ann)

        assertEquals(row(-2, -1, 0, 1).map { it.pile }.toSet(), view.piles.filter { Glow.MOVED in it.glow.values }.mapTo(mutableSetOf()) { it.id })
        assertEquals(listOf("Black pushed off 2 of 6", "White pushed off 0 of 6"), listOf(ann, bob).map { view.scoreOf(setOf(it)) })
    }

    @Test
    fun fourPushTwoWithTheFrontThreeAndTheFourthStays() {
        val four = turn(row(-4, -3, -2, -1), row(0, 1))

        assertEquals(listOf(-4, -2, -1, 0) to listOf(1, 2), four.shove(-3, 0).rights)
        assertEquals("At most three marbles move at once", four.told(Hex(-4, 0), Hex(0, 0)))
    }

    @Test
    fun asManyAsTheirsIsAStandoff() {
        for (count in 1..3) {
            val pac = turn((-count..-1).map { Hex(it, 0) }, (0 until count).map { Hex(it, 0) })

            assertTrue("$count against $count", Hex(0, 0) !in pac.goes(Hex(-count, 0)))
            assertEquals("It takes more marbles than theirs to push", pac.told(Hex(-count, 0), Hex(0, 0)))
        }
    }

    @Test
    fun theirsCannotBePushedIntoOneOfYours() {
        val sandwiched = turn(row(-2, -1, 1), row(0))

        assertTrue(Hex(0, 0) !in sandwiched.goes(Hex(-2, 0)))
        assertEquals("A marble of yours is in the way behind theirs", sandwiched.told(Hex(-2, 0), Hex(0, 0)))
    }

    @Test
    fun oneThatIsPushedOffLiesInTheGutterOfThatSide() {
        val pushed = turn(listOf(Hex(1, 1), Hex(2, 1)), listOf(Hex(3, 1), Hex(-4, 0))).make(play(Hex(1, 1), Hex(3, 1)))

        assertEquals(setOf(Hex(2, 1), Hex(3, 1)), pushed.marblesOf(ann))
        assertEquals(setOf(Hex(-4, 0)), pushed.marblesOf(bob))
        assertEquals(1, pushed.pushedOff(ann))
        assertEquals(Notice("pushes off a white marble", ann, Sound.DROP), pushed.said)
        assertEquals(bob, pushed.turn)

        // Along the lower right side for her, and so the upper left for him
        for (seat in listOf(ann, bob)) {
            val places = Abalone.view(pushed, seat).piles.associate { it.id.name to it.place as PilePlace.Cell }
            val (middle, gutter) = listOf("0,0", "gutter ${sideOf(Hex(4, 1))} 0").map(places::getValue)
            assertEquals("$seat", List(2) { seat == ann }, listOf(gutter.column > middle.column, gutter.row > middle.row))
        }
    }

    @Test
    fun yourOwnMarbleNeverGoesOff() {
        val corner = Hex(4, 0)

        assertEquals(setOf(Hex(3, 0), Hex(4, -1), Hex(3, 1)), turn(listOf(corner)).goes(corner))
        assertEquals("not along the row, out over the edge", setOf(Hex(2, 0), Hex(3, 1), Hex(3, -1), Hex(4, -1), Hex(2, 1)), turn(row(3, 4)).goes(Hex(3, 0)))
    }

    @Test
    fun aSideStepIsMadeAMarbleAtATimeAndPassesOnceThreeHaveGone() {
        val first = turn(row(0, 1, 2), row(-4)).make(play(Hex(0, 0), Hex(0, -1)))
        assertEquals(ann, first.turn)
        assertEquals(listOf(play(Hex(1, 0), Hex(1, -1)), done(Hex(0, -1))), Abalone.legalMoves(first, ann))

        val second = first.make(play(Hex(1, 0), Hex(1, -1)))
        assertEquals(listOf(play(Hex(2, 0), Hex(2, -1)), done(Hex(1, -1))), Abalone.legalMoves(second, ann))

        val third = second.make(play(Hex(2, 0), Hex(2, -1)))
        assertEquals(bob, third.turn)
        assertEquals(setOf(0, 1, 2).map { Hex(it, -1) }.toSet(), third.marblesOf(ann))
    }

    @Test
    fun aSideStepEndsWithDoneOrWhenNoneCanFollow() {
        val two = turn(row(0, 1), row(-4)).make(play(Hex(0, 0), Hex(0, -1))).let { it.make(done(Hex(0, -1))) }
        assertEquals(bob, two.turn)
        assertEquals(setOf(Hex(0, -1), Hex(1, 0)), two.marblesOf(ann))

        val alone = turn(listOf(Hex(0, 0), Hex(0, 1)), row(-4)).make(play(Hex(0, 0), Hex(0, -1)))
        assertEquals("one behind it goes along its way, not beside it", bob, alone.turn)
    }

    @Test
    fun whileASideStepGoesOnOnlyOneBesideItMayFollow() {
        val first = turn(row(0, 1, -3), row(-4)).make(play(Hex(0, 0), Hex(0, -1)))

        assertEquals("Only a marble in a row with it can follow it, the same way", first.told(Hex(-3, 0), Hex(-3, -1)))
        assertTrue("one that has moved says Done", Abalone.tries(first, ann).none { (it.move as? Move.Play)?.from == Hex(0, -1).pile })
        assertTrue("nor talk", Abalone.legalMoves(first, ann).none { it == EarlyEnd.DRAW.ask })
    }

    @Test
    fun theSixthMarblePushedOffWins() {
        val won = turn(listOf(Hex(1, 1), Hex(2, 1)), listOf(Hex(3, 1)), off = 5).make(play(Hex(1, 1), Hex(3, 1)))

        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bob))), Abalone.outcome(won))
        assertEquals(Notice("wins", ann, Sound.CHEER), won.said)
        assertEquals(6, won.gutters.sumOf { it.size })
    }

    @Test
    fun aSeatThatCannotMoveLoses() {
        val hemmed = turn(listOf(Hex(3, 0), Hex(4, -1), Hex(3, 1), Hex(-4, 0)), listOf(Hex(4, 0)))

        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bob))), Abalone.outcome(hemmed.make(play(Hex(-4, 0), Hex(-3, 0)))))
    }

    @Test
    fun aDrawIsTheOtherSeatsToAcceptAndAResignationNeedsAYes() {
        val start = turn(row(-2), row(2))
        val asked = start.make(EarlyEnd.DRAW.ask)
        assertEquals(Notice("offers a draw", ann), asked.said)
        assertEquals(outcomeOf(listOf(setOf(ann, bob))), Abalone.outcome(asked.make(EarlyEnd.DRAW.yes, bob)))
        assertTrue(EarlyEnd.DRAW.ask !in Abalone.legalMoves(asked.make(EarlyEnd.DRAW.no, bob), ann))

        val resigning = start.make(EarlyEnd.RESIGNING.ask)
        assertNull(Abalone.outcome(resigning))
        assertEquals(outcomeOf(listOf(setOf(bob), setOf(ann))), Abalone.outcome(resigning.make(EarlyEnd.RESIGNING.yes)))
    }
}
