package com.sqftware.gamenight.platform

/** The house rules each game was last started with on this device, kept in [store] as the words each choice is shown in. */
class HouseRules(private val store: KeyValueStore) {
    /** The defaults, for a game never yet started and for any rule saved as a choice its game no longer offers. */
    operator fun get(game: Game<*, *, *>): Rules = game.options.fold(Rules.DEFAULT) { rules, option -> rules.withSaved(option) }

    operator fun set(game: Game<*, *, *>, rules: Rules) = game.options.forEach { option -> store[option.key] = rules[option].toString() }

    private fun <T : Any> Rules.withSaved(option: RuleOption<T>): Rules {
        val choice = store[option.key]

        return option.choices.firstOrNull { it.toString() == choice }?.let { with(option, it) } ?: this
    }
}
