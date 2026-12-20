package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import kotlin.random.Random

/** Catan: Seafarers: across the sea with ships, by one of the scenarios of its book. */
internal object Seafarers : Book("Seafarers", "seafarers", Scenario.entries.filter { Build.SHIP in it.builds }) {
    val varied = RuleOption.Switch("seafarers.varied", "Random Seafarers map", default = false, onlyWith = { Catan.expansion(it) == this && scenario(it).random != null })

    override val options = listOf(scenario, varied)

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun island(players: Int, rules: Rules, random: Random) = scenario(rules).run { waters(players).dealt(random, isVaried = rules[varied] && this.random != null) }
}
