package com.sqftware.gamenight.platform

// Enough for a name, and few enough to sit beside a pile of cards
private const val LONGEST_SHOWN = 24

// Unicode's own line and paragraph breaks, which it does not count among the control characters
private const val LINE_BREAKS = "  "

/** At most [longest] characters of this text, never cut through an emoji. A name is cut by this as it is typed, too. */
fun String.cutToShow(longest: Int = LONGEST_SHOWN): String = substring(0, offsetByCodePoints(0, minOf(longest, codePointCount(0, length))))

/** Text typed by a player or sent by another device, made fit for a screen. */
fun String.shown(longest: Int = LONGEST_SHOWN): String =
    filterNot { it.isISOControl() || it in LINE_BREAKS }.trim().cutToShow(longest).trim().ifEmpty { "?" }

/** This name, numbered if one of [others] is called the same. */
internal fun String.toldFrom(others: List<String>): String {
    val numbered = generateSequence(2) { it + 1 }.map { number -> " $number".let { cutToShow(LONGEST_SHOWN - it.length).trimEnd() + it } }

    return (sequenceOf(this) + numbered).first { it !in others }
}
