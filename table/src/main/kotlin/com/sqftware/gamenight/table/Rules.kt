package com.sqftware.gamenight.table

/** One house rule a game lets the table set before play. */
sealed interface RuleOption<T : Any> {
    val key: String
    val label: String
    val choices: List<T>
    val default: T

    /** The choice of another rule that this one makes a difference only with, if any: otherwise it is beside the point, and cannot be changed. */
    val onlyWith: Chosen<*>?

    /** The most players [choice] is enough for, if that is fewer than [players]. */
    fun limit(choice: T, players: Int): Int?

    /** [most] is how many players it can be on for, if not any number. */
    data class Switch(
        override val key: String,
        override val label: String,
        override val default: Boolean,
        private val most: Int? = null,
        override val onlyWith: Chosen<*>? = null,
    ) : RuleOption<Boolean> {
        override val choices get() = listOf(false, true)

        override fun limit(choice: Boolean, players: Int): Int? = most?.takeIf { choice && it < players }
    }

    /** [words] are for the choices that a number does not say, and [most] is how many players a choice is enough for, if not any number. */
    data class Pick(
        override val key: String,
        override val label: String,
        override val choices: List<Int>,
        override val default: Int,
        private val words: Map<Int, String> = emptyMap(),
        private val most: Map<Int, Int> = emptyMap(),
        override val onlyWith: Chosen<*>? = null,
    ) : RuleOption<Int> {
        fun said(choice: Int): String = words[choice] ?: choice.grouped

        override fun limit(choice: Int, players: Int): Int? = most[choice]?.takeIf { it < players }

        init {
            require(default in choices) { "$key defaults to $default, which is not among $choices" }
            require(choices.any { it !in most }) { "$key has no choice that is enough for any number of players" }
        }
    }
}

/** That [option] is set to a choice that [holds]. */
class Chosen<T : Any>(val option: RuleOption<T>, val holds: (T) -> Boolean) {
    fun isIn(rules: Rules): Boolean = holds(rules[option])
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

    /** What [players] play by: of [options], a choice that is not enough for them gives way to the first that is. */
    fun fitted(options: List<RuleOption<*>>, players: Int): Rules = options.fold(this) { rules, option -> rules.fitted(option, players) }

    private fun <T : Any> fitted(option: RuleOption<T>, players: Int): Rules =
        if (option.limit(this[option], players) == null) this else with(option, option.choices.first { option.limit(it, players) == null })

    companion object {
        val DEFAULT = Rules(emptyMap())
    }
}
