package com.sqftware.gamenight.platform

// Enough for a name, and few enough to sit beside a pile of cards
private const val LONGEST_SHOWN = 24

// Unicode's own line and paragraph breaks, which it does not count among the control characters
private const val LINE_BREAKS = "\u2028\u2029"

/**
 * As much of this text as a screen shows, of a name unless told [longest]: at most that many characters, and never cut
 * through an emoji.
 * Whatever takes a name as it is typed cuts it by this too, so that nobody types more than the others will see.
 */
fun String.cutToShow(longest: Int = LONGEST_SHOWN): String = substring(0, offsetByCodePoints(0, minOf(longest, codePointCount(0, length))))

/**
 * Text typed by a player or sent by another device, made fit for a screen: on one line, no longer than [cutToShow]
 * leaves it, and "?" when nothing is left.
 */
fun String.shown(longest: Int = LONGEST_SHOWN): String =
    filterNot { it.isISOControl() || it in LINE_BREAKS }.trim().cutToShow(longest).trim().ifEmpty { "?" }

/** This name as it is, or numbered if one of [others] is called the same: no longer either way than a screen shows of a name. */
internal fun String.toldFrom(others: List<String>): String {
    val numbered = generateSequence(2) { it + 1 }.map { number -> " $number".let { cutToShow(LONGEST_SHOWN - it.length).trimEnd() + it } }

    return (sequenceOf(this) + numbered).first { it !in others }
}
