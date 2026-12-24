package com.sqftware.gamenight.games.mousetrap

import com.sqftware.gamenight.table.ChainReaction
import com.sqftware.gamenight.table.Clack
import com.sqftware.gamenight.table.LoosePiece
import com.sqftware.gamenight.table.MovingPart
import com.sqftware.gamenight.table.Way
import java.util.Random
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The real trap's times and troubles are as measured on films of it being set off. */
class LaunchTest {
    private val good = Setting(boot = -0.12, bootAside = 0.0, bucket = 0.03, marble = 0.4, marbleAside = 0.0, diver = 0.5, diverAside = 0.0, cage = 0.5)

    /** From one end of what a hand can do to the other. */
    private fun sweeping(from: Double, to: Double, setting: Setting.(Double) -> Setting): List<Stall?> = (0..20)
        .map { launch(good.setting(from + (to - from) * it / 20), CALM).stalled }
        .fold(emptyList()) { seen, stall -> if (seen.isNotEmpty() && seen.last() == stall) seen else seen + stall }

    private fun ChainReaction.seconds(part: MovingPart) = ways.getValue(part).frames.toDouble() / ChainReaction.FRAMES

    private fun Way.places() = List(frames) { at(it.toFloat()) }.map { (right, up, near) -> at(right.toDouble(), up.toDouble(), near.toDouble()) }

    @Test
    fun aWellSetTrapTakesAsLongAsTheRealOne() {
        val launch = launch(good, CALM, Reel(isReal = true))

        assertEquals(null, launch.stalled)
        assertEquals(setOf(LoosePiece.BUCKET, LoosePiece.MARBLE, LoosePiece.DIVER, LoosePiece.CAGE), launch.down)
        assertEquals(6.5, launch.reaction.ways.getValue(MovingPart.CAGE).run { from + frames }.toDouble() / ChainReaction.FRAMES, 0.7)
        assertEquals(4.3, launch.reaction.seconds(MovingPart.MARBLE), 0.5)
        assertEquals(0.6, launch.reaction.seconds(MovingPart.CAGE), 0.3)
    }

    /** The owner's wish, for each part that sets off the next to be seen to. */
    @Test
    fun whatIsOverInABlinkIsSeenSlowedDown() {
        val seen = launch(good, CALM).reaction
        val real = launch(good, CALM, Reel(isReal = true)).reaction
        fun ChainReaction.first(clack: Clack) = heard.first { it.clack == clack }.at / 1000.0

        assertEquals("in all", 14.0, seen.millis / 1000.0, 3.0)
        assertTrue("the kick", seen.first(Clack.TIP) > 0.9)
        assertTrue("the throw", seen.first(Clack.DIVE) - seen.first(Clack.BOARD) > 1.5)
        assertTrue("the cage", seen.first(Clack.CAGE) - seen.first(Clack.TOOTH) > 1.2)
        assertEquals("the same is heard", real.heard.map { it.clack }.distinct(), seen.heard.map { it.clack }.distinct())
        for ((part, way) in real.ways) assertEquals("$part ends where it does", way.at(way.frames.toFloat()), seen.ways.getValue(part).run { at(frames.toFloat()) })
    }

    @Test
    fun aLaunchThatStallsIsNotDrawnOut() {
        for (setting in listOf(good.copy(boot = 0.3), good.copy(marble = -0.6), good.copy(diverAside = 1.1), good.copy(cage = 0.05))) {
            val (real, seen) = listOf(true, false).map { launch(setting, CALM, Reel(isReal = it)).reaction.millis / 1000.0 }

            assertTrue("$setting takes $real s, and is seen for $seen", seen < 2 * real + 3)
        }
    }

    @Test
    fun eachPieceStallsWhereItSitsTooFirmAndFallsWhereItSitsTooLightly() {
        assertEquals(listOf(null, Stall.KICK), sweeping(-0.27, 0.36) { copy(boot = it) })
        assertEquals(listOf(Stall.EARLY, Stall.KICK, null, Stall.KICK), sweeping(-1.3, 1.1) { copy(bootAside = it) })
        assertEquals(listOf(Stall.KICK, null, Stall.EARLY), sweeping(-0.5, 0.4) { copy(bucket = it) })
        assertEquals(listOf(Stall.HAND, null, Stall.EARLY), sweeping(-1.0, 1.0) { copy(marble = it) })
        assertEquals(listOf(Stall.EARLY, null, Stall.EARLY), sweeping(0.0, 1.0) { copy(diver = it) })
        assertEquals(listOf(Stall.EARLY, Stall.DIVE, null, Stall.DIVE, Stall.EARLY), sweeping(-1.4, 1.4) { copy(diverAside = it) })
        assertEquals(listOf(Stall.EARLY, null, Stall.CAGE, null, Stall.EARLY), sweeping(-1.0, 1.0) { copy(cage = it) })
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
        val careful = caught(ORDINARY)
        val practiced = caught(Hand(boot = -0.12, bucket = 0.03, marble = 0.4, cage = 0.5, unsure = 0.18, jolt = 2.0))

        assertTrue("careless $careless, careful $careful, practiced $practiced", careless in 0.15..0.4 && careful in 0.55..0.8 && practiced in 0.85..0.98)
    }

    @Test
    fun aLaunchIsHeardAsTheRealOneIs() {
        val reaction = launch(good, CALM, Reel(isReal = true)).reaction

        assertEquals(Clack.entries - Clack.FALL, reaction.heard.map { it.clack }.distinct())
        val marble = reaction.ways.getValue(MovingPart.MARBLE)
        val (first, last) = marble.rolls
        val gutter = marble.near.indexOfFirst { it < 1900 }
        assertEquals("a marble rolls down the stairs for", 2.8, (gutter - first).toDouble() / ChainReaction.FRAMES, 0.6)
        assertEquals("and down the gutter for", 1.3, (last - gutter).toDouble() / ChainReaction.FRAMES, 0.4)
        assertTrue("in turn", reaction.heard.zipWithNext().all { (one, next) -> one.at <= next.at })
        assertTrue("none after it is over", reaction.heard.last().at < reaction.millis)
    }

    @Test
    fun aPieceThatIsShakenOffIsHeardFalling() {
        val early = (0..20).map { launch(good, it.toDouble()) }.filter { it.stalled == Stall.EARLY }

        assertTrue(early.isNotEmpty() && early.all { it.reaction.heard.isNotEmpty() })
    }

    /** Or the next to set the trap, who sees only what fell, would have it spoiled by what they cannot see. */
    @Test
    fun whateverIsStillInPlaceAfterALaunchStaysThere() {
        val random = Random(7)

        for (jolt in 0..20) {
            for (set in listOf(good) + List(40) { ORDINARY.set(random) }) {
                val launch = launch(set, jolt.toDouble())

                assertEquals("after a jolt of $jolt to $set", emptySet<LoosePiece>(), launch.after.knocked().second - launch.down)
            }
        }
    }

    @Test
    fun aLaunchIsAlwaysTheSame() {
        assertEquals(launch(good, CALM).reaction, launch(good, CALM).reaction)
    }

    /** The board is struck and stops within a frame, and would else be seen so from the start. */
    @Test
    fun everythingWaitsAsItWasSetUntilItIsItsTurn() {
        val set = good.knocked(CALM).first

        for ((part, way) in launch(good, CALM).reaction.ways - MovingPart.SIGN) {
            val waits = set.pose(part).run { listOf(at.x, at.z, -at.y, tip, lean) }

            assertTrue("$part waits at ${way.at(0f)}, and was set at $waits", way.at(0f).zip(waits).all { (one, other) -> abs(one - other) < 0.2 })
        }
    }

    @Test
    fun nothingJumpsOrGoesThroughTheStairsOrTheGutter() {
        val random = Random(3)
        val settings = listOf(good, good.copy(boot = 0.3), good.copy(marble = -0.6), good.copy(diverAside = 1.1), good.copy(cage = 0.05)) + List(20) { ORDINARY.set(random) }

        for (given in settings) {
            val set = given.knocked(CALM).first
            val ways = launch(given, CALM).reaction.ways
            for ((part, way) in ways) {
                val places = listOf(set.pose(part).at).takeIf { part != MovingPart.SIGN }.orEmpty() + way.places()
                val farthest = places.zipWithNext { one, next -> (next - one).length }.max()
                assertTrue("$part jumps $farthest cm", farthest < FASTEST / ChainReaction.FRAMES)
            }

            val solid = stairs() + Gutter
            val deepest = ways[MovingPart.MARBLE]?.places().orEmpty().filter { it.z > 2 }.flatMap { place -> solid.flatMap { it.touches(place) } }.maxOfOrNull { it.deep } ?: 0.0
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
        }.first { it.knocked().second.isEmpty() }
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
