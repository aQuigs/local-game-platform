package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.sum
import kotlin.random.Random

/** Catan: Traders & Barbarians, 5th edition: [Settling] on one island, by a scenario of its book. */
object TradersBarbarians : Settling() {
    override val name = "Catan: Traders & Barbarians"
    override val options = listOf(friendly, allBuild)
    override val inPlay = MidGame(600, deal = 3)
    override val wire = 180

    override fun howToPlay(rules: Rules) = lessons(rules)

    override val tallies get() = super.tallies + sum("Fish caught") { seat -> maxOf(0, added { it.fishery.catches[seat.index].sum() }) }

    /** Only the host shows the boot before whoever is given it, and not in their hand. */
    override fun showsAtOnce(move: Move, view: TableView) = super.showsAtOnce(move, view) && !(move is Move.Play && move.from == move.from.seat?.let(Piles::boot))

    override fun scenario(rules: Rules) = Scenario.FISHERMEN

    override fun start(players: Int, rules: Rules, seed: Long) = scenario(rules).waters(players).begun(super.start(players, rules, seed))

    override fun island(players: Int, rules: Rules, random: Random) = scenario(rules).waters(players).dealt(random, isVaried = false)
}
