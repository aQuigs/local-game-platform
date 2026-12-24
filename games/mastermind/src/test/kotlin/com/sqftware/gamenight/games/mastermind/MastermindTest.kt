package com.sqftware.gamenight.games.mastermind

import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Offer
import com.sqftware.gamenight.table.Orb
import com.sqftware.gamenight.table.Pick
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MastermindTest : GameContract<MastermindState>(Mastermind) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    private val start = MastermindState(repeats = true, rounds = 2, maker = ann)

    /** Colors by their first letters, but K for black. */
    private fun pegs(letters: String) = letters.map { letter -> if (letter == 'K') Dye.BLACK else Mastermind.colors.first { it.name.startsWith(letter) } }

    private fun MastermindState.make(seat: Seat, move: Move) = Mastermind.play(this, seat, move)

    private fun placing(color: Dye, row: Int, hole: Int) = Move.Take(Mastermind.tray(color), Mastermind.hole(row, hole))

    private fun MastermindState.place(letters: String) = pegs(letters).foldIndexed(this) { hole, state, color -> state.make(checkNotNull(placer), placing(color, guesses.size, hole)) }

    private fun MastermindState.hide(letters: String) = place(letters).make(maker, Mastermind.hide)

    private fun MastermindState.guess(letters: String) = Mastermind.making(place(letters), breaker, Mastermind.guess)

    private fun MastermindState.shown(seat: Seat, row: Int) = Mastermind.view(this, seat).piles.run { (0 until HOLES).map { hole -> first { it.id == Mastermind.hole(row, hole) }.pieces } }

    private fun MastermindState.marks(row: Int) = Mastermind.view(this, bob).piles.first { it.id == Mastermind.key(row) }.pieces

    @Test
    fun eachPegOfAGuessScoresOnceForItsHoleOrElseItsColor() {
        val scores = mapOf(
            ("RGBY" to "RGBY") to Key(4, 0),
            ("RGBY" to "YBGR") to Key(0, 4),
            ("RGBY" to "WKWK") to Key(0, 0),
            ("RRGG" to "RGRR") to Key(1, 2),
            ("RRGG" to "RRRR") to Key(2, 0),
            ("RGBB" to "BBBG") to Key(1, 2),
            ("RGBY" to "RRRR") to Key(1, 0),
        )

        for ((pair, key) in scores) {
            assertEquals("$pair", key, pegs(pair.first).key(pegs(pair.second)))
        }
    }

    @Test
    fun aGuessIsSeenBeforeItIsScored() {
        val guessed = start.hide("RGBY").place("RBWW").make(bob, Mastermind.guess)
        assertEquals(emptyList<Orb>(), guessed.marks(1))
        assertEquals(setOf(bob), Mastermind.waitingOn(guessed, emptySet()))

        val scored = checkNotNull(Mastermind.onward(guessed))
        assertEquals(listOf(Orb(Dye.BLACK), Orb(Dye.WHITE)), scored.marks(1))
        assertEquals(bob, scored.placer)
    }

    @Test
    fun aPegCanBeTakenBackUntilItsRowIsDone() {
        val green = Move.Take(Mastermind.hole(0, 1), Mastermind.tray(Dye.GREEN))
        val placed = start.place("RGBY").make(ann, green)

        assertEquals(listOf(Dye.RED, null, Dye.BLUE, Dye.YELLOW), placed.code)
        assertTrue(Mastermind.hide !in Mastermind.legalMoves(placed, ann))
        assertTrue(Mastermind.legalMoves(start.hide("RGBY"), ann).none { it is Move.Take })
    }

    @Test
    fun aTouchOnAColorFillsTheFirstHoleWithNone() {
        val placed = start.place("RGBY").make(ann, Move.Take(Mastermind.hole(0, 1), Mastermind.tray(Dye.GREEN)))

        for (state in listOf(start, placed)) {
            val moves = Mastermind.legalMoves(state, ann)
            val touched = Offer(Mastermind.view(state, ann), moves, live = moves).touches[Mastermind.tray(Dye.BLACK)]

            assertEquals(placing(Dye.BLACK, row = 0, hole = state.code.indexOf(null)), touched)
        }
    }

    @Test
    fun withAColorPickedAPegOfItIsTakenBackAndAnyOtherIsReplaced() {
        val placed = start.place("RGBY")
        val moves = Mastermind.legalMoves(placed, ann)
        val touches = Offer(Mastermind.view(placed, ann), moves, Pick(Mastermind.tray(Dye.RED), listOf(0), listOf(Orb(Dye.RED))), moves).touches

        assertEquals(Move.Take(Mastermind.hole(0, 0), Mastermind.tray(Dye.RED)), touches[Mastermind.hole(0, 0)])
        assertEquals(pegs("RRBY"), placed.make(ann, checkNotNull(touches[Mastermind.hole(0, 1)])).code)
    }

    @Test
    fun aCodeHasEachColorOnceWhereItMustButAGuessNeedNot() {
        val once = start.copy(repeats = false)
        val placed = once.place("R")

        assertTrue(Mastermind.legalMoves(placed, ann).none { it is Move.Take && it.from == Mastermind.tray(Dye.RED) })
        assertEquals(Stage.GUESSING, once.hide("RGBY").guess("RRRR").stage)
    }

    /** What the breaker is sent has to be the same whatever the code, or it would be there for a phone to give away. */
    @Test
    fun theBreakerIsShownNothingOfTheCodeUntilItIsCracked() {
        fun hidden(code: String) = listOf(start.place(code), start.hide(code), start.hide(code).place("RRYY").make(bob, Mastermind.guess))

        val (some, others) = listOf("GBWK", "KKGG").map { code -> hidden(code).map { Mastermind.view(it, bob) } }
        assertEquals(some, others)

        val cracked = start.hide("GBWK").guess("GBWK")
        assertEquals(pegs("GBWK").map { listOf(Orb(it)) }, cracked.shown(bob, row = 0))
    }

    @Test
    fun itsMakerSeesTheCodeAllAlong() = assertEquals(pegs("RGBY").map { listOf(Orb(it)) }, start.hide("RGBY").shown(ann, row = 0))

    @Test
    fun theSeatsTakeTurnsToMakeACodeAndWhoeverNeedsFewerGuessesWins() {
        val first = start.hide("RGBY").guess("RRRR").guess("RGBY")
        assertEquals(listOf(0, 2), first.needed)
        assertEquals(listOf(Mastermind.next), Mastermind.legalMoves(first, bob))

        val second = first.make(bob, Mastermind.next)
        assertEquals(bob, second.maker)

        val over = second.hide("WWWW").guess("WWWW")
        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bob))), Mastermind.outcome(over))
        assertEquals(Notice("needed fewer guesses, 1 to 2", ann, Sound.CHEER), Mastermind.view(over, bob).notice)
    }

    @Test
    fun aCodeThatIsNotCrackedCountsAsOneMoreGuessThanThereAre() {
        val first = (1..GUESSES).fold(start.hide("RGBY")) { state, _ -> state.guess("RRRR") }
        assertEquals(Stage.SHOWN, first.stage)
        assertEquals(listOf(0, 11), first.needed)

        val tied = (1..GUESSES).fold(first.make(bob, Mastermind.next).hide("RGBY")) { state, _ -> state.guess("RRRR") }
        assertEquals(outcomeOf(listOf(setOf(ann, bob))), Mastermind.outcome(tied))
    }

    @Test
    fun thereAreAsManyRoundsAsTheTableWants() {
        assertEquals(6, Mastermind.start(2, Rules.DEFAULT.with(Mastermind.codesOption, 3), seed = 1).rounds)
    }

    @Test
    fun aGuessIsImpossibleOnceAnEarlierScoreRulesItOut() {
        fun placing(letters: String, row: Int) = pegs(letters).mapIndexed { hole, color -> (if (row == 0) ann else bob) to placing(color, row, hole) }

        val hiding = placing("RGBY", row = 0) + (ann to Mastermind.hide)
        val guessing = listOf("RBWW", "WWWW", "RGBY").flatMapIndexed { index, letters -> placing(letters, index + 1) + (bob to Mastermind.guess) }
        val results = Mastermind.results(start.copy(rounds = 1), players = 2, *(hiding + guessing).toTypedArray())

        assertEquals(listOf(0, 1), results.line("Impossible guesses"))
        assertEquals(listOf(null, 2), results.line("Best first guess"))
        assertNull(results.line("Changes of mind"))
    }
}
