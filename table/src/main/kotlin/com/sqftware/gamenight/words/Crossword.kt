package com.sqftware.gamenight.words

import com.sqftware.gamenight.table.LetterTile
import com.sqftware.gamenight.table.Square

/** The lines of tiles that those [through] these squares are in: those across, and those down. */
fun Map<Square, LetterTile>.lines(through: Set<Square> = keys): List<List<List<Square>>> =
    listOf(1 to 0, 0 to -1).map { (across, up) -> through.map { it.along(across, up, ::containsKey) }.distinct() }

fun Map<Square, LetterTile>.spelled(word: List<Square>): String = word.joinToString("") { "${getValue(it).letter}" }
