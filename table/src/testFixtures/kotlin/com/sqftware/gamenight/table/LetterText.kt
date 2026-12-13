package com.sqftware.gamenight.table

/** A die for each letter, with the U that a Q comes with. */
fun letterDice(text: String): List<LetterDie> = text.filter { it != ' ' }.map { LetterDie(if (it == 'Q') "QU" else "$it", turns = 0) }

/** A tile worth nothing for each letter. */
fun letterTilesOf(text: String): List<LetterTile> = text.map { LetterTile(it, points = 0) }

/** Such tiles on a table, a row to a line down from the one whose first letter is [at] that square, with a dot where there is none. */
fun letterGrid(vararg rows: String, at: Square = Square(0, 0)): Map<Square, LetterTile> =
    rows.flatMapIndexed { down, row -> row.mapIndexedNotNull { across, letter -> if (letter == '.') null else at.toward(across, -down) to LetterTile(letter, points = 0) } }.toMap()
