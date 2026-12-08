package com.sqftware.gamenight.platform

/** One house rule a game lets the table set before play. */
sealed interface RuleOption<T : Any> {
    val key: String
    val label: String
    val choices: List<T>
    val default: T

    data class Switch(override val key: String, override val label: String, override val default: Boolean) : RuleOption<Boolean> {
        override val choices get() = listOf(false, true)
    }

    /** [words] are for the choices that a number does not say. */
    data class Pick(
        override val key: String,
        override val label: String,
        override val choices: List<Int>,
        override val default: Int,
        private val words: Map<Int, String> = emptyMap(),
    ) : RuleOption<Int> {
        fun said(choice: Int): String = words[choice] ?: "$choice"

        init {
            require(default in choices) { "$key defaults to $default, which is not among $choices" }
        }
    }
}

/**
 * The house rules a table chose for one game. An option nobody set keeps its default. [races] is whether seats can race to
 * move first, which those at one phone cannot.
 */
data class Rules private constructor(private val chosen: Map<String, Any>, val races: Boolean = true) {
    /** One of the option's own choices, even from rules set for another game. */
    operator fun <T : Any> get(option: RuleOption<T>): T = option.choices.firstOrNull { it == chosen[option.key] } ?: option.default

    fun <T : Any> with(option: RuleOption<T>, choice: T): Rules {
        require(choice in option.choices) { "${option.key} cannot be $choice, only one of ${option.choices}" }

        return Rules(chosen + (option.key to choice), races)
    }

    fun withoutRaces() = Rules(chosen, races = false)

    companion object {
        val DEFAULT = Rules(emptyMap())
    }
}
