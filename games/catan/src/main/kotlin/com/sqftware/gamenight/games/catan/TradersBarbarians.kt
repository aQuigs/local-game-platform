package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.sum

/** Catan: Traders & Barbarians: one island, by a scenario of its book. */
internal object TradersBarbarians : Expansion("Traders & Barbarians") {
    val tales = listOf(Scenario.FISHERMEN, Scenario.RIVERS)

    val scenario = RuleOption.Pick(
        "traders.scenario", "Traders & Barbarians scenario", tales.map { it.number }, Scenario.FISHERMEN.number, words = tales.associate { it.number to it.title },
        onlyWith = { Catan.expansion(it) == this },
    )

    override val options = listOf(scenario)
    override val tallies = listOf(
        sum<CatanState>("Fish caught") { seat -> maxOf(0, added { (it.own as? Fishery)?.catches?.get(seat.index).orEmpty().sum() }) },
        count("Bridges built") { seat -> before.left(seat, Build.BRIDGE) > after.left(seat, Build.BRIDGE) },
    )

    override fun scenario(rules: Rules) = tales.single { it.number == rules[scenario] }

    override fun howToPlay(rules: Rules) = lessons(rules)
}
