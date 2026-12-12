package com.sqftware.gamenight.platform

// What an address is made of: those copied from a browser have anything else encoded, and a phone's curly quotes are no part of one
private const val WITHIN = """[a-z0-9\-_~%\/#&=+$@?!*,.;:\[\]]"""
private const val LAST = """[a-z0-9\-_~%\/#&=+$@]"""

/**
 * A web address in what a player typed, without the punctuation of the sentence around it. The page is given it too, so it is written as
 * JavaScript reads it. Only "www" has to start a word ("Awww...so close"), as for Android `\b` is not between "は" and "https".
 */
val WEB_ADDRESS = Regex("""(?:https?:\/\/|\bwww\.)(?:\($WITHIN*\)|$WITHIN)*(?:\($WITHIN*\)|$LAST)""", RegexOption.IGNORE_CASE)

/** Where in a text a link is, and the address it goes [to]. */
data class WebLink(val at: IntRange, val to: String)

fun String.webLinks(): List<WebLink> = WEB_ADDRESS.findAll(this).map { WebLink(it.range, it.value.completed()) }.toList()

// A keyboard starts a sentence with "Https:", which Android does not open
private fun String.completed() = if (startsWith("www.", ignoreCase = true)) "https://$this" else replaceBefore(':', substringBefore(':').lowercase())
