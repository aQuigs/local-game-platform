package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count

/** Catan: Explorers & Pirates: out to sea from one island, for what is hidden beyond it, by a scenario of its book. */
internal object ExplorersPirates : Book("Explorers & Pirates", "explorers", listOf(Scenario.LAND_HO, Scenario.PIRATE_LAIRS)) {
    /** Its book has rules of its own for two players, where the other colors only stand in the way. */
    override val hasDuel get() = false

    /** There are no harbors, no robber and no knights. */
    override val hasVariants get() = false

    override val tallies = listOf(
        count<CatanState>("Hexes explored") { seat -> seat == this.seat && before.own is Explorers && after.island.fog.size < before.island.fog.size },
        count("Settlers landed") { seat -> seat == this.seat && (before.own as? Explorers)?.let { before.phase is Sailing && after.buildings.size > before.buildings.size } == true },
        count("Pirate ships driven off") { seat -> seat == before.turn && before.phase is Chasing && after.phase is Prowling },
        atTheEnd("Points from missions") { seat -> (own as? Explorers)?.points(this, seat) ?: 0 },
    )

    override fun howToPlay(rules: Rules) = lessons(rules)
}
