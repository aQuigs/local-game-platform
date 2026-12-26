package com.sqftware.gamenight.games.couronne

import com.sqftware.gamenight.table.PocketBoard
import com.sqftware.gamenight.table.PocketBoard.On
import com.sqftware.gamenight.table.Vector
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SliderTest {
    private val near = PocketBoard.CUE_RING + PocketBoard.RING

    private fun List<Slider>.untilStill() = generateSequence(slid()) { slide -> slide.takeIf { it.rings.any(Slider::isMoving) }?.rings?.slid() }.take(1_000)

    private fun List<Slider>.atRest() = untilStill().last().rings

    private fun List<Slider>.ring(number: Int) = single { it.number == number }

    private fun cue(at: Vector, speed: Vector) = Slider(0, null, at, speed)

    private fun ring(number: Int, at: Vector, speed: Vector = Vector.NONE) = Slider(number, number % 2, at, speed)

    @Test
    fun noTwoRingsOfARackTouchAndTheyLieInTheCircle() {
        for (each in listOf(Couronne.FEW, Couronne.MANY)) {
            val rings = laid(each)

            assertEquals(listOf(each, each), (0..1).map { team -> rings.count { it.team == team } })
            for (i in rings.indices) for (j in 0 until i) assertTrue("$each: ${rings[i]} and ${rings[j]}", (rings[i].at - rings[j].at).length > 2 * PocketBoard.RING)
            for (ring in rings) assertTrue("$ring", ring.at.length + PocketBoard.RING < PocketBoard.MIDDLE)
        }
    }

    /** However fast it comes, and so however deep in the other a step finds it. */
    @Test
    fun aRingGoesTheWayItWasHit() {
        for (fast in listOf(0.5, 2.0, 5.0)) for (degrees in listOf(0, 20, 45, 60)) {
            val cut = degrees * PI / 180
            // Aside so far that the line between their middles is so far off the way of the first as they touch
            val hit = listOf(cue(Vector(-near * sin(cut), -0.06), Vector(0.0, fast)), ring(1, Vector.NONE)).untilStill().first { it.rings.ring(1).speed != Vector.NONE }.rings.ring(1)
            val goes = atan2(hit.speed.x, hit.speed.y)

            // They rub, by which it is thrown some way off
            assertEquals("$degrees° at $fast m/s", cut, goes, asin(0.1) + 0.005)
            if (degrees == 0) assertEquals(0.0, goes, 1e-9)
        }
    }

    @Test
    fun aRimSendsARingBackAsItCame() {
        val back = listOf(cue(Vector.NONE, Vector(2.0, 0.0))).untilStill().first { it.hits.isNotEmpty() }

        assertEquals(listOf(On.RIM), back.hits.map { it.on })
        assertTrue(back.rings.single().speed.x < 0)
        assertEquals(0.0, back.rings.single().speed.y, 1e-9)
    }

    @Test
    fun aRingDropsWhereItsMiddleIsPastTheEdgeAndHangsShortOfIt() {
        val middle = PocketBoard.POCKETS[2]
        val toward = Vector(1.0, 1.0).to(1.0)
        fun left(far: Double) = listOf(ring(1, middle - toward * (PocketBoard.HOLE + far), toward * 0.05)).atRest().single()

        assertEquals("over it", 2, left(0.0005).pocket)
        assertNull("short of it", left(0.004).pocket)
        assertTrue("short of it, with the pocket seen through it", left(0.004).isHanging)
        assertTrue("sunk ${left(0.0005)}", left(0.0005).down in PocketBoard.TALL..PocketBoard.DEEP + PocketBoard.TALL)
    }

    @Test
    fun aHardShotStillFallsButOneAcrossItsEdgeSlidesOn() {
        val toward = Vector(1.0, 1.0).to(1.0)
        fun shot(from: Vector, fast: Double) = listOf(ring(1, from, toward * fast)).atRest().single().pocket

        // Over the pocket the first time, it is off the corner behind that it falls
        assertEquals(2, shot(Vector.NONE, 3.0))
        assertNull(shot(Vector(0.28, 0.35) - toward * 0.1, 0.3).takeIf { it != 2 })
    }

    /** As films have it, where nothing behind the pocket stops the ring. */
    @Test
    fun aRingLeapsOverAPocketFromAboutTheSpeedThatItDoesInFilms() {
        val (start, middle) = Vector(0.31 - 0.06, 0.31) to PocketBoard.POCKETS[2]
        fun isOver(fast: Double) = listOf(ring(1, start, Vector(fast, 0.0))).untilStill().map { it.rings.single() }.first { it.pocket != null || it.at.x > middle.x + PocketBoard.HOLE || it.speed.x < 0 }.pocket == null

        assertEquals(listOf(false, false, true, true), listOf(1.0, 1.6, 1.9, 3.0).map(::isOver))
    }

    @Test
    fun ringsThatMeetTwiceAsFastAreHeardTwiceAsLoud() {
        fun loud(fast: Double) = listOf(cue(Vector.NONE, Vector(0.0, fast)), ring(1, Vector(0.0, near + 0.0001))).slid().hits.single { it.on == On.RING }.loud.toDouble()

        assertEquals(2 * loud(1.0), loud(2.0), 2.0)
    }

    @Test
    fun aBreakScattersThemAndNoneLeavesTheBoardNorLiesInAnother() {
        for (nth in 0 until 40) {
            val way = Vector(0.0, 1.0).spun((nth % 9 - 4) * 0.02)
            val rings = laid(if (nth % 2 == 0) Couronne.MANY else Couronne.FEW) + cue(PocketBoard.onLine(0, 0.03 * (nth % 7 - 3)), way * (2.0 + nth % 4))
            val slides = rings.untilStill().toList()
            val lying = slides.last().rings.filter { it.pocket == null }

            assertTrue("$nth: ${slides.size * TICK} s", slides.size * TICK in 0.3..12.0)
            assertEquals(rings.size, slides.last().rings.size)
            for (slide in slides) for (ring in slide.rings) assertTrue("$nth: $ring", maxOf(abs(ring.at.x), abs(ring.at.y)) < PocketBoard.INNER)
            for (i in lying.indices) for (j in 0 until i) {
                val apart = (lying[i].at - lying[j].at).length - lying[i].radius - lying[j].radius
                assertTrue("$nth: ${apart * 1000} mm", apart > -0.0003)
            }
        }
    }

    /** Past its edge for a single step, in which it begins to fall but gets no lower. */
    @Test
    fun aRingThatOnlyClipsAPocketComesToRest() {
        val slides = listOf(ring(1, Vector(0.25, 0.26201), Vector(1.096, 0.0))).untilStill().take(100).toList()

        assertTrue("$slides", slides.size < 100 && slides.last().rings.single().pocket == null)
    }

    @Test
    fun ringsSunkInOnePocketLieOnEachOther() {
        val toward = Vector(1.0, 1.0).to(1.0)
        val sunk = (1..6).fold(emptyList<Slider>()) { lying, number -> (lying + ring(number, Vector.NONE, toward * 2.0)).atRest() }

        assertEquals(List(6) { 2 }, sunk.map { it.pocket })
        assertTrue("$sunk", sunk.map { it.down }.distinct().size > 1)
    }
}
