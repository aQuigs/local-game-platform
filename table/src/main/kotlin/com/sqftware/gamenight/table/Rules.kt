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

    /** [words] are for the choices that a number does not say, and [least] and [most] are how many players a choice is for, if not any number. */
    data class Pick(
        override val key: String,
        override val label: String,
        override val choices: List<Int>,
        override val default: Int,
        private val words: Map<Int, String> = emptyMap(),
        private val most: Map<Int, Int> = emptyMap(),
        private val least: Map<Int, Int> = emptyMap(),
        override val onlyWith: (Rules) -> Boolean = { true },
    ) : RuleOption<Int> {
        fun said(choice: Int): String = words[choice] ?: choice.grouped

        /** The number of players nearest to [players] that [choice] is for, if it is not for so many. */
        fun limit(choice: Int, players: Int): Int? = most[choice]?.takeIf { it < players } ?: least[choice]?.takeIf { it > players }

        init {
            require(default in choices) { "$key defaults to $default, which is not among $choices" }
            require(choices.any { it !in most && it !in least }) { "$key has no choice that is for any number of players" }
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

    /** What [players] play by: of [options], a choice that is not for so many gives way to the first that is. */
    fun fitted(options: List<RuleOption<*>>, players: Int): Rules = options.filterIsInstance<RuleOption.Pick>().fold(this) { rules, option ->
        if (option.limit(rules[option], players) == null) rules else rules.with(option, option.choices.first { option.limit(it, players) == null })
    }

    companion object {
        val DEFAULT = Rules(emptyMap())
    }
}

/** What so many [players] play [game] by, if it is known how many: a choice of these rules that is not for them gives way, but not while they are still too few to start. */
fun Rules.playedBy(game: Game<*>, players: Int?): Rules = if (players == null || players < game.players.first) this else fitted(game.options, players)
