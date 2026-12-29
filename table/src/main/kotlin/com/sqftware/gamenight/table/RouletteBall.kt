package com.sqftware.gamenight.table

import com.sqftware.gamenight.exact.hypot
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.random.Random

/** In seconds: a step, when the first of the ball may come down onto the pockets, and when it lies still at the latest. */
private const val STEP = 1e-4
private const val DROPS = 2.25
private const val STILL = 4.3

/** Gravity in pockets a second each second, for pockets some 33 mm wide, but two thirds of it, for a hop to be seen. */
private const val G = 200.0

/** Of the ball, as the wheel draws it, and of a fret, which is lower than the middle of the ball, so the ball only ever meets its edge. */
private const val BALL = 0.343
private const val FRET = 0.26

/** How much of its speed into a fret's edge or the floor the ball bounces back with, and how much of the floor's push takes hold along it. */
private const val BARS = 0.65
private const val FLOOR = 0.8
private const val GRIP = 0.1

/** How much the ball slows each second while it rolls, and slow enough to lie still. */
private const val ROLLING = 15.0
private const val LIES = 0.6

/** A solid ball's moment of inertia, in m r². */
private const val INERTIA = 0.4

/** How fast it hits something, at least, to be heard, and how much later than the last strike, for both not to be heard as one. */
private const val HEARD = 3.0
private const val APART = 0.003

/**
 * A roulette ball let go at random onto the pockets, as they see it: [x] along them in pockets, from the middle of one with a fret halfway
 * to each next, [z] how high its bottom is over their floor, in pockets too, and [w] how fast its surface turns, as fast as it goes along
 * where it rolls. It turns about a fret's edge as a ball rolling into a step does, over it if fast enough, or back, and bounces off.
 */
internal class RouletteBall(random: Random) {
    private var t = DROPS + 0.15 * random.nextDouble()
    private var x = random.nextDouble()
    private var z = FRET + 0.05 + 0.25 * random.nextDouble()
    private var vx = RouletteWheel.LANDING * (0.85 + 0.3 * random.nextDouble())
    private var vz = -(1 + 4 * random.nextDouble())
    private var w = 0.6 * vx
    private var rolling = false

    private class Hit(val t: Double, val x: Double, var high: Double = 0.0)

    private val hits = mutableListOf<Hit>()
    private var high = 0.0

    val strikes: List<RouletteWheel.Strike>

    /** Whether it came to lie still in time, or would still be moving as the wheel goes. */
    val isStill: Boolean get() = rolling && abs(vx) < LIES

    init {
        while (t < STILL && !isStill) step()

        val own = hits.last().x.roundToInt()
        strikes = hits.map { RouletteWheel.Strike((it.t * 1_000).roundToInt(), ((own - it.x) * 100).roundToInt(), (it.high * 100).roundToInt()) }
    }

    private fun step() {
        if (rolling) {
            vx -= sign(vx) * min(abs(vx), ROLLING * STEP)
            w = vx
        } else {
            vz -= G * STEP
        }
        x += vx * STEP
        z += vz * STEP
        t += STEP
        high = max(high, z)

        if (z < 0) landed()
        fretted()
    }

    private fun landed() {
        z = 0.0
        if (vz >= 0) return

        val hit = -vz
        val most = GRIP * (1 + FLOOR) * hit
        val grip = ((w - vx) / (1 + 1 / INERTIA)).coerceIn(-most, most)
        vz = FLOOR * hit
        vx += grip
        w -= grip / INERTIA
        if (vz < HEARD) {
            vz = 0.0
            rolling = true
            vx = rolled(vx)
            w = vx
        }
        struck(hit)
    }

    private fun fretted() {
        val fret = (x - 0.5).roundToInt() + 0.5
        val dx = x - fret
        val dz = z + BALL - FRET
        if (abs(dx) >= BALL || dz >= BALL) return

        val apart = hypot(dx, dz)
        if (apart >= BALL) return

        val nx = dx / apart
        val nz = dz / apart
        val into = vx * nx + vz * nz
        if (into < 0) {
            // As much as it turned about the edge it now turns, rolling on it, and it bounces off it as well
            val turns = rolled((dz * vx - dx * vz) / BALL)
            val back = if (into < -HEARD) -BARS * into else 0.0
            vx = turns * dz / BALL + back * nx
            vz = -turns * dx / BALL + back * nz
            w = turns
            rolling = false
            struck(-into)
        }
        x = fret + nx * BALL
        z = FRET + nz * BALL - BALL
    }

    /** How fast it goes once it rolls with no slip on what it touches, from how fast it went [about] that. */
    private fun rolled(about: Double) = (INERTIA * w + about) / (1 + INERTIA)

    private fun struck(speed: Double) {
        if (speed < HEARD || hits.isNotEmpty() && t - hits.last().t < APART) return

        hits.lastOrNull()?.high = high
        hits += Hit(t, x)
        high = 0.0
    }
}
