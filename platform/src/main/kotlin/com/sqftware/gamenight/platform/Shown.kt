package com.sqftware.gamenight.platform

// Enough for a name, and few enough to sit beside a pile of cards
private const val LONGEST_SHOWN = 24

/**
 * As much of this text as a screen shows of a name: at most [LONGEST_SHOWN] characters, and never cut through an emoji.
 * Whatever takes a name as it is typed cuts it by this too, so that nobody types more than the others will see.
 */
fun String.cutToShow(): String = substring(0, offsetByCodePoints(0, minOf(LONGEST_SHOWN, codePointCount(0, length))))

/**
 * Text typed by a player or sent by another device, made fit for a screen: on one line, no longer than [cutToShow]
 * leaves it, and "?" when nothing is left.
 */
fun String.shown(): String = filterNot(Char::isISOControl).trim().cutToShow().trim().ifEmpty { "?" }
