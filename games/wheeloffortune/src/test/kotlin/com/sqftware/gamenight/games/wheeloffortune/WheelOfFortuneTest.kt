package com.sqftware.gamenight.games.wheeloffortune

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.PrizeWheel
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WheelOfFortuneTest : GameContract<WheelState>(WheelOfFortune) {
    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))

    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cat = Seat(2)

    /** Ann is up, to solve "BETTER LATE" and then "HOT TEA" before the bonus round, "JUMP FOR JOY". */
    private val start = WheelOfFortune.start(3, Rules.DEFAULT, seed = 1).let { dealt ->
        dealt.copy(puzzles = listOf("BETTER LATE", "HOT TEA", "JUMP FOR JOY").map { Puzzle("Phrase", it) }, turn = ann, starter = ann, shown = emptySet())
    }

    private fun WheelState.played(move: Move) = WheelOfFortune.play(this, turn, move)

    private fun WheelState.onward() = checkNotNull(WheelOfFortune.onward(this))

    /** Once all that happens by itself has. */
    private fun WheelState.settled(): WheelState = if (phase == Phase.TURNING) onward().settled() else this

    /** Having spun the first wedge with such [words] on it. */
    private fun WheelState.spun(words: String) = spunTo(wedges.indexOfFirst { it.words == words })

    private fun WheelState.spunTo(stop: Int) = played(WheelOfFortune.spin).copy(stop = stop).onward()

    private fun WheelState.called(letter: Char) = played(WheelOfFortune.call(letter)).settled()

    private fun WheelState.solved(text: String) = (if (phase == Phase.SOLVING) this else played(WheelOfFortune.toSolve)).let { asked ->
        asked.played(WheelOfFortune.solve(asked.line).copy(text = text.filterIndexed { at, _ -> asked.line[at] == '_' }))
    }

    private fun WheelState.moves() = WheelOfFortune.legalMoves(this, turn)

    private fun WheelState.bonus() = copy(number = 2, turn = ann, earned = listOf(0, 0, 0), shown = emptySet()).let { state ->
        "MPFU".fold(state.played(WheelOfFortune.spin).onward().settled()) { now, letter -> now.called(letter) }
    }

    @Test
    fun aConsonantEarnsWhatWasSpunForEachTimeItIsThere() {
        val called = start.spun("$800").called('T')

        assertEquals(listOf(2400, 0, 0), called.earned)
        assertEquals(ann, called.turn)
        assertEquals("__TT__ __T_", called.line)
    }

    @Test
    fun aLetterThatIsNotThereEndsTheTurnAndIsNotCalledAgain() {
        val called = start.spun("$800").called('Z')

        assertEquals(listOf(0, 0, 0), called.earned)
        assertEquals(bob, called.turn)
        assertFalse(WheelOfFortune.call('Z') in called.spun("$500").moves())
    }

    @Test
    fun bankruptTakesWhatWasEarnedInThisPuzzleAlone() {
        val state = start.copy(earned = listOf(900, 400, 0), kept = listOf(2000, 0, 0)).spun(BANKRUPT)

        assertEquals(listOf(0, 400, 0), state.earned)
        assertEquals(listOf(2000, 0, 0), state.kept)
        assertEquals(bob, state.turn)
    }

    @Test
    fun loseATurnTakesOnlyTheTurn() {
        val state = start.copy(earned = listOf(900, 0, 0)).spun(LOSE_A_TURN)

        assertEquals(listOf(900, 0, 0) to bob, state.earned to state.turn)
    }

    private val freeSpinAt = WHEELS.first().indexOfFirst { it.isFreeSpin }

    /** Ann has the Free Spin, won with the T's of "BETTER LATE". */
    private val winner = start.spunTo(freeSpinAt).called('T')

    @Test
    fun theFreeSpinIsWonWithTheMoneyByALetterThatIsThere() {
        assertEquals("$700 and the Free Spin! Call a consonant", WheelOfFortune.view(start.spunTo(freeSpinAt), ann).ask)
        assertEquals(listOf(2100, 0, 0), winner.earned)
        assertEquals(ann, winner.freeSpin)
        assertFalse("off the wheel", winner.wedges.any { it.isFreeSpin })

        val missed = start.copy(earned = listOf(0, 900, 0)).spunTo(freeSpinAt).called('Z')
        assertEquals("still there", freeSpinAt, missed.wedges.indexOfFirst { it.isFreeSpin })
        assertNull("a vowel wins nothing, wherever the wheel lies", missed.played(WheelOfFortune.buy).called('E').freeSpin)
    }

    @Test
    fun whoeverHasTheFreeSpinIsAskedForItAtEveryTurnThatTheyLose() {
        val lost = listOf(winner.spun(BANKRUPT), winner.spun(LOSE_A_TURN), winner.spun("$800").called('Z'), winner.solved("LITTLE LATE"))
        assertEquals(
            listOf("{0} is bankrupt. Free Spin?", "{0} loses a turn. Free Spin?", "{0} calls Z. There is none. Free Spin?", "It isn't LITTLE LATE. Free Spin?"),
            lost.map { it.notice.text },
        )

        for (state in lost) {
            assertEquals(listOf(endTurn, WheelOfFortune.useFreeSpin), state.moves())

            val used = state.played(WheelOfFortune.useFreeSpin)
            assertEquals(Triple(ann, Phase.DECIDING, null), Triple(used.turn, used.phase, used.freeSpin))
            assertEquals("only once", bob, used.spun(LOSE_A_TURN).turn)

            val kept = state.played(endTurn)
            assertEquals(Triple(bob, Phase.DECIDING, ann), Triple(kept.turn, kept.phase, kept.freeSpin))
            assertEquals("nobody else is asked", cat, kept.spun(LOSE_A_TURN).turn)
        }
        assertEquals("Bankrupt takes the money all the same", listOf(0, 0, 0), lost.first().played(WheelOfFortune.useFreeSpin).earned)
    }

    @Test
    fun theFreeSpinLiesOnTheWheelInTheFirstTwoRoundsAndIsKeptForLaterOnes() {
        val puzzles = List(5) { start.puzzle }
        val rounds = generateSequence(start.copy(puzzles = puzzles)) { it.solved("BETTER LATE").onward() }.take(4)
        assertEquals(listOf(true, true, false, false), rounds.map { state -> state.wedges.any { it.isFreeSpin } }.toList())

        val won = generateSequence(winner.copy(puzzles = puzzles)) { it.solved("BETTER LATE").onward() }.take(4)
        assertEquals(listOf(ann to false), won.map { state -> state.freeSpin to state.wedges.any { it.isFreeSpin } }.distinct().toList())
    }

    @Test
    fun eachRoundHasTheWheelOfTheShow() {
        val wheels = WHEELS.map { wheel -> wheel.map { it.words } }

        assertEquals(listOf(24, 24, 24, 24), wheels.map { it.size })
        assertEquals(listOf(1, 1, 2, 2), wheels.map { wheel -> wheel.count { it == BANKRUPT } })
        assertEquals(listOf(1, 1, 1, 1), wheels.map { wheel -> wheel.count { it == LOSE_A_TURN } })
        assertEquals(listOf(150 to 1000, 150 to 2500, 150 to 3500, 200 to 5000), WHEELS.map { wheel -> wheel.mapNotNull { it.sum }.let { it.min() to it.max() } })
        assertTrue("no two alike side by side", WHEELS.all { wheel -> (wheel + wheel.first()).zipWithNext().all { (one, next) -> one.color != next.color } })
    }

    /** Its wheel had other wedges then, so what it lies at now says nothing of what was spun. */
    @Test
    fun aGameKeptFromBeforeTheClassicWheelGoesOnForWhatWasSpun() {
        val before = Json.encodeToJsonElement(WheelState.serializer(), start.copy(phase = Phase.CALLING, stop = freeSpinAt, notice = Notice("spins $2,500. Call a consonant.", ann))).jsonObject - setOf("spun", "isForFreeSpin", "freeSpin", "isFreeSpinWon")
        val read = Json.decodeFromJsonElement(WheelState.serializer(), JsonObject(before))

        assertEquals("$2,500! Call a consonant", WheelOfFortune.view(read, ann).ask)
        assertEquals(listOf(7500, 0, 0) to null, read.called('T').let { it.earned to it.freeSpin })
    }

    @Test
    fun aVowelCosts250HoweverOftenItIsThere() {
        assertEquals(listOf(WheelOfFortune.toSolve, WheelOfFortune.spin), start.copy(earned = listOf(200, 900, 0)).moves())

        val rich = start.copy(earned = listOf(900, 0, 0)).played(WheelOfFortune.buy)
        assertEquals("AEIOU".map(WheelOfFortune::call) + WheelOfFortune.neverMind, rich.moves())

        val bought = rich.called('E')
        assertEquals(listOf(650, 0, 0), bought.earned)
        assertEquals("_E__E_ ___E", bought.line)
        assertEquals(ann, bought.turn)
        assertEquals(listOf(650, 0, 0) to bob, rich.called('I').let { it.earned to it.turn })
    }

    @Test
    fun vowelsAreFreeOnceOnlyTheyAreLeft() {
        val state = "BTRL".fold(start) { state, letter -> state.spun("$500").called(letter) }.copy(earned = listOf(0, 0, 0))

        assertEquals(listOf(WheelOfFortune.toSolve, WheelOfFortune.pick), state.moves())
        assertEquals(listOf(0, 0, 0), state.played(WheelOfFortune.pick).called('E').earned)
    }

    @Test
    fun aSeatThatWaitsSetsItsSpinAsideWhileThereAreConsonantsToSpinFor() {
        fun WheelState.premoves() = listOf(ann, bob, cat).map { WheelOfFortune.premoves(this, it) }
        val none = emptyList<Premove>()
        val spin = listOf(Premove(WheelOfFortune.spin))

        assertEquals(listOf(none, spin, spin), start.premoves())
        assertEquals("only vowels are left", listOf(none, none, none), start.copy(shown = start.puzzle.board.indices.filter { start.puzzle.board[it] !in WheelOfFortune.VOWELS }.toSet()).premoves())
        assertEquals("the bonus round is one player's", listOf(none, none, none), start.copy(number = 2).premoves())
    }

    @Test
    fun lettersAreTurnedOneAfterAnother() {
        val states = generateSequence(start.spun("$500").played(WheelOfFortune.call('T'))) { state -> WheelOfFortune.onward(state).takeIf { state.phase == Phase.TURNING } }

        assertEquals(listOf(0 to 3, 1 to 2, 2 to 1, 3 to 0), states.map { it.shown.size to it.lit.size }.toList())
    }

    @Test
    fun whoeverSolvesItKeepsWhatTheyEarnedAndNobodyElseDoes() {
        val solved = start.copy(earned = listOf(1700, 2900, 0)).solved("BETTER LATE")
        assertEquals(listOf(1700, 0, 0), solved.kept)
        assertEquals("BETTER LATE", solved.line)

        val next = solved.onward()
        assertEquals(listOf(0, 0, 0), next.earned)
        assertEquals(bob, next.turn)
    }

    @Test
    fun solvingIsWorthAtLeast1000() = assertEquals(listOf(1000, 0, 0), start.copy(earned = listOf(300, 0, 0)).solved("BETTER LATE").kept)

    @Test
    fun everyoneSeesWhoIsSolvingForAsLongAsTheyAre() {
        fun WheelState.signs() = listOf(ann, bob, cat).map { seat -> WheelOfFortune.view(this, seat).pile(WheelOfFortune.solving)?.pieces }.distinct().single()
        val solving = start.played(WheelOfFortune.toSolve)

        assertEquals(listOf(Panel(PanelMake.SCREEN, "{0} is solving…")), solving.signs())
        assertEquals(listOf(Panel(PanelMake.SCREEN, "{0} is solving…")), start.bonus().signs())
        for (other in listOf(start, solving.played(WheelOfFortune.neverMind), solving.solved("LITTLE LATE"), solving.solved("BETTER LATE"))) assertNull(other.signs())
    }

    @Test
    fun aWrongSolutionEndsTheTurn() {
        val wrong = start.copy(earned = listOf(1700, 0, 0)).solved("LITTLE LATE")

        assertEquals("It isn't LITTLE LATE. {1} is up.", wrong.notice.text)
        assertEquals(bob, wrong.turn)
        assertEquals(listOf(1700, 0, 0), wrong.earned)
        assertEquals(Phase.DECIDING, wrong.phase)

        val long = start.copy(puzzles = listOf(Puzzle("Phrase", "BETTER LATE THAN NEVER THEY ALL SAY")) + start.puzzles)
        assertEquals("too long to read beside who is up", "{0} is wrong. {1} is up.", long.solved("LITTLE LATE THAN NEVER THEY ALL SAY").notice.text)
    }

    @Test
    fun theLastLetterSolvesIt() {
        val solved = start.copy(shown = start.puzzle.board.indices.filter { start.puzzle.board[it] !in " B" }.toSet()).spun("$900").called('B')

        assertEquals(listOf(1000, 0, 0), solved.kept)
        assertEquals(Phase.OVER, solved.phase)
    }

    @Test
    fun theLeaderPlaysTheBonusRoundAndOfThoseTiedWhoeverSolvedOneLast() {
        fun upNext(vararg kept: Int) = start.copy(number = 1, turn = cat, kept = kept.toList(), solvers = listOf(ann, bob)).solved("HOT TEA").onward().let { it.turn to it.isBonus }

        assertEquals(ann to true, upNext(5000, 1000, 0))
        assertEquals(bob to true, upNext(2000, 2000, 0))
        assertEquals(cat to true, upNext(2000, 2000, 1000))

        fun told(vararg kept: Int) = start.copy(number = 1, turn = cat, kept = kept.toList(), solvers = listOf(ann, bob)).solved("HOT TEA").onward().notice
        assertEquals(Notice("plays the bonus round", ann), told(5000, 1000, 0))
        assertEquals(Notice("wins the tie by solving last, and plays the bonus round", bob), told(2000, 2000, 0))
    }

    @Test
    fun theBonusRoundGivesSixLettersAndThreeConsonantsAndAVowelOfThePlayersOwn() {
        val given = start.copy(number = 2).spun("?").settled()
        assertEquals("____ __R ___", given.line)

        val picked = "MPF".fold(given) { state, letter -> state.called(letter) }
        assertEquals("only turned with the last of them", given.line, picked.line)
        assertEquals("AIOU".map(WheelOfFortune::call), picked.moves())
        assertEquals("_UMP F_R ___", picked.called('U').line)
    }

    @Test
    fun theBonusIsSolvedInAnyNumberOfTriesUntilTimeIsUp() {
        val solving = start.bonus()
        assertEquals(WheelOfFortune.timer(solving), WheelOfFortune.timer(solving.solved("BUMP FOR TOY")))
        assertEquals("It isn't BUMP FOR TOY", WheelOfFortune.view(solving.solved("BUMP FOR TOY"), ann).ask)
        assertEquals(listOf(solving.prize, 0, 0), solving.solved("BUMP FOR TOY").solved("JUMP FOR JOY").kept)

        val late = WheelOfFortune.timeUp(solving)
        assertEquals(listOf(0, 0, 0), late.kept)
        assertEquals("JUMP FOR JOY", late.line)
    }

    @Test
    fun thePrizeIsShownOnlyOnceTheBonusRoundIsOver() {
        fun WheelState.read() = WheelOfFortune.view(this, bob).piles.flatMap { it.pieces }.filterIsInstance<PrizeWheel>().single().run { wedges[stop].words }
        val solving = start.bonus()

        assertEquals("?", solving.read())
        assertEquals("$${solving.prize}", solving.solved("JUMP FOR JOY").read())
    }

    @Test
    fun whereTheWheelStopsTellsNothingOfThePrize() {
        val rounds = (1L..200L).map { seed -> WheelOfFortune.start(2, Rules.DEFAULT, seed).let { it.copy(number = it.puzzles.lastIndex) }.played(WheelOfFortune.spin) }

        assertTrue(rounds.groupBy { it.stop }.values.any { alike -> alike.distinctBy { it.prize }.size > 1 })
        for (round in rounds) assertEquals(WheelOfFortune.view(round, bob), WheelOfFortune.view(round.copy(prize = 0), bob))
    }

    @Test
    fun theMostMoneyWinsAfterTheBonusRound() {
        val over = WheelOfFortune.timeUp(start.copy(kept = listOf(3000, 1000, 2000)).bonus())
        assertNull(WheelOfFortune.outcome(over))

        assertEquals(outcomeOf(listOf(setOf(ann), setOf(cat), setOf(bob))), WheelOfFortune.outcome(over.onward()))
    }

    @Test
    fun nothingShownTellsOfALetterThatIsStillToBeTurned() {
        val called = start.spun("$500").played(WheelOfFortune.call('T'))
        val words = WheelOfFortune.view(called, ann).piles.flatMap { it.pieces }.filterIsInstance<Panel>().map { it.words }.filter { it.isNotEmpty() }

        assertEquals(listOf("PHRASE"), words)
    }

    @Test
    fun theWheelComesToRestWhereItsTurnsTakeItFromWhereItLay() {
        val spun = generateSequence(start) { it.played(WheelOfFortune.spin).copy(phase = Phase.DECIDING) }.take(50).zipWithNext()

        for ((from, to) in spun) assertEquals(from.stop, (to.stop + to.turned) % to.wedges.size)
    }

    @Test
    fun everyPuzzleFitsOnTheBoardAndIsWrittenAsTheyAre() {
        val puzzles = Puzzle.all + Puzzle.bonuses

        for (puzzle in puzzles) {
            assertTrue(puzzle.text, Regex("[A-Z][A-Z'&.,!?-]*( [A-Z'&.,!?-]+)*").matches(puzzle.text) && puzzle.category.isNotBlank())
            assertEquals(puzzle.text, puzzle.board.chunked(ACROSS).map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" "))
            puzzle.board.chunked(ACROSS).zip(ROWS).forEach { (line, room) -> assertTrue(puzzle.text, line.indices.all { line[it] == ' ' || it in room }) }
        }
        assertEquals(puzzles.map { it.text }.distinct(), puzzles.map { it.text })
    }

    @Test
    fun aPuzzleIsOnTheFewestLinesThatHoldIt() {
        fun lines(text: String) = Puzzle("Phrase", text).board.chunked(ACROSS).map { it.trim() }

        assertEquals(listOf("", "JUMP FOR JOY", "", ""), lines("JUMP FOR JOY"))
        assertEquals(listOf("", "BETTER LATE", "THAN NEVER", ""), lines("BETTER LATE THAN NEVER"))
    }
}
