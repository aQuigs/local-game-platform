package com.sqftware.gamenight.games.slots.oceanmagic

import com.sqftware.gamenight.games.slots.Key
import com.sqftware.gamenight.games.slots.Machine
import com.sqftware.gamenight.table.SlotScreen
import kotlin.random.Random

/** What came of many paid spins in a row, with every free game that those led to: how many won, led to free games, blew the horn and blew a big bubble, and bubbles seen. */
internal class Tally(var spins: Int = 0, var wins: Int = 0, var bonuses: Int = 0, var paid: Long = 0, var horns: Int = 0, var big: Int = 0, var bubbles: Int = 0) {
    fun every(count: Int) = spins.toDouble() / count
}

internal val Machine.ocean get() = screen as SlotScreen

/** So many [spins] in a row at a machine of this make, for a [wager]. */
internal fun Ocean.played(wager: Wager, spins: Int, seed: Int): Tally {
    val random = Random(seed)
    val tally = Tally()
    var machine: Machine = machine(random)
    if (machine.bet != wager.cost || !wager.isBoosted) machine = machine.pressed(Key.Bet(wagers.indexOf(wager)), credits = 0, random)

    repeat(spins) {
        machine = machine.pressed(Key.Spin, credits = wager.cost, random)
        with(machine.ocean.bubbles) {
            tally.spins++
            if (machine.ocean.pays > 0) tally.wins++
            if (blown.isNotEmpty() || big.blown.isNotEmpty()) tally.horns++
            tally.big += big.blown.size
            tally.bubbles += before.count { it >= grid.reels } + rose.size + blown.size
        }
        var isBonus = false
        while (machine.owed == null) {
            isBonus = isBonus || machine.ocean.bonus != null
            machine = if (machine.isRunning) machine.ticked(random) else machine.pressed(Key.Bubble, credits = 0, random)
        }
        if (isBonus) tally.bonuses++
        tally.paid += checkNotNull(machine.owed)
        machine = machine.paid()
    }

    return tally
}
