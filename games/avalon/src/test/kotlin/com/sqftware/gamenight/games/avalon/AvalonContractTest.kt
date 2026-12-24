package com.sqftware.gamenight.games.avalon

import com.sqftware.gamenight.table.MissionStage
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.SecretRolesContract
import com.sqftware.gamenight.table.seats
import kotlin.random.Random

class AvalonContractTest : SecretRolesContract<AvalonState>(Avalon) {
    override val stages = setOf("Choosing", "Voting", "OnMission", "Turning", "Told", "Looking", "Naming", "Named", "Ending")

    override fun rolesOf(state: AvalonState) = state.roles
    override fun stageOf(state: AvalonState) = state.stage
    override fun dealing(state: AvalonState, roles: List<Print>) = state.copy(roles = roles)
    override fun isWon(state: AvalonState) = state.stage is MissionStage.Ending
    override fun isWhoSeen(state: AvalonState) = state.stage in setOf(MissionStage.Ending.REVEALED, MissionStage.Ending.OVER)
    override fun isUsual(state: AvalonState) = state.stage in setOf(MissionStage.Choosing, MissionStage.Voting)

    /**
     * Its own character, those that one is shown, the side of whoever the Lady of the Lake showed it, and at the last chance who is evil,
     * who the Assassin is, and then who was named.
     */
    override fun known(state: AvalonState, seat: Seat): Any = with(state) {
        fun whereIs(vararg roles: Print) = this.roles.withIndex().filter { it.value in roles }.map { it.index }.toSet()
        val evil = whereIs(Print.MERLINS_ASSASSIN, Print.MORGANA, Print.MORDRED, Print.OBERON, Print.MINION_A, Print.MINION_B, Print.MINION_C)
        val own = roles[seat.index]
        val looks = (ladies + listOfNotNull((stage as? CourtStage.Looking)?.at)).zipWithNext().filter { (holder) -> holder == seat }.map { (_, at) -> at.index in evil }
        val isLate = stage in setOf(CourtStage.Naming, CourtStage.Named, MissionStage.Ending.WON) && results.count { it.isSuccess } == 3

        val shown = when (own) {
            Print.MERLIN -> evil - whereIs(Print.MORDRED)
            Print.PERCIVAL -> whereIs(Print.MERLIN, Print.MORGANA)
            Print.OBERON -> emptySet()
            else -> if (seat.index in evil) evil - whereIs(Print.OBERON) else emptySet()
        }

        listOf(own, shown, looks) + if (isLate) listOf(evil, whereIs(Print.MERLINS_ASSASSIN), named?.takeIf { stage == MissionStage.Ending.WON }?.let { roles[it.index] }) else emptyList()
    }

    /** Whoever of them is on a quest may have played either card. */
    override fun swapping(state: AvalonState, one: Seat, other: Seat): AvalonState {
        val instead = super.swapping(state, one, other)
        val played = (state.stage as? MissionStage.OnMission)?.played ?: return instead
        if (one !in played || other !in played) return instead

        return instead.copy(stage = MissionStage.OnMission(played + mapOf(one to played.getValue(other), other to played.getValue(one))))
    }

    /** From the last chance on, everyone knows who is evil. */
    override fun redealt(state: AvalonState, random: Random): AvalonState {
        val isLate = state.stage == CourtStage.Naming || state.stage == CourtStage.Named
        val moved = seats(state.roles.size).filter { !isLate || state.roles[it.index] !in Avalon.EVIL }
        val roles = moved.zip(moved.map { state.roles[it.index] }.shuffled(random)).toMap()

        return state.copy(roles = state.roles.mapIndexed { at, role -> roles[Seat(at)] ?: role }, seed = 1)
    }
}
