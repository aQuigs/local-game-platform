package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import com.sqftware.gamenight.transport.lan.answers
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** How wide a phone's screen is, in pixels, how often it tells where a finger is, in milliseconds, and how fast a finger dragged slowly aside goes, in pixels a millisecond. */
private const val ACROSS = 1080f
private const val FRAME = 1000f / 120
private const val DRAGGED = 0.3f

/** How fast a finger's way turned as it flicked is read from the flick itself and nothing before it, and alike by the app and the page. */
class TwistedTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val random = Random(1)

    /**
     * A finger that rests for so long, [resting], shaking a pixel either way, is dragged slowly aside for so long, then flicks up the screen for so long,
     * [flicking], so [fast] in pixels a millisecond, with its way turning so many radians clockwise over that, [turns], and is lifted where it last was.
     */
    private fun finger(resting: Int = 40, dragged: Int = 0, flicking: Int = 50, fast: Float = 2.4f, turns: Float = 0f): List<Pair<Long, Offset>> {
        val trail = mutableListOf<Pair<Long, Offset>>()
        var at = Offset(500f, 1500f)
        var heading = -PI.toFloat() / 2 - turns / 2
        val shake = { most: Float -> Offset(random.nextFloat() * 2 - 1, random.nextFloat() * 2 - 1) * most }

        for (frame in 0 until ((resting + dragged + flicking) / FRAME).toInt()) {
            val time = frame * FRAME
            if (time >= resting + dragged) {
                heading += turns * FRAME / flicking
                at += Offset(cos(heading), sin(heading)) * fast * FRAME
            } else if (time >= resting) {
                at += Offset(DRAGGED * FRAME, 0f)
            }
            trail += time.roundToLong() to at + shake(if (time < resting + dragged) 1f else 0.5f)
        }

        return trail + (trail.last().first + 4 to trail.last().second)
    }

    @Test
    fun aStraightFlickReadsNoTwistAfterAShakingRestOrASlowDragAside() {
        val flicks = List(100) { finger(flicking = listOf(50, 80)[it % 2]) } + List(100) { finger(dragged = 40, flicking = listOf(50, 80)[it % 2]) }
        val most = flicks.maxOf { abs(twisted(it, ACROSS)) } / (2 * PI)

        assertTrue("$most turns a second", most < 0.4)
    }

    @Test
    fun aCurvedFlickReadsHowFastItsWayTurnedUnlessItIsTooShortToTell() {
        for ((turns, flicking, dragged) in listOf(Triple(0.7f, 50, 0), Triple(-0.7f, 80, 0), Triple(0.4f, 50, 40), Triple(-0.9f, 150, 0))) {
            val turning = turns / flicking * 1000

            assertEquals("$turns over $flicking ms", turning, twisted(finger(dragged = dragged, flicking = flicking, turns = turns), ACROSS), abs(turning) * 0.35f)
        }
        assertEquals(0f, twisted(finger(fast = 0.6f, turns = 0.7f), ACROSS))
    }

    @Test
    fun thePageReadsEachFlickAsTheAppDoes() {
        val flicks = List(60) { finger(resting = it % 3 * 20, dragged = it % 2 * 40, flicking = 30 + it % 4 * 20, fast = 0.8f + it % 3, turns = (it % 5 - 2) * 0.3f) }
        val questions = folder.newFile().apply {
            writeText(flicks.joinToString("") { trail -> """{"trail":[${trail.joinToString(",") { (time, at) -> "[$time,${at.x},${at.y}]" }}],"across":$ACROSS}""" + "\n" })
        }
        val answers = folder.answers(questions, mapOf("twists.mjs" to "/twists.mjs", "drag.js" to "/browser/drag.js"), "twists.mjs").readLines()

        for ((trail, answer) in flicks zip answers) assertEquals(twisted(trail, ACROSS), answer.toFloat(), 1e-3f)
    }
}
