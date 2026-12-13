package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules

/** What is chosen of each option, by its key. */
internal fun Game<*>.written(rules: Rules): Map<String, String> = options.associate { it.key to rules[it].toString() }

/** The rules whose choices were [saved] by their keys, with the default for any that was not, or that the game no longer offers. */
internal fun Game<*>.rules(saved: (key: String) -> String?): Rules = options.fold(Rules.DEFAULT) { rules, option ->
    when (option) {
        is RuleOption.Switch -> rules.withSaved(option, saved(option.key)?.toBooleanStrictOrNull())
        is RuleOption.Pick -> rules.withSaved(option, saved(option.key)?.toIntOrNull())
    }
}

private fun <T : Any> Rules.withSaved(option: RuleOption<T>, saved: T?) = if (saved != null && saved in option.choices) with(option, saved) else this

/** The house rules each game was last started with on this device. */
class HouseRules(private val store: KeyValueStore) {
    /** The defaults, for a game never yet started. */
    operator fun get(game: Game<*>): Rules = game.rules(store::get)

    operator fun set(game: Game<*>, rules: Rules) = game.written(rules).forEach(store::set)
}
