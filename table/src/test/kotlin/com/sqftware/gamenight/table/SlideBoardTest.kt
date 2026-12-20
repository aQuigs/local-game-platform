package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SlideBoardTest {
    private fun running(seed: Int) = SlideBoard(List(SlideBoard.SQUARES) { square -> List(3) { square * 3 + it } }, seed, after = null)

    private fun SlideBoard.way(jumps: Int) = List(jumps) { litAt(it * SlideBoard.JUMP) }

    @Test
    fun theLightIsOnEverySquareBeforeItComesBackToAnyAndNeverStaysOnOne() {
        for (seed in 0 until 200) {
            val way = running(seed).way(SlideBoard.SQUARES * 6)

            for (round in way.chunked(SlideBoard.SQUARES)) assertEquals(SlideBoard.SQUARES, round.toSet().size)
            assertTrue(way.zipWithNext().none { (one, next) -> one == next })
        }
    }

    @Test
    fun noTwoRunsGoAlike() {
        assertEquals(500, (0 until 500).map { running(it).way(8) }.toSet().size)
    }

    @Test
    fun everySlideIsAnotherOnceTheyChange() {
        for (seed in 0 until 50) {
            for (square in 0 until SlideBoard.SQUARES) assertTrue((0 until 40).map { running(seed).shown(square, it) }.zipWithNext().none { (one, next) -> one == next })
        }
    }

    @Test
    fun itStandsAsItWasWhenItWasStopped() {
        val stopped = running(7).stopped(5_000)

        assertFalse(stopped.isRunning)
        assertEquals(listOf(running(7).litAt(5_000)), stopped.lit)
        assertEquals(SlideBoard.LONGEST, running(7).stopped(Int.MAX_VALUE).after)
        assertEquals(0, running(7).stopped(-1).after)
    }

    /** What `slides.js` works out for the same seeds: where the light is after so many jumps, and what a square shows after so many changes. */
    @Test
    fun thePageHasTheSameLight() {
        val page = mapOf(
            0 to (listOf(6, 8, 16, 11) to listOf(1, 0, 2, 2)),
            7 to (listOf(16, 1, 15, 1) to listOf(0, 1, 2, 2)),
            -12345 to (listOf(4, 3, 14, 1) to listOf(2, 1, 0, 1)),
            Int.MAX_VALUE to (listOf(13, 16, 7, 8) to listOf(1, 2, 0, 2)),
        )

        assertEquals(page, page.mapValues { (seed, _) -> listOf(0, 1, 17, 40).map { running(seed).litAt(it * SlideBoard.JUMP) } to listOf(0, 1, 2, 9).map { running(seed).slideAt(3, it * SlideBoard.CHANGE) } })
    }
}
