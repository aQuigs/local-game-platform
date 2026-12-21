package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count

/** Catan: Explorers & Pirates: out to sea from one island, for what is hidden beyond it, by a scenario of its book. */
internal object ExplorersPirates : Book("Explorers & Pirates", "explorers", listOf(Scenario.LAND_HO, Scenario.PIRATE_LAIRS, Scenario.FISH, Scenario.SPICES, Scenario.MISSIONS)) {
    /** There are no harbors, no robber and no knights, and its book has rules of its own for two players, where the other colors only stand in the way. */
    override val hasVariants get() = false

    /** Before anyone has a pile of gold, as players at random never spend it, and nearly every roll gives one. */
    override val shownAfter get() = 150

    override val tallies = listOf(
        count<CatanState>("Hexes explored") { seat -> seat == this.seat && before.own is Explorers && after.island.fog.size < before.island.fog.size },
        count("Settlers landed") { seat -> seat == this.seat && before.phase is Sailing && after.buildings.size > before.buildings.size },
        count("Pirate ships driven off") { seat -> seat == before.turn && before.phase is Chasing && after.phase is Prowling },
        delivered("Fish hauls delivered", Mission.FISH),
        delivered("Spice sacks delivered", Mission.SPICES),
        atTheEnd("Points from missions") { seat -> (own as? Explorers)?.points(this, seat) ?: 0 },
    )

    override fun howToPlay(rules: Rules) = lessons(rules)

    private fun delivered(title: String, mission: Mission) = atTheEnd<CatanState>(title) { seat -> (own as? Explorers)?.missions?.get(mission)?.run { steps[seat.index] } ?: 0 }
}
