package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.ui.pieces.CARD_ASPECT
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoreCardsTest {
    /** The middles of a traditional five's marks, from that of the card, and how far one reaches, in card widths. */
    private val marks = listOf(0f to 0f) + listOf(-0.17f, 0.17f).flatMap { x -> listOf(-0.475f, 0.475f).map { y -> x to y } }
    private val reach = 0.085f

    /** How far inside the covering card a mark is, or outside it if less than 0. */
    private fun Cover.over(mark: Pair<Float, Float>): Float {
        val angle = -turn * PI.toFloat() / 180
        val (x, y) = mark.first - right to mark.second - down

        return minOf(0.5f - abs(x * cos(angle) - y * sin(angle)), CARD_ASPECT / 2 - abs(x * sin(angle) + y * cos(angle)))
    }

    @Test
    fun asManyMarksShowAsThereArePointsAndTheRestAreWhollyCovered() {
        for (points in 0..10) {
            val cover = coverFor(points)
            val depths = marks.map { cover.over(it) }

            assertTrue("$points: $depths", depths.all { abs(it) >= reach })
            assertEquals(points, depths.count { it < 0 } + if (cover.up) 5 else 0)
        }
    }

    @Test
    fun moreThanTwoFivesCanShowIsDrawnAsTen() {
        assertEquals(coverFor(10), coverFor(13))
    }
}
