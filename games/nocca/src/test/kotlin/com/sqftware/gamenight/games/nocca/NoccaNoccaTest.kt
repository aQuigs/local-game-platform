package com.sqftware.gamenight.games.nocca

import com.sqftware.gamenight.table.Block
import com.sqftware.gamenight.table.EarlyEnd
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.playingOn
import com.sqftware.gamenight.table.square
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoccaNoccaTest : GameContract<NoccaState>(NoccaNocca) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    override val seeds = 1L..2L

    override fun choose(snapshot: Snapshot, random: Random): Move = snapshot.playingOn(random)

    /** Ann's turn, who is white and at the near side. Each square named has a tower, such as "c3:abA#" for one of Bob's blocks on one of Ann's, then a tall one of Ann's and one that is nobody's. */
    private fun turn(towers: String, highest: Int = 3): NoccaState {
        val placed = towers.split(' ').associate { it.split(':').let { (name, blocks) -> square(name) to blocks.map(::cube) } }

        return NoccaState(ann, Position(placed, ann, highest), said = null)
    }

    private fun cube(letter: Char) = Cube(mapOf('a' to ann, 'b' to bob)[letter.lowercaseChar()], if (letter.isUpperCase()) 2 else 1)

    private fun rules(vararg chosen: Pair<RuleOption.Pick, Int>) = chosen.fold(Rules.DEFAULT) { rules, (option, choice) -> rules.with(option, choice) }

    private fun starts(vararg chosen: Pair<RuleOption.Pick, Int>) = (1L..50L).map { NoccaNocca.start(2, rules(*chosen), it) }

    /** What lies in each cell in front of [seat], with its own blocks as Ann's. */
    private fun NoccaState.seenBy(seat: Seat) = position.towers.entries.associate { (square, tower) ->
        board.cell(square, isTurned = seat == bob, Shade.SHEET) to tower.map { it.copy(seat = it.seat?.let { owner -> if (owner == seat) ann else bob }) }
    }

    private fun NoccaState.make(move: Move, seat: Seat = turn) = NoccaNocca.making(this, seat, move)

    /** Each pair of squares, as "c3 c4", in turn. */
    private fun NoccaState.go(vararg steps: String) = steps.fold(this) { state, step ->
        val (from, to) = step.split(' ')

        state.make(NoccaNocca.legalMoves(state, state.turn).single { it is Move.Play && it.from.name == from && it.to.name == to })
    }

    private fun NoccaState.steps(from: String) =
        NoccaNocca.legalMoves(this, turn).filterIsInstance<Move.Play>().filter { it.from.name == from }.mapTo(mutableSetOf()) { it.to.name }

    private fun NoccaState.tower(name: String) = NoccaNocca.view(this, ann).piles.single { it.id.name == name }.pieces

    private fun NoccaState.glowing(glow: Glow) = NoccaNocca.view(this, ann).piles.filter { it.glow[0] == glow }.mapTo(mutableSetOf()) { it.id.name }

    private val draw = wonBy(setOf(ann, bob))

    @Test
    fun eachSeatHasFiveBlocksInTheRowNearestItAndItsGoalAtTheFarEnd() {
        val start = NoccaNocca.start(2, Rules.DEFAULT, seed = 1)

        for (seat in listOf(ann, bob)) {
            val cells = NoccaNocca.view(start, seat).piles.mapNotNull { pile -> (pile.place as? PilePlace.Cell)?.let { it to pile.pieces } }
            val (squares, goals) = cells.partition { (cell, _) -> cell.columns == 1 }
            val (own, shade) = if (seat == start.white) PieceColor.WHITE to Shade.LIGHT else PieceColor.BLACK to Shade.DARK

            assertEquals((1..6).flatMap { row -> (0..4).map { it to row } }.toSet(), squares.mapTo(mutableSetOf()) { (cell, _) -> cell.column to cell.row })
            assertEquals(List(5) { listOf(Block(own)) }, squares.filter { (cell, _) -> cell.row == 6 }.map { it.second })
            assertEquals(10, squares.count { (_, pieces) -> pieces.isNotEmpty() })
            assertEquals(List(5) { shade }, squares.filter { (cell, _) -> cell.row == 6 }.map { it.first.shade })

            assertEquals(PilePlace.Cell(0, 0, shade, columns = 5), goals.single { (cell, _) -> cell.row == 0 }.first)
            assertEquals(setOf(0, 7), goals.mapTo(mutableSetOf()) { (cell, _) -> cell.row })
        }
    }

    @Test
    fun eitherSeatMayGoFirst() {
        val starts = (1L..20L).map { NoccaNocca.start(2, Rules.DEFAULT, it) }

        assertTrue(starts.all { it.turn == it.white })
        assertEquals(setOf(ann, bob), starts.mapTo(mutableSetOf()) { it.white })
    }

    @Test
    fun aBlockGoesOneSquareAnyWayButIntoTheGoalBehindIt() {
        assertEquals(setOf("b3", "b4", "b5", "c3", "c5", "d3", "d4", "d5"), turn("c4:a a7:b").steps("c4"))
        assertEquals(setOf("a3", "b2", "b3"), turn("a2:a a7:b").steps("a2"))
    }

    @Test
    fun aBlockClimbsOntoAnyOtherUpToThreeHigh() {
        val start = turn("c4:a c5:b d5:aa b5:bbb")

        assertEquals(setOf("b3", "b4", "c3", "c5", "d3", "d4", "d5"), start.steps("c4"))
        assertEquals(listOf(PieceColor.BLACK, PieceColor.WHITE).map(::Block), start.go("c4 c5").tower("c5"))
        assertEquals(emptyList<Block>(), start.go("c4 c5").tower("c4"))
    }

    @Test
    fun theHighestStackIsAHouseRule() {
        val towers = "c4:a b5:b c5:ab d5:aab"

        assertEquals(setOf("b5"), turn(towers, highest = 2).steps("c4") intersect setOf("b5", "c5", "d5"))
        assertEquals(setOf("b5", "c5", "d5"), turn(towers, highest = 4).steps("c4") intersect setOf("b5", "c5", "d5"))
        assertEquals(listOf(2, 3, 4), NoccaNocca.highestOption.choices.map { NoccaNocca.start(2, rules(NoccaNocca.highestOption to it), seed = 1).position.highest })
    }

    @Test
    fun aTallBlockCountsAsTwo() {
        val start = turn("c4:A b5:b c5:ab d5:B b3:a e6:a")

        assertEquals(setOf("b3", "b4", "b5", "c3", "d3", "d4"), start.steps("c4"))
        assertEquals(setOf("d5", "d6", "d7", "e5", "e7"), start.steps("e6"))
        assertEquals(listOf(Block(PieceColor.BLACK), Block(PieceColor.WHITE, isTall = true)), start.go("c4 b5").tower("b5"))
    }

    @Test
    fun aBlockWithALimitOfItsOwnGoesAsHighAsThat() {
        fun steps(limit: Int?) = turn("c4:a b5:b c5:bb d5:bbb").run { copy(position = position.copy(towers = position.towers + (square("c4") to listOf(Cube(ann, limit = limit))))) }.steps("c4") intersect setOf("b5", "c5", "d5")

        assertEquals(setOf("b5", "c5"), steps(limit = null))
        assertEquals(setOf("b5"), steps(limit = 2))
        assertEquals(setOf("b5", "c5", "d5"), steps(limit = 4))
    }

    @Test
    fun asManyBlocksAsChosenGoOneHigherOrLowerAndSayHowHigh() {
        for (tall in NoccaNocca.tallOption.choices) for (highest in NoccaNocca.highestOption.choices) {
            val start = NoccaNocca.start(2, rules(NoccaNocca.tallOption to tall, NoccaNocca.highestOption to highest, NoccaNocca.higherOption to 2, NoccaNocca.lowerOption to 2), seed = 1)
            val own = start.position.towers.values.map { it.single() }.filter { it.seat == ann }
            val numbers = NoccaNocca.view(start, ann).piles.filter { it.place is PilePlace.Cell }.flatMap { it.pieces }.mapNotNull { (it as Block).number }

            assertEquals(start.seenBy(ann), start.seenBy(bob))
            assertEquals(mapOf(highest - 1 to 2, highest + 1 to 2, null to 1), own.groupingBy { it.limit }.eachCount())
            assertTrue("$own", own.none { it.levels > 1 && it.limit == highest - 1 })
            assertEquals(listOf(highest - 1, highest + 1).flatMap { limit -> List(4) { limit } }, numbers.sorted())
        }
    }

    @Test
    fun nobodysBlocksAreClimbedButNeverMove() {
        val start = turn("c4:a b5:# c5:## d5:### a7:b")

        assertEquals(setOf("b3", "b4", "b5", "c3", "c5", "d3", "d4"), start.steps("c4"))
        assertEquals(listOf("c4"), NoccaNocca.legalMoves(start, ann).filterIsInstance<Move.Play>().map { it.from.name }.distinct())
        assertEquals(listOf(Block(PieceColor.GRAY), Block(PieceColor.WHITE)), start.go("c4 b5").tower("b5"))
    }

    @Test
    fun tallBlocksAreSpreadEvenlyAlongTheRow() {
        fun heights(tall: Int) = NoccaNocca.start(2, rules(NoccaNocca.tallOption to tall), seed = 1).run { (0..4).map { position.towers.getValue(Square(it, 1)).single().levels } }

        assertEquals(listOf(listOf(1, 1, 1, 1, 1), listOf(1, 1, 2, 1, 1), listOf(1, 2, 1, 2, 1), listOf(2, 1, 2, 1, 2)), NoccaNocca.tallOption.choices.map(::heights))
    }

    @Test
    fun aRandomSetupIsTheNearestRowInAnyOrderAndTheSameForBoth() {
        val starts = starts(NoccaNocca.setupOption to NoccaNocca.RANDOM, NoccaNocca.tallOption to 2, NoccaNocca.wallsOption to 4)

        for (start in starts) {
            val own = start.position.towers.filterValues { it.first().seat == ann }

            assertEquals(start.seenBy(ann), start.seenBy(bob))
            assertEquals(listOf(1, 1, 1, 2, 2), own.values.map { it.single().levels }.sorted())
            assertEquals((0..4).map { Square(it, 1) }.toSet(), own.keys)
        }
        assertEquals(10, starts.map { start -> (0..4).map { start.position.towers.getValue(Square(it, 1)).single().levels } }.distinct().size)
    }

    @Test
    fun wallsAreTheSameForBothAndOfAnyHeight() {
        val option = NoccaNocca.wallsOption
        val heights = listOf(2, 4).flatMap { count ->
            starts(option to count).flatMap { start ->
                val walls = start.position.towers.filterValues { it.first().seat == null }

                assertEquals(start.seenBy(ann), start.seenBy(bob))
                assertEquals(count, walls.size)
                assertTrue(walls.keys.all { it.row in 2..5 })
                walls.values.map { it.size }
            }
        }

        assertEquals(setOf(1, 2, 3), heights.toSet())
    }

    @Test
    fun seatsTakeTurnsToPlaceTheirOwnBlocksAndThenPlay() {
        val start = NoccaNocca.start(2, rules(NoccaNocca.setupOption to NoccaNocca.OWN, NoccaNocca.tallOption to 1), seed = 1)
        val (first, second) = start.white to start.white.other
        fun NoccaState.places() = NoccaNocca.legalMoves(this, turn).filterIsInstance<Move.Play>()

        assertEquals((0..4).map { Square(it, if (first == ann) 1 else 6).name }.toSet(), start.places().mapTo(mutableSetOf()) { it.to.name })
        assertEquals(setOf(NoccaNocca.supply(first)), start.places().mapTo(mutableSetOf()) { it.from })
        assertEquals("Place a block in your row", NoccaNocca.view(start, first).ask)
        assertEquals("", NoccaNocca.view(start.make(EarlyEnd.DRAW.ask), second).ask)

        val placed = generateSequence(start) { state -> state.places().first().let { state.make(it) } }.take(11).toList()

        assertEquals(List(5) { listOf(first, second) }.flatten() + first, placed.map { it.turn })
        assertEquals(listOf(5, 4, 4), placed.take(3).map { state -> NoccaNocca.view(state, first).piles.single { it.id == NoccaNocca.supply(first) }.pieces.size })
        assertEquals(Cube(first, 2), placed[1].position.towers.values.single().single())
        assertEquals(10, placed.last().position.towers.size)
        assertEquals("", NoccaNocca.view(placed.last(), first).ask)
        assertTrue(placed.last().places().all { it.from != NoccaNocca.supply(first) })
    }

    @Test
    fun onlyTheTopOfATowerMoves() {
        val start = turn("c4:ab a2:ba e7:b")

        assertEquals(emptySet<String>(), start.steps("c4"))
        assertEquals(setOf("a3", "b2", "b3"), start.steps("a2"))

        val freed = start.go("a2 a3", "c4 c5")
        assertEquals(listOf(Block(PieceColor.WHITE)), freed.tower("c4"))
        assertEquals(listOf(Block(PieceColor.BLACK)), freed.tower("a2"))
        assertEquals(8, freed.steps("c4").size)
    }

    @Test
    fun aBlockThatGetsToTheGoalPastTheFarRowWins() {
        for (from in listOf("a7", "c7", "e7")) {
            val won = turn("$from:a b4:b").go("$from c8")

            assertEquals(wonBy(setOf(ann)), NoccaNocca.outcome(won))
            assertEquals(Notice("gets through and wins", ann), NoccaNocca.view(won, bob).notice)
            assertEquals(listOf(Block(PieceColor.WHITE)), won.tower("c8"))
            assertEquals(setOf("c8"), won.glowing(Glow.WON))
        }
        assertEquals(wonBy(setOf(bob)), NoccaNocca.outcome(turn("c4:a a2:b").go("c4 c5", "a2 c1")))
    }

    @Test
    fun aSeatThatCannotMoveLoses() {
        val stuck = turn("b4:a a4:b").go("b4 a4")

        assertEquals(wonBy(setOf(ann)), NoccaNocca.outcome(stuck))
        assertEquals(Notice("traps every block and wins", ann), NoccaNocca.view(stuck, ann).notice)
    }

    @Test
    fun theSamePositionThreeTimesIsADraw() {
        val around = arrayOf("a2 a3", "e7 e6", "a3 a2", "e6 e7")
        val twice = turn("a2:a e7:b").go(*around)

        assertNull(NoccaNocca.outcome(twice))
        assertEquals(draw, NoccaNocca.outcome(twice.go(*around)))
    }

    @Test
    fun theLastMoveShows() = assertEquals(setOf("c4", "c5"), turn("c4:a a7:b").go("c4 c5").glowing(Glow.MOVED))

    @Test
    fun aSeatCanOfferADraw() {
        val start = turn("c4:a a7:b")

        assertEquals(draw, NoccaNocca.outcome(start.make(EarlyEnd.DRAW.ask).make(EarlyEnd.DRAW.yes, bob)))
    }
}
