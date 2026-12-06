package com.sqftware.gamenight

import android.content.Context
import androidx.core.content.edit
import com.sqftware.gamenight.platform.Game
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules

/** The house rules this phone last started each game with, kept between runs of the app. */
interface HouseRules {
    /** The defaults, for a game never yet started and for any rule saved as a choice its game no longer offers. */
    operator fun get(game: Game<*, *, *>): Rules

    operator fun set(game: Game<*, *, *>, rules: Rules)
}

/** Kept in the app's own preferences, each rule under its own key as the words its choice is shown in. */
class SavedHouseRules(context: Context) : HouseRules {
    private val saved = context.getSharedPreferences("rules", Context.MODE_PRIVATE)

    override fun get(game: Game<*, *, *>): Rules = game.options.fold(Rules.DEFAULT) { rules, option -> rules.withSaved(option) }

    override fun set(game: Game<*, *, *>, rules: Rules) = saved.edit {
        for (option in game.options) {
            putString(option.key, rules[option].toString())
        }
    }

    private fun <T : Any> Rules.withSaved(option: RuleOption<T>): Rules {
        val choice = saved.getString(option.key, null)

        return option.choices.firstOrNull { it.toString() == choice }?.let { with(option, it) } ?: this
    }
}
