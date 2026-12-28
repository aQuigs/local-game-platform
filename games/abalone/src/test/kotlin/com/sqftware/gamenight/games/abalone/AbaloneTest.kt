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
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.watched
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AbaloneTest : GameContract<AbaloneState>(Abalone) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    /**
     * Marbles that go forward pass each other by, and those that push at random push each other back and forth: it always pushes one off if it can,
     * and otherwise mostly pushes, or moves up to theirs.
     */
    override fun choose(snapshot: Snapshot, random: Random): Move {
        val seen = holes.associateWith { snapshot.view.pile(it.pile)?.pieces?.singleOrNull() }
        val plays = snapshot.moves.filterIsInstance<Move.Play>().map { play -> listOf(play.from, play.to).map(holeOf::getValue) }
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

    private fun AbaloneState.goes(from: Hex) = Abalone.legalMoves(this, turn).filterIsInstance<Move.Play>().filter { it.from == from.pile }.mapTo(mutableSetOf()) { holeOf.getValue(it.to) }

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
        assertEquals(listOf("Pushed off 2 of 6", "Pushed off 0 of 6"), listOf(ann, bob).map { view.scoreOf(setOf(it)) })
    }

    @Test
    fun fourPushTwoWithTheFrontThreeAndTheFourthStays() {
        val four = turn(row(-4, -3, -2, -1), row(0, 1))

        assertEquals(listOf(-4, -2, -1, 0) to listOf(1, 2), four.shove(-3, 0).rights)
        assertTrue(Hex(0, 0) !in four.goes(Hex(-4, 0)))
    }

    @Test
    fun asManyAsTheirsIsAStandoff() {
        for (count in 1..3) {
            val pac = turn((-count..-1).map { Hex(it, 0) }, (0 until count).map { Hex(it, 0) })

            assertTrue("$count against $count", Hex(0, 0) !in pac.goes(Hex(-count, 0)))
        }
    }

    @Test
    fun theirsCannotBePushedIntoOneOfYours() {
        val sandwiched = turn(row(-2, -1, 1), row(0))

        assertTrue(Hex(0, 0) !in sandwiched.goes(Hex(-2, 0)))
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

        assertEquals(listOf(play(Hex(1, 0), Hex(1, -1)), done(Hex(0, -1))), Abalone.legalMoves(first, ann))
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
    fun aDrawIsTheOtherSeatsToAccept() {
        val start = turn(row(-2), row(2))
        val asked = start.make(EarlyEnd.DRAW.ask)
        assertEquals(Notice("offers a draw", ann), asked.said)
        assertEquals(outcomeOf(listOf(setOf(ann, bob))), Abalone.outcome(asked.make(EarlyEnd.DRAW.yes, bob)))
        assertTrue(EarlyEnd.DRAW.ask !in Abalone.legalMoves(asked.make(EarlyEnd.DRAW.no, bob), ann))
    }

    /** Bob's turn, with marbles along the middle row from its left end on, by whose they are, and [others] elsewhere. */
    private fun rowOf(row: String, players: Int, others: Map<Hex, Seat> = emptyMap()) =
        AbaloneState(ann, row.withIndex().mapNotNull { (at, whose) -> whose.digitToIntOrNull()?.let { Hex(at - 4, 0) to Seat(it) } }.toMap() + others, bob, said = null, players = players)

    /** With so many marbles of [whose] that each of three players has pushed off. */
    private fun AbaloneState.having(vararg pushedOff: Int, whose: Seat): AbaloneState {
        val lying = pushedOff.flatMapIndexed { seat, count -> kept(Seat(seat)).zip(listOf(minOf(count, PLACES), maxOf(count - PLACES, 0))) }.toMap()

        return copy(gutters = List(SIDES) { side -> List(lying[side] ?: 0) { whose } })
    }

    private fun AbaloneState.row() = (-4..4).map { marbles[Hex(it, 0)]?.index }.dropLastWhile { it == null }

    @Test
    fun moreThanTwoStartWithTheirMarblesAlongASideOfTheirOwnInTurnClockwise() {
        for ((players, each) in listOf(3 to 11, 4 to 9)) {
            val state = Abalone.start(players, Rules.DEFAULT, seed = 1)
            val middles = seats(players).map { nth ->
                val seat = state.black.after(players, steps = nth.index)
                assertEquals(each, state.marblesOf(seat).size)

                val places = Abalone.view(state, seat).piles.associate { it.id to it.place as PilePlace.Cell }
                assertTrue("$seat of $players", state.marblesOf(seat).all { places.getValue(it.pile).row > places.getValue(Hex(0, 0).pile).row - if (players == 3) 8 else 0 })

                val fromFirst = Abalone.view(state, state.black).piles.associate { it.id to it.place as PilePlace.Cell }
                state.marblesOf(seat).map { fromFirst.getValue(it.pile) }.let { cells -> cells.map { it.column }.average() - 48 to cells.map { it.row }.average() - 41 }
            }

            // Down is the near side, from where each is less than half a turn clockwise of the one before
            for ((one, next) in (middles + middles.first()).zipWithNext()) {
                assertTrue("$players: $one, then $next", one.first * next.second - one.second * next.first > 0)
            }
        }
    }

    @Test
    fun withThreePlayersThreeMarblesPushTwoOfDifferentColorsAndWhoeverPushesOneOffKeepsIt() {
        assertEquals(listOf(null, 1, 1, 1, 0, 2), rowOf("11102", players = 3).make(play(Hex(-4, 0), Hex(-1, 0))).row())

        val edge = rowOf("20....112", players = 3)
        val pushed = edge.make(play(Hex(2, 0), Hex(4, 0)))
        assertEquals(listOf(0, 1, 0), seats(3).map { pushed.pushedOff(it) })
        assertEquals(Notice("pushes off a blue marble", Seat(1), Sound.DROP), pushed.said)

        val gutter = Abalone.view(pushed, Seat(1)).piles.single { it.id.name.startsWith("gutter") }.place as PilePlace.Cell
        assertTrue("in front of who pushed it off", gutter.row > (Abalone.view(pushed, Seat(1)).piles.maxOf { if (it.id.name.startsWith("gutter")) 0 else (it.place as PilePlace.Cell).row }))
    }

    @Test
    fun withThreePlayersTheOthersArePlacedByHowManyTheyPushedOff() {
        val near = rowOf("20....110", players = 3).having(2, 5, 3, whose = ann)
        assertEquals(listOf(2, 5, 3), seats(3).map { near.pushedOff(it) })

        assertEquals(outcomeOf(listOf(setOf(bob), setOf(Seat(2)), setOf(ann))), Abalone.outcome(near.make(play(Hex(2, 0), Hex(4, 0)))))
    }

    @Test
    fun aPlayerWhoseLastMarbleIsTheSixthPushedOffIsStillPlaced() {
        val start = rowOf("0.....112", players = 3)
        val won = start.having(5, 5, 0, whose = Seat(2)).make(play(Hex(2, 0), Hex(4, 0)))

        assertEquals(outcomeOf(listOf(setOf(bob), setOf(ann), setOf(Seat(2)))), Abalone.outcome(won))
        assertEquals(listOf("6 of 6", "5 of 6", "0 of 6"), listOf(1, 0, 2).map { seat -> Abalone.view(won, Seat(seat)).facts.last { Seat(seat) in it.seats }.value })
    }

    @Test
    fun aSeatThatIsPassedOverIsSaidToBe() {
        val hemmed = rowOf("1......02", players = 3, mapOf(Hex(3, 1) to ann, Hex(4, -1) to ann))
        val passed = hemmed.make(play(Hex(-4, 0), Hex(-3, 0)))

        assertEquals(Notice("can't move", Seat(2)), passed.said)
        assertEquals(ann, passed.turn)
    }

    @Test
    fun partnersMarblesMoveAndPushAlongButOnlyWithOneOfYourOwnAtTheBack() {
        assertEquals(listOf(null, 1, 3, 0), rowOf("130", players = 4, mapOf(Hex(0, -4) to Seat(2))).make(play(Hex(-4, 0), Hex(-2, 0))).row())
        assertEquals(listOf(null, 1, 1, 3, 0, 2), rowOf("11302", players = 4).make(play(Hex(-4, 0), Hex(-1, 0))).row())

        val behind = rowOf("3102", players = 4)
        assertTrue("one of its own alone", behind.goes(Hex(-3, 0)).none { it == Hex(-2, 0) })
        assertTrue("its partner's is not its to move", behind.goes(Hex(-4, 0)).isEmpty())
        assertTrue("nor to push", Hex(-3, 0) !in rowOf("133302", players = 4).goes(Hex(-4, 0)))
    }

    @Test
    fun aGuestSeesItsMoveAtOnceUnlessAPartnersMarbleMovesAlong() {
        val state = rowOf("13.....20", players = 4, mapOf(Hex(-4, 1) to bob, Hex(-3, 1) to bob))
        val view = Abalone.view(state, bob)

        assertTrue(Abalone.showsAtOnce(play(Hex(-4, 1), Hex(-2, 1)), view))
        assertTrue(!Abalone.showsAtOnce(play(Hex(-4, 0), Hex(-2, 0)), view))

        val between = Abalone.view(rowOf("131....20", players = 4), bob)
        assertTrue("nor between two of its own", !Abalone.showsAtOnce(play(Hex(-4, 0), Hex(-1, 0)), between))
    }

    @Test
    fun aPartnersMarbleFollowsASideStep() {
        val first = rowOf("1302", players = 4).make(play(Hex(-4, 0), Hex(-3, -1)))

        assertEquals(listOf(play(Hex(-3, 0), Hex(-2, -1)), done(Hex(-3, -1))), Abalone.legalMoves(first, bob))
        assertEquals("and stays its partner's", Seat(3), first.make(play(Hex(-3, 0), Hex(-2, -1))).marbles[Hex(-2, -1)])
    }

    @Test
    fun someoneWithoutASeatIsToldWhoIsWithWhomAndHowFarEachTeamIs() {
        val start = Abalone.start(4, Rules.DEFAULT, seed = 1).copy(black = ann)
        val told = watched(seats(4).map { Abalone.view(start, it) }, before = null).facts

        assertEquals(mapOf("Black and white" to setOf(ann, Seat(2)), "Orange and purple" to setOf(bob, Seat(3))), told.filter { it.value.isEmpty() }.associate { it.label to it.seats })
    }

    @Test
    fun aTeamWinsTogetherWithWhatBothOfThemPushedOff() {
        val lying = List(SIDES) { side -> if (side == 0) listOf(ann, ann, Seat(2)) else if (side == 1) listOf(ann, Seat(2)) else emptyList() }
        val near = rowOf("20....130", players = 4).copy(gutters = lying)
        val won = near.make(play(Hex(2, 0), Hex(4, 0)))

        assertEquals(listOf(setOf(bob, Seat(3)), setOf(ann, Seat(2))), Abalone.outcome(won)?.places)
        assertEquals(Notice("and partner win", bob, Sound.CHEER), won.said)
    }
}
