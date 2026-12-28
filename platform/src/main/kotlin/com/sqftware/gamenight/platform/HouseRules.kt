package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.read
import com.sqftware.gamenight.table.written

/** The house rules each game was last started with on this device. */
class HouseRules(private val store: KeyValueStore) {
    /** The defaults, for a game never yet started. */
    operator fun get(game: Game<*>): Rules = game.options.read(store::get)

    operator fun set(game: Game<*>, rules: Rules) = game.options.written(rules).forEach { (key, choice) -> store[key] = choice }
}
