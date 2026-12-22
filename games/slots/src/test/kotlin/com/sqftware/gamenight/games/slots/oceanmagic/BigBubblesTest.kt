package com.sqftware.gamenight.games.slots.oceanmagic

import com.sqftware.gamenight.games.slots.Cabinet
import com.sqftware.gamenight.games.slots.Key
import com.sqftware.gamenight.games.slots.Machine
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.SlotScreen
import com.sqftware.gamenight.table.SlotScreen.Big
import com.sqftware.gamenight.table.SlotScreen.Bubbles
import com.sqftware.gamenight.table.SlotScreen.Companion.BLOWS
import com.sqftware.gamenight.table.SlotScreen.Companion.LANDED
import com.sqftware.gamenight.table.SlotScreen.Reel
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.bare
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** That big bubbles come, rise, stand for others and burst as Ocean Magic Grand's help has it, on a stand-in for it whose bubbles are known: Ocean Magic in six rows, with big bubbles. */
class BigBubblesTest {
    private object Grand : Ocean(
        Grid(reels = 5, rows = 6),
        OceanMagic.strips,
        OceanMagic.lines,
        OceanMagic.pays(isBoosted = false),
        OceanMagic.pays(isBoosted = true),
        Tides(plain = Tide(0.03), boosted = Tide(0.03, blows = 0.2, mean = 1.5, big = 0.3), free = Tide(0.07), freeBoosted = Tide(0.07, blows = 0.2, mean = 1.5, big = 0.3)),
        OceanMagic.wagers,
    ) {
        override val name = "Ocean Magic Grand"
        override val cabinet = PrintedBoard.OCEAN_MAGIC_GRAND
        override val screenCell = bare(4, 72, 232, 203)

        override fun howToPlay(shown: (SlotScreen) -> TableView) = emptyList<Lesson>()
    }

    private val plain = Wager(times = 1, isBoosted = false)

    /** Reels with no logo on them, where nothing wins but for bubbles. */
    private val quiet = listOf("STGFJY", "JYRHFS", "FRGTSJ", "HGSYTF", "TJRSGH")

    private fun with(reel: Int, row: Int, letter: Char) = quiet.mapIndexed { at, window -> if (at == reel) window.replaceRange(row, row + 1, "$letter") else window }

    private fun screen(windows: List<String>, vararg big: Int) = Grand.stopped(windows.map { Reel(it, at = 0, from = it) }, Water(big = big.toList()), Bubbles(), plain)

    @Test
    fun itsDeckLiesUnderItsTallerScreenAndItsMachinesAtTheFootOfItsCabinet() = with(OceanMagicGrand) {
        val keys = deck.values.map { it.cell }
        val machines = Cabinet.cells(this, machines = 6).flatMap { it.toList() }

        assertTrue(keys.all { it.row >= screenCell.row + screenCell.rows })
        assertTrue(machines.all { it.row >= keys.maxOf { key -> key.row + key.rows } && it.row + it.rows <= cabinet.rows })
    }

    @Test
    fun aBigBubbleIsWildOverItsFourCells() {
        val shown = screen(quiet, 16)

        assertEquals(listOf(11, 12, 16, 17), shown.wilds)
        assertEquals(emptyList<Int>(), shown.bubbles.big.bursts)
        assertEquals(PrintedBoard.OCEAN_MAGIC_GRAND, shown.cabinet)
    }

    @Test
    fun aChestUnderABigBubbleStillCounts() {
        val chests = with(0, 0, CHEST).let { it.take(3) + listOf(it[3].replaceRange(2, 3, "$CHEST"), it[4].replaceRange(5, 6, "$CHEST")) }

        assertEquals(listOf(0, 13, 29), screen(chests, 18).lit)
    }

    @Test
    fun aBigBubbleOnALogoTurnsItAndAllBesideItWild() {
        val shown = screen(with(2, 2, LOGO), 16)

        assertEquals(listOf(16), shown.bubbles.big.bursts)
        assertEquals(listOf(6, 7, 10, 11, 12, 13, 15, 16, 17, 18, 21, 22), shown.wilds)
        assertEquals("by a side", listOf(0, 1, 2, 5, 6, 7, 10, 11), screen(with(0, 1, LOGO), 5).wilds)
    }

    @Test
    fun inTheTopRowOnlyItsLowerHalfIsOnTheScreen() {
        assertEquals(listOf(1, 2), screen(quiet, 1).wilds)
        assertEquals(listOf(0, 1, 2, 3, 6, 7), screen(with(2, 0, LOGO), 1).wilds)
    }

    @Test
    fun bigBubblesRiseARowAGameAsABlockAndAreGoneFromHalfOffTheTop() {
        val (after, seen) = Water(big = listOf(16, 2)).risen(Grand.tides.of(plain, isFree = false), Grand.grid, Random(1))

        assertEquals(listOf(11), after.big)
        assertEquals(Big(before = listOf(16, 2)), seen.big)
    }

    @Test
    fun theHornBlowsAtMostTwoAGameEachWhereNoneOfItIsOnABubble() {
        val always = Tide(comes = 0.5, blows = 1.0, mean = 3.0, big = 1.0)
        var blown = 0

        repeat(2_000) { seed ->
            val random = Random(seed)
            val big = Grand.grid.landings.random(random)
            val before = Water(bubbles = List(random.nextInt(12)) { random.nextInt(30) }.distinct() - Grand.grid.big(big).toSet(), next = listOf(random.nextInt(5)), big = listOf(big))
            val (after, seen) = before.risen(always, Grand.grid, random)
            val bigs = after.big.map(Grand.grid::big)

            blown += seen.big.blown.size
            assertTrue("$seed", seen.big.blown.size <= 2 && seen.big.blown.all { it in Grand.grid.landings })
            assertEquals("$seed: $after", bigs.sumOf { it.size }, (bigs.flatten() + after.bubbles).distinct().size - after.bubbles.size)
        }
        assertTrue("$blown blown", blown > 2_000)
    }

    @Test
    fun aBlownBigBubbleFliesAndTheReelsWaitForItToLand() {
        val shown = Grand.stopped(quiet.map { Reel(it, at = 0, from = it) }, Water(big = listOf(16)), Bubbles(big = Big(blown = listOf(16))), plain)
        val times = checkNotNull(shown.times)

        assertEquals(1, times.flights.size)
        assertEquals(BLOWS + times.flights.single() + LANDED, times.stops.first())
    }

    @Test
    fun withTheBoostItsMachineBlowsBigBubblesThatStandForOthers() {
        val random = Random(2)
        val boosted = Grand.wagers.indexOf(Wager(times = 1, isBoosted = true))
        var machine: Machine = Grand.machine(random).pressed(Key.Bet(boosted), credits = 0, random)
        var blown = 0

        repeat(3_000) {
            machine = machine.pressed(Key.Spin, credits = 100, random)
            val screen = machine.screen
            val cells = (screen.bubbles.big.before.map { it - 5 }.filter { it >= 0 } + screen.bubbles.big.blown).flatMap(Grand.grid::big)

            blown += screen.bubbles.big.blown.size
            assertTrue("$screen", screen.wilds.containsAll(cells))
            while (machine.owed == null) machine = if (machine.isRunning) machine.ticked(random) else machine.pressed(Key.Bubble, credits = 0, random)
            machine = machine.paid()
        }
        assertTrue("$blown blown", blown > 50)
    }
}
