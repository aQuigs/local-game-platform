package com.sqftware.gamenight.games.catalog

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.next
import kotlin.random.Random
import kotlinx.serialization.json.Json

private const val STEPS = 100

/** What a game of this comes to, step by step, played as it always is: a number for all that is kept of it and all that each seat sees. */
fun Game<*>.played(): List<String> = steps().map { "$name ${it.version} ${it.told().digest()}" }.toList()

private fun <S> Game<S>.steps(): Sequence<Match<S>> {
    val random = Random(1)

    return generateSequence(Match.start(this, players.last.coerceAtMost(4).coerceAtLeast(players.first), Rules.DEFAULT, seed = 1)) { it.next(random) }.take(STEPS)
}

private fun Match<*>.told() = "${stand()}" + seats.map { Json.encodeToString(TableView.serializer(), snapshot(it).view) }

/** FNV-1a, since platforms may each have a hash of their own. */
private fun String.digest(): String = fold(-0x340d631b7bdddcdbL) { hash, char -> (hash xor char.code.toLong()) * 0x100000001b3L }.toULong().toString(16)
