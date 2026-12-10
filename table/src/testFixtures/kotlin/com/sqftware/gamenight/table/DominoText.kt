package com.sqftware.gamenight.table

/** Dominoes as they are written: `"6-4 4-1"`. */
fun dominoes(text: String): List<Domino> = text.split(" ").filter { it.isNotEmpty() }.map { tile -> tile.split("-").map(String::toInt).let { (first, second) -> Domino(first, second) } }

/** How many there are of each, whichever way it lies. */
fun List<Domino>.counted(): Map<Domino?, Int> = groupingBy { it.from(maxOf(it.first, it.second)) }.eachCount()
