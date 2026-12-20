package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.sum

/** Catan: Traders & Barbarians: one island, by a scenario of its book. */
internal object TradersBarbarians : Expansion("Traders & Barbarians") {
    override val tallies = listOf(sum<CatanState>("Fish caught") { seat -> maxOf(0, added { (it.own as? Fishery)?.catches?.get(seat.index).orEmpty().sum() }) })

    override fun scenario(rules: Rules) = Scenario.FISHERMEN

    override fun howToPlay(rules: Rules) = lessons(rules)
}
