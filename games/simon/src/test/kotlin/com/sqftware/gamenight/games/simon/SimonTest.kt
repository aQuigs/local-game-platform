package com.sqftware.gamenight.games.simon

import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Lenses
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.settled
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SimonTest : GameContract<SimonState>(Simon) {
    private val ann = Seat(0)
    private val bea = Seat(1)
    private val cal = Seat(2)

    /** A player who remembers what Simon played and what the others pressed back, as everyone at the table hears it, and slips now and then. */
    override fun next(match: Match<SimonState>, random: Random): Pair<Seat, Move>? {
        val state = match.state
        val lens = state.expected?.takeIf { state.phase == Phase.REPEATING && random.nextInt(30) > 0 } ?: return super.next(match, random)

        return checkNotNull(state.ownerOf(lens)) to Simon.press(lens)
    }

    private fun dealt(mode: Mode = Mode.SAYS, players: Int = 2, toWin: Int = LONGEST, turn: Seat = ann) =
        Match.start(Simon, players, Rules.DEFAULT.with(Simon.game, mode.ordinal).with(Simon.skill, toWin), seed = 1).state.copy(turn = turn)

    private fun SimonState.started() = Simon.making(this, turn, Simon.startButton)

    private fun SimonState.pressing(lens: Int, seat: Seat = checkNotNull(ownerOf(lens))) = Simon.play(this, seat, Simon.press(lens))

    /** With all of Simon's sequence pressed back, by its owners or the seat whose turn it is, and what follows of it. */
    private fun SimonState.pressedBack() = Simon.settled(sequence.fold(this) { state, lens -> state.pressing(lens) })

    private val SimonState.lenses get() = Simon.view(this, ann).piles.single().pieces.single() as Lenses

    private val SimonState.places get() = Simon.outcome(this)?.places

    /** As its turn's seat makes [move], and what follows of it. */
    private fun Match<SimonState>.make(move: Move) = checkNotNull(play(state.turn, move, version)).settled()

    /** A lens other than [lens], that [seat] may press. */
    private fun SimonState.wrong(lens: Int, seat: Seat = turn) = lensesOf(seat).first { it != lens }

    @Test
    fun simonPlaysOneMoreSignalEachTimeAndTheSeatsTakeTurnsRepeatingThem() {
        val first = dealt().started()
        val second = first.pressedBack()
        val third = second.pressedBack()

        assertEquals(listOf(1, 2, 3), listOf(first, second, third).map { it.sequence.size })
        assertEquals(first.sequence, second.sequence.take(1))
        assertEquals(listOf(ann, bea, ann), listOf(first, second, third).map { it.turn })
        assertEquals(Phase.REPEATING, third.phase)
    }

    @Test
    fun whoeverIsRazzedInSimonSaysLosesAndEveryoneElseWins() {
        val started = dealt(players = 3).started().pressedBack()
        val wrong = started.wrong(started.sequence.first())
        val razzed = started.pressing(wrong)

        assertEquals(Phase.RAZZING, razzed.phase)
        assertEquals(Lenses(listOf(wrong), 2_500, isBuzzing = true), razzed.lenses)
        assertEquals(listOf(setOf(ann, cal), setOf(bea)), Simon.settled(razzed).places)
    }

    @Test
    fun outOfTimeTheLensThatWasNextLights() {
        val started = dealt().started()

        assertEquals(listOf(started.sequence.single()), Simon.timeUp(started).lenses.signals)
    }

    @Test
    fun repeatingAsManyAsTheSkillLevelAsksIsSalutedAndWinsForEveryone() {
        val last = generateSequence(dealt(toWin = 8).started()) { it.pressedBack() }.first { it.sequence.size == 8 }
        val done = last.sequence.fold(last) { state, lens -> state.pressing(lens) }
        val saluting = Simon.onward(done)!!

        assertEquals(Phase.REPEATED to 1_000.milliseconds, done.phase to Simon.pause(done))
        assertEquals(Lenses(List(8) { last.sequence.last() }, 90, 20), saluting.lenses)
        assertEquals(860.milliseconds, Simon.pause(saluting))
        assertEquals(listOf(setOf(ann, bea)), Simon.settled(saluting).places)
    }

    @Test
    fun atTheLongestTheSaluteFollowsTheLastPressAsSoonAsItHasShown() {
        val done = dealt(players = 1).copy(phase = Phase.REPEATING, sequence = List(LONGEST) { 0 }, repeated = LONGEST - 1).pressing(0)

        assertEquals(195.milliseconds, Simon.pause(done))
        assertEquals(Phase.SALUTING, Simon.onward(done)?.phase)
    }

    @Test
    fun theTempoQuickensAfterThe5th9thAnd13thSignalAndTheFirstAfterStartIsLongest() {
        val played = listOf(1, 2, 5, 6, 9, 10, 13, 14, LONGEST).map { dealt().copy(phase = Phase.PLAYING, sequence = List(it) { 0 }) }

        assertEquals(listOf(680, 480, 480, 390, 390, 290, 290, 195, 195), played.map { it.lenses.on })
        assertEquals(listOf(90, 90, 72, 72, 55, 55, 37, 37), played.drop(1).map { it.lenses.off })
        assertEquals(listOf(680, 1050, 2760), played.take(3).map { Simon.pause(it).inWholeMilliseconds.toInt() })
    }

    @Test
    fun everyPressStartsTheTimeToPressTheNextAgain() {
        val two = Match.start(Simon, players = 1, Rules.DEFAULT, seed = 1).make(Simon.startButton).let { it.make(Simon.press(it.state.expected!!)) }
        val one = two.make(Simon.press(two.state.expected!!))

        assertEquals(listOf(TO_PRESS, TO_PRESS), listOf(two, one).map { it.timer })
        assertEquals(one.version, one.timerSince)
    }

    @Test
    fun inPlayerAddsSimonGivesTheFirstSignalAloneAndEachPlayerRepeatsAllAndAddsOne() {
        val started = dealt(Mode.ADDS).started()
        val repeated = started.pressing(started.sequence.single())
        val added = repeated.pressing(3)
        val next = added.pressing(added.sequence[0]).pressing(added.sequence[1])

        assertEquals("only to add", listOf(null, null), listOf(repeated.expected, next.expected))
        assertEquals(started.sequence + 3, added.sequence)
        assertEquals(Phase.REPEATING to bea, added.phase to added.turn)
        assertEquals(added.presses, added.lenses.presses)
        assertEquals("the last player's still show", added.presses + Lenses.Press(added.sequence[0], bea), added.pressing(added.sequence[0]).lenses.presses)
        assertEquals("and no more, as counted", listOf(4, 6), next.pressing(1).pressing(added.sequence[0]).lenses.run { listOf(presses.size, pressed) })
        assertEquals("Repeat the signals, then add one", Simon.view(started, ann).ask)
        assertEquals("Add a signal", Simon.view(repeated, ann).ask)
    }

    @Test
    fun aMissInPlayerAddsPutsItsPlayerOutAndTheNextPressesStartForANewSequence() {
        val started = dealt(Mode.ADDS, players = 3).started()
        val razzed = started.pressing(started.wrong(started.sequence.single()))
        val next = Simon.settled(razzed)

        assertEquals(listOf(setOf(ann)), razzed.contenders.out)
        assertEquals(Triple(Phase.READY, bea, emptyList<Int>()), Triple(next.phase, next.turn, next.sequence))
        assertEquals(1, next.started().sequence.size)
    }

    @Test
    fun outOfTimeToAddARazzLightsNoLens() {
        val started = dealt(Mode.ADDS).started()
        val adding = started.pressing(started.sequence.single())

        assertEquals(Lenses(on = 2_500, isBuzzing = true), Simon.timeUp(adding).lenses)
    }

    @Test
    fun theLastPlayerLeftInPlayerAddsWinsAndAllOfTheLongestEndsItForEveryoneStillIn() {
        val started = dealt(Mode.ADDS).started()
        val longest = dealt(Mode.ADDS, players = 3).copy(phase = Phase.REPEATING, sequence = List(LONGEST) { 1 }, contenders = Contenders(3).without(setOf(cal)))

        assertEquals(listOf(setOf(bea), setOf(ann)), Simon.settled(started.pressing(started.wrong(started.sequence.single()))).places)
        assertEquals(listOf(setOf(ann, bea), setOf(cal)), longest.pressedBack().places)
    }

    @Test
    fun chooseYourColorDealsEachPlayerTheLensesAtTheirSideAndFallsBackToSimonSaysPastFour() {
        val owners = (1..4).map { players -> dealt(Mode.COLORS, players).owners }
        val seated = { indices: List<Int?> -> indices.map { it?.let(::Seat) } }

        assertEquals(listOf(listOf(0, 0, 0, 0), listOf(1, 1, 0, 0), listOf(1, 2, 0, null), listOf(1, 2, 0, 3)).map(seated), owners)
        assertEquals(Mode.SAYS, dealt(Mode.COLORS, players = 5).mode)
    }

    @Test
    fun inChooseYourColorAPressOutOfTurnPutsThePressedLensOutAndItsPlayerWithIt() {
        val started = dealt(Mode.COLORS, players = 4).started()
        val owner = checkNotNull(started.owners[started.sequence.single()])
        val other = started.repeaters.first { it != owner }
        val razzed = started.pressing(started.lensesOf(other).single(), other)

        assertTrue(Simon.isContested(started))
        assertEquals(listOf(setOf(other)), razzed.contenders.out)
        assertEquals(started.lensesOf(other), razzed.lenses.signals)
        assertNull(razzed.owners[started.lensesOf(other).single()])
    }

    @Test
    fun inChooseYourColorSimonStartsANewSequenceBySelfAfterTheRazzFromTheLensesLeft() {
        val started = dealt(Mode.COLORS, players = 4).started()
        val razzed = Simon.timeUp(started)
        val again = Simon.settled(razzed)

        assertNull(razzed.owners[started.sequence.single()])
        assertEquals(3_500.milliseconds, Simon.pause(razzed))
        assertEquals(Phase.REPEATING to 1, again.phase to again.sequence.size)
        assertTrue(again.sequence.single() in again.inPlay)
    }

    @Test
    fun chooseYourColorEndsWhenOnePlayerHasLensesLeftSalutingOneOfThem() {
        val two = dealt(Mode.COLORS).copy(owners = listOf(bea, bea, ann, null))
        val over = Simon.settled(Simon.timeUp(two.copy(phase = Phase.REPEATING, sequence = listOf(2))))

        assertEquals(listOf(setOf(bea), setOf(ann)), over.places)
        assertEquals("wins with green", over.said?.text)
    }

    @Test
    fun aloneChooseYourColorIsPlayedDownToOneLens() {
        val down = generateSequence(dealt(Mode.COLORS, players = 1).started()) { Simon.settled(Simon.timeUp(it)) }

        assertEquals(listOf(4, 3, 2, 1), down.take(4).map { it.inPlay.size }.toList())
        assertEquals(listOf(setOf(ann)), down.elementAt(3).places)
    }

    @Test
    fun theLongestSequenceEachRepeatedAndTheSignalsTheyPressedBackAreTold() {
        var match = Match.start(Simon, players = 2, Rules.DEFAULT.with(Simon.skill, 8), seed = 1).settled()
        val first = match.state.turn

        match = match.make(Simon.startButton)
        repeat(3) { match.state.sequence.forEach { match = match.make(Simon.press(it)) } }
        match = match.make(Simon.press(match.state.expected!!))
        match = match.make(Simon.press(match.state.wrong(match.state.expected!!)))
        val results = checkNotNull(match.results())
        val longest = seats(2).associateWith { if (it == first) 3 else 2 }

        assertEquals(seats(2).map(longest::get), results.line("Longest sequence"))
        assertEquals(seats(2).map { if (it == first) 1 + 3 else 2 + 1 }, results.line("Signals repeated"))
    }
}
