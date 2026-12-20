package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import kotlin.random.Random

/** Catan: Seafarers, 5th edition: [Settling] across the sea with ships, by one of the scenarios of its book. */
object Seafarers : Settling() {
    private val voyages = Scenario.entries.filter { it.isAtSea }

    val scenario = RuleOption.Pick("seafarers.scenario", "Scenario", voyages.map { it.ordinal }, Scenario.NEW_SHORES.ordinal, words = voyages.associate { it.ordinal to it.title })
    val varied = RuleOption.Switch("seafarers.varied", "Random map", default = false)

    override val name = "Catan: Seafarers"
    override val options = listOf(scenario, varied, friendly, allBuild)
    override val inPlay = MidGame(600, deal = 3)
    override val wire = 155

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun scenario(rules: Rules) = Scenario.entries[rules[scenario]]

    override fun island(players: Int, rules: Rules, random: Random) = scenario(rules).chart(players).dealt(random, isVaried = rules[varied])
}
