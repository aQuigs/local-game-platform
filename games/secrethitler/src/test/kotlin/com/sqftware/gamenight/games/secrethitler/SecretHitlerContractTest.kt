package com.sqftware.gamenight.games.secrethitler

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.MatchCheck
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import kotlin.random.Random
import org.junit.After
import org.junit.Assert.assertEquals

class SecretHitlerContractTest : GameContract<SecretHitlerState>(SecretHitler) {
    override val hasSecretSides = true
    override val seeds = 1L..3L

    /** All that [seat] could tell the state by: what it is shown, peeking or not, what it is offered, and whom and how long the table waits for. In words, as sets are alike in any order, which its phone is sent too. */
    private fun SecretHitlerState.shownTo(seat: Seat): String {
        val offered = everyone.associateWith { SecretHitler.legalMoves(this, it) }

        return listOf(SecretHitler.view(this, seat), offered.getValue(seat), SecretHitler.waitingOn(this, offered.filterValues { it.isNotEmpty() }.keys), SecretHitler.pause(this), SecretHitler.onward(this) != null, SecretHitler.outcome(this)).joinToString("\n")
    }

    /** What [seat] may know of who is who, as the publisher's rules have it and not as the game's own code does. */
    private fun SecretHitlerState.known(seat: Seat): Any {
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

        return listOf(own, shown, looks, hitler.takeIf { isHitlerSeen })
    }

    private fun SecretHitlerState.swapping(one: Seat, other: Seat) = copy(roles = roles.toMutableList().also { it[one.index] = roles[other.index]; it[other.index] = roles[one.index] })

    /** In all games together, how often two seats that some other cannot tell apart were swapped, by what the table waited for. */
    private val swapped = mutableMapOf<String, Int>()

    // Played at random, most of a game is spent on votes that are much alike
    override fun checks(playthrough: Playthrough<SecretHitlerState>) = super.checks(playthrough) + listOf<MatchCheck<SecretHitlerState>>({ match, told ->
        if (match.version % 10 == 0 || match.state.stage !in setOf(Stage.Nominating, Stage.Voting)) {
            nobodyIsShownWhoIsWhoBeyondTheRules(match, told)
            whoASeatIsChangesNothingThatShowsWithoutAPeek(match, told)
            nobodyIsShownATileThatIsNotTheirs(match, told)
        }
    })

    /** At any moment, two others whom a seat cannot tell apart may trade roles, and it is shown and offered the same, whether it peeks or not. */
    private fun nobodyIsShownWhoIsWhoBeyondTheRules(match: Match<SecretHitlerState>, told: String) {
        val state = match.state
        if (state.isWhoSeen) return

        val random = Random(match.version)

        repeat(8) {
            val (seat, one, other) = match.seats.shuffled(random)
            val instead = state.swapping(one, other)

            if (state.roles[one.index].word != state.roles[other.index].word && state.known(seat) == instead.known(seat)) {
                assertEquals("$told, $seat with $one and $other swapped", state.shownTo(seat), instead.shownTo(seat))
                swapped.merge(state.stage.javaClass.simpleName, 1, Int::plus)
            }
        }
    }

    @After
    fun suchSwapsWereMadeAtEveryStage() {
        if (swapped.isNotEmpty()) assertEquals("$swapped", setOf("Nominating", "Voting", "Asked", "Discarding", "Enacting", "Vetoing", "Failed", "Told", "Using", "Peeking", "Looking", "Executed", "Ending"), swapped.filterValues { it >= 5 }.keys)
    }

    /** Nor does what shows without a peek, or to someone without a seat, tell of anyone's role. */
    private fun whoASeatIsChangesNothingThatShowsWithoutAPeek(match: Match<SecretHitlerState>, told: String) {
        val state = match.state
        if (state.stage is Stage.Ending) return

        val other = state.copy(roles = state.roles.shuffled(Random(match.version)))

        assertAlikeWithoutAPeek(match, other, told)
        assertEquals("$told, as watched", state.watched(), other.watched())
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

        for (seat in match.seats - setOfNotNull(holder)) assertEquals("$told, $seat with other tiles", state.shownTo(seat), other.shownTo(seat))
        assertAlikeWithoutAPeek(match, other, "$told, with other tiles")
    }

    private fun SecretHitlerState.watched(): Snapshot {
        val game = object : Game<SecretHitlerState> by SecretHitler {
            override fun start(players: Int, rules: Rules, seed: Long) = this@watched
        }

        return Match.start(game, roles.size, Rules.DEFAULT, seed = 0).watching
    }
}
