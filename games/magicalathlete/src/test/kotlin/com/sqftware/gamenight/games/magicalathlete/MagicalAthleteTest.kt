package com.sqftware.gamenight.games.magicalathlete

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.leaveToCiWhenQuick
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.watched
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MagicalAthleteTest : GameContract<MagicalAthleteState>(MagicalAthlete) {
    private val three = Rules.DEFAULT.with(MagicalAthlete.double, 3)

    override val seeds = 1L..3L

    /** Each step that a player takes at random, or that happens by itself, until [isDone]. */
    private fun MagicalAthleteState.playedTo(random: Random = Random(1), isDone: (MagicalAthleteState) -> Boolean): MagicalAthleteState = generateSequence(this) { state ->
        MagicalAthlete.onward(state) ?: state.seats.flatMap { MagicalAthlete.choices(state, it) }.random(random).let { it.effect(it.move) }
    }.first(isDone)

    @Test
    fun theHighestNumberThatOnlyOneRolledGoesFirst() = with(MagicalAthlete) {
        fun winner(vararg faces: Int) = Phase.RollingOff(seats(faces.size).toSet(), faces.withIndex().associate { (seat, face) -> Seat(seat) to face }).winner

        assertEquals(Seat(2), winner(5, 5, 4, 2))
        assertEquals(Seat(0), winner(6, 5, 4, 2))
        assertNull(winner(5, 5, 2, 2))
    }

    @Test
    fun theDraftGoesAroundAndBackAndTheNextLineStartsWithTheNextPlayer() {
        fun order(players: Int, rules: Rules = Rules.DEFAULT): String {
            var state = MagicalAthlete.start(players, rules, seed = 3).playedTo { it.phase is Phase.Drafting }
            val first = (state.phase as Phase.Drafting).order.first().index
            val taken = StringBuilder()

            while (state.phase is Phase.Drafting) {
                val phase = state.phase as Phase.Drafting
                if (state.line.none { it == null }) taken.append(" ")
                taken.append('A' + (phase.order.first().index - first).mod(players))
                state = MagicalAthlete.play(state, phase.order.first(), MagicalAthlete.legalMoves(state, phase.order.first()).first())
            }
            assertTrue(state.teams.all { it.size == 4 * state.each } && state.teams.flatten().distinct().size == 4 * state.each * players)

            return "$taken".trim()
        }

        assertEquals("ABBAABBA BAABBAAB", order(2))
        assertEquals("ABCCBA BCAACB", order(3))
        assertEquals("ABCCBA BCAACB CABBAC ABCCBA", order(3, three))
        assertEquals("ABCDEFFEDCBA BCDEFAAFEDCB", order(6))
    }

    @Test
    fun whatIsPickedForARaceIsSeenByNobodyElseUntilAllHave() {
        val state = MagicalAthlete.start(4, Rules.DEFAULT, seed = 5).playedTo { it.phase is Phase.Picking }
        val picked = MagicalAthlete.play(state, Seat(1), Move.Play(MagicalAthlete.hand(Seat(1)), listOf(2), MagicalAthlete.racing(Seat(1)), word = "Race"))

        fun seen(by: Int) = picked.seenBy(Seat(by)).piles.single { it.id == MagicalAthlete.racing(Seat(1)) }.pieces
        assertEquals(listOf(state.teams[1][2].card), seen(by = 1))
        assertEquals(listOf(null), seen(by = 0))
        assertEquals(state.teams[1].toSet(), MagicalAthlete.play(picked, Seat(1), Move.Take(MagicalAthlete.racing(Seat(1)), MagicalAthlete.hand(Seat(1)), "Take back")).teams[1].toSet())
    }

    @Test
    fun whoeverHasPickedIsNotWaitedOnThoughTheyMayTakeItBack() {
        val state = MagicalAthlete.start(3, Rules.DEFAULT, seed = 5).playedTo { it.phase is Phase.Picking }
        val picked = MagicalAthlete.play(state, Seat(1), MagicalAthlete.legalMoves(state, Seat(1)).first())
        val able = seats(3).filter { MagicalAthlete.legalMoves(picked, it).isNotEmpty() }.toSet()

        assertEquals(seats(3).toSet(), able)
        assertEquals(setOf(Seat(0), Seat(2)), MagicalAthlete.waitingOn(picked, able))
    }

    @Test
    fun anOnlookerIsNotLeftWithTheHandsOfTheDraft() {
        val drafting = MagicalAthlete.start(3, Rules.DEFAULT, seed = 5).playedTo { it.teams.all { team -> team.isNotEmpty() } }
        val racing = drafting.playedTo { it.phase is Phase.Racing }
        fun seen(state: MagicalAthleteState, before: TableView?) = watched(seats(3).map(state::seenBy), before)

        val before = seen(drafting, null)
        assertEquals(3, before.piles.count { it.layout == PileLayout.SPREAD })
        assertEquals(0, seen(racing, before).piles.count { it.layout == PileLayout.SPREAD })
    }

    @Test
    fun eachRacePaysMoreAndWhoeverDidWorstStartsTheNext() {
        var state = MagicalAthlete.start(5, Rules.DEFAULT, seed = 8)

        for ((race, won) in PRIZES.withIndex()) {
            state = state.playedTo { it.phase is Phase.Raced && it.races == race + 1 }
            val ran = checkNotNull(state.race)

            assertEquals(if (race % 2 == 0) Track.MILD_MILE else Track.WILD_WILDS, ran.track)
            assertEquals(won.first, state.trophies[ran.runners[ran.places.first()].seat.index].last())
            if (race == PRIZES.lastIndex) break

            val next = MagicalAthlete.play(state, Seat(0), MagicalAthlete.nextRace)
            val rest = ran.runners.filter { it.place == null }
            val worst = rest.filter { it.out == 0 }.ifEmpty { rest.filter { runner -> runner.space == rest.minOf { it.space } } }.map { it.seat }
            assertEquals(worst.toSet(), (next.phase as? Phase.RollingOff)?.rolling ?: setOf((next.phase as Phase.Picking).first))
        }
        assertEquals(PRIZES.sumOf { it.first.points }, state.trophies.flatten().filter { it.name.startsWith("GOLD") }.sumOf { it.points })
        assertTrue(MagicalAthlete.outcome(state) != null)
    }

    /** Each racer runs in many of these, and every power that can go off does. */
    @Test
    fun everyRaceComesToAnEndWithEveryPowerSeenToGoOff() {
        leaveToCiWhenQuick()

        val games = (2..6).flatMap { players -> (0L until 40L).map { players to it } }
        val happened = games.parallelStream().map { (players, seed) ->
            val seen = mutableSetOf<Racer>()
            var steps = 0

            MagicalAthlete.start(players, three, seed).playedTo(Random(seed)) { state ->
                state.race?.run { cause?.let { seen += heldBy(runners[it]) } }
                check(steps++ < 4000) { "$players players, seed $seed: still going" }
                state.races == PRIZES.size
            }
            seen
        }.toList().flatten().toSet()

        // Those that only add to a move, change how it goes or have another's power
        assertEquals(emptySet<Racer>(), Racer.entries.toSet() - happened - setOf(Racer.BLIMP, Racer.COACH, Racer.COPYCAT, Racer.EGG, Racer.GUNK, Racer.HUGE_BABY, Racer.LEAPTOAD, Racer.MASTERMIND, Racer.STICKLER, Racer.TWIN))
    }
}
