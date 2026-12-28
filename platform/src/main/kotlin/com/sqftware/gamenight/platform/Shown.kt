package com.sqftware.gamenight.platform

import kotlin.text.unicode.ExperimentalUnicodeApi
import kotlin.text.unicode.codePointCount
import kotlin.text.unicode.offsetByCodePoints

// Enough for a name, and few enough to sit beside a pile of cards
private const val LONGEST_SHOWN = 24

// Unicode's own line and paragraph breaks, which it does not count among the control characters
private const val LINE_BREAKS = "  "

// They can have a link read backward, as one to somewhere else
private val TURNS_OF_DIRECTION = ('\u202A'..'\u202E') + ('\u2066'..'\u2069')

/** At most [longest] characters of this text, never cut through an emoji. A name is cut by this as it is typed, too. */
@OptIn(ExperimentalUnicodeApi::class)
fun String.cutToShow(longest: Int = LONGEST_SHOWN): String = substring(0, offsetByCodePoints(0, minOf(longest, codePointCount(0, length))))

/** Text typed by a player or sent by another device, made fit for a screen. */
fun String.shown(longest: Int = LONGEST_SHOWN): String =
    filterNot { it.isISOControl() || it in LINE_BREAKS || it in TURNS_OF_DIRECTION }.trim().cutToShow(longest).trim().ifEmpty { "?" }

/** This name, numbered if one of [others] is called the same. */
internal fun String.toldFrom(others: List<String>): String = (sequenceOf(this) + generateSequence(2) { it + 1 }.map(::numbered)).first { it !in others }

/** Whether this is [name], or became of it beside others called the same. */
internal fun String.isOf(name: String) = this == name || this == substringAfterLast(' ').toIntOrNull()?.let(name::numbered)

private fun String.numbered(number: Int) = " $number".let { cutToShow(LONGEST_SHOWN - it.length).trimEnd() + it }
