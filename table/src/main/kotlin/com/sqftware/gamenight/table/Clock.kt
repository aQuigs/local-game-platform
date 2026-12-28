package com.sqftware.gamenight.table

/** So many [seconds] as a stopwatch shows them. */
fun clock(seconds: Int): String = "${seconds / 60}:${(seconds % 60).twoDigits}"

/** With a zero before it where it is a single digit, as minutes, cents and hundredths are written. */
val Int.twoDigits: String get() = "$this".padStart(2, '0')
