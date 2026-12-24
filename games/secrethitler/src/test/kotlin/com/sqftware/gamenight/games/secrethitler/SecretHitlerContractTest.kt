package com.sqftware.gamenight.games.secrethitler

import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.SecretRolesContract
import kotlin.random.Random
import org.junit.Assert.assertEquals

class SecretHitlerContractTest : SecretRolesContract<SecretHitlerState>(SecretHitler) {
    override val stages = setOf("Nominating", "Voting", "Asked", "Discarding", "Enacting", "Vetoing", "Failed", "Told", "Using", "Peeking", "Looking", "Executed", "Ending")
    override val swapsEach = 5

    override fun rolesOf(state: SecretHitlerState) = state.roles
    override fun stageOf(state: SecretHitlerState) = state.stage
    override fun dealing(state: SecretHitlerState, roles: List<Print>) = state.copy(roles = roles)
    override fun isWon(state: SecretHitlerState) = state.stage is Stage.Ending
    override fun isWhoSeen(state: SecretHitlerState) = state.isWhoSeen
    override fun isUsual(state: SecretHitlerState) = state.stage == Stage.Nominating || state.stage == Stage.Voting

    /** Its own role, those that one is shown, the party of whoever it investigated, and who Hitler is once that ended the game. */
    override fun known(state: SecretHitlerState, seat: Seat): Any = with(state) {
        val fascists = everyone.filter { roles[it.index] in setOf(Print.FASCIST_A, Print.FASCIST_B, Print.FASCIST_C) }.toSet()
        val hitler = everyone.single { roles[it.index] == Print.HITLER }
        val own = roles[seat.index]

        val shown = when {
            seat in fascists -> listOf(fascists, hitler)
            seat == hitler && roles.size <= 6 -> listOf(fascists)
            else -> emptyList()
        }
        val looks = investigated.filterValues { it == seat }.keys.map { it to (it in fascists + hitler) }
        val isHitlerSeen = stage == Stage.Ending.WON && (victory == Victory.HITLER_ELECTED || victory == Victory.HITLER_KILLED)

        listOf(own, shown, looks, hitler.takeIf { isHitlerSeen })
    }

    override fun keepsItsSecrets(match: Match<SecretHitlerState>, told: String) {
        super.keepsItsSecrets(match, told)
        nobodyIsShownATileThatIsNotTheirs(match, told)
    }

    /** The tiles that a seat is not shown may be any others, but for how many lie where. */
    private fun nobodyIsShownATileThatIsNotTheirs(match: Match<SecretHitlerState>, told: String) {
        val state = match.state
        val holder = when (state.stage) {
            Stage.Discarding, Stage.Peeking -> state.president
            is Stage.Enacting, Stage.Vetoing -> state.chancellor
            else -> null
        }
        val mixed = (state.deck + state.discarded + state.tiles).shuffled(Random(match.version))
        val (deck, rest) = mixed.take(state.deck.size) to mixed.drop(state.deck.size)
        val other = state.copy(deck = deck, discarded = rest.take(state.discarded.size), tiles = rest.drop(state.discarded.size))

        for (seat in match.seats - setOfNotNull(holder)) assertEquals("$told, $seat with other tiles", shown(state, seat), shown(other, seat))
        assertAlikeWithoutAPeek(match, other, "$told, with other tiles")
    }
}
