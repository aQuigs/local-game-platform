package com.sqftware.gamenight.games.pictionary

import com.sqftware.gamenight.games.pictionary.Pictionary.word
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sketch
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.WordCard
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sensibleMove
import kotlin.math.abs
import kotlin.random.Random
import kotlin.time.Duration.Companion.minutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PictionaryTest : GameContract<PictionaryState>(Pictionary) {
    override val seeds = 1L..2L

    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))

    // Red is Ann and Cat, and Yellow is Bea and Dee
    private val ann = Seat(0)
    private val bea = Seat(1)
    private val cat = Seat(2)
    private val dee = Seat(3)

    private val allPlay = Category.ALL_PLAY.ordinal
    private val last = 54

    /** With Ann to draw for Red. */
    private fun dealt(red: Int = 0, yellow: Int = 0, players: Int = 4) = Pictionary.start(players, Rules.DEFAULT, seed = 0).copy(squares = listOf(red, yellow))

    private fun PictionaryState.say(seat: Seat, vararg moves: Move) = moves.fold(this) { state, move -> Pictionary.play(state, seat, move) }

    private fun PictionaryState.drawing(artist: Seat = ann) = say(artist, Pictionary.takeCard, Pictionary.start)

    private fun PictionaryState.allDrawing() = drawing().say(bea, Pictionary.start)

    private fun PictionaryState.guess(seat: Seat, text: String) = copy(typing = setOf(seat)).say(seat, Pictionary.guess.copy(text = text.uppercase()))

    private val PictionaryState.late: PictionaryState get() = Pictionary.timeUp(this)
    private val PictionaryState.timeUp: PictionaryState get() = Pictionary.timeUp(late)
    private val PictionaryState.next get() = checkNotNull(Pictionary.onward(this))

    private fun PictionaryState.view(seat: Seat) = Pictionary.view(this, seat)
    private fun PictionaryState.movers() = seats(teams.size).filter { Pictionary.legalMoves(this, it).isNotEmpty() }
    private fun PictionaryState.notice() = view(ann).notice

    @Test
    fun onlyWhoeverDrawsEverSeesTheWord() {
        for (state in listOf(dealt().say(ann, Pictionary.takeCard), dealt().drawing())) {
            val cards = seats(4).associateWith { seat -> state.view(seat).piles.flatMap { it.secret }.filterIsInstance<WordCard>() }

            assertEquals(state.word, cards.getValue(ann).single().run { lines[at].word })
            assertTrue(cards.filterKeys { it != ann }.values.all { it.isEmpty() })
            assertFalse(seats(4).any { seat -> state.view(seat).copy(piles = emptyList()).toString().contains(state.word, ignoreCase = true) })
        }
    }

    @Test
    fun theTimerRunsOnlyOnceTheyStartIt() {
        val looking = dealt().say(ann, Pictionary.takeCard)

        assertEquals(listOf(null, 1.minutes), listOf(looking, looking.say(ann, Pictionary.start)).map(Pictionary::timer))
    }

    @Test
    fun onlyWhoeverDrawsCanMarkThePad() {
        val drawing = dealt().drawing()

        assertEquals(listOf(0, null, null, null), seats(4).map { drawing.view(it).draws })
        assertTrue(seats(4).all { seat -> drawing.view(seat).piles.single().pieces == listOf(Sketch(0, PieceColor.RED)) })
        assertNull(dealt().say(ann, Pictionary.takeCard).view(ann).draws)
    }

    @Test
    fun onlyTheirOwnTeamGuesses() = assertEquals(listOf(ann, cat), dealt().drawing().movers())

    @Test
    fun aTeamThatGetsItRollsMovesAndDrawsAgainWithItsNextPlayer() {
        val got = dealt().drawing().say(ann, Pictionary.gotIt)
        assertEquals(Sound.CHEER, got.notice()?.sound)

        val rolling = got.next
        assertEquals(listOf(cat), rolling.movers())

        val moved = rolling.say(cat, Pictionary.roll).next
        assertTrue(moved.squares[0] in 1..6)
        assertEquals(0, moved.squares[1])
        assertEquals(listOf(Pictionary.takeCard), Pictionary.legalMoves(moved, cat))
    }

    @Test
    fun aTeamThatRunsOutOfTimeStaysAndTheOtherDrawsWithoutRolling() {
        val missed = dealt(red = 7, yellow = 3).drawing().timeUp
        assertEquals("It was ${missed.word.uppercase()}", missed.notice()?.text)

        assertEquals(listOf(7, 3), missed.next.squares)
        assertEquals(listOf(Pictionary.takeCard), Pictionary.legalMoves(missed.next, bea))
    }

    @Test
    fun whatWasSaidInTimeStillCountsForAMomentThoughNothingMoreIsDrawn() {
        val late = dealt().drawing().late

        assertFalse(late.notice().toString().contains(late.word, ignoreCase = true))
        assertNull(late.view(ann).draws)
        assertFalse(Pictionary.showsTimer(late))
        assertEquals(0, late.say(ann, Pictionary.gotIt).got)
    }

    @Test
    fun aTypedGuessThatIsRightCountsByItselfAndAnyOtherIsReadOut() {
        val drawing = dealt().drawing()
        val wrong = drawing.guess(cat, "a wild guess")

        assertEquals("says A WILD GUESS", wrong.notice()?.text)
        assertEquals(Stage.DRAW, wrong.stage)
        for (right in listOf(drawing.word, "the ${drawing.word}", "${drawing.word}s", drawing.word.replace(" ", ""))) {
            assertEquals(right, 0, wrong.guess(cat, right).got)
        }
    }

    @Test
    fun theKeyboardIsForWhoeverAsksForIt() {
        val asked = dealt().drawing().say(cat, Pictionary.type)

        assertEquals(listOf(false, false, true, false), seats(4).map { asked.view(it).hasKeyboard })
        assertFalse(asked.say(cat, Pictionary.shout).view(cat).hasKeyboard)
    }

    @Test
    fun inAnAllPlaySomeoneFromEachTeamDrawsTheSameWordOnAPadOfTheirOwn() {
        val looking = dealt(red = allPlay).say(ann, Pictionary.takeCard)
        assertEquals(listOf(ann, bea), looking.movers())
        assertEquals(Stage.LOOK, looking.say(ann, Pictionary.start).stage)

        val drawing = dealt(red = allPlay).allDrawing()
        assertEquals(seats(4), drawing.movers())
        assertEquals(listOf(0, 1, null, null), seats(4).map { drawing.view(it).draws })
        assertEquals(listOf(Pictionary.pad(bea), Pictionary.pad(ann)), drawing.view(dee).piles.map { it.id })
    }

    @Test
    fun theFirstTeamToGetAnAllPlayTakesTheTurn() {
        val taken = dealt(red = allPlay).allDrawing().say(bea, Pictionary.gotIt).next
        assertEquals(listOf(dee), taken.movers())
        assertEquals(listOf(Pictionary.roll), Pictionary.legalMoves(taken, dee))

        val missed = dealt(red = allPlay).allDrawing().timeUp.next
        assertEquals(listOf(Pictionary.takeCard), Pictionary.legalMoves(missed, dee))
    }

    @Test
    fun eachSquareIsBesideOnlyTheOnesBeforeAndAfterIt() {
        for (count in Pictionary.squaresOption.choices) {
            val state = Pictionary.start(4, Rules.DEFAULT.with(Pictionary.squaresOption, count), seed = 0)
            val piles = state.view(ann).piles.associateBy { it.id }
            val path = List(count) { piles.getValue(Pictionary.square(it)).place as PilePlace.Cell }

            for ((at, square) in path.withIndex()) for ((to, other) in path.withIndex()) {
                assertEquals("$at and $to", abs(at - to) <= 1, abs(square.column - other.column) + abs(square.row - other.row) <= 1)
            }
        }
    }

    @Test
    fun aRollPastTheLastSquareStopsThere() = assertEquals(last, dealt(red = last - 1).copy(stage = Stage.ROLLED).next.squares[0])

    @Test
    fun aTeamOnTheLastSquareWinsWithAWordOnItsOwnTurn() {
        val won = dealt(red = last).allDrawing().say(ann, Pictionary.gotIt).next

        assertEquals(outcomeOf(listOf(setOf(ann, cat), setOf(bea, dee)), tied = emptySet()), Pictionary.outcome(won))
        assertEquals(1, won.view(ann).piles.single { it.id == Pictionary.square(last) }.pieces.size)
    }

    @Test
    fun aTeamOnTheLastSquareOnlyTakesTheTurnWithTheOthersWord() {
        val taken = dealt(red = allPlay, yellow = last).allDrawing().say(bea, Pictionary.gotIt).next

        assertNull(Pictionary.outcome(taken))
        assertEquals(listOf(Pictionary.takeCard), Pictionary.legalMoves(taken, dee))
    }

    @Test
    fun everyoneOnALargerTeamDraws() {
        val drew = generateSequence(dealt(players = 5)) { it.drawing(it.movers().single()).timeUp.next }.take(6).map { it.movers().single().index }

        assertEquals(listOf(0, 1, 2, 3, 4, 1), drew.toList())
    }

    @Test
    fun aCardHasAWordOfEachKindAndNoneComesUpTwiceBeforeTheyRunOut() {
        for (category in Category.entries) {
            val words = category.words

            assertEquals(words.distinct(), words)
            assertTrue(words.all { Pictionary.guess.covers(Pictionary.guess.copy(text = it.uppercase())) })
        }
    }
}
