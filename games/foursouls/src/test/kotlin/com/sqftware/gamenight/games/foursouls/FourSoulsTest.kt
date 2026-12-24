package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random

class FourSoulsTest : GameContract<Table>(FourSouls) {
    // Each game is hundreds of moves long
    override val seeds = 1L..1L

    /** [WholeGamesTest] plays with all the expansions at every one. */
    override fun sizes(rules: Rules) = listOf(2, 4)

    /** They change only how long there is to respond. */
    override val beyondRandomPlay = setOf("foursouls.clock=3", "foursouls.clock=8", "foursouls.clock=0")

    /** Any move at random would mostly give coins away, and the game would go on for ever. */
    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))
}
