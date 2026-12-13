package com.sqftware.gamenight.platform

import kotlin.math.exp
import kotlin.math.hypot
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.Flow

/** What a player does with the whole device in their hands. */
enum class Handled { TWISTED, SHAKEN }

/** Tells how this device is handled, or nothing on one that cannot feel it. */
fun interface Handling {
    fun handled(): Flow<Handled>
}

// In degrees
private const val TWISTED = 40
private const val UNTWISTED = 15

/** In which a device held at a new angle comes to be at rest there. */
private val SETTLING = 1.seconds

/** In meters per second squared, without gravity. */
private const val SWUNG = 12
private const val SWINGS = 3
private val SHAKING = 800.milliseconds
private val STILL = 350.milliseconds

/**
 * Makes out what is done with a device from what its sensors measure, each at a time since the same start. Turning a wrist back
 * is no second twist, and a shake is over only once the device is still, so that neither answers for what is asked next.
 */
class HandlingReader {
    private var turnedAt: Duration? = null
    private var across = 0.0
    private var around = 0.0
    private var isTwisted = false

    private var swing = listOf(0.0, 0.0, 0.0)
    private val swings = ArrayDeque<Duration>()
    private var isShaken = false

    /** It turns so many degrees a second about its long side and about the middle of its screen. */
    fun turning(at: Duration, across: Double, around: Double): Handled? {
        val seconds = (at - (turnedAt ?: at)).inWholeMicroseconds / 1e6
        val kept = exp(-seconds / SETTLING.inWholeSeconds)
        turnedAt = at
        this.across = this.across * kept + across * seconds
        this.around = this.around * kept + around * seconds

        val turned = hypot(this.across, this.around)
        val isNew = turned >= TWISTED && !isTwisted && !isSwinging(at)
        isTwisted = if (isTwisted) turned > UNTWISTED else isNew

        return Handled.TWISTED.takeIf { isNew }
    }

    /** It is moved along each of its sides by so much. */
    fun moving(at: Duration, along: List<Double>): Handled? {
        if (isShaken && !isSwinging(at)) isShaken = false
        while (swings.isNotEmpty() && at - swings.first() > SHAKING) swings.removeFirst()
        if (along.sumOf { it * it } < SWUNG * SWUNG) return null

        // Each swing is the other way from the one before
        val isBack = swings.isEmpty() || along.zip(swing) { one, other -> one * other }.sum() < 0
        if (!isBack) return null

        swing = along
        swings += at
        if (isShaken || swings.size < SWINGS) return null

        isShaken = true
        return Handled.SHAKEN
    }

    private fun isSwinging(at: Duration) = swings.size > 1 && at - swings.last() < STILL
}
