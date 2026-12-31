package com.sqftware.gamenight.table

import kotlin.math.abs
import kotlinx.serialization.Serializable

/** What a game dealt before a house rule was added counts as, whether it is over, where only the scores of games played alike are compared, or paused, when it goes on so. */
sealed interface Before<out T : Any> {
    /** Played by this [choice], as the game always was until then. */
    data class As<out T : Any>(val choice: T) : Before<T>

    /** Played by none of its choices, so once over it stays apart from every game since, even one that was paused and went on by the default. */
    data object Omitted : Before<Nothing>
}

/** One house rule a game lets the table set before play. */
sealed interface RuleOption<T : Any> {
    val key: String
    val label: String
    val choices: List<T>
    val default: T

    /** Whether it makes a difference by what is chosen of the others: where not, it is beside the point, and cannot be changed. */
    val onlyWith: (Rules) -> Boolean

    /**
     * What games from before it was added count as, for good, or null for a rule that its game always had. `SavesTest` fails where a save is from before a rule that
     * does not say. One that games share says it in a copy for that game alone.
     */
    val before: Before<T>?

    /** The number of players nearest to [players] that [choice] is for, if it is known to be not for so many. */
    fun limit(choice: T, players: Int?): Int?

    /** Whether [choice] can be played by so many [players], if it is known how many, maybe [sharing] one device, with what else [rules] choose. */
    fun fits(choice: T, rules: Rules, players: Int?, sharing: Boolean): Boolean = limit(choice, players) == null

    /** [mostOff] is how many players it can be off for, if not any number. */
    data class Switch(
        override val key: String,
        override val label: String,
        override val default: Boolean,
        private val mostOff: Int? = null,
        override val onlyWith: (Rules) -> Boolean = { true },
        override val before: Before<Boolean>? = null,
    ) : RuleOption<Boolean> {
        override val choices get() = listOf(false, true)

        override fun limit(choice: Boolean, players: Int?): Int? = mostOff?.takeIf { !choice && players != null && it < players }
    }

    /** So many [times] a choice may come to no more than what is chosen of [whole]. */
    data class Part(val whole: Pick, val times: Int) {
        /** The choice of the [whole] that [choice] needs at least, if [rules] have less. */
        fun needs(choice: Int, rules: Rules): Int? = (choice * times).takeIf { it > rules[whole] }?.let { least -> whole.choices.first { it >= least } }
    }

    /**
     * [words] are for the choices that a number does not say, [least] and [most] are how many players a choice is for, if not any number, and those
     * [apart] take a device for each of them. It may only be a [part] of another.
     */
    data class Pick(
        override val key: String,
        override val label: String,
        override val choices: List<Int>,
        override val default: Int,
        private val words: Map<Int, String> = emptyMap(),
        private val most: Map<Int, Int> = emptyMap(),
        private val least: Map<Int, Int> = emptyMap(),
        val apart: Set<Int> = emptySet(),
        val part: Part? = null,
        override val onlyWith: (Rules) -> Boolean = { true },
        override val before: Before<Int>? = null,
    ) : RuleOption<Int> {
        fun said(choice: Int): String = words[choice] ?: choice.grouped

        override fun limit(choice: Int, players: Int?): Int? = if (players == null) null else most[choice]?.takeIf { it < players } ?: least[choice]?.takeIf { it > players }

        /** Whether [choice] is for so many [players], if it is known how many, maybe [sharing] one device. */
        fun suits(choice: Int, players: Int?, sharing: Boolean): Boolean = limit(choice, players) == null && !(sharing && choice in apart)

        override fun fits(choice: Int, rules: Rules, players: Int?, sharing: Boolean): Boolean = suits(choice, players, sharing) && part?.needs(choice, rules) == null

        init {
            require(default in choices) { "$key defaults to $default, which is not among $choices" }
            require(before !is Before.As || before.choice in choices) { "$key was $before, which is not among $choices" }
            require(choices.any { it !in most && it !in least }) { "$key has no choice that is for any number of players" }
            require(choices.any { it !in apart }) { "$key has no choice for one device" }
            require(part?.run { choices.first() * times <= whole.choices.min() && choices.max() * times <= whole.choices.max() } != false) { "$key does not go with ${part?.whole?.key}" }
        }
    }
}

/** Whether a table shows which moves are legal, for anyone still learning. It is one rule for every game that has it, so a phone keeps one choice for them all. */
val showMoves = RuleOption.Switch("showMoves", "Show possible moves", default = false)

const val NO_CLOCK = 0

/** How many seconds there are to respond to what someone does, for a game to go on by itself after that. */
fun timeToRespond(key: String) = RuleOption.Pick(key, "Time to respond", listOf(3, 5, 8, NO_CLOCK), default = 5, words = mapOf(3 to "3 s", 5 to "5 s", 8 to "8 s", NO_CLOCK to "No clock"))

/** The house rules a table chose for one game. An option nobody set keeps its default. */
@Serializable(with = RulesInState::class)
data class Rules private constructor(private val chosen: Map<String, Any>) {
    /** One of the option's own choices, even from rules set for another game. */
    operator fun <T : Any> get(option: RuleOption<T>): T = option.choices.firstOrNull { it == chosen[option.key] } ?: option.default

    fun <T : Any> with(option: RuleOption<T>, choice: T): Rules {
        require(choice in option.choices) { "${option.key} cannot be $choice, only one of ${option.choices}" }

        // However they were chosen, the same rules are equal, and read the same
        return Rules((if (choice == option.default) chosen - option.key else chosen + (option.key to choice)).sortedByKey())
    }

    /**
     * What [players] play by, if it is known how many: of [options], a choice that is not for so many, or for the one device they are [sharing], or too much of
     * what it is a part of, gives way to the first that is not.
     */
    fun fitted(options: List<RuleOption<*>>, players: Int?, sharing: Boolean = false): Rules = options.fold(this) { rules, option -> rules.fitted(option, players, sharing) }

    private fun <T : Any> fitted(option: RuleOption<T>, players: Int?, sharing: Boolean): Rules {
        fun fits(choice: T) = option.fits(choice, this, players, sharing)

        return if (fits(this[option])) this else with(option, option.choices.first(::fits))
    }

    companion object {
        val DEFAULT = Rules(emptyMap())
    }
}

/** What [rules] choose of each option, by its key. */
fun List<RuleOption<*>>.written(rules: Rules): Map<String, String> = associate { it.key to rules[it].toString() }

/** The rules whose choices were [saved] by their keys, with the default for any that was not, or that is no longer offered. */
fun List<RuleOption<*>>.read(saved: (key: String) -> String?): Rules = fold(Rules.DEFAULT) { rules, option ->
    when (option) {
        is RuleOption.Switch -> rules.withSaved(option, saved(option.key)?.toBooleanStrictOrNull())
        is RuleOption.Pick -> rules.withSaved(option, saved(option.key)?.toIntOrNull())
    }
}

/** What was chosen of these in a game that was dealt, [saved] by their keys, and of those added since what it counts as by their [Before]. */
fun List<RuleOption<*>>.withThoseSince(saved: Map<String, String>): Map<String, String> =
    mapNotNull { option -> (option.before as? Before.As)?.let { option.key to it.choice.toString() } }.toMap() + saved

private fun <T : Any> Rules.withSaved(option: RuleOption<T>, saved: T?) = if (saved != null && saved in option.choices) with(option, saved) else this

/** What so many [players] play [game] by, if it is known how many, maybe [sharing] one device: a choice of these rules that is not for them gives way, but not while they are still too few to start. */
fun Rules.playedBy(game: Game<*>, players: Int?, sharing: Boolean = false): Rules = fitted(game.options, players?.takeIf { it >= game.players.first }, sharing)

/** How many can play it on one device, which [seatsMore] than it is meant for or does not: any number that every house rule has a choice for there. */
fun Game<*>.sharers(seatsMore: Boolean = true): List<Int> = seated(seatsMore).filter { count ->
    count > 1 && options.filterIsInstance<RuleOption.Pick>().all { option -> option.choices.any { option.suits(it, count, sharing = true) } }
}

/** The one of these numbers of players nearest to [players], if there is any. */
fun List<Int>.nearestTo(players: Int): Int? = minByOrNull { abs(it - players) }
