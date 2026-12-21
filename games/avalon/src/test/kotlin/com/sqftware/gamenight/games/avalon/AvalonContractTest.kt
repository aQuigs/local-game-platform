package com.sqftware.gamenight.games.avalon

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.MatchCheck
import com.sqftware.gamenight.table.MissionStage
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.seats
import kotlin.random.Random
import org.junit.After
import org.junit.Assert.assertEquals

class AvalonContractTest : GameContract<AvalonState>(Avalon) {
    override val hasSecretSides = true
    override val seeds = 1L..3L

    /** All that [seat] could tell the state by: what it is shown, peeking or not, what it is offered, and whom and how long the table waits for. In words, as sets are alike in any order, which its phone is sent too. */
    private fun AvalonState.seenBy(seat: Seat): String {
        val offered = seats(roles.size).associateWith { Avalon.legalMoves(this, it) }

        return listOf(Avalon.view(this, seat), offered.getValue(seat), Avalon.waitingOn(this, offered.filterValues { it.isNotEmpty() }.keys), Avalon.pause(this), Avalon.onward(this) != null, Avalon.outcome(this)).joinToString("\n")
    }

    /**
     * What [seat] may know of who is who, as the publisher's rules have it and not as the game's own code does: its own character, those that one is
     * shown, the side of whoever the Lady of the Lake showed it, and at the last chance who is evil, who the Assassin is, and then who was named.
     */
    private fun AvalonState.known(seat: Seat): Any {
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

        return listOf(own, shown, looks) + if (isLate) listOf(evil, whereIs(Print.MERLINS_ASSASSIN), named?.takeIf { stage == MissionStage.Ending.WON }?.let { roles[it.index] }) else emptyList()
    }

    private fun AvalonState.swapping(one: Seat, other: Seat): AvalonState {
        fun <T> swapped(of: Map<Seat, T>) = of.mapKeys { (seat, _) -> if (seat == one) other else if (seat == other) one else seat }
        val stage = stage

        // Whoever of them is on a quest may have played either card
        return copy(
            roles = roles.toMutableList().also { it[one.index] = roles[other.index]; it[other.index] = roles[one.index] },
            stage = if (stage is MissionStage.OnMission && one in stage.played && other in stage.played) MissionStage.OnMission(stage.played.keys.associateWith { swapped(stage.played).getValue(it) }) else stage,
        )
    }

    /** In all games together, how often two seats that some other cannot tell apart were swapped, by what the table waited for. */
    private val swapped = mutableMapOf<String, Int>()

    // Played at random, most of a game is spent on teams and votes that are much alike
    override fun checks(playthrough: Playthrough<AvalonState>) = super.checks(playthrough) + listOf<MatchCheck<AvalonState>>({ match, told ->
        if (match.version % 10 == 0 || match.state.stage !in setOf(MissionStage.Choosing, MissionStage.Voting)) {
            nobodyIsShownWhatTheirCharacterDoesNotKnow(match, told)
            whoASeatIsChangesNothingThatShowsWithoutAPeek(match, told)
        }
    })

    /** At any moment, two others whom a seat cannot tell apart may trade characters, and it is shown and offered the same, whether it peeks or not. */
    private fun nobodyIsShownWhatTheirCharacterDoesNotKnow(match: Match<AvalonState>, told: String) {
        val state = match.state
        if (state.stage in setOf(MissionStage.Ending.REVEALED, MissionStage.Ending.OVER)) return

        val random = Random(match.version)

        repeat(8) {
            val (seat, one, other) = match.seats.shuffled(random)
            val instead = state.swapping(one, other)

            if (state.roles[one.index].word != state.roles[other.index].word && state.known(seat) == instead.known(seat)) {
                assertEquals("$told, $seat with $one and $other swapped", state.seenBy(seat), instead.seenBy(seat))
                swapped.merge(state.stage.javaClass.simpleName, 1, Int::plus)
            }
        }
    }

    @After
    fun suchSwapsWereMadeAtEveryStage() {
        if (swapped.isNotEmpty()) assertEquals("$swapped", setOf("Choosing", "Voting", "OnMission", "Turning", "Told", "Looking", "Naming", "Named", "Ending"), swapped.filterValues { it >= 20 }.keys)
    }

    /** Nor does what shows without a peek, or to someone without a seat, tell of anyone's character, but that everyone knows who is evil from the last chance on. */
    private fun whoASeatIsChangesNothingThatShowsWithoutAPeek(match: Match<AvalonState>, told: String) {
        val state = match.state
        if (state.stage is MissionStage.Ending) return

        val isLate = state.stage == CourtStage.Naming || state.stage == CourtStage.Named
        val moved = match.seats.filter { !isLate || state.roles[it.index] !in Avalon.EVIL }
        val roles = moved.zip(moved.map { state.roles[it.index] }.shuffled(Random(match.version))).toMap()

        val other = state.copy(roles = match.seats.map { roles[it] ?: state.roles[it.index] }, seed = 1)

        assertAlikeWithoutAPeek(match, other, told)
        assertEquals("$told, as watched", state.watched(), other.watched())
    }

    private fun AvalonState.watched(): Snapshot {
        val game = object : Game<AvalonState> by Avalon {
            override fun start(players: Int, rules: Rules, seed: Long) = this@watched
        }

        return Match.start(game, roles.size, Rules.DEFAULT, seed = 0).watching
    }
}
