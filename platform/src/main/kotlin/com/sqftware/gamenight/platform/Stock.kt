package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Stocked

/** How a game is dealt, on a device that has [had] so much of it before if it is [Stocked], to seats on these [teams] where they were picked, with so many dollars each in their [purses] on a night for money: all that its [match] comes from. */
class Deal<S>(val game: Game<S>, val players: Int, val rules: Rules, val seed: Long, val had: List<String> = emptyList(), val teams: List<Int>? = null, val purses: List<Int>? = null) {
    val match: Match<S> = Match.start(game, players, rules, seed, had, teams, purses)
}

/** Deals games, and keeps in [store], if there is one, what this device has had of each that is [Stocked], for the next to be new. What How to play [shows][drewForExample] of it is not. */
class Stock(private val store: KeyValueStore? = null) {
    fun <S> deal(game: Game<S>, players: Int, rules: Rules, seed: Long, teams: List<Int>? = null, purses: List<Int>? = null): Deal<S> {
        if (store == null || game !is Stocked<S>) return Deal(game, players, rules, seed, teams = teams, purses = purses)

        val key = "had.${game.name}"
        val had = store[key]?.lines().orEmpty()
        val deal = Deal(game, players, rules, seed, had + game.drewForExample(), teams, purses)
        val drew = game.drew(deal.match.state)

        store[key] = (had - drew.toSet() + drew).joinToString("\n")

        return deal
    }
}
