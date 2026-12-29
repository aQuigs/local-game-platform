package com.sqftware.gamenight.table

import kotlin.jvm.JvmInline
import kotlinx.serialization.Serializable

/** The [points] along a line, drawn with the pen at that place among its [Sketch.pens]. */
data class DrawnLine(val points: List<Int>, val pen: Int = 0)

/**
 * What is drawn on a [Sketch], as all that its pencil or [pen]s have done, in order: went to a [point], or did one of the others here. Even
 * taking something back adds to it, so a device that has the start of it needs only the rest. The page's sketch.js reads it the same.
 *
 * Where everyone draws at once, as on [Filings], it is what all of them did in the order the host heard of it, each entry [byHand]. What one
 * [hand][by] did is still only ever added to.
 */
@Serializable
@JvmInline
value class Drawing(val done: List<Int> = emptyList()) {
    val size: Int get() = done.size

    /** Whether there is no room for another stroke, with enough left for those that others are in the middle of. */
    val isFull: Boolean get() = size > LONGEST - LEFT

    /** The place of the pen in hand. */
    val penInHand: Int get() = done.lastOrNull { it < CLEAR }?.let { pen(it) } ?: 0

    /** The lines there are to see, of whoever drew alone. */
    val lines: List<DrawnLine> get() {
        val lines = mutableListOf<DrawnLine>()
        var points = mutableListOf<Int>()
        var inHand = 0
        var isDown = false

        for (each in done) {
            if (handOf(each) != ALONE) continue

            when {
                each == LIFT -> Unit
                each == UNDO -> lines.removeLastOrNull()
                // As a line with nothing to it, for that to be taken back too
                each == CLEAR -> if (lines.lastOrNull()?.points?.isNotEmpty() == true) lines += DrawnLine(emptyList())
                each < CLEAR -> inHand = pen(each)
                isDown -> points += each
                else -> lines += DrawnLine(mutableListOf(each).also { points = it }, inHand)
            }
            isDown = each >= 0
        }

        return lines.takeLastWhile { it.points.isNotEmpty() }
    }

    /** With [more] done, but for what no pen or hand does and what is past the [LONGEST] that anyone draws, either of which another device may send. */
    operator fun plus(more: List<Int>) = Drawing(done + more.filter { doneBy(it) in Done && handOf(it) in ALONE until MOST_HANDS }.take(LONGEST - size))

    /** What that [hand] did of it, which is all of it where one draws [ALONE]. */
    fun by(hand: Int) = Drawing(done.filter { isBy(hand, it) }.map(::doneBy))

    fun sizeBy(hand: Int): Int = done.count { isBy(hand, it) }

    private fun isBy(hand: Int, entry: Int) = handOf(entry).let { it == hand || it == ALONE }

    /** With [more] done by a [hand] after the first [from] that it did, which this may have some of. One that lacks any before that stays as it is. */
    fun with(from: Int, more: List<Int>, hand: Int = ALONE): Drawing {
        val size = sizeBy(hand)

        return if (from in 0..size) this + more.drop(size - from).filter { it in Done }.map { byHand(hand, it) } else this
    }

    companion object {
        /** How many places a sheet has across, and down. */
        const val SIDE = 1000

        const val LIFT = -1

        /** Takes back the last line, or a blank sheet. */
        const val UNDO = -2

        /** Starts on a blank sheet. */
        const val CLEAR = -3

        private const val LONGEST = 100_000
        private const val LEFT = 5_000

        private const val HAND = 2 * SIDE * SIDE

        /** Far more than play any game. */
        const val MOST_HANDS = 100

        /** Whoever draws alone. */
        const val ALONE = -1

        /** What [each] of a pen's points and the like is where that [hand] does it among others. The other way around, whose hand did an entry ([handOf]) and what ([doneBy]). */
        fun byHand(hand: Int, each: Int): Int = (hand + 1) * HAND + each

        fun handOf(entry: Int): Int = (entry + HAND / 2).floorDiv(HAND) - 1

        fun doneBy(entry: Int): Int = entry - (handOf(entry) + 1) * HAND

        /** All that a pen or a hand does. */
        private val Done = pen(Dye.entries.lastIndex) until SIDE * SIDE

        /** Takes up the pen at that [place], for the lines that follow. The other way around, the place of the pen that this takes up. */
        fun pen(place: Int): Int = CLEAR - 1 - place

        /** So much of the way [across] a sheet and [down] it, off which there is nothing to draw on. */
        fun point(across: Float, down: Float): Int = if (across in 0f..1f && down in 0f..1f) place(across) * SIDE + place(down) else LIFT

        fun across(point: Int): Float = (point / SIDE).toFloat() / (SIDE - 1)

        fun down(point: Int): Float = (point % SIDE).toFloat() / (SIDE - 1)

        private fun place(part: Float) = (part * (SIDE - 1)).toInt()
    }
}
