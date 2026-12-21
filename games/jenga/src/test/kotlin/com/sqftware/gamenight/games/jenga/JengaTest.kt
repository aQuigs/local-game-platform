package com.sqftware.gamenight.games.jenga

import com.sqftware.gamenight.table.BlockTower
import com.sqftware.gamenight.table.BlockTower.Stage
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.played
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JengaTest : GameContract<JengaState>(Jenga) {
    override val seeds = 1L..3L

    override fun choose(snapshot: Snapshot, random: Random) = snapshot.sensibleMove(random)

    private fun game(players: Int) = Jenga.start(players, Rules.DEFAULT, seed = 1).copy(first = 0)

    /** Once whoever's turn it is has said that the tower is so. */
    private fun JengaState.told(tower: BlockTower?) = Jenga.play(this, seat, Move.Hold(Jenga.pile, tower))

    private fun JengaState.stacked() = told(tower.topped(tower.spare.first()))

    private fun JengaState.toppled() = told(tower.toppled(tower.spare.first()))

    private fun JengaState.places() = checkNotNull(Jenga.outcome(checkNotNull(Jenga.onward(this)))).places.map { place -> place.map { it.index } }

    private fun JengaState.offered() = (0 until players).map(::Seat).filter { Jenga.choices(this, it).isNotEmpty() }

    @Test
    fun eachTurnPutsOneBlockOnTopAndTheTurnPassesOnceTheTowerStoodIt() {
        val start = game(3)
        val block = start.tower.spare.first()
        val drawn = start.told(start.tower.drawn(block, 38.0))
        val held = drawn.told(drawn.tower.topped(block, up = 16.0))
        val next = held.told(held.tower.topped(block))

        assertEquals(listOf(0, 0, 0, 1), listOf(start, drawn, held, next).map { it.seat.index })
        assertEquals(listOf(Seat(1)), next.offered())
        assertEquals(listOf(18, 18, 18, 19), listOf(start, drawn, held, next).map { it.tower.levels.size })
        assertEquals(listOf(block), next.tower.levels.last())
        assertEquals("Tap to feel for a loose block, then drag it out" to "Drag the block over the top, and let go", drawn.asked() to held.asked())
        assertEquals("", Jenga.view(held, Seat(1)).ask)
        assertNull(Jenga.outcome(next))
    }

    private fun JengaState.asked() = Jenga.view(this, seat).ask

    @Test
    fun aLevelIsCompleteBeforeAnotherIsStarted() {
        val built = generateSequence(game(2)) { it.stacked() }.elementAt(7).tower

        assertEquals(listOf(3, 1), built.levels.takeLast(2).map { it.size })
        assertEquals(20 + 1, built.levels.size)
        assertEquals("nothing may be taken from the highest complete level, nor from one on top of it", emptyList<Int>(), built.spare.filter { it in built.levels.takeLast(2).flatten() })
    }

    @Test
    fun theLastToHaveStackedWinsAndWhoeverMakesItFallIsLastWithTheRestBetweenThem() {
        val fallen = game(4).stacked().stacked().toppled()

        assertEquals(emptyList<Seat>(), fallen.offered())
        assertNull("until all have seen it lie", Jenga.outcome(fallen))
        assertEquals(listOf(listOf(1), listOf(0, 3), listOf(2)), fallen.places())
    }

    @Test
    fun whoMadeItFallIsSaidOnceItHas() {
        val fallen = game(2).toppled()

        assertNull(Jenga.view(fallen, Seat(1)).notice)
        assertEquals(Notice("makes it fall", Seat(0)), Jenga.view(checkNotNull(Jenga.onward(fallen)), Seat(1)).notice)
    }

    @Test
    fun withNothingStackedAllButWhoeverMadeItFallWin() {
        assertEquals(listOf(listOf(1, 2), listOf(0)), game(3).toppled().places())
        assertEquals("alone", listOf(listOf(0)), game(1).toppled().places())
    }

    @Test
    fun aReportThatIsLateOrOutOfOrderOrComesAfterTheFallChangesNothing() {
        val start = game(2)
        val block = start.tower.spare.first()
        val drawn = start.tower.drawn(block, 38.0)
        val now = start.told(drawn)
        val held = now.told(now.tower.topped(block, up = 16.0))
        val next = start.stacked()
        val fallen = next.toppled()

        assertEquals("told before", held, held.told(drawn))
        assertEquals("a block that was in hand is not in the tower again", held, held.told(held.tower.drawn(block, 38.0)))
        assertEquals("of the turn before", next, next.told(drawn.copy(told = 9)))
        assertNull("after the fall", fallen.tower.after(fallen.tower.copy(stage = Stage.STOOD, told = 9)))
        assertEquals("nothing said of it", start, start.told(null))
    }

    @Test
    fun aReportThatMakesNoSenseChangesNothing() {
        val start = game(2)
        val tower = start.tower
        val block = tower.spare.first()
        val stood = tower.topped(block)
        val top = tower.levels.last().first()
        val fallen = tower.toppled(block)
        val refused = mapOf(
            "one turned no way at all" to fallen.copy(moved = fallen.moved.mapValues { (_, at) -> at.mapIndexed { each, value -> if (each in 3..6) 0 else value } }),
            "one farther away than there are numbers for" to fallen.copy(moved = mapOf(block to List(13) { Int.MIN_VALUE })),
            "fell with a block of the top in hand" to fallen.copy(held = top),
            "a block of the top" to tower.drawn(top, 38.0),
            "no such block" to tower.drawn(block, 38.0).copy(held = 54),
            "one that is somewhere else than any block" to stood.copy(moved = mapOf(99 to tower.rest[0])),
            "one that tells too little" to stood.copy(moved = mapOf(block to listOf(1, 2, 3))),
            "one that is miles away" to stood.copy(moved = mapOf(block to stood.moved.getValue(block).map { it + 9_000_000 })),
            "stood with the block still in it" to tower.drawn(block, 0.0).copy(stage = Stage.STOOD),
            "stood with another on the table" to stood.copy(moved = stood.moved + (50 to listOf(200_000, 0, 7_500, 0, 0, 0, 100_000))),
        )

        for ((what, report) in refused) assertEquals(what, start, start.told(report))
    }

    @Test
    fun aTowerThatOnlySaggedStoodIt() {
        val start = game(2)
        val stood = start.tower.topped(start.tower.spare.first())
        val sagged = start.tower.rest[40].mapIndexed { each, at -> if (each == 2) at - 9_500 else at }

        assertEquals(1, start.told(stood.copy(moved = stood.moved + (40 to sagged))).tower.turn)
    }

    @Test
    fun whatItsHostAloneKnowsIsTakenFromNoReport() {
        val start = game(2)
        val told = start.told(start.tower.drawn(start.tower.spare.first(), 38.0).copy(thick = listOf(1), levels = emptyList(), rest = emptyList()))

        assertEquals(start.tower.run { Triple(thick, levels, rest) }, told.tower.run { Triple(thick, levels, rest) })
        assertEquals(1, told.tower.moved.size)
    }

    @Test
    fun aWholeGameByAHandAtTheTowerItselfIsTakenAsItIsTold() {
        val hands = game(2).tower.played(Random(1))
        val states = hands.flatMap { it.told }.runningFold(game(2)) { state, told -> state.told(told).also { check(it != state) { "refused $told" } } }

        assertEquals(hands.size - 1, states.last().tower.turn)
        assertEquals(true, states.last().hasFallen)
    }
}
