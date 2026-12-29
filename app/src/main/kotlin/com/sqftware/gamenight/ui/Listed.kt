package com.sqftware.gamenight.ui

/** These as a sentence lists them, with [last] before the last: Ann, Bea, and Cy. */
internal fun List<String>.listed(last: String): String = if (size < 3) joinToString(" $last ") else "${dropLast(1).joinToString()}, $last ${last()}"
