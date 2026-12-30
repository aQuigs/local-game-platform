package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Seat
import kotlin.time.Instant
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A [game] that was over at a moment, [at], for [players], in seat order, of whom one at a shared device may have given no name. [scores] has what those
 * in each place of its [outcome] came to, in the words of its result, or null where that did not say. This device's player had the seat [own], unless
 * everyone played on it.
 */
@Serializable
data class PastGame(val match: String, val game: String, val at: Instant, val players: List<String>, val outcome: Outcome, val scores: List<String?>, val own: Seat? = null) {
    /** Everyone but this device's player, where that is known, who gave a name. */
    val others: List<String> get() = if (players.size == 1) emptyList() else players.filterIndexed { index, name -> name.isNotEmpty() && Seat(index) != own }

    /** How good the score that won it is, as that one of the [games] has it, or null where it has none to go by. */
    fun merit(games: List<Game<*>>): Double? = scores.firstOrNull()?.let { games.called(game)?.meritOf(it) }
}

/** Which past games are shown: those of [game], and those that all of [players] were in. What is null or empty narrows nothing. [bestFirst] has them go by their scores, which only those of one game can, and else the last one is first. */
@Serializable
data class HistoryFilter(val game: String? = null, val players: Set<String> = emptySet(), val bestFirst: Boolean = false) {
    val isOn: Boolean get() = this != HistoryFilter()

    fun of(game: String?): HistoryFilter = copy(game = game, bestFirst = false)
}

/** Those that [filter] shows, of past games with the last one first, whose scores are as good as the [games] say. */
fun List<PastGame>.shownBy(filter: HistoryFilter, games: List<Game<*>>): List<PastGame> {
    val shown = filter { (filter.game == null || it.game == filter.game) && it.players.containsAll(filter.players) }

    return if (filter.bestFirst) shown.sortedByDescending { it.merit(games) ?: Double.NEGATIVE_INFINITY } else shown
}

/** The one that goes by this [name], or did before. */
internal fun List<Game<*>>.called(name: String): Game<*>? = firstOrNull { name == it.name || name == it.formerName }

/** Every game that was over with a seat played on this device, kept in a [journal] with a line for each. One of the [games] that was renamed since goes by its new name. */
class GameHistory(private val journal: Journal, private val games: List<Game<*>> = emptyList()) {
    // Other versions of the app may have written more
    private val format = Json { ignoreUnknownKeys = true }
    private val writing = SynchronizedObject()

    fun keep(past: PastGame) {
        val line = format.encodeToString(past)

        synchronized(writing) {
            // Which drops a line that was cut off, or this one would be added to it
            journal.read()
            journal.add(line)
        }
    }

    /** The last one first. */
    fun read(): List<PastGame> = synchronized(writing) { journal.read() }
        .mapNotNull { line -> runCatching { format.decodeFromString<PastGame>(line) }.getOrNull() }
        // One that the app was closed on is shown again how it ended
        .distinctBy { it.match }
        .map { past -> past.copy(game = games.called(past.game)?.name ?: past.game) }
        .asReversed()
}
