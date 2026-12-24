package com.sqftware.gamenight.table

import kotlin.random.Random
import org.junit.After
import org.junit.Assert.assertEquals

/** The contract of a game that deals everyone a secret role: a seat is shown and offered no more of who is who than the published rules tell it, and nobody who does not peek is told any of it. */
abstract class SecretRolesContract<S>(private val game: Game<S>) : GameContract<S>(game) {
    override val hasSecretSides = true
    override val seeds = 1L..3L

    protected abstract fun rolesOf(state: S): List<Print>
    protected abstract fun stageOf(state: S): Any

    /** [state] if [roles] had been dealt instead. */
    protected abstract fun dealing(state: S, roles: List<Print>): S

    /** What [seat] may know of who is who, as the publisher's rules have it and not as the game's own code does. */
    protected abstract fun known(state: S, seat: Seat): Any

    /** Whether the game has ended, and then whether everyone has been turned up. */
    protected abstract fun isWon(state: S): Boolean
    protected abstract fun isWhoSeen(state: S): Boolean

    /** Whether what the table waits for is most of a game played at random, and much alike each time. */
    protected abstract fun isUsual(state: S): Boolean

    /** What the table can wait for, by the names of its classes, and how often two seats must have been swapped at each, in all games together. */
    protected abstract val stages: Set<String>
    protected open val swapsEach = 20

    /** [state] if [one] and [other] had each other's roles. */
    protected open fun swapping(state: S, one: Seat, other: Seat): S {
        val roles = rolesOf(state)

        return dealing(state, roles.toMutableList().also { it[one.index] = roles[other.index]; it[other.index] = roles[one.index] })
    }

    /** [state] with all that nobody can tell without a peek dealt anew. */
    protected open fun redealt(state: S, random: Random): S = dealing(state, rolesOf(state).shuffled(random))

    private val swapped = mutableMapOf<String, Int>()

    override fun checks(playthrough: Playthrough<S>) = super.checks(playthrough) + listOf<MatchCheck<S>>({ match, told -> if (match.version % 10 == 0 || !isUsual(match.state)) keepsItsSecrets(match, told) })

    protected open fun keepsItsSecrets(match: Match<S>, told: String) {
        if (isWhoSeen(match.state)) everyoneIsShownWhoIsWho(match, told) else nobodyIsShownWhoIsWhoBeyondTheRules(match, told)
        if (!isWon(match.state)) whoASeatIsChangesNothingThatShowsWithoutAPeek(match, told)
    }

    /** Someone without a seat too. */
    private fun everyoneIsShownWhoIsWho(match: Match<S>, told: String) {
        for (view in match.seats.map { game.view(match.state, it) } + watched(match.state).view) {
            assertEquals("$told, as each seat's role shows", emptyList<Print>(), rolesOf(match.state) - view.piles.flatMap { it.pieces }.filterIsInstance<PrintedCard>().map { it.print }.toSet())
        }
    }

    /** At any moment, two others whom a seat cannot tell apart may trade roles, and it is shown and offered the same, whether it peeks or not. */
    private fun nobodyIsShownWhoIsWhoBeyondTheRules(match: Match<S>, told: String) {
        val state = match.state
        val roles = rolesOf(state)
        val random = Random(match.version)

        repeat(8) {
            val (seat, one, other) = match.seats.shuffled(random)
            val instead = swapping(state, one, other)

            if (roles[one.index].word != roles[other.index].word && known(state, seat) == known(instead, seat)) {
                assertEquals("$told, $seat with $one and $other swapped", shown(state, seat), shown(instead, seat))
                swapped.merge(stageOf(state).javaClass.simpleName, 1, Int::plus)
            }
        }
    }

    /** Nor does what shows without a peek, or to someone without a seat, tell of anyone's role. */
    private fun whoASeatIsChangesNothingThatShowsWithoutAPeek(match: Match<S>, told: String) {
        val other = redealt(match.state, Random(match.version))

        assertAlikeWithoutAPeek(match, other, told)
        assertEquals("$told, as watched", watched(match.state), watched(other))
    }

    @After
    fun suchSwapsWereMadeAtEveryStage() {
        if (swapped.isNotEmpty()) assertEquals("$swapped", stages, swapped.filterValues { it >= swapsEach }.keys)
    }

    /** All that [seat] could tell [state] by: what it is shown, peeking or not, what it is offered, and whom and how long the table waits for. In words, as sets are alike in any order, which its phone is sent too. */
    protected fun shown(state: S, seat: Seat): String {
        val offered = seats(rolesOf(state).size).associateWith { game.legalMoves(state, it) }

        return listOf(game.view(state, seat), offered.getValue(seat), game.waitingOn(state, offered.filterValues { it.isNotEmpty() }.keys), game.pause(state), game.onward(state) != null, game.outcome(state)).joinToString("\n")
    }

    private fun watched(state: S): Snapshot {
        val here = object : Game<S> by game {
            override fun start(players: Int, rules: Rules, seed: Long) = state
        }

        return Match.start(here, rolesOf(state).size, Rules.DEFAULT, seed = 0).watching
    }
}
