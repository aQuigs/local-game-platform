package com.sqftware.gamenight.games.dominion

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.MatchCheck
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals

class DominionTest : GameContract<Realm>(Dominion) {
    // A kingdom plays alike with any number of them
    override fun sizes(rules: Rules) = if (rules == Rules.DEFAULT) Dominion.players else listOf(3)

    override fun choose(snapshot: Snapshot, random: Random) = checkNotNull(snapshot.sensibleMove(random))

    override fun checks(playthrough: Playthrough<Realm>) = super.checks(playthrough) + noCardIsLost(playthrough.matches.first())

    private fun noCardIsLost(dealt: Match<Realm>): MatchCheck<Realm> = { match, told -> if (match.state.asked == null) assertEquals(told, dealt.state.everything(), match.state.everything()) }

    private fun Realm.everything(): Map<Card, Int> =
        (players.flatMap { it.cards } + trash).groupingBy { it }.eachCount().let { held -> supply.mapValues { (card, left) -> left + (held[card] ?: 0) } }
}
