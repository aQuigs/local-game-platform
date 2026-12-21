package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.sum

/** Catan: Traders & Barbarians: one island, by a scenario of its book. */
internal object TradersBarbarians : Book("Traders & Barbarians", "traders", listOf(Scenario.FISHERMEN, Scenario.RIVERS, Scenario.CARAVANS, Scenario.ATTACK, Scenario.WAGONS)) {
    override val tallies = listOf(
        sum<CatanState>("Fish caught") { seat -> maxOf(0, added { (it.own as? Fishery)?.catches?.get(seat.index).orEmpty().sum() }) },
        atTheEnd("Bridges built") { seat -> 3 - left(seat, Build.BRIDGE) },
        sum("Votes for camels") { seat -> maxOf(0, added { it.votes(seat) }) },
        atTheEnd("Points from camels") { seat -> (own as? Caravans)?.points(this, seat) ?: 0 },
        atTheEnd("Barbarians taken prisoner") { seat -> (own as? Invasion)?.prisoners?.get(seat.index) ?: 0 },
        atTheEnd("Goods delivered") { seat -> (own as? Wagons)?.wagons?.get(seat)?.delivered ?: 0 },
    )

    override fun howToPlay(rules: Rules) = lessons(rules)
}
