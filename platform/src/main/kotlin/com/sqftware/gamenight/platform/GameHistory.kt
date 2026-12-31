package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.RuleOption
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

    /** How good the score that won it is, as this version of its [game][now] has it, or null where it has none to go by. */
    fun merit(now: Game<*>?): Double? = scores.firstOrNull()?.let { now?.meritOf(it) }

    /**
     * What it was played by of each house rule of its [game][now] that made a difference in it, by its key, or [NO_CHOICE]. It is empty where that was not kept. Only
     * scores of games played alike are compared.
     */
    fun way(now: Game<*>?): Map<String, String> {
        val kept = rules ?: return emptyMap()
        if (now == null) return kept

        val chosen = now.options.withThoseSince(kept)
        val played = now.options.read(chosen::get)
        val understood = now.options.written(played)
        val offered = now.offered(played)
        // Any other rule may have made a difference by one that is not known
        val isKnown = offered.all { it.key in chosen } && chosen.all { (rule, choice) -> understood[rule] == choice }

        return if (isKnown) offered.associate { it.key to chosen.getValue(it.key) } else offered.associate { it.key to NO_CHOICE } + chosen
    }
}

/** How a game was played by a rule that came later, where none of its choices is how it was. */
const val NO_CHOICE = ""

/** The house rule that goes by [key] with this [choice] of it, in words, as far as an update has not taken them out. */
fun Game<*>?.houseRule(key: String, choice: String): HouseRule {
    val option = this?.options?.firstOrNull { it.key == key }
    val label = option?.label ?: key.substringAfterLast('.')

    return choice.toBooleanStrictOrNull()?.let { HouseRule.Switch(label, it) } ?: HouseRule.Pick(label, choice.toIntOrNull()?.let { (option as? RuleOption.Pick)?.said(it) } ?: choice)
}

/**
 * Which past games are shown: those of [game], those that all of [players] were in, and those played by these choices of its [rules], by their keys, the one picked last at the
 * end. What is null or empty narrows nothing. [bestFirst] has them go by their scores, which only those of one game played alike can, and else the last one is first.
 */
@Serializable
data class HistoryFilter(val game: String? = null, val players: Set<String> = emptySet(), val bestFirst: Boolean = false, val rules: List<Pair<String, String>> = emptyList()) {
    val isOn: Boolean get() = this != HistoryFilter()

    fun of(game: String?): HistoryFilter = copy(game = game, bestFirst = false, rules = emptyList())

    /** With this [choice] of the rule that goes by [key], or any where it is null. */
    fun playedBy(key: String, choice: String?): HistoryFilter = copy(rules = rules.filter { it.first != key } + listOfNotNull(choice?.let { key to it }))
}

/**
 * What a filter leaves of the past games: those [shown], by as much of the [filter] as any of them were played by, and all by these [rules], of which there are these
 * [choices] where they were not always the same. Whether any [are scored][isScored] says if they have a best one, and [isPart] if some are left out for how they were played.
 */
class Narrowed(
    val shown: List<PastGame>,
    val filter: HistoryFilter,
    val rules: Map<String, String> = emptyMap(),
    val choices: Map<String, List<String>> = emptyMap(),
    val isScored: Boolean = false,
    val isPart: Boolean = false,
)

/** What [filter] leaves of past games with the last one first, whose scores are as good as the [games] say. */
fun List<PastGame>.narrowed(filter: HistoryFilter, games: List<Game<*>>): Narrowed {
    val all = filter { (filter.game == null || it.game == filter.game) && it.players.containsAll(filter.players) }
    val game = games.called(filter.game ?: return Narrowed(all, filter))
    val ways = all.map { it.way(game) }

    // Where no game was played by all that was picked, what was picked last counts
    val picked = filter.rules.asReversed().fold(ways.distinct()) { left, (rule, choice) -> left.filter { it[rule] == choice }.ifEmpty { left } }
    // What was not picked is as it was played last, as far as it ever was with what was, and as far as that was kept
    val last = ways.firstOrNull { it.isNotEmpty() }.orEmpty()
    val best = picked.maxByOrNull { way -> way.count { (rule, choice) -> last[rule] == choice } }.takeIf { filter.bestFirst }

    val left = best?.let(::setOf) ?: picked.toSet()
    val shown = all.filterIndexed { index, _ -> ways[index] in left }
    val held = filter.rules.filter { (rule, choice) -> left.all { it[rule] == choice } }

    return Narrowed(
        if (best == null) shown else shown.map { it to (it.merit(game) ?: Double.NEGATIVE_INFINITY) }.sortedByDescending { (_, merit) -> merit }.map { (past, _) -> past },
        filter.copy(rules = held),
        best ?: held.toMap(),
        game?.options.orEmpty().choicesIn(ways.distinct()),
        isScored = all.any { it.merit(game) != null },
        isPart = shown.size < all.size,
    )
}

/** What was chosen in these [ways] of each rule that they differ in, by its key, in the order that a setup has them. */
private fun List<RuleOption<*>>.choicesIn(ways: List<Map<String, String>>): Map<String, List<String>> {
    val order = associate { option -> option.key to option.choices.map { it.toString() } }

    return (order.keys + ways.flatMap { it.keys }).associateWith { rule ->
        val offered = order[rule].orEmpty()
        val chosen = ways.mapNotNullTo(mutableSetOf()) { it[rule] }

        offered.filter { it in chosen } + (chosen - offered.toSet())
    }.filterValues { it.size > 1 }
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
