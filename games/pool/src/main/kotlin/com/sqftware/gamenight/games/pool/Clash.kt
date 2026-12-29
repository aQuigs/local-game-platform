package com.sqftware.gamenight.games.pool

import com.sqftware.gamenight.exact.hypot
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.Vector3
import kotlin.math.sqrt

/** How hard two balls of phenolic resin push each other apart, for each unit of their mass, for how far they are pressed into each other, as Hertz has it. */
private const val YOUNG = 5.84e9
private const val POISSON = 0.34
private const val MASS = 0.170
private val STIFF = sqrt(2 * PoolTable.BALL) / 3 * YOUNG / (1 - POISSON * POISSON) / MASS

/** How finely a clash is worked out, how long balls have to be apart for it to be over, and the longest it may take, in seconds. */
private const val MOMENT = 4e-6
private const val PARTED = 2e-4
private const val LONGEST = 6e-3

/** How near each other balls are as good as touching, in meters. */
private const val TOUCH = 0.0003

/** Those that touch [ball] or another of them, itself with them. */
internal fun List<Ball>.touching(ball: Ball): Set<Ball> {
    val found = mutableSetOf(ball)
    val left = ArrayDeque(found)

    while (left.isNotEmpty()) {
        val next = left.removeFirst()
        left += filter { it.isOnTable && it !in found && (it.at - next.at).length < 2 * PoolTable.BALL + TOUCH }.onEach(found::add)
    }

    return found
}

/**
 * These once they have parted, and how long that took, where more than two touch, as in a rack that is struck [coming] at it so fast. One after another, all but
 * the last of a row would stop dead, as in Newton's cradle. In truth balls give a little, so that all of them push at once.
 */
internal fun List<Ball>.clashed(coming: Double): Pair<List<Ball>, Double> = Clash(this, damped = 1.5 * (1 - IVORY) / coming).run {
    while (time < LONGEST && apart < PARTED) go()
    ended() to time
}

private class Clash(private val balls: List<Ball>, private val damped: Double) {
    private val x = DoubleArray(balls.size) { balls[it].at.x }
    private val y = DoubleArray(balls.size) { balls[it].at.y }
    private val fastX = DoubleArray(balls.size) { balls[it].speed.x }
    private val fastY = DoubleArray(balls.size) { balls[it].speed.y }
    private val spinX = DoubleArray(balls.size) { balls[it].spins.x }
    private val spinY = DoubleArray(balls.size) { balls[it].spins.y }
    private val spinZ = DoubleArray(balls.size) { balls[it].spins.z }

    var time = 0.0
        private set

    var apart = 0.0
        private set

    fun go() {
        apart += MOMENT
        for (i in balls.indices) for (j in 0 until i) push(i, j)
        for (i in balls.indices) {
            x[i] += fastX[i] * MOMENT
            y[i] += fastY[i] * MOMENT
        }
        time += MOMENT
    }

    private fun push(i: Int, j: Int) {
        // Plain numbers all through, as a rack comes here a hundred thousand times
        val offX = x[j] - x[i]
        val offY = y[j] - y[i]
        val square = offX * offX + offY * offY
        if (square >= 4 * PoolTable.BALL * PoolTable.BALL) return
        val off = sqrt(square)
        val pressed = 2 * PoolTable.BALL - off
        apart = 0.0

        val wayX = offX / off
        val wayY = offY / off
        val overX = fastX[i] - fastX[j]
        val overY = fastY[i] - fastY[j]
        val push = maxOf(STIFF * pressed * sqrt(pressed) * (1 + damped * (overX * wayX + overY * wayY)), 0.0) * MOMENT

        // How their surfaces slide on each other: to the left of the way between them, and up
        val aside = -overX * wayY + overY * wayX + (spinZ[i] + spinZ[j]) * PoolTable.BALL
        val up = ((spinX[i] + spinX[j]) * wayY - (spinY[i] + spinY[j]) * wayX) * PoolTable.BALL
        val sliding = hypot(aside, up)
        // No more than stops it
        val rub = if (sliding == 0.0) 0.0 else minOf(grip(sliding) * push, sliding / 7) / sliding
        val turn = 2.5 / PoolTable.BALL * rub

        fastX[i] += -wayX * push + wayY * aside * rub
        fastY[i] += -wayY * push - wayX * aside * rub
        fastX[j] += wayX * push - wayY * aside * rub
        fastY[j] += wayY * push + wayX * aside * rub
        turn(i, wayX * up * turn, wayY * up * turn, aside * turn)
        turn(j, wayX * up * turn, wayY * up * turn, aside * turn)
    }

    private fun turn(i: Int, wayX: Double, wayY: Double, aside: Double) {
        spinX[i] -= wayY
        spinY[i] += wayX
        spinZ[i] -= aside
    }

    fun ended() = balls.indices.map { balls[it].copy(at = Vector(x[it], y[it]), speed = Vector(fastX[it], fastY[it]), spins = Vector3(spinX[it], spinY[it], spinZ[it])) }
}
