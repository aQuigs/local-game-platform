package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.sqftware.gamenight.table.Direction
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.DominoLine
import com.sqftware.gamenight.ui.pieces.around
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** How far to each side a line may go, in widths of a domino. */
private const val EDGE = 5.75f

/** Two that do not follow one another and lie nearer than this look as if they did. */
private const val APART = 0.39f

private const val LINES = 400

/** What looks wrong with a line, to whoever looks at where its dominoes lie and at their dots. */
private enum class Flaw(val seldom: Double = 0.0) {
    OFF_THE_TABLE,
    TOUCHES_ONE_IT_IS_NOT_PLAYED_ON,
    LIES_APART_FROM_THE_ONE_IT_IS_PLAYED_ON,
    DOTS_DO_NOT_MEET,
    NOT_STRAIGHT_OFF_A_DOUBLE,

    // Where one before it cannot have turned, there is no other way
    TURNS_ON_A_DOUBLE(seldom = 0.01),
    TURNS_WITH_ROOM_TO_GO_ON(seldom = 0.03),
}

/** Judges lines as they are drawn after every domino, and never by how they were laid, so that nothing that takes for granted goes unseen. */
class ChainTest {
    private class Tile(val domino: Domino, val laid: Laid) {
        val bounds = laid.bounds
        val middle = laid.middle
        val stands = bounds.height > bounds.width

        /** Where the middle of each half is, and its dots. */
        val halves = listOf(domino.first to -0.5f, domino.second to 0.5f).map { (dots, down) -> dots to around(middle, down, laid.turn + 90) }

        fun isLevelWith(other: Tile) = abs(middle.y - other.middle.y) < 0.01f
        fun isUnder(other: Tile) = abs(middle.x - other.middle.x) < 0.01f
    }

    /** Each arm of it, from the middle one on. */
    private fun DominoLine.arms(): Map<Direction, List<Tile>> {
        val start = checkNotNull(first).let { Tile(it, Laid(Offset.Zero, if (it.isDouble) 0f else -90f)) }

        return chains.associate { chain -> chain.pile.direction to listOf(start) + chain.pile.pieces.zip(chain.laid) { piece, laid -> Tile(piece as Domino, laid) } }
    }

    private fun DominoLine.flaws(): List<Pair<Flaw, String>> {
        val arms = arms()
        val all = arms.values.flatten().distinct()
        val linked = arms.values.flatMapTo(mutableSetOf()) { it.zipWithNext() }
        val found = mutableListOf<Pair<Flaw, String>>()

        fun check(isRight: Boolean, flaw: Flaw, vararg tiles: Tile) {
            if (!isRight) found += flaw to "$this: ${tiles.joinToString { "${it.domino} at ${it.laid}" }}"
        }

        for (tile in all) check(tile.bounds.left > -EDGE - 0.02f && tile.bounds.right < EDGE + 0.02f, Flaw.OFF_THE_TABLE, tile)
        all.forEachIndexed { index, one ->
            for (other in all.drop(index + 1)) {
                val gap = one.bounds.gapTo(other.bounds)

                if (one to other in linked) check(gap in 0.05f..0.12f, Flaw.LIES_APART_FROM_THE_ONE_IT_IS_PLAYED_ON, one, other) else check(gap > APART, Flaw.TOUCHES_ONE_IT_IS_NOT_PLAYED_ON, one, other)
            }
        }

        for ((one, next) in linked) {
            val (here, there) = one.halves.flatMap { half -> next.halves.map { half to it } }.minBy { (a, b) -> (a.second - b.second).getDistance() }

            check(here.first == there.first, Flaw.DOTS_DO_NOT_MEET, one, next)
            for ((double, other) in listOf(one to next, next to one)) {
                if (double.domino.isDouble) check(if (other.stands) other.isUnder(double) else other.isLevelWith(double), Flaw.NOT_STRAIGHT_OFF_A_DOUBLE, double, other)
            }
        }

        for ((direction, arm) in arms) {
            for (at in 1 until arm.lastIndex) {
                val (before, tile, after) = arm.subList(at - 1, at + 2)
                val mayHaveTurned = (1 until at).any { !arm[it].domino.isDouble && !arm[it - 1].domino.isDouble }

                if (tile.domino.isDouble) check(!mayHaveTurned || before.isLevelWith(after) || before.isUnder(after), Flaw.TURNS_ON_A_DOUBLE, before, tile, after)
                if (!tile.domino.isDouble && !tile.stands && after.stands && !after.domino.isDouble) check(!hasRoomToGoOn(direction.takeIf { arms.size > 2 }, arm, at, all), Flaw.TURNS_WITH_ROOM_TO_GO_ON, tile, after)
            }
        }

        return found
    }

    /** Whether the line could have gone straight on after the one at [at] in [arm], until after it could have turned again, clear of all others. */
    private fun hasRoomToGoOn(amongFour: Direction?, arm: List<Tile>, at: Int, all: List<Tile>): Boolean {
        val tile = arm[at]
        val way = if (tile.middle.x > arm[at - 1].middle.x) 1 else -1
        // From a spinner, each arm leaves the next its own side of the table
        if (amongFour != null && way != if (amongFour == Direction.RIGHT || amongFour == Direction.UP) 1 else -1) return false

        /** As far as the next that need not go straight on, with room for one after a double. */
        fun run(from: Int): List<Boolean> {
            val doubles = arm.drop(from).map { it.domino.isDouble }
            val length = (1..doubles.size).firstOrNull { it == doubles.size || !doubles[it] && !doubles[it - 1] } ?: 0

            return doubles.take(length).let { if (it.lastOrNull() == true) it + false else it }
        }

        val first = run(at + 1)
        val second = run(at + 1 + first.size).takeIf { it.size > 1 }.orEmpty()
        val others = all - arm.drop(at - 1).toSet()
        var end = if (way > 0) tile.bounds.right else -tile.bounds.left

        return (first + second).all { isDouble ->
            val length = if (isDouble) 1 else 2
            val there = Laid(Offset(way * (end + BETWEEN + length / 2f), tile.middle.y), if (isDouble) 0f else 90f).bounds

            end += BETWEEN + length
            end < EDGE && others.all { it.bounds.gapTo(there) > APART }
        }
    }

    private fun assertLaidWell(spins: Boolean) {
        val lines = grownLines(LINES, spins).flatten().toList()
        val flaws = lines.flatMap { line -> line.flaws().distinctBy { it.first } }.groupBy({ it.first }, { it.second })

        for ((flaw, where) in flaws) assertTrue("$flaw in ${where.size} of ${lines.size}, as in ${where.take(3).joinToString("\n")}", where.size <= flaw.seldom * lines.size)
    }

    @Test
    fun everyLineLooksAsPlayersLayIt() = assertLaidWell(spins = false)

    /** Enough of them for one arm to close in another now and then, as it does in one of a hundred that run as far as they can. */
    @Test
    fun soDoesEveryOneFromASpinner() = assertLaidWell(spins = true)

    /** For the eye to follow a line, and as nobody at a table would lay all of it anew. */
    @Test
    fun aPlayLeavesNearlyAllThatLiesWhereItWas() {
        val moved = listOf(false, true).flatMap { grownLines(LINES, it) }.flatMap { grown -> grown.map { it.first to it.chains }.zipWithNext() }.filter { (was, now) -> was.first == now.first }.map { (was, now) ->
            was.second.zip(now.second).sumOf { (then, chain) -> then.laid.zip(chain.laid).count { (before, it) -> before != it } }
        }

        assertTrue("${moved.count { it > 0 }} of ${moved.size}", moved.count { it > 0 } < moved.size / 7)
        assertTrue("${moved.count { it > 3 }} of ${moved.size}", moved.count { it > 3 } < moved.size / 33)
    }

    /** As high as leaves each domino 27 dp wide on a phone 411 by 923 dp. */
    @Test
    fun aLineSeldomOutgrowsATallPhone() {
        val heights = listOf(false, true).flatMap { grownLines(LINES, it) }.map { grown -> grown.last().chains.map { it.bounds }.reduce(Rect::around).height }.sorted()

        assertTrue("${heights[heights.size * 9 / 10]}", heights[heights.size * 9 / 10] < 20)
    }

    @Test
    fun theFirstDominoLiesBesideTheMiddleOnItsOwnSide() {
        val spinner = DominoLine(Domino(6, 6), spins = true)
        val (left, right, up, down) = spinner.chains.map { it.first.middle }

        assertTrue(left.x < -1)
        assertTrue(right.x > 1)
        assertTrue(up.y < -1)
        assertTrue(down.y > 1)
        assertEquals(spinner.copy(right = listOf(Domino(6, 4))).chains[1].laid.single(), spinner.chains[1].first)
    }

    @Test
    fun everyChainIsAsWideHoweverLong() = assertEquals(setOf(2 * EDGE), grownLines(20, spins = true).flatten().flatMap { it.chains }.map { it.bounds.width }.toSet())
}
