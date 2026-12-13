package com.sqftware.gamenight.table

/** So many [seconds] as a stopwatch shows them. */
fun clock(seconds: Int): String = "${seconds / 60}:${"${seconds % 60}".padStart(2, '0')}"
