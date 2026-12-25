package com.sqftware.gamenight.games.dominion

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random

class DominionTest : GameContract<Realm>(Dominion) {
    /** [WholeGamesTest] plays each kingdom with every number of them. */
    override fun sizes(rules: Rules) = if (rules == Rules.DEFAULT) Dominion.players else listOf(3)

    override fun choose(snapshot: Snapshot, random: Random) = checkNotNull(snapshot.sensibleMove(random))
}
