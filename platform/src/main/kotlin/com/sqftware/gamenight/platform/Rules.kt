package com.sqftware.gamenight.platform

/**
 * One house rule a game lets the table set before play: a pick among [choices]. Every kind of rule is a pick from a short
 * list (on or off, a number, a named variant), so one setup screen can offer any of them and a test can try them all.
 */
data class RuleOption<T : Any>(val key: String, val label: String, val choices: List<T>, val default: T) {
    init {
        require(default in choices) { "$key defaults to $default, which is not among $choices" }
    }
}

/** The house rules a table chose for one game. An option nobody set keeps its default. */
data class Rules private constructor(private val chosen: Map<String, Any>) {
    /**
     * Answers with one of the option's own choices whatever is stored, so rules set for another game, or saved before an
     * option's choices changed, fall back to the default rather than hand a game a choice it does not offer.
     */
    operator fun <T : Any> get(option: RuleOption<T>): T = option.choices.firstOrNull { it == chosen[option.key] } ?: option.default

    fun <T : Any> with(option: RuleOption<T>, choice: T): Rules {
        require(choice in option.choices) { "${option.key} cannot be $choice, only one of ${option.choices}" }

        return Rules(chosen + (option.key to choice))
    }

    companion object {
        val DEFAULT = Rules(emptyMap())
    }
}
