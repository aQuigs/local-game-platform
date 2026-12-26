package com.sqftware.gamenight.games.pressyourluck

import com.sqftware.gamenight.table.SlideBoard
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.stock
import kotlinx.serialization.Serializable

/**
 * What a square of the Big Board may show, by its place among their pictures: cash or a prize [worth] so much, maybe with another spin, or
 * a way to other squares, one of which its player gets. A Whammy is none of those.
 */
@Serializable
data class Slide(val index: Int, val name: String, val worth: Int, val hasSpin: Boolean, val goesTo: List<Int>) {
    val picture: Int get() = TokenSheet.SHOWSLIDES.picture(index)
    val isWhammy: Boolean get() = worth == 0 && goesTo.isEmpty()
    val isCash: Boolean get() = name.startsWith("$")

    companion object {
        /** Each is written as it reads, a number after a # where several do, and then what a prize is worth or where the light goes, counted from 1. */
        private val written by lazy {
            stock("pressyourluck/slides.txt").mapIndexed { index, line ->
                val (name, worth, goesTo) = checkNotNull(Regex("(.+?)(?: = (\\d+))?(?: > ([\\d ]+))?").matchEntire(line)).destructured
                val cash = name.removePrefix("$").takeWhile(Char::isDigit)

                name to Slide(index, name.substringBefore(" #"), (worth + cash).toIntOrNull() ?: 0, SPIN in name, goesTo.split(' ').filter { it.isNotEmpty() }.map { it.toInt() - 1 })
            }.toMap()
        }

        private val all by lazy { written.values.toList() }

        /** The boards of both rounds, a square to a line, as they were on June 8, 1984. Where it says so a prize comes up. */
        val boards by lazy { stock("pressyourluck/boards.txt").map { line -> line.split(" | ").map { if (it == PRIZE) null else written.getValue(it) } }.chunked(SlideBoard.SQUARES) }

        /** What comes up in each round: the show's own of that day, which were all worth less than $1,000 in the first. */
        val prizes by lazy { all.filter { it.worth > 0 && !it.isCash }.partition { it.worth < 1_000 }.toList() }

        val whammy by lazy { all.first { it.isWhammy } }

        fun of(picture: Int) = all[picture % TokenSheet.ROOM]

        private const val SPIN = "+ One Spin"
        private const val PRIZE = "Prize"
    }
}
