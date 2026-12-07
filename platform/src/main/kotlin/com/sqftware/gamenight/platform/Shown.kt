package com.sqftware.gamenight.platform

// Enough for a name, and few enough to sit beside a pile of cards
private const val LONGEST_SHOWN = 24

/**
 * Text typed by a player or sent by another device, made fit for a screen: on one line, at most [LONGEST_SHOWN]
 * characters and never cut through an emoji, and "?" when nothing is left.
 */
fun String.shown(): String {
    val oneLine = filterNot(Char::isISOControl).trim()
    val kept = oneLine.offsetByCodePoints(0, minOf(LONGEST_SHOWN, oneLine.codePointCount(0, oneLine.length)))

    return oneLine.substring(0, kept).trim().ifEmpty { "?" }
}
