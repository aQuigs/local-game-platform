package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.change
import com.sqftware.gamenight.ofEveryGame
import com.sqftware.gamenight.pixels
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Hoops
import com.sqftware.gamenight.table.Lane
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.Ring
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Spun
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tube
import com.sqftware.gamenight.table.next
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What a game's physics moves is seen to turn as it goes, in every game there is and any that is yet to come: its host says how it is turned, as a [Spun], and the
 * app draws it so. A game is known to have physics by how often it goes on by itself, whatever it says of itself. That the page turns things alike between
 * views is for `SpunAlikeTest`, but nothing checks that the page draws them so.
 */
@RunWith(AndroidJUnit4::class)
class TurnsTest {
    @get:Rule
    val compose = createComposeRule()

    /** Why what physics moves in a kind of piece need not be [Spun]. A new kind is only for here if nobody could see it turn, or if it says how it turns in a way of its own. */
    private val excused = mapOf(
        PieceKind.POND to "a marble of one color looks the same however it is turned",
        PieceKind.YARD to "so does a ball of one color",
        PieceKind.MAZE to "so does a ball of polished steel",
        PieceKind.ALLEY to "a puck lies flat and is alike all around",
        PieceKind.DESK to "its football says how it is turned, tipped and rolled",
        PieceKind.ICE_TRAY to "its blocks say how they lean, tip and turn",
        PieceKind.TISSUE_HOOP to "a marble of one color looks the same however it is turned, as in a pond",
        PieceKind.MONKEYS to "a monkey says how it hangs",
        PieceKind.POCKET_BOARD to "a ring of one color looks the same however it is turned, and lies flat",
        PieceKind.PROP to "the Dark Tower only lights up as often as that",
    )

    @Test
    fun allThatPhysicsMovesIsSpunOrIsExcused() {
        val moved = played.values.flatMapTo(mutableSetOf()) { it.moved }
        val spun = played.values.flatMapTo(mutableSetOf()) { game -> game.views.last().piles.filter { it.spun.isNotEmpty() }.map { it.kind } }

        assertEquals("Have the game's physics spin what it moves, with a Round, and its view tell it, as a Spun that is listed here, or say why not", excused.keys, moved - spun)
    }

    @Test
    fun whatMovesTurnsAsItGoes() {
        for ((game, played) in spinning) {
            val moved = played.views.map { it.spun }.zipWithNext { before, now -> now.mapNotNull { (key, thing) -> before[key]?.takeIf { it != thing }?.let { it to thing } } }.flatten()
            val turned = moved.count { (before, now) -> before.turned != now.turned }

            assertEquals("${game.name}: a screen turns on what spins for as long as this between views", Spun.TICK.milliseconds, played.tick)
            // A hand may carry it without a turn
            assertTrue("${game.name}: turned in only $turned of the ${moved.size} times that something moved", turned > moved.size / 2)
        }
    }

    @Test
    fun whatIsTurnedIsDrawnSo() {
        var shown by mutableStateOf(TableView(emptyList()))
        compose.show { GameTable(TableUi(shown, listOf(SeatUi(Seat(0), "Ann", toAct = true, here = true), SeatUi(Seat(1), "Bea", toAct = false, here = false)), emptyMap()), onMove = { _, _ -> }) }

        for ((game, played) in spinning) {
            // Tipped an eighth of the way over to the side, and then away: a basketball's seams look the same after a quarter
            val (one, other) = listOf(listOf(924, 0, 383, 0), listOf(924, 383, 0, 0)).map { turned ->
                played.views.last().run { copy(piles = piles.map { pile -> pile.copy(pieces = pile.pieces.map { it?.turned(turned) }) }) }
            }
            fun drawn() = compose.pixels().buffer.contentHashCode()

            compose.change { shown = one }
            val before = drawn()
            compose.mainClock.autoAdvance = false
            compose.runOnUiThread { shown = other }
            var first: Int? = null
            // Longer than it glides, since the table takes some frames to hand its board a view
            repeat(FRAMES) {
                compose.mainClock.advanceTimeByFrame()
                if (first == null) first = drawn().takeIf { it != before }
            }
            val last = drawn()
            compose.mainClock.autoAdvance = true

            assertNotEquals("${game.name}: drawn the same however it is turned", before, last)
            assertNotEquals("${game.name}: jumps from how it was turned to how it is", first, last)
        }
    }

    /** What one seat saw of a game with physics, the kinds of piece that moved in it, and how often. */
    private class Played(val views: List<TableView>, val moved: Set<PieceKind>, val tick: Duration)

    private companion object {
        /** Within how many steps a game shows whether it has physics, and how many of one that has are looked at. */
        const val SOON = 100
        const val LOOKED_AT = 600

        const val FRAMES = 15

        /** Each [Spun] in it, by what it is known by from one view to the next. */
        val Piece.spun: Map<Int, Spun> get() = when (this) {
            is Ring -> marbles.associateBy { it.number }
            is Tube -> marbles.withIndex().associate { (place, it) -> place to it }
            is Hoops -> balls.withIndex().associate { (place, it) -> place to it }
            is Lane -> disks.withIndex().associate { (place, it) -> place to it }
            is PoolTable -> balls.associateBy { it.number }
            else -> emptyMap()
        }

        fun Piece.turned(to: List<Int>): Piece = when (this) {
            is Ring -> copy(marbles = marbles.map { it.copy(turned = to) })
            is Tube -> copy(marbles = marbles.map { it.copy(turned = to) })
            is Hoops -> copy(balls = balls.map { it.copy(turned = to) })
            is Lane -> copy(disks = disks.map { it.copy(turned = to) })
            is PoolTable -> copy(balls = balls.map { it.copy(turned = to) })
            else -> this
        }

        val PileView.spun get() = pieces.mapNotNull { it?.spun }.fold(emptyMap<Int, Spun>()) { all, some -> all + some }

        val TableView.spun get() = piles.map { it.spun }.fold(emptyMap<Int, Spun>()) { all, some -> all + some }

        /** How long until it goes on by itself, if it does so many times a second. Time that is up at once, as everyone is done, is no tick. */
        val Match<*>.tick get() = (if (onward != null) pause else timer)?.takeIf { it > Duration.ZERO && it < 100.milliseconds }

        /** A step on: mostly by itself where it does that so often, since where a seat may always move, time would never pass. */
        fun <S> Match<S>.stepped(random: Random) = if (onward == null && tick != null && random.nextInt(10) > 0) timeUp() else next(random)

        /** Of two views in a row, the kinds of the piles where a piece is no longer as it was. */
        fun moved(before: TableView, now: TableView) = now.piles.filter { pile ->
            before.piles.firstOrNull { it.id == pile.id }?.pieces.orEmpty().zip(pile.pieces).any { (was, piece) -> was != null && piece != null && was != piece }
        }.map { it.kind }

        fun <S> played(game: Game<S>): Played? {
            val random = Random(1)
            val matches = mutableListOf(Match.start(game, game.players.first, Rules.DEFAULT, seed = 1))

            while (matches.size < LOOKED_AT) {
                matches += matches.last().stepped(random) ?: break
                if (matches.size == SOON && matches.all { it.tick == null }) return null
            }
            val views = matches.map { it.snapshot(Seat(0)).view }
            val moved = matches.zip(views.zipWithNext()).filter { (match) -> match.tick != null }.flatMapTo(mutableSetOf()) { (_, step) -> moved(step.first, step.second) }

            return if (moved.isEmpty()) null else Played(views, moved, matches.firstNotNullOf { it.tick })
        }

        val played by lazy { ofEveryGame { game -> played(game)?.let { game to it } }.filterNotNull().toMap() }

        val spinning by lazy { played.filterValues { it.views.last().spun.isNotEmpty() } }
    }
}
