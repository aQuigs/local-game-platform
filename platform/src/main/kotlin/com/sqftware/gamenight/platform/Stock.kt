package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Stocked

/** Deals games, and keeps in [store], if there is one, what this device has had of each that is [Stocked], for the next to be new. */
class Stock(private val store: KeyValueStore? = null) {
    fun <S> deal(game: Game<S>, players: Int, rules: Rules, seed: Long): Match<S> {
        if (store == null || game !is Stocked<S>) return Match.start(game, players, rules, seed)

        val key = "had.${game.name}"
        val had = store[key]?.lines().orEmpty()
        val match = Match.start(game, players, rules, seed, had)
        val drew = game.drew(match.state)

        store[key] = (had - drew.toSet() + drew).joinToString("\n")

        return match
    }
}
