package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules

/** The house rules each game was last started with on this device. */
class HouseRules(private val store: KeyValueStore) {
    /** The defaults, for a game never yet started and for any rule saved as a choice its game no longer offers. */
    operator fun get(game: Game<*>): Rules = game.options.fold(Rules.DEFAULT) { rules, option ->
        when (option) {
            is RuleOption.Switch -> rules.withSaved(option, store[option.key]?.toBooleanStrictOrNull())
            is RuleOption.Pick -> rules.withSaved(option, store[option.key]?.toIntOrNull())
        }
    }

    operator fun set(game: Game<*>, rules: Rules) = game.options.forEach { option -> store[option.key] = rules[option].toString() }

    private fun <T : Any> Rules.withSaved(option: RuleOption<T>, saved: T?) = if (saved != null && saved in option.choices) with(option, saved) else this
}
