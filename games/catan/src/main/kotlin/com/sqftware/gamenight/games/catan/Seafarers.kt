package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Chosen
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Worth
import kotlin.random.Random

/** Catan: Seafarers, 5th edition: [Settling] across the sea with ships, by one of the scenarios of its book. */
object Seafarers : Settling() {
    internal val voyages = Scenario.entries.filter { Build.SHIP in it.builds }

    val scenario = RuleOption.Pick("seafarers.scenario", "Scenario", voyages.map { it.number }, Scenario.NEW_SHORES.number, words = voyages.associate { it.number to it.title })
    val varied = RuleOption.Switch("seafarers.varied", "Random map", default = false, onlyWith = Chosen(scenario) { number -> voyages.single { it.number == number }.random != null })

    /** But where there is no robber. */
    override val friendly = super.friendly.copy(key = "seafarers.friendly", onlyWith = Chosen(scenario) { it != Scenario.PIRATES.number })

    override val name = "Catan: Seafarers"
    override val route = "route"
    override val options = listOf(scenario, varied, friendly, allBuild)
    override val inPlay = MidGame(600, deal = 3)
    override val wire = 164

    override fun howToPlay(rules: Rules) = lessons(rules)

    /** With what a level of each wonder costs. */
    override fun worths(rules: Rules) = super.worths(rules) + if (scenario(rules) == Scenario.WONDERS) Wonder.entries.map { wonder -> Worth(wonder.title, "a level", PieceKind.CARD, wonder.cost.map { it.card }) } else emptyList()

    override fun scenario(rules: Rules) = voyages.single { it.number == rules[scenario] }

    override fun start(players: Int, rules: Rules, seed: Long) = scenario(rules).waters(players).begun(super.start(players, rules, seed))

    override fun island(players: Int, rules: Rules, random: Random) = scenario(rules).run { waters(players).dealt(random, isVaried = rules[varied] && this.random != null) }
}
