package com.sqftware.gamenight.games.shadowtheater

import com.sqftware.gamenight.games.shadowtheater.ShadowTheater.answer
import com.sqftware.gamenight.games.shadowtheater.ShadowTheater.dare
import com.sqftware.gamenight.games.shadowtheater.ShadowTheater.rope
import com.sqftware.gamenight.games.shadowtheater.ShadowTheater.touch
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ShadowTheaterTest : GameContract<ShadowTheaterState>(ShadowTheater) {
    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))

    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cat = Seat(2)
    private val lines = LearnYourLines(listOf(3, 1, 5, 0, 2))

    private fun night(act: Act = LooseEnds(0), strings: List<Int> = listOf(2, 2, 2)) = ShadowTheater.start(strings.size, Rules.DEFAULT, seed = 1).let { dealt ->
        dealt.copy(questions = dealt.questions.map { it.copy(right = 0) }, finale = dealt.finale.mapValues { (_, asked) -> asked.map { it.copy(right = 0) } }, acts = dealt.acts.map { act }, strings = strings)
    }

    private fun ShadowTheaterState.until(phase: Phase): ShadowTheaterState = if (this.phase == phase) this else checkNotNull(ShadowTheater.onward(this)).until(phase)
    private fun ShadowTheaterState.played(seat: Seat, move: Move) = ShadowTheater.play(this, seat, move)
    private fun ShadowTheaterState.answering(vararg answers: Int) = answers.foldIndexed(this) { index, state, at -> state.played(Seat(index), touch(answer(at))) }
    /** With the act under way, and all three on stage for it. */
    private fun ShadowTheaterState.acting() = until(Phase.ANSWERING).answering(1, 1, 1).until(Phase.ACTING)
    private fun ShadowTheaterState.grabbing(vararg ropes: Int) = ropes.foldIndexed(this) { index, state, at -> state.played(Seat(index), touch(rope(at))) }

    @Test
    fun whoeverWatchesIsNotToldWhichAnswerIsRight() {
        val asked = night().until(Phase.ANSWERING)
        val (one, other) = listOf(asked, asked.copy(questions = asked.questions.map { it.copy(right = 1) })).map { ShadowTheater.watched(it, TableView(emptyList())) }

        assertEquals(one, other)
    }

    @Test
    fun onlyWhoeverMissedIsOnStageAndLosesAStringForFailing() {
        val acting = night().until(Phase.ANSWERING).answering(0, 1, 1).until(Phase.ACTING)
        assertEquals(setOf(bob, cat), acting.onStage)

        assertEquals(listOf(2, 2, 1), acting.grabbing(0, 2, 0).until(Phase.READING).strings)
    }

    @Test
    fun everyoneIsOnStageWhereNobodyMissed() =
        assertEquals(setOf(ann, bob, cat), night().until(Phase.ANSWERING).answering(0, 0, 0).until(Phase.JUDGED).onStage)

    @Test
    fun aGhostIsNeverOnStageAndGetsAheadByPassing() {
        val next = night(strings = listOf(0, 2, 2)).until(Phase.ANSWERING).answering(1, 1, 0).until(Phase.ACTING).also { assertEquals(setOf(bob), it.onStage) }.grabbing(2, 2, 2).until(Phase.READING)

        assertEquals(listOf(1, 0, 0) to listOf(0, 2, 2), next.boards to next.strings)
    }

    @Test
    fun theFinaleComesOnceNoMoreThanOneIsAliveAndTheLivingStartAheadByTheirStrings() {
        val finale = night(strings = listOf(1, 1, 2)).until(Phase.ANSWERING).answering(1, 1, 0).until(Phase.ACTING).grabbing(0, 0, 0).until(Phase.DARING)

        assertEquals(listOf(0, 0, 2), finale.boards)
    }

    @Test
    fun aRightAnswerRunsAsFarAsWasDaredButNoFartherThanTheDoor() {
        val daring = night().copy(phase = Phase.DARING, boards = listOf(8, 0, 9))
        val ran = listOf(Dare.HARD, Dare.MEDIUM, Dare.HARD).foldIndexed(daring) { index, state, dare -> state.played(Seat(index), touch(dare(dare))) }.answering(0, 0, 1).until(Phase.RAN)

        assertEquals(listOf(ShadowTheaterState.DOOR, 3, 9), ran.boards)
        assertEquals(Phase.OVER, ran.until(Phase.OVER).phase)
    }

    @Test
    fun aStepCountsWithinASecondOfTheCue() {
        val dark = night(OnCue).acting()
        val stepped = listOf(6_000, 8_001, 7_300).foldIndexed(dark) { index, state, took -> ShadowTheater.clocked(state.played(Seat(index), ShadowTheater.step), Seat(index), took.milliseconds) }

        assertEquals(listOf(true, false, true), stepped.seats.map(stepped::hasPassed))
        assertEquals("in the dark nobody is told who is left", emptySet<Seat>(), ShadowTheater.waitingOn(dark, setOf(ann, bob)))
    }

    /** Everything that a seat could do, of which only that it is done may show, and that not in the view. */
    @Test
    fun nothingTellsASeatWhatAnotherDidBeforeEveryoneIsDone() {
        val answering = night().until(Phase.ANSWERING)
        val acts = listOf(LooseEnds(0), lines, OnCue, QuickChange((0 until QuickChange.PLACES).toList(), 4, 12))
        val daring = night().copy(phase = Phase.DARING)
        fun ShadowTheaterState.seen() = listOf(ShadowTheater.view(this, ann), ShadowTheater.choices(this, ann).map { it.move })
        fun ShadowTheaterState.offered(seat: Seat) = ShadowTheater.choices(this, seat).map { it.move }.flatMap { if (it is Move.Write) listOf(it.copy(text = "DBFAC"), it.copy(text = "ABCDE")) else listOf(it) }

        for (state in listOf(answering, daring) + acts.map { act -> night(act).acting() }) {
            for (move in state.offered(bob)) assertEquals("${state.phase} of ${state.act}: $move", state.seen(), state.played(bob, move).seen())
        }
    }

    @Test
    fun aSeatSeesWhichRopeItTookAndThenTheRightOneToo() {
        val acting = night().acting().played(ann, touch(rope(0)))
        fun ShadowTheaterState.papers() = List(LooseEnds.ROPES) { at -> (checkNotNull(ShadowTheater.view(this, ann).pile(rope(at))).pieces.single() as Panel).make }

        assertEquals(listOf(PanelMake.PICKED_PAPER, PanelMake.TORN_PAPER, PanelMake.TORN_PAPER, PanelMake.TORN_PAPER), acting.papers())
        assertEquals(listOf(PanelMake.PICKED_PAPER, PanelMake.TORN_PAPER, PanelMake.LIT_PAPER, PanelMake.TORN_PAPER), acting.played(bob, touch(rope(2))).played(cat, touch(rope(2))).papers())
    }

    /** In a room where everyone counts to the same second, a piece that sounds as it lands would tell when. */
    @Test
    fun aStepIntoTheLightPutsNothingOnTheTableThatWouldBeHeard() {
        val dark = night(OnCue).acting()
        val (before, after) = listOf(dark, dark.played(ann, ShadowTheater.step)).map { ShadowTheater.view(it, ann) }

        assertEquals(before.piles, after.piles)
        assertEquals(null, checkNotNull(after.notice).sound)
        assertNotEquals("the lamp is back on for it", before.board, after.board)
    }

    @Test
    fun anActThatIsCutShortIsShownAgainFromItsStart() {
        for (act in listOf(OnCue, lines)) {
            val showing = night(act).until(Phase.ANSWERING).answering(1, 1, 1).until(Phase.SHOWING)
            val acting = showing.until(Phase.ACTING)

            assertEquals(showing, ShadowTheater.resumed(acting.played(bob, ShadowTheater.choices(acting, bob).first().move.let { if (it is Move.Write) it.copy(text = "ABCDE") else it })))
        }
    }

    @Test
    fun aNightWhereNobodyDoesAnythingKillsEveryoneAndStillEnds() {
        val phases = generateSequence(night()) { state -> if (state.phase == Phase.OVER) null else ShadowTheater.onward(state) ?: ShadowTheater.timeUp(state) }.toList()

        assertEquals(listOf(0, 0, 0) to listOf(0, 0, 0), phases.last().let { it.strings to it.boards })
        assertEquals(ShadowTheater.TURNS, phases.count { it.phase == Phase.DARING })
        assertEquals("all share first place", 1, checkNotNull(ShadowTheater.outcome(phases.last())).places.distinct().size)
    }

    @Test
    fun aGhostGetsNoFartherAheadThanTwoBoardsAndIsPromisedNoMore() {
        val showing = night(strings = listOf(0, 2, 2)).copy(boards = listOf(ShadowTheaterState.MOST_AHEAD, 0, 0)).until(Phase.ANSWERING).answering(1, 1, 0).until(Phase.SHOWING)

        assertEquals("You're safe, but play along", ShadowTheater.view(showing, ann).notice?.text)
        assertEquals(ShadowTheaterState.MOST_AHEAD, showing.until(Phase.ACTING).grabbing(2, 2, 2).until(Phase.READING).boards.first())
    }

    /** What a view says of an act it says of its picture alone, or anyone who hears the table read out would be told which rope it is. */
    @Test
    fun nothingButThePictureTellsWhichRopeHoldsTheSandbag() {
        val acts = List(LooseEnds.ROPES, ::LooseEnds)
        val seen = acts.map { act -> ShadowTheater.view(night(act).acting(), ann).let { view -> view.copy(piles = view.piles.filter { it.id != PileId("tangle") }) } }

        assertEquals("another rope in each", LooseEnds.ROPES, acts.distinctBy { it.slipping }.size)
        assertEquals(1, seen.distinct().size)
    }

    @Test
    fun theStageManagerHasALineForEveryMoment() = assertEquals(Moment.entries.toSet(), remarks.keys)

    @Test
    fun noActComesTwiceRunning() {
        for (seed in 0..200) Act.dealt(ShadowTheater.ACTS, Random(seed)).map { it.title }.zipWithNext { one, next -> assertNotEquals(one, next) }
    }

    @Test
    fun everyQuestionHasFourAnswersOfItsOwn() {
        for (written in Written.questions) assertEquals(written.ask, 4, written.asked(Random(1)).answers.distinct().size)
        assertEquals(Written.questions.size, Written.questions.distinctBy { it.ask }.size)
    }
}
