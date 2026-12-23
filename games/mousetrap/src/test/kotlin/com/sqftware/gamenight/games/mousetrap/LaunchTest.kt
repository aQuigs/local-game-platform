package com.sqftware.gamenight.games.mousetrap

import com.sqftware.gamenight.table.LoosePiece
import com.sqftware.gamenight.table.MovingPart
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The real trap's times and troubles are as measured on films of it being set off. */
class LaunchTest {
    private val good = Setting(boot = -0.12, bootAside = 0.0, bucket = 0.03, marble = 0.4, marbleAside = 0.0, diver = 0.5, diverAside = 0.0, cage = 0.5)

    /** From one end of what a hand can do to the other. */
    private fun Setting.sweeping(from: Double, to: Double, setting: Setting.(Double) -> Setting): List<Pair<Double, Stall?>> =
        (0..20).map { from + (to - from) * it / 20 }.map { it to launch(setting(it), CALM).stalled }

    private fun Film.seconds(part: MovingPart) = tracks.getValue(part).poses.size.toDouble() / Film.FRAMES_A_SECOND

    @Test
    fun aWellSetTrapTakesAsLongAsTheRealOne() {
        val launch = launch(good, CALM)

        assertEquals(null, launch.stalled)
        assertEquals(setOf(LoosePiece.BUCKET, LoosePiece.MARBLE, LoosePiece.DIVER, LoosePiece.CAGE), launch.down)
        assertEquals(6.5, launch.film.tracks.getValue(MovingPart.CAGE).let { it.from + it.poses.size }.toDouble() / Film.FRAMES_A_SECOND, 0.7)
        assertEquals(4.3, launch.film.seconds(MovingPart.MARBLE), 0.5)
        assertEquals(0.6, launch.film.seconds(MovingPart.CAGE), 0.3)
    }

    @Test
    fun eachPieceStallsWhereItSitsTooFirmAndFallsWhereItSitsTooLightly() {
        fun reasons(of: List<Pair<Double, Stall?>>) = of.map { it.second }.fold(emptyList<Stall?>()) { seen, stall -> if (seen.isNotEmpty() && seen.last() == stall) seen else seen + stall }

        assertEquals(listOf(null, Stall.KICK), reasons(good.sweeping(-0.27, 0.36) { copy(boot = it) }))
        assertEquals(listOf(Stall.EARLY, Stall.KICK, null, Stall.KICK), reasons(good.sweeping(-1.3, 1.1) { copy(bootAside = it) }))
        assertEquals(listOf(Stall.KICK, null, Stall.EARLY), reasons(good.sweeping(-0.5, 0.4) { copy(bucket = it) }))
        assertEquals(listOf(Stall.HAND, null, Stall.EARLY), reasons(good.sweeping(-1.0, 1.0) { copy(marble = it) }))
        assertEquals(listOf(Stall.EARLY, null, Stall.EARLY), reasons(good.sweeping(0.0, 1.0) { copy(diver = it) }))
        assertEquals(listOf(Stall.EARLY, Stall.DIVE, null, Stall.DIVE, Stall.EARLY), reasons(good.sweeping(-1.4, 1.4) { copy(diverAside = it) }))
        assertEquals(listOf(Stall.EARLY, null, Stall.CAGE, null, Stall.EARLY), reasons(good.sweeping(-1.0, 1.0) { copy(cage = it) }))
    }

    @Test
    fun aJerkOfTheCrankSpoilsAGoodSetting() {
        val jerked = (0..20).map { launch(good, it.toDouble()).stalled }

        assertTrue(jerked.take(9).all { it == null })
        assertEquals(setOf(Stall.STAIRS, Stall.EARLY), jerked.takeLast(9).toSet())
    }

    /** The owner's wish for how much skill counts, with hands made up to be as sure as theirs may be. */
    @Test
    fun theTrapWorksAsOftenAsItIsSetWithCare() {
        val careless = caught(Hand(boot = -0.05, bucket = -0.08, marble = 0.1, cage = 0.15, unsure = 0.4, jolt = 4.0))
        val careful = caught(Hand(boot = -0.12, bucket = 0.03, marble = 0.4, cage = 0.5, unsure = 0.3, jolt = 3.0))
        val practiced = caught(Hand(boot = -0.12, bucket = 0.03, marble = 0.4, cage = 0.5, unsure = 0.18, jolt = 2.0))

        assertTrue("careless $careless, careful $careful, practiced $practiced", careless in 0.15..0.4 && careful in 0.55..0.8 && practiced in 0.85..0.98)
    }

    @Test
    fun aLaunchIsAlwaysTheSame() {
        val (one, other) = List(2) { launch(good, CALM).film.tracks.mapValues { (_, track) -> track.from to track.poses } }

        assertEquals(one, other)
    }

    @Test
    fun nothingJumpsOrGoesThroughTheStairsOrTheGutter() {
        val random = Random(3)
        val settings = listOf(good, good.copy(boot = 0.3), good.copy(marble = -0.6), good.copy(diverAside = 1.1), good.copy(cage = 0.05)) + List(20) { ORDINARY.set(random) }

        for (given in settings) {
            val set = given.knocked(CALM).first
            val film = launch(given, CALM).film
            for ((part, track) in film.tracks) {
                val poses = listOf(set.pose(part)).takeIf { part != MovingPart.SIGN }.orEmpty() + track.poses
                val farthest = poses.zipWithNext { one, next -> (next.at - one.at).length }.max()
                assertTrue("$part jumps $farthest cm", farthest < FASTEST / Film.FRAMES_A_SECOND)
            }

            val solid = stairs() + Gutter
            val deepest = film.tracks[MovingPart.MARBLE]?.poses.orEmpty().filter { it.at.z > 2 }.flatMap { pose -> solid.flatMap { it.touches(pose.at) } }.maxOfOrNull { it.deep } ?: 0.0
            assertTrue("a marble is $deepest cm deep", deepest < DEEPEST)
        }
    }

    /** Someone who sets each piece about so, and turns the crank with about such a jolt. */
    private class Hand(val boot: Double, val bucket: Double, val marble: Double, val cage: Double, val unsure: Double, val jolt: Double) {
        /** A piece that falls as they let go of it is set again. */
        fun set(random: Random): Setting = generateSequence {
            fun near(aim: Double, off: Double) = aim + random.nextGaussian() * unsure * off
            Setting(
                near(boot, 0.35), near(0.0, 1.1), near(bucket, 0.35), near(marble, 0.9), near(0.0, 0.8), near(0.5, 0.5), near(0.0, 1.2), near(cage, 0.8),
            )
        }.first { it.knocked().second == null }
    }

    private fun caught(hand: Hand): Double {
        val random = Random(1994)

        return List(LAUNCHES) { launch(hand.set(random), hand.jolt) }.count { it.stalled == null }.toDouble() / LAUNCHES
    }

    private companion object {
        const val CALM = 1.0
        const val LAUNCHES = 200

        /** In centimeters a second: how fast the diver is thrown. */
        const val FASTEST = 260.0

        /** How far a marble is into what it hits for the instant of a hit, as far as a picture can catch it. */
        const val DEEPEST = 0.25

        val ORDINARY = Hand(boot = -0.12, bucket = 0.03, marble = 0.4, cage = 0.5, unsure = 0.3, jolt = 3.0)
    }
}
