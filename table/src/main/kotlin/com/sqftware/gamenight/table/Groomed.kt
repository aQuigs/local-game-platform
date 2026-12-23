package com.sqftware.gamenight.table

import kotlin.math.abs

/** How many steps are seen in a frame at least, and in how many frames about, what waits is to be done. */
private const val LEAST = 2
private const val WITHIN = 3

/** How many entries wait where a screen is far behind its host, as one that has just come. */
private const val FAR_BEHIND = 200

/** How much of the way to where the host has it a filing still has to go a frame on, and how little of it nobody sees, in millimeters. */
private const val GLIDES = 0.8f
private const val UNSEEN = 0.05f

/**
 * The filings of a [sheet] as one screen shows them: as the [Drawing] that its host tells of leaves them, but for those that the magnet of the
 * [hand] at this screen has touched since, which move at once. The same strokes leave them in the same places, so each goes back to how the host
 * has it, once that has come to the stroke that touched it, and glides there where two magnets were at the same hair.
 */
class Groomed(private val sheet: Int, private val hand: Int? = null) {
    /** All of them as they are to be shown. */
    var shown: Grooming = Grooming(sheet)
        private set

    private var told = Grooming(sheet)
    private var read = 0
    private var last = 0

    /** By its number among all of this hand's own, the entry that last touched each filing, and those that are drawn, done here, told of by the host, and done as it told of them. */
    private val touched = IntArray(Grooming.COUNT)
    private var drawn = 0
    private var done = 0
    private var toldOf = 0
    private var heard = 0

    /** How far each filing has yet to glide. */
    private val awayX = FloatArray(Grooming.COUNT)
    private val awayY = FloatArray(Grooming.COUNT)
    private var isGliding = false

    val isMoving: Boolean get() = shown.isWaiting || told.isWaiting || isGliding

    /** Whether this screen is yet to catch up with what was done before it came, until when nothing can be drawn here. */
    val isFarBehind: Boolean get() = told.waits > FAR_BEHIND

    /** The magnet of a [hand] as this screen has it, if that has been put down. */
    fun magnet(hand: Int): Magnet? = (if (hand == this.hand) shown else told).magnet(hand)

    /** Where a filing is to be shown. */
    fun x(i: Int): Float = shown.x[i] + awayX[i]
    fun y(i: Int): Float = shown.y[i] + awayY[i]

    /** Takes in whatever is new of the [drawing] as the host tells of it, or all of it where that is another than before, as in a game resumed from a little earlier. */
    fun tell(drawing: Drawing) {
        if (read > 0 && drawing.done.getOrNull(read - 1) != last) startOver()

        while (read < drawing.size) {
            val entry = drawing.done[read++]
            last = entry
            told.add(entry)
            if (Drawing.handOf(entry) == hand) toldOf++
        }
    }

    private fun startOver() {
        shown = Grooming(sheet)
        told = Grooming(sheet)
        read = 0
        drawn = 0
        done = 0
        toldOf = 0
        heard = 0
        touched.fill(0)
        awayX.fill(0f)
        awayY.fill(0f)
    }

    /** Does an [entry] of this hand's own, which the host is yet to tell of. */
    fun draw(entry: Int) {
        // After what the host already had of this hand, on a screen that has just come back
        if (drawn < toldOf) {
            drawn = toldOf
            done = toldOf
        }
        shown.add(Drawing.byHand(checkNotNull(hand), entry))
        drawn++
    }

    /** Leaves out all that the host never told of, once it takes no more of this hand for good. */
    fun forget() {
        heard = maxOf(heard, drawn)
    }

    /** Goes on for a frame, by as much as is in time. */
    fun tick(isInTime: () -> Boolean = { true }) {
        shown.goOn(isInTime) { whose ->
            shown.eachReached { touched[it] = done + 1 }
            if (whose != null) done++
        }
        told.goOn(isInTime) { whose -> if (whose == hand) heard++ }

        isGliding = false
        for (i in touched.indices) {
            awayX[i] = glided(awayX[i])
            awayY[i] = glided(awayY[i])
            if (touched[i] <= heard && !shown.isAs(told, i)) goBack(i)
            if (awayX[i] != 0f || awayY[i] != 0f) isGliding = true
        }
    }

    private fun goBack(i: Int) {
        // What only others moved is seen to go as they move it
        if (touched[i] > 0) {
            awayX[i] += shown.x[i] - told.x[i]
            awayY[i] += shown.y[i] - told.y[i]
            touched[i] = 0
        }
        shown.take(told, i)
    }

    private fun glided(away: Float) = (away * GLIDES).let { if (abs(it) < UNSEEN) 0f else it }

    private inline fun Grooming.goOn(isInTime: () -> Boolean, afterStep: (whose: Int?) -> Unit) {
        var due = maxOf(LEAST, (waits + WITHIN - 1) / WITHIN)

        while (isWaiting && due-- > 0 && isInTime()) afterStep(step())
    }
}
