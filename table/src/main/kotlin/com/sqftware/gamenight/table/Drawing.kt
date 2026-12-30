package com.sqftware.gamenight.table

import kotlin.jvm.JvmInline
import kotlinx.serialization.Serializable

/** The [points] along a line, drawn with the pen at that place among its [Sketch.pens]. */
data class DrawnLine(val points: List<Int>, val pen: Int = 0)

/**
 * What is drawn on a [Sketch], as all that its pencil or [pen]s have done, in order: went to a [point], or did one of the others here. Even
 * taking something back adds to it, so a device that has the start of it needs only the rest. The page's sketch.js reads it the same.
 */
@Serializable
@JvmInline
value class Drawing(val done: List<Int> = emptyList()) {
    val size: Int get() = done.size
    /** The place of the pen in hand. */
    val penInHand: Int get() = done.lastOrNull { it < CLEAR }?.let { pen(it) } ?: 0

    /** The lines there are to see. */
    val lines: List<DrawnLine> get() {
        val lines = mutableListOf<DrawnLine>()
        var points = mutableListOf<Int>()
        var inHand = 0
        var isDown = false

        for (each in done) {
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

    /** With [more] done, but for what no pen does and what is past the [LONGEST] that anyone draws, either of which another device may send. */
    operator fun plus(more: List<Int>) = Drawing(done + more.filter { it in Done }.take(LONGEST - size))

    /** With [more] done after the first [from] of what is, which this may have some of. One that lacks any before that stays as it is. */
    fun with(from: Int, more: List<Int>): Drawing = if (from in 0..size) this + more.drop(size - from) else this

    companion object {
        /** How many places a sheet has across, and down. */
        const val SIDE = 1000

        const val LIFT = -1

        /** Takes back the last line, or a blank sheet. */
        const val UNDO = -2

        /** Starts on a blank sheet. */
        const val CLEAR = -3

        private const val LONGEST = 100_000

        /** All that a pen does. */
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
