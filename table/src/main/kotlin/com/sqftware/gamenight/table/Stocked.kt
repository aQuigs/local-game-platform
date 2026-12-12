package com.sqftware.gamenight.table

import kotlin.random.Random

/**
 * A game that uses up what comes with it, as a quiz does its questions. All that a game needs is drawn as it is dealt, so that a device that
 * remembers what it [drew] sees none of it again while there is something new.
 */
interface Stocked<S> : Game<S> {
    /** As [Game.start], on a device that has [had] so much before, the longest ago first. */
    fun start(players: Int, rules: Rules, seed: Long, had: List<String>): S

    override fun start(players: Int, rules: Rules, seed: Long): S = start(players, rules, seed, had = emptyList())

    /** What was drawn for a game as it was [dealt], each by a name in one line that it keeps from one version of the app to the next. */
    fun drew(dealt: S): List<String>
}

/** The lines of the text at [path] in what comes with the app. */
fun stock(path: String): List<String> = resource(path).openStream().bufferedReader().use { it.readLines() }

/** So [many] of these at random, with any that has been [had] only after all that have not, and then the longest ago first. */
fun <T> List<T>.drawn(many: Int, random: Random, had: List<String>, name: (T) -> String): List<T> {
    val last = had.withIndex().associate { (at, each) -> each to at }

    return shuffled(random).sortedBy { last[name(it)] ?: -1 }.take(many)
}
