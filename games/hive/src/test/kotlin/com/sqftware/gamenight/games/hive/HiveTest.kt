package com.sqftware.gamenight.games.hive

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HiveTest : GameContract<HiveState>(Hive) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val everything = Hive.expansions.values.fold(Rules.DEFAULT) { rules, option -> rules.with(option, true) }

    /** Tiles by how far right and down each place is, those of a stack from the bottom up: Ann's in capitals and Bob's not, by the first letter, but P for a pillbug, L for a ladybug and M for a mosquito. */
    private fun swarm(vararg places: Pair<Pair<Int, Int>, String>) = Swarm(
        places.associate { (at, tiles) ->
            Hex(at.first, at.second) to tiles.map { letter -> Tile(Bug.entries.first { it.word.first() == letter.lowercaseChar() }, if (letter.isUpperCase()) ann else bob) }
        },
    )

    /** Later in a game, once both have placed their queen bees, and Ann's turn, who has the white tiles. */
    private fun later(swarm: Swarm) = HiveState(ann, everything, swarm, turns = 20, said = null)

    private fun Swarm.goes(right: Int, down: Int, rests: Hex? = null) = moves(ann, rests)[Hex(right, down)].orEmpty().map { it.right to it.down }.toSet()

    private fun HiveState.place(bug: Bug, right: Int, down: Int) = Hive.making(this, turn, Hive.place(this, bug, Hex(right, down)))

    private fun HiveState.move(from: Pair<Int, Int>, to: Pair<Int, Int>) = Hive.making(this, turn, Hive.move(swarm, Hex(from.first, from.second), Hex(to.first, to.second)))

    private val HiveState.placing get() = Hive.legalMoves(this, turn).filterIsInstance<Move.Play>().filter { it.from == Hive.reserve(turn) }.mapTo(mutableSetOf()) { bugs[it.positions.single()] }

    private val HiveState.moving get() = Hive.legalMoves(this, turn).filterIsInstance<Move.Play>().any { it.from != Hive.reserve(turn) }

    private val row = arrayOf((0 to 0) to "g", (1 to 0) to "a", (2 to 0) to "s")

    @Test
    fun aQueenGoesOnePlaceAnAntAnywhereAndASpiderExactlyThree() {
        assertEquals(setOf(0 to -1, -1 to 1), swarm((-1 to 0) to "Q", *row).goes(-1, 0))
        assertEquals(setOf(2 to -1, 1 to 1), swarm((-1 to 0) to "S", *row).goes(-1, 0))
        assertEquals(setOf(0 to -1, 1 to -1, 2 to -1, 3 to -1, 3 to 0, 2 to 1, 1 to 1, 0 to 1, -1 to 1), swarm((-1 to 0) to "A", *row).goes(-1, 0))
    }

    @Test
    fun aGrasshopperJumpsStraightOverEveryTileInItsWay() {
        assertEquals(setOf(3 to 0), swarm((-1 to 0) to "G", *row).goes(-1, 0))
        assertEquals(setOf(3 to 0, -1 to 2), swarm((-1 to 0) to "G", (-1 to 1) to "b", *row).goes(-1, 0))
    }

    @Test
    fun aBeetleGoesOnePlaceOrUpAndCoversWhatIsUnderIt() {
        assertEquals(setOf(0 to -1, -1 to 1, 0 to 0), swarm((-1 to 0) to "B", *row).goes(-1, 0))

        val up = later(swarm((-1 to 0) to "B", *row, (3 to 0) to "Q")).move(-1 to 0, 0 to 0)
        assertEquals(listOf(Bug.GRASSHOPPER, Bug.BEETLE), up.swarm.stacks.getValue(Hex(0, 0)).map { it.bug })
        assertTrue(Hex(0, 0) !in up.swarm.moves(bob, rests = null))
    }

    @Test
    fun aBeetleThatIsUpGoesOnOverTheHiveButNotBetweenHigherStacks() {
        val beside = arrayOf((0 to 0) to "aB", (1 to 0) to "s")

        assertTrue(1 to 0 in swarm(*beside, (1 to -1) to "gbb", (0 to 1) to "g").goes(0, 0))
        assertTrue(1 to 0 !in swarm(*beside, (1 to -1) to "gb", (0 to 1) to "gb").goes(0, 0))
    }

    @Test
    fun nothingThatHoldsTheHiveTogetherMoves() {
        assertEquals(emptySet<Any>(), swarm((0 to 0) to "a", (1 to 0) to "A", (2 to 0) to "s").goes(1, 0))
        assertEquals(emptySet<Any>(), swarm((0 to 0) to "a", (1 to 0) to "G", (2 to 0) to "s").goes(1, 0))
    }

    @Test
    fun aTileSlidesOnlyWhereItFitsAndStaysInTouch() {
        val ring = Hex(0, 0).beside.drop(1).map { (it.right to it.down) to "a" }.toTypedArray()

        assertEquals(emptySet<Any>(), swarm((0 to 0) to "A", *ring).goes(0, 0))
        assertEquals(emptySet<Any>(), swarm((0 to 0) to "Q", *ring).goes(0, 0))
        assertEquals(ring.map { it.first }.toSet(), swarm((0 to 0) to "B", *ring).goes(0, 0))

        val outside = swarm((2 to -1) to "A", *ring).goes(2, -1)
        assertTrue(1 to 0 in outside)
        assertTrue(0 to 0 !in outside)
    }

    @Test
    fun aLadybugGoesOverTwoTilesAndDown() {
        assertEquals(setOf(1 to -1, 2 to -1, 0 to 1, 1 to 1), swarm((-1 to 0) to "L", *row).goes(-1, 0))
    }

    @Test
    fun aMosquitoGoesAsWhatItTouches() {
        assertEquals(setOf(3 to 0), swarm((-1 to 0) to "M", *row).goes(-1, 0))
        assertEquals(emptySet<Any>(), swarm((-1 to 0) to "M", (0 to 0) to "m", (1 to 0) to "a").goes(-1, 0))
        // Up as a beetle, whatever it touches
        assertEquals(6, swarm((0 to 0) to "sM", (1 to 0) to "a", (-1 to 0) to "g").goes(0, 0).size)
    }

    @Test
    fun aPillbugLiftsWhatIsBesideItButNotWhatJustMovedNorFromAStack() {
        val around = setOf(0 to -1, 1 to -1, 0 to 1, -1 to 1)

        assertEquals(around, swarm((-1 to 0) to "q", (0 to 0) to "P", (1 to 0) to "A").goes(-1, 0))
        assertEquals(emptySet<Any>(), swarm((-1 to 0) to "q", (0 to 0) to "P", (1 to 0) to "A").goes(-1, 0, rests = Hex(-1, 0)))
        assertEquals(emptySet<Any>(), swarm((-1 to 0) to "q", (0 to 0) to "P", (1 to 0) to "A").goes(-1, 0, rests = Hex(0, 0)))
        assertEquals(emptySet<Any>(), swarm((-1 to 0) to "qb", (0 to 0) to "P", (1 to 0) to "A").goes(-1, 0))
        assertEquals(around, swarm((-1 to 0) to "q", (0 to 0) to "M", (1 to 0) to "p").goes(-1, 0))
    }

    @Test
    fun aTileThatAPillbugMovedRestsForATurnAndOneJustPlacedDoesNot() {
        val state = later(swarm((-1 to 0) to "q", (0 to 0) to "P", (1 to 0) to "Q")).move(-1 to 0, 0 to -1)

        assertTrue(Hex(0, -1) !in state.moves)
        assertEquals(null, later(swarm((-1 to 0) to "q", (0 to 0) to "P", (1 to 0) to "Q")).place(Bug.ANT, 2, 0).run { last.takeIf { rests } })
    }

    @Test
    fun aNewTileTouchesOnlyItsOwnColorWhichForAStackIsThatOfItsTop() {
        fun spots(vararg places: Pair<Pair<Int, Int>, String>) = swarm(*places).spots(ann).map { it.right to it.down }.toSet()

        assertEquals(setOf(-1 to 0, 0 to -1, -1 to 1), spots((0 to 0) to "Q", (1 to 0) to "a"))
        assertEquals(8, spots((0 to 0) to "Q", (1 to 0) to "aB").size)
        assertEquals(6, swarm((0 to 0) to "a").spots(ann).size)
    }

    @Test
    fun theQueenIsPlacedByTheFourthTurnButNotFirstAndNothingMovesBefore() {
        var state = Hive.start(2, Rules.DEFAULT, seed = 1)
        assertEquals(setOf(Bug.SPIDER, Bug.BEETLE, Bug.GRASSHOPPER, Bug.ANT), state.placing)
        assertTrue(Bug.QUEEN in Hive.start(2, Rules.DEFAULT.with(Hive.queenFirst, true), seed = 1).placing)

        for (turn in 0 until 6) {
            state = state.place(Bug.ANT.takeIf { turn / 2 < 3 && turn % 2 == 0 } ?: Bug.GRASSHOPPER, if (turn % 2 == 0) -turn / 2 else 1 + turn / 2, 0)
            assertTrue(!state.moving)
        }

        assertEquals(setOf(Bug.QUEEN), state.placing)
        assertEquals("Place your queen bee now", Hive.view(state, state.turn).ask)

        state = state.place(Bug.QUEEN, -3, 0).place(Bug.QUEEN, 4, 0)
        assertTrue(state.moving)
        assertTrue(Bug.QUEEN !in state.placing)
    }

    @Test
    fun whoeverSurroundsAQueenWins() {
        val ring = arrayOf((0 to 0) to "q", (1 to 0) to "a", (-1 to 0) to "s", (0 to 1) to "g", (0 to -1) to "a", (1 to -1) to "B")
        val won = later(swarm(*ring, (-2 to 1) to "A", (-2 to 0) to "Q")).move(-2 to 1, -1 to 1)

        assertEquals(setOf(ann), won.winners)
        assertEquals(6, Hive.view(won, ann).piles.count { Glow.WON in it.glow.values })
        assertTrue(Hive.outcome(won) != null)
    }

    @Test
    fun bothQueensSurroundedByOneMoveIsADraw() {
        val between = swarm(
            (0 to 0) to "Q", (2 to 0) to "q", (1 to 1) to "A",
            (-1 to 0) to "a", (-1 to 1) to "a", (0 to 1) to "g", (0 to -1) to "s", (1 to -1) to "G", (2 to -1) to "G", (3 to -1) to "S", (3 to 0) to "S", (2 to 1) to "b", (1 to 2) to "G",
        )
        val jumped = later(between).move(1 to 2, 1 to 0)

        assertEquals(setOf(ann, bob), jumped.winners)
    }

    @Test
    fun theSamePositionThreeTimesIsADraw() {
        val back = listOf((0 to 0) to (0 to 1), (2 to 0) to (2 to -1), (0 to 1) to (0 to 0), (2 to -1) to (2 to 0))
        val twice = (back + back).fold(later(swarm((0 to 0) to "Q", (1 to 0) to "a", (2 to 0) to "q"))) { state, (from, to) -> state.move(from, to) }

        assertEquals(emptySet<Seat>(), twice.winners)
        assertEquals(setOf(ann, bob), twice.move(0 to 0, 0 to 1).winners)
    }

    @Test
    fun aHiveThatHasMovedAlongAsAWholeIsInTheSamePosition() {
        // The queen bees are both below the ants after the second, the sixth and the tenth of these, each time one place further to the right
        val along = listOf((0 to 0) to (0 to 1), (3 to 0) to (2 to 1), (0 to 1) to (1 to 1), (2 to 0) to (3 to 0), (1 to 0) to (2 to 0), (2 to 1) to (3 to 1), (1 to 1) to (1 to 0), (3 to 1) to (4 to 0), (1 to 0) to (1 to 1))
        val twice = along.fold(later(swarm((0 to 0) to "Q", (1 to 0) to "A", (2 to 0) to "a", (3 to 0) to "q"))) { state, (from, to) -> state.move(from, to) }

        assertEquals(emptySet<Seat>(), twice.winners)
        assertEquals(setOf(ann, bob), twice.move(4 to 0, 3 to 1).winners)
    }

    @Test
    fun whoeverCanDoNothingIsPassedOver() {
        val state = later(swarm((-1 to 0) to "Q", (0 to 0) to "q", (1 to 0) to "A")).place(Bug.ANT, 2, 0)

        assertEquals(ann, state.turn)
        assertEquals(bob, state.said?.seat)
        assertEquals(22, state.turns)
    }

    @Test
    fun theHiveLiesTurnedAroundForWhoeverSitsAcrossAndStaysWhereItIsWhileItFits() {
        val state = Hive.start(2, Rules.DEFAULT, seed = 1).run { place(Bug.ANT, 0, 0).place(Bug.SPIDER, 1, 0) }
        fun cell(at: Hex, seat: Seat, of: HiveState = state) = of.view(seat).piles.first { it.id == at.pile }.place as PilePlace.Cell
        val (white, black) = state.white to Seat(1 - state.white.index)

        assertTrue(cell(Hex(1, 0), white).column > cell(Hex(0, 0), white).column)
        assertTrue(cell(Hex(1, 0), black).column < cell(Hex(0, 0), black).column)
        assertEquals(cell(Hex(0, 0), white), cell(Hex(0, 0), white, state.place(Bug.ANT, -1, 0)))
    }
}
