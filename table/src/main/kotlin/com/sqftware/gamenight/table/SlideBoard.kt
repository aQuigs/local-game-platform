package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Squares along the edge of a board, clockwise from its top left corner: each shows one of its [slides] at a time, by their [Token.picture], and
 * a light is on those [lit]. While it runs, a light jumps from square to square and every slide changes again and again, as [seed] alone has it, so
 * that every screen shows the same, and no two runs can be told to go alike. It has run for as much of the table's [Timer], which lasts [LONGEST], as
 * is gone, so it stands still as that does, and is as far on wherever it is drawn anew. It then stands as it was [after] so many milliseconds of
 * that, which is null until it has been stopped.
 */
@Serializable
@SerialName("slideBoard")
data class SlideBoard(val slides: List<List<Int>>, val seed: Int = 0, val after: Int? = 0, val lit: List<Int> = emptyList()) : Prop {
    init {
        require(slides.size == SQUARES && slides.all { it.size in FEWEST..MOST } && lit.all(slides.indices::contains) && (after ?: 0) in 0..LONGEST) { "No board of ${slides.map { it.size }} stands after $after with $lit lit" }
    }

    val isRunning: Boolean get() = after == null

    /** Nothing goes its way from when it is seen to start, as in any other. */
    override val millis get() = 0
    override val hits get() = emptyList<Int>()

    /** As it stands once stopped after so many [millis], with the square lit that its light was on. */
    fun stopped(millis: Int): SlideBoard = millis.coerceIn(0, LONGEST).let { copy(after = it, lit = listOf(litAt(it))) }

    /** Which square the light is on after so many [millis]. It goes to every one before it comes back to any, each time in another order. */
    fun litAt(millis: Int): Int = (millis / JUMP).let { jump -> round(jump / SQUARES)[jump % SQUARES] }

    private fun round(number: Int): List<Int> {
        val order = shuffled(number).toMutableList()

        // Never twice in a row on the same
        if (number > 0 && shuffled(number - 1).last() == order.first()) order[0] = order[1].also { order[1] = order[0] }
        return order
    }

    private fun shuffled(number: Int): List<Int> = slides.indices.toMutableList().also { order ->
        for (last in slides.lastIndex downTo 1) (mixed(seed, number * SQUARES + last) % (last + 1)).let { at -> order[last] = order[at].also { order[at] = order[last] } }
    }

    /** Which of its slides a [square] shows after so many [millis]. It is always another once they change. */
    fun slideAt(square: Int, millis: Int): Int = shown(square, (millis + FADE / 2) / CHANGE)

    /** Which of its slides a [square] shows after so many times that they [change], each of which is over as another [CHANGE] is, and starts a [FADE] before. */
    fun shown(square: Int, change: Int): Int {
        val own = slides[square].indices
        val drawn = mixed(seed, -1 - (change * SQUARES + square))
        if (change % 2 == 0) return drawn % own.count()
        val others = own - setOf(shown(square, change - 1), shown(square, change + 1))

        return others[drawn % others.size]
    }

    companion object {
        const val SQUARES = 18

        /** How many squares are along its top and down its side. */
        private const val ACROSS = 6
        private const val DOWN = 5

        private const val FEWEST = 3
        private const val MOST = 9

        /** How long the light stays on a square, how often the slides change and how long they take to fade into the next, in milliseconds, as measured on the Big Board of Press Your Luck. */
        const val JUMP = 267
        const val CHANGE = 744
        const val FADE = 300

        /** Any longer, and it stands still. */
        const val LONGEST = 30_000

        /** Which column and row a [square] is in. */
        fun at(square: Int): Pair<Int, Int> = when {
            square < ACROSS -> square to 0
            square < ACROSS + DOWN - 1 -> ACROSS - 1 to square - ACROSS + 1
            square < SQUARES - DOWN + 2 -> SQUARES - DOWN + 1 - square to DOWN - 1
            else -> 0 to SQUARES - square
        }
    }
}

/** A number of 31 bits that looks drawn at random, always the same for the same two. The page mixes them alike in `slides.js`. */
private fun mixed(seed: Int, number: Int): Int {
    var bits = seed xor number * -1640531527

    bits = (bits xor (bits ushr 16)) * -2048144789
    bits = (bits xor (bits ushr 13)) * -1028477387
    return (bits xor (bits ushr 16)) and Int.MAX_VALUE
}
