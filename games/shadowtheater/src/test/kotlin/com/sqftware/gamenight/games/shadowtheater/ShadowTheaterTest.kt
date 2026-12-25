package com.sqftware.gamenight.games.shadowtheater

import com.sqftware.gamenight.games.shadowtheater.ShadowTheater.answer
import com.sqftware.gamenight.games.shadowtheater.ShadowTheater.dare
import com.sqftware.gamenight.games.shadowtheater.ShadowTheater.rope
import com.sqftware.gamenight.games.shadowtheater.ShadowTheater.touch
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShadowTheaterTest : GameContract<ShadowTheaterState>(ShadowTheater) {
    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))

    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cat = Seat(2)

    private fun night(act: Act = LooseEnds(0, 2), strings: List<Int> = listOf(2, 2, 2)) = ShadowTheater.start(strings.size, Rules.DEFAULT, seed = 1).let { dealt ->
        dealt.copy(questions = dealt.questions.map { it.copy(right = 0) }, finale = dealt.finale.mapValues { (_, asked) -> asked.map { it.copy(right = 0) } }, acts = dealt.acts.map { act }, strings = strings)
    }

    private fun ShadowTheaterState.until(phase: Phase): ShadowTheaterState = if (this.phase == phase) this else checkNotNull(ShadowTheater.onward(this)).until(phase)
    private fun ShadowTheaterState.played(seat: Seat, move: Move) = ShadowTheater.play(this, seat, move)
    private fun ShadowTheaterState.answering(vararg answers: Int) = answers.foldIndexed(this) { index, state, at -> state.played(Seat(index), touch(answer(at))) }
    private fun ShadowTheaterState.grabbing(vararg ropes: Int) = ropes.foldIndexed(this) { index, state, at -> state.played(Seat(index), touch(rope(at))) }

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
        assertTrue(checkNotNull(ShadowTheater.onward(ran)).isOver)
    }

    @Test
    fun aStepCountsWithinASecondOfTheCue() {
        val dark = night(OnCue).until(Phase.ANSWERING).answering(1, 1, 1).until(Phase.ACTING)
        val stepped = listOf(6_000, 8_001, 7_300).foldIndexed(dark) { index, state, took -> ShadowTheater.clocked(state.played(Seat(index), ShadowTheater.step), Seat(index), took.milliseconds) }

        assertEquals(mapOf(ann to true, bob to false, cat to true), stepped.passed)
        assertEquals("in the dark nobody is told who is left", emptySet<Seat>(), ShadowTheater.waitingOn(dark, setOf(ann, bob)))
    }

    @Test
    fun nothingTellsASeatWhatAnotherDidBeforeEveryoneIsDone() {
        val answering = night().until(Phase.ANSWERING)
        val acting = answering.answering(1, 1, 1).until(Phase.ACTING)
        val daring = night().copy(phase = Phase.DARING)
        fun ShadowTheaterState.seen() = listOf(ShadowTheater.view(this, ann), ShadowTheater.choices(this, ann).map { it.move })

        assertEquals(answering.played(bob, touch(answer(0))).seen(), answering.played(bob, touch(answer(1))).seen())
        assertEquals(acting.played(bob, touch(rope(2))).seen(), acting.played(bob, touch(rope(0))).seen())
        assertEquals(daring.played(bob, touch(dare(Dare.EASY))).seen(), daring.played(bob, touch(dare(Dare.HARD))).seen())
    }

    /** What a view says of an act it says of its picture alone, or anyone who hears the table read out would be told which rope it is. */
    @Test
    fun nothingButThePictureTellsWhichRopeHoldsTheSandbag() {
        val seen = List(LooseEnds.ROPES) { slipping -> ShadowTheater.view(night(LooseEnds(0, slipping)).until(Phase.ANSWERING).answering(1, 1, 1).until(Phase.ACTING), ann) }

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
