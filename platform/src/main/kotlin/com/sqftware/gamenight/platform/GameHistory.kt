package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.offered
import com.sqftware.gamenight.table.read
import com.sqftware.gamenight.table.withThoseSince
import com.sqftware.gamenight.table.written
import kotlin.time.Instant
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A [game] that was over at a moment, [at], for [players], in seat order, of whom one at a shared device may have given no name. [scores] has what those
 * in each place of its [outcome] came to, in the words of its result, or null where that did not say. This device's player had the seat [own], unless
 * everyone played on it. [rules] has what was chosen of every house rule there was, by its key, or null where that is not known, as at the table of an older app.
 */
@Serializable
data class PastGame(
    val match: String,
    val game: String,
    val at: Instant,
    val players: List<String>,
    val outcome: Outcome,
    val scores: List<String?>,
    val own: Seat? = null,
    val rules: Map<String, String>? = null,
) {
    /** Everyone but this device's player, where that is known, who gave a name. */
    val others: List<String> get() = if (players.size == 1) emptyList() else players.filterIndexed { index, name -> name.isNotEmpty() && Seat(index) != own }

    /** How good the score that won it is, as that one of the [games] has it, or null where it has none to go by. */
    fun merit(games: List<Game<*>>): Double? = scores.firstOrNull()?.let { games.called(game)?.meritOf(it) }

    /** How it was played, by the house rules that this one of the [games] has by now. */
    fun way(games: List<Game<*>>): WayPlayed {
        val now = games.called(game)
        val kept = rules ?: emptyMap<String, String>().takeIf { now?.options?.isEmpty() == true }
        if (now == null || kept == null) return WayPlayed(isKnown = false)

        val chosen = now.options.withThoseSince(kept)
        val played = now.options.read(chosen::get)
        val understood = now.options.written(played)
        val offered = now.offered(played)
        val missing = offered.filter { it.key !in chosen }
        val another = chosen.filter { (key, choice) -> understood[key] != choice }
        // Any other rule may have made a difference by one that is not known
        val known = if (missing.isEmpty() && another.isEmpty()) offered else now.options

        return WayPlayed(known.filter { it.key in chosen && played[it] != it.default }.map { it.chosenIn(played) }, missing.map { it.label }, another)
    }
}

/**
 * How a past game was played, by the house rules that made a difference in it: those that were [unusual], the labels of those that it was played [without], as they
 * came later and have no choice for how it was, and by their keys those of [another] version, which this one does not know. Where none were kept, it is not [known][isKnown].
 * Only scores of games played alike are compared.
 */
@Serializable
data class WayPlayed(val unusual: List<HouseRule> = emptyList(), val without: List<String> = emptyList(), val another: Map<String, String> = emptyMap(), val isKnown: Boolean = true)

/**
 * Which past games are shown: those of [game], those played that [way], and those that all of [players] were in. What is null or empty narrows nothing. [bestFirst] has them
 * go by their scores, which only those of one game played one way can, and else the last one is first.
 */
@Serializable
data class HistoryFilter(val game: String? = null, val players: Set<String> = emptySet(), val bestFirst: Boolean = false, val way: WayPlayed? = null) {
    val isOn: Boolean get() = this != HistoryFilter()

    fun of(game: String?): HistoryFilter = copy(game = game, bestFirst = false, way = null)

    fun playedIn(way: WayPlayed?): HistoryFilter = copy(way = way, bestFirst = bestFirst && way != null)

    /** Of the [ways] there are, the one that is shown: the one picked, or else the last one played where the best comes first. */
    fun shown(ways: Collection<WayPlayed>): WayPlayed? = way ?: ways.firstOrNull().takeIf { bestFirst }
}

/** Those that [filter] shows, of past games with the last one first, whose scores are as good as the [games] say. */
fun List<PastGame>.shownBy(filter: HistoryFilter, games: List<Game<*>>): List<PastGame> {
    val way = filter.shown(ways(filter, games))
    val shown = matching(filter).filter { way == null || it.way(games) == way }

    return if (filter.bestFirst) shown.sortedByDescending { it.merit(games) ?: Double.NEGATIVE_INFINITY } else shown
}

/** Each way that the game picked in [filter] was played with the players picked in it, the last one first, and any way that is picked. */
fun List<PastGame>.ways(filter: HistoryFilter, games: List<Game<*>>): List<WayPlayed> =
    if (filter.game == null) emptyList() else (matching(filter).map { it.way(games) } + listOfNotNull(filter.way)).distinct()

private fun List<PastGame>.matching(filter: HistoryFilter) = filter { (filter.game == null || it.game == filter.game) && it.players.containsAll(filter.players) }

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
