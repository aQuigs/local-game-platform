package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import kotlin.random.Random

/** Catan: Seafarers: across the sea with ships, by one of the scenarios of its book. */
internal object Seafarers : Expansion("Seafarers") {
    val voyages = Scenario.entries.filter { Build.SHIP in it.builds }

    val scenario = RuleOption.Pick(
        "seafarers.scenario", "Seafarers scenario", voyages.map { it.number }, Scenario.NEW_SHORES.number, words = voyages.associate { it.number to it.title },
        onlyWith = { Catan.expansion(it) == this },
    )
    val varied = RuleOption.Switch("seafarers.varied", "Random Seafarers map", default = false, onlyWith = { Catan.expansion(it) == this && scenario(it).random != null })

    override val options = listOf(scenario, varied)

    override fun scenario(rules: Rules) = voyages.single { it.number == rules[scenario] }

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun island(players: Int, rules: Rules, random: Random) = scenario(rules).run { waters(players).dealt(random, isVaried = rules[varied] && this.random != null) }
}
