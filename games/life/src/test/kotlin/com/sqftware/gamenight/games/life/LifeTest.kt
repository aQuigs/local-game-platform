package com.sqftware.gamenight.games.life

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

class LifeTest : GameContract<LifeState>(Life) {
    // Games are long, and there are many sizes of table
    override val seeds = 1L..2L

    override fun checks(playthrough: Playthrough<LifeState>) =
        super.checks(playthrough) + listOf(::noCardOrTileIsLostOrHeldByTwo, ::onlyThoseWhoHaveRetiredAreOverdrawnAndNobodyThenOwes, ::aCareerThatTakesADegreeIsOnlyHadWithOne)

    private fun noCardOrTileIsLostOrHeldByTwo(match: Match<LifeState>, told: String) {
        val state = match.state
        val held = state.players.flatMap { listOfNotNull(it.career, it.salary, it.home) + it.stocks }

        assertEquals(told, held.distinct(), held)
        assertEquals(told, Tile.entries, (state.tiles + state.prize + state.players.flatMap { it.tiles }).sorted())
    }

    private fun onlyThoseWhoHaveRetiredAreOverdrawnAndNobodyThenOwes(match: Match<LifeState>, told: String) {
        assertTrue(told, match.state.players.all { it.cash >= 0 || it.left == 0 })
        assertTrue(told, match.state.players.none { it.estate != null && it.loans > 0 })
    }

    private fun aCareerThatTakesADegreeIsOnlyHadWithOne(match: Match<LifeState>, told: String) =
        assertTrue(told, match.state.players.all { it.hasDegree || it.career?.needsDegree != true })
}
