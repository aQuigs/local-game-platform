package com.sqftware.gamenight.games.codenames

import com.sqftware.gamenight.games.codenames.Codenames.aloud
import com.sqftware.gamenight.games.codenames.Codenames.back
import com.sqftware.gamenight.games.codenames.Codenames.begin
import com.sqftware.gamenight.games.codenames.Codenames.give
import com.sqftware.gamenight.games.codenames.Codenames.lead
import com.sqftware.gamenight.games.codenames.Codenames.stop
import com.sqftware.gamenight.games.codenames.Codenames.unlimited
import com.sqftware.gamenight.games.codenames.Codenames.zero
import com.sqftware.gamenight.table.Agent
import com.sqftware.gamenight.table.Badge
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CodenamesContractTest : GameContract<CodenamesState>(Codenames) {
    override val seeds = 1L..2L

    override fun choose(snapshot: Snapshot, random: Random) = checkNotNull(snapshot.sensibleMove(random))

    @Test
    fun whoseAWordIsChangesNothingThatShowsWithoutAPeek() = everyMatch { match, told ->
        val hidden = match.state.key.filterIndexed { at, _ -> at !in match.state.covered }.shuffled(Random(1)).iterator()
        val other = match.state.copy(key = match.state.key.mapIndexed { at, agent -> if (at in match.state.covered) agent else hidden.next() })

        if (match.state.stage !is Stage.Won) assertAlikeWithoutAPeek(match, other, told)
    }
}

/** Seats 0 and 1 are red and start, and 2 and 3 are blue, the spymaster first. The first words are red's, then come blue's, the bystanders' and the assassin's. */
class CodenamesTest {
    private val red = 0
    private val blue = 9
    private val bystander = 17
    private val assassin = 24

    private val start = CodenamesState(
        words = List(25) { "Word$it" },
        key = List(9) { Agent.RED } + List(8) { Agent.BLUE } + List(7) { Agent.BYSTANDER } + Agent.ASSASSIN,
        turn = Team.RED,
        teams = mapOf(Team.RED to listOf(Seat(0), Seat(1)), Team.BLUE to listOf(Seat(2), Seat(3))),
        stage = Stage.Clue,
    )

    private fun CodenamesState.moves(seat: Int) = Codenames.legalMoves(this, Seat(seat))

    private fun CodenamesState.making(seat: Int, move: Move) = Codenames.making(this, Seat(seat), move)

    private fun CodenamesState.clue(count: Int) = clue(Codenames.clue(count))

    private fun CodenamesState.clue(move: Move, given: Move = aloud) = teams.getValue(turn)[0].index.let { making(it, move).making(it, given) }

    private fun CodenamesState.guess(at: Int) = teams.getValue(turn)[1].index.let { seat -> making(seat, moves(seat).first { it is Move.Play && it.from == Codenames.word(at) }) }

    @Test
    fun theTeamsAreEvenAndWhoeverStartsHasOneMoreToFind() {
        for (players in Codenames.players) {
            val dealt = Codenames.start(players, Rules.DEFAULT, seed = 1)

            assertEquals(seats(players).toSet(), dealt.teams.values.flatten().toSet())
            assertTrue(dealt.teams.values.all { it.size >= players / 2 })
            assertEquals(listOf(9, 8, 7, 1), listOf(dealt.turn.agent, dealt.turn.other.agent, Agent.BYSTANDER, Agent.ASSASSIN).map { agent -> dealt.key.count { it == agent } })
        }
    }

    @Test
    fun noTwoWordsAreAlike() = assertEquals(WORDS.size, WORDS.toSet().size)

    @Test
    fun aTeamChangesItsSpymasterUntilASpymasterStarts() {
        val leading = start.copy(stage = Stage.Leading)

        assertEquals(mapOf(Team.RED to listOf(Seat(1), Seat(0)), Team.BLUE to start.teams.getValue(Team.BLUE)), leading.making(1, lead).teams)
        assertFalse(begin in leading.moves(3))
        assertEquals(Stage.Clue, leading.making(2, begin).stage)
    }

    @Test
    fun aTeamIsWhoeverPickedItWithAnotherSpymasterFromGameToGame() {
        val games = (1L..40L).map { seed -> Codenames.teamed(Codenames.start(5, Rules.DEFAULT, seed), listOf(0, 1, 1, 1, 0)) }

        assertEquals(setOf(mapOf(Team.RED to those(0, 4), Team.BLUE to those(1, 2, 3))), games.map { it.teams.mapValues { (_, team) -> team.toSet() } }.toSet())
        assertEquals(those(0, 4) to those(1, 2, 3), games.map { it.teams.getValue(Team.RED).first() }.toSet() to games.map { it.teams.getValue(Team.BLUE).first() }.toSet())
    }

    private fun those(vararg indices: Int) = indices.map(::Seat).toSet()

    @Test
    fun aTeamMayGuessOnceMoreThanItsClueSays() {
        val guessed = start.clue(2).guess(red).guess(red + 1)
        assertEquals(Stage.Guessing(clue = 2, guessed = 2), guessed.stage)

        val done = guessed.guess(red + 2)
        assertEquals(Team.BLUE to Stage.Clue, done.turn to done.stage)
    }

    @Test
    fun aTeamGuessesAtLeastOnceAndMayThenStop() {
        val clued = start.clue(3)
        assertFalse(stop in clued.moves(1))

        val stopped = clued.guess(red).making(1, stop)
        assertEquals(Team.BLUE to Stage.Clue, stopped.turn to stopped.stage)
    }

    @Test
    fun aClueIsForAnyOfTheWordsLeftOrForNoneOrForAnyNumber() {
        assertEquals(listOf(zero, unlimited) + (1..9).map(Codenames::clue), start.moves(0))
        assertEquals("with one found", 8, start.copy(covered = listOf(red)).moves(0).count { (it as Move.Say).bid != null })
    }

    @Test
    fun aClueIsTypedForAllToSeeOrSaidAloud() {
        fun told(clued: CodenamesState) = clued.notice?.text to Codenames.view(clued, Seat(1)).facts.first { it.label == "Clue" }.value

        assertEquals("gives a clue for 2: Cloud" to "Cloud, 2", told(start.clue(Codenames.clue(2), give.copy(text = "CLOUD"))))
        assertEquals("gives a clue for 2" to "2", told(start.clue(2)))
        assertEquals("gives an unlimited clue: Cloud" to "Cloud, unlimited", told(start.clue(unlimited, give.copy(text = "CLOUD"))))
    }

    @Test
    fun aWordOnTheTableIsNoClueUntilItIsFound() {
        val named = start.copy(words = listOf("Cloud", "Ice Cream") + start.words.drop(2))
        val refused = named.clue(Codenames.clue(2), give.copy(text = "CLOUD"))

        assertEquals(Stage.Wording(clue = 2, isRefused = true), refused.stage)
        assertEquals("told only to whoever typed it", listOf("That's on the table", "", "", ""), (0..3).map { Codenames.view(refused, Seat(it)).ask })
        assertEquals("typed without its space", refused, named.clue(Codenames.clue(2), give.copy(text = "ICECREAM")))
        assertEquals(Stage.Guessing(clue = 2, word = "Cloud"), named.copy(covered = listOf(red)).clue(Codenames.clue(2), give.copy(text = "CLOUD")).stage)
    }

    @Test
    fun aSpymasterMayChooseHowManyAgain() = assertEquals(start, start.clue(zero, back))

    @Test
    fun aTeamGuessesAsOftenAsItLikesByAClueForNoneOrForAnyNumber() {
        for (clued in listOf(start.clue(zero), start.clue(unlimited))) {
            assertFalse(stop in clued.moves(1))

            val most = (red until red + 8).fold(clued) { state, at -> state.guess(at) }
            assertEquals(Team.RED, most.turn)
            assertEquals(Team.BLUE, most.making(1, stop).turn)
            assertEquals(Team.BLUE, most.guess(bystander).turn)
        }
    }

    @Test
    fun aBystandersWordOrTheOthersEndsTheTurn() {
        for (at in listOf(bystander, blue)) {
            val over = start.clue(3).guess(at)

            assertEquals(Triple(Team.BLUE, Stage.Clue, listOf(at)), Triple(over.turn, over.stage, over.covered))
        }
    }

    @Test
    fun theAssassinLosesTheGame() = assertEquals(setOf(Seat(2), Seat(3)), Codenames.outcome(start.clue(1).guess(assassin))?.places?.first())

    @Test
    fun aTeamWinsOnceItsWordsAreFoundWhoeverFindsThem() {
        val last = start.copy(covered = (blue until blue + 7).toList())

        assertNull(Codenames.outcome(last))
        assertEquals(setOf(Seat(2), Seat(3)), Codenames.outcome(last.clue(1).guess(blue + 7))?.places?.first())
    }

    @Test
    fun onlyTheSpymastersSeeWhoseTheWordsAre() {
        val clued = start.clue(1).guess(red)

        for (seat in 0..3) {
            val known = Codenames.view(clued, Seat(seat)).piles.flatMap { it.secret }.filterIsInstance<Badge>().mapNotNull { it.agent }

            assertEquals("seat $seat", if (seat % 2 == 0) start.key else emptyList<Agent>(), known)
        }
        assertEquals("a spymaster guesses nothing", emptyList<Move>(), clued.moves(0))
    }

    @Test
    fun aWordIsCreditedToWhoeverGuessedItAndAClueToItsSpymaster() {
        val (redSpy, redGuesser, blueSpy, blueGuesser) = seats(4)
        fun guess(at: Int, by: Agent) = Move.Play(Codenames.word(at), listOf(0), Codenames.stack(by), word = "Guess Word$at")

        val results = Codenames.results(
            start.copy(covered = (red + 3 until red + 9).toList()),
            players = 4,
            redSpy to Codenames.clue(2), redSpy to aloud, redGuesser to guess(red, Agent.RED), redGuesser to guess(red + 1, Agent.RED), redGuesser to guess(bystander, Agent.RED),
            blueSpy to Codenames.clue(1), blueSpy to aloud, blueGuesser to guess(red + 2, Agent.BLUE),
        )

        assertEquals(listOf(0, 2, 0, 0), results.line("Words found"))
        assertEquals(listOf(0, 1, 0, 0), results.line("Bystanders"))
        assertEquals(listOf(0, 0, 0, 1), results.line("Other team's words"))
        assertEquals(listOf(2, null, 0, null), results.line("Best clue"))
        assertEquals(listOf(listOf(6, 8, 9), listOf(0, 0, 0)), results.chart?.courses?.map { it.points })
    }
}
