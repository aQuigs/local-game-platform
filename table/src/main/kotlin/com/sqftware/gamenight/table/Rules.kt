package com.sqftware.gamenight.table

/** One house rule a game lets the table set before play. */
sealed interface RuleOption<T : Any> {
    val key: String
    val label: String
    val choices: List<T>
    val default: T

    /** Whether it makes a difference by what is chosen of the others: where not, it is beside the point, and cannot be changed. */
    val onlyWith: (Rules) -> Boolean

    data class Switch(override val key: String, override val label: String, override val default: Boolean, override val onlyWith: (Rules) -> Boolean = { true }) : RuleOption<Boolean> {
        override val choices get() = listOf(false, true)
    }

    /** So many [times] a choice may come to no more than what is chosen of [whole]. */
    data class Part(val whole: Pick, val times: Int) {
        /** The choice of the [whole] that [choice] needs at least, if [rules] have less. */
        fun needs(choice: Int, rules: Rules): Int? = (choice * times).takeIf { it > rules[whole] }?.let { least -> whole.choices.first { it >= least } }
    }

    /** [words] are for the choices that a number does not say, and [least] and [most] are how many players a choice is for, if not any number. It may only be a [part] of another. */
    data class Pick(
        override val key: String,
        override val label: String,
        override val choices: List<Int>,
        override val default: Int,
        private val words: Map<Int, String> = emptyMap(),
        private val most: Map<Int, Int> = emptyMap(),
        private val least: Map<Int, Int> = emptyMap(),
        val part: Part? = null,
        override val onlyWith: (Rules) -> Boolean = { true },
    ) : RuleOption<Int> {
        fun said(choice: Int): String = words[choice] ?: choice.grouped

        /** The number of players nearest to [players] that [choice] is for, if it is known to be not for so many. */
        fun limit(choice: Int, players: Int?): Int? = if (players == null) null else most[choice]?.takeIf { it < players } ?: least[choice]?.takeIf { it > players }

        init {
            require(default in choices) { "$key defaults to $default, which is not among $choices" }
            require(choices.any { it !in most && it !in least }) { "$key has no choice that is for any number of players" }
            require(part?.run { choices.first() * times <= whole.choices.min() && choices.max() * times <= whole.choices.max() } != false) { "$key does not go with ${part?.whole?.key}" }
        }
    }
}

/** Whether a table shows which moves are legal, for anyone still learning. It is one rule for every game that has it, so a phone keeps one choice for them all. */
val showMoves = RuleOption.Switch("showMoves", "Show possible moves", default = false)

/** The house rules a table chose for one game. An option nobody set keeps its default. */
data class Rules private constructor(private val chosen: Map<String, Any>) {
    /** One of the option's own choices, even from rules set for another game. */
    operator fun <T : Any> get(option: RuleOption<T>): T = option.choices.firstOrNull { it == chosen[option.key] } ?: option.default

    fun <T : Any> with(option: RuleOption<T>, choice: T): Rules {
        require(choice in option.choices) { "${option.key} cannot be $choice, only one of ${option.choices}" }

        // However they were chosen, the same rules are equal, and read the same
        return Rules((if (choice == option.default) chosen - option.key else chosen + (option.key to choice)).toSortedMap())
    }

    /** What [players] play by, if it is known how many: of [options], a choice that is not for so many, or too much of what it is a part of, gives way to the first that is not. */
    fun fitted(options: List<RuleOption<*>>, players: Int?): Rules = options.filterIsInstance<RuleOption.Pick>().fold(this) { rules, option ->
        fun fits(choice: Int) = option.limit(choice, players) == null && option.part?.needs(choice, rules) == null

        if (fits(rules[option])) rules else rules.with(option, option.choices.first(::fits))
    }

    companion object {
        val DEFAULT = Rules(emptyMap())
    }
}

/** What so many [players] play [game] by, if it is known how many: a choice of these rules that is not for them gives way, but not while they are still too few to start. */
fun Rules.playedBy(game: Game<*>, players: Int?): Rules = fitted(game.options, players?.takeIf { it >= game.players.first })
