package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.DominoLine
import com.sqftware.gamenight.table.TableView
import kotlin.random.Random

/** Every domino of a set, each once. */
private val Set = (0..6).flatMap { first -> (first..6).map { Domino(first, it) } }

/** How each of so many lines grows, from its first domino on, as any left of the set goes to any end that it fits, until none does: as long as a game could ever get one. */
fun grownLines(count: Int, spins: Boolean): Sequence<List<DominoLine>> = (1L..count).asSequence().map { seed ->
    val random = Random(seed)
    val left = Set.shuffled(random).toMutableList()

    generateSequence(DominoLine(spins = spins).adding(left.removeLast(), DominoLine.START)) { line ->
        left.flatMap { tile -> line.placesFor(tile).map { tile to it } }.randomOrNull(random)?.let { (tile, to) ->
            left -= tile
            line.adding(tile, to)
        }
    }.toList()
}

/** Where the dominoes of each arm lie, as the table's view shows it. */
val DominoLine.chains: List<Chain> get() = TableView(views()).chains.values.single()
