package com.sqftware.gamenight.table

import kotlinx.serialization.Serializable

/**
 * What is drawn on a [Sketch], as all that its pencil has done, in order: it went to a [point], or did one of the others here. Even
 * taking something back adds to it, so a device that has the start of it needs only the rest. The page's sketch.js reads it the same.
 */
@Serializable
@JvmInline
value class Drawing(val done: List<Int> = emptyList()) {
    val size: Int get() = done.size

    /** The lines there are to see, each as the points along it. */
    val lines: List<List<Int>> get() {
        val lines = mutableListOf<MutableList<Int>>()
        var isDown = false

        for (each in done) {
            when (each) {
                LIFT -> Unit
                UNDO -> lines.removeLastOrNull()
                // As a line with nothing to it, for that to be taken back too
                CLEAR -> if (!lines.lastOrNull().isNullOrEmpty()) lines += mutableListOf<Int>()
                else -> if (isDown) lines.last() += each else lines += mutableListOf(each)
            }
            isDown = each >= 0
        }

        return lines.takeLastWhile { it.isNotEmpty() }
    }

    /** With [more] done, but for what no pencil does and what is past the [LONGEST] that anyone draws, either of which another device may send. */
    operator fun plus(more: List<Int>) = Drawing((done + more.filter { it in CLEAR until SIDE * SIDE }).take(LONGEST))

    /** With [more] done after the first [from], which it may have some of. One that lacks any before that stays as it is. */
    fun with(from: Int, more: List<Int>) = if (from in 0..size) this + more.drop(size - from) else this

    companion object {
        /** How many places a sheet has across, and down. */
        const val SIDE = 1000

        const val LIFT = -1

        /** Takes back the last line, or a blank sheet. */
        const val UNDO = -2

        /** Starts on a blank sheet. */
        const val CLEAR = -3

        private const val LONGEST = 20_000

        /** So much of the way [across] a sheet and [down] it, off which there is nothing to draw on. */
        fun point(across: Float, down: Float): Int = if (across in 0f..1f && down in 0f..1f) place(across) * SIDE + place(down) else LIFT

        fun across(point: Int): Float = (point / SIDE).toFloat() / (SIDE - 1)

        fun down(point: Int): Float = (point % SIDE).toFloat() / (SIDE - 1)

        private fun place(part: Float) = (part * (SIDE - 1)).toInt()
    }
}
