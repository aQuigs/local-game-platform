package com.sqftware.gamenight.games.catchphrase

import com.sqftware.gamenight.games.catchphrase.Team.PURPLE
import com.sqftware.gamenight.games.catchphrase.Team.TEAL
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatchPhraseTest : GameContract<CatchPhraseState>(CatchPhrase) {
    // Teal is Ann and Cat, and Purple is Bea and Dee
    private val ann = Seat(0)
    private val bea = Seat(1)
    private val cat = Seat(2)
    private val dee = Seat(3)

    /** Nobody at random waits for the timer to go off. */
    override val statsBeyondRandomPlay = setOf("Stuck with it", "Words stolen")

    /** With Ann to press for a word. */
    private fun dealt(teal: Int = 0, purple: Int = 0, players: Int = 4, rules: Rules = Rules.DEFAULT) =
        CatchPhrase.start(players, rules, seed = 7).copy(turn = TEAL, spaces = mapOf(TEAL to teal, PURPLE to purple)).next

    private val CatchPhraseState.next get() = checkNotNull(CatchPhrase.onward(this))

    private fun CatchPhraseState.say(move: Move, seat: Seat = holder) = CatchPhrase.play(this, seat, move)

    private val CatchPhraseState.pressed get() = say(CatchPhrase.press)
    private val CatchPhraseState.timeUp get() = CatchPhrase.timeUp(this)

    /** Once the timer has gone off. */
    private val CatchPhraseState.buzzed get() = timeUp.timeUp.timeUp

    private fun CatchPhraseState.view(seat: Seat) = CatchPhrase.view(this, seat)
    private fun CatchPhraseState.moves(seat: Seat) = CatchPhrase.legalMoves(this, seat)
    private fun CatchPhraseState.told(seat: Seat = ann) = view(seat).notice?.text

    private val CatchPhraseState.score get() = spaces.getValue(TEAL) to spaces.getValue(PURPLE)
    private val CatchPhraseState.winners get() = CatchPhrase.outcome(this)?.places?.first()

    @Test
    fun whoeverWatchesIsNotToldTheWord() {
        val (one, other) = listOf(1L, 2L).map { dealt().pressed.copy(seed = it) }
        fun CatchPhraseState.watched() = CatchPhrase.watched(this, TableView(emptyList()))

        assertNotEquals(one.view(one.holder), other.view(other.holder))
        assertEquals(one.watched(), other.watched())
    }

    @Test
    fun teamsAlternateAndEachHasAnOrderOfItsOwn() {
        val holders = generateSequence(dealt(players = 5)) { it.pressed.say(CatchPhrase.gotIt) }.map { it.holder.index }

        assertEquals(listOf(0, 1, 2, 3, 4, 1, 0, 3, 2), holders.take(9).toList())
    }

    @Test
    fun theTimerStartsWithTheFirstWordAndQuickensTwice() {
        assertNull(CatchPhrase.timer(dealt()))
        assertNull(dealt().view(bea).ticks)

        val paces = generateSequence(dealt().pressed) { it.timeUp }.take(3).toList()
        assertEquals(Pace.entries.map { it.ticks }, paces.map { it.view(bea).ticks })
        assertEquals(listOf(1), paces.map { it.words }.distinct())
        assertNull(paces.last().timeUp.view(bea).ticks)
    }

    @Test
    fun nobodyIsShownHowLongIsLeft() = assertFalse(CatchPhrase.showsTimer(dealt().pressed))

    @Test
    fun aPassKeepsTheTimerRunningAndTheNextRoundHasAnother() {
        val first = dealt().pressed
        val passed = first.timeUp.say(CatchPhrase.gotIt)
        assertEquals(CatchPhrase.timer(first.timeUp), CatchPhrase.timer(passed))
        assertEquals(CatchPhrase.timer(first.timeUp), CatchPhrase.timer(passed.pressed))

        val lasts = generateSequence(first) { it.say(CatchPhrase.ownUp).next.pressed }.take(5).map(CatchPhrase::timer).toList()
        assertTrue(lasts.distinct().size > 2)
    }

    @Test
    fun aWordThatWasGotIsToldToAllAndTheNextTeamPressesForAnother() {
        val passed = dealt().pressed.say(CatchPhrase.gotIt)

        assertTrue(passed.told()!!.startsWith("It was ${passed.word}. "))
        assertEquals(listOf(CatchPhrase.press), passed.moves(bea))
        assertEquals("", passed.view(bea).window)
        assertFalse(passed.word == passed.pressed.word)
        assertEquals(passed.told(), passed.pressed.told())
    }

    @Test
    fun onlyTheHolderSeesTheWordBeforeItIsTold() {
        val giving = dealt().pressed

        for (state in listOf(giving, giving.timeUp, giving.buzzed)) {
            assertEquals(listOf(ann), seats(4).filter { state.word in state.view(it).toString() })
            assertEquals(state.word, state.view(ann).window)
        }
        assertEquals(listOf(PrintedBoard.DISC, PrintedBoard.HORSESHOE, PrintedBoard.HORSESHOE, PrintedBoard.HORSESHOE), seats(4).map { giving.view(it).board })
        assertTrue(seats(4).all { giving.say(CatchPhrase.ownUp).view(it).board == PrintedBoard.HORSESHOE })
    }

    @Test
    fun theBuzzGivesTheOtherTeamASpaceAndOneGuess() {
        val buzzed = dealt().pressed.buzzed

        assertEquals(0 to 1, buzzed.score)
        assertEquals(Sound.BUZZER, buzzed.view(bea).notice?.sound)
        assertEquals(listOf(listOf(CatchPhrase.guessed, CatchPhrase.missed), emptyList<Move>(), emptyList(), emptyList()), seats(4).map { buzzed.moves(it) })

        val (guessed, missed) = listOf(CatchPhrase.guessed, CatchPhrase.missed).map { buzzed.say(it) }
        assertEquals(listOf(0 to 2, 0 to 1), listOf(guessed.score, missed.score))
        for (over in listOf(guessed, missed)) {
            assertTrue("It was ${over.word}" in over.told()!!)
            assertTrue(seats(4).all { over.moves(it).isEmpty() })
            assertEquals(cat, over.next.holder)
        }
    }

    @Test
    fun theBuzzLeavesNothingToGuessOnceAWordIsGotAndNoneIsYetInTheWindow() {
        val buzzed = dealt().pressed.say(CatchPhrase.gotIt).buzzed

        assertEquals(1 to 0, buzzed.score)
        assertEquals("Time's up", buzzed.told())
        assertEquals(dee, buzzed.next.holder)
    }

    @Test
    fun theOtherTeamStopsTheTimerForABrokenRule() {
        val giving = dealt().pressed
        assertEquals(listOf(CatchPhrase.stop), giving.moves(bea))
        assertEquals(listOf(CatchPhrase.stop), giving.moves(dee))
        assertEquals(emptyList<Move>(), giving.moves(cat))
        assertEquals(setOf(ann), CatchPhrase.waitingOn(giving, setOf(ann, bea, dee)))

        val stopped = giving.say(CatchPhrase.stop, seat = dee)
        assertEquals(0 to 1, stopped.score)
        assertNull(stopped.view(bea).ticks)
        assertEquals("Teal broke a rule. It was ${stopped.word}", stopped.told())
        assertEquals(cat, stopped.next.holder)
    }

    @Test
    fun theHolderOwnsUpToABrokenRule() = assertEquals(dealt().pressed.say(CatchPhrase.stop, seat = bea), dealt().pressed.say(CatchPhrase.ownUp))

    @Test
    fun anotherWordIsToBeHadOnlyByTheHouseRule() {
        assertFalse(CatchPhrase.press in dealt().pressed.moves(ann))

        val giving = dealt(rules = Rules.DEFAULT.with(CatchPhrase.skips, true)).pressed
        val skipped = giving.pressed
        assertFalse(giving.word == skipped.word)
        assertEquals(giving.copy(words = 2), skipped)
    }

    @Test
    fun theSeventhSpaceWinsWithNothingLeftToGuess() {
        val won = dealt(purple = 6).pressed.buzzed

        assertEquals(setOf(bea, dee), won.winners)
        assertEquals("Time's up. It was ${won.word}. Purple wins!", won.told())
    }

    @Test
    fun theGuessWinsTooAndAMissDoesNot() {
        val buzzed = dealt(purple = 5).pressed.buzzed

        assertNull(buzzed.winners)
        assertEquals(setOf(bea, dee), buzzed.say(CatchPhrase.guessed).winners)
        assertNull(buzzed.say(CatchPhrase.missed).winners)
    }

    @Test
    fun noWordComesBackUntilAllHaveBeenSeen() {
        val words = (1..WORDS.size).map { dealt().copy(words = it).word }

        assertEquals(WORDS.size, words.distinct().size)
        assertEquals(words.first(), dealt().copy(words = WORDS.size + 1).word)
    }

    @Test
    fun everyWordFitsTheWindow() {
        assertTrue(WORDS.size >= 800)
        assertEquals(emptyList<String>(), WORDS.filterNot { it.length <= 18 && it.matches(Regex("[A-Za-z][A-Za-z' ]*[a-z]")) })
        assertEquals(emptyMap<String, Int>(), WORDS.groupingBy { it.lowercase() }.eachCount().filterValues { it > 1 })
    }

    private val TableView.window get() = piles.flatMap { it.pieces }.filterIsInstance<Panel>().single { it.make == PanelMake.WINDOW }.words

    @Test
    fun whoeverHasTheDiscWhenTheTimerGoesOffIsStuckWithIt() {
        val game = object : Game<CatchPhraseState> by CatchPhrase {
            override fun start(players: Int, rules: Rules, seed: Long) = dealt(teal = 4)
        }
        fun Match<CatchPhraseState>.say(seat: Seat, move: Move) = checkNotNull(play(seat, move, version))

        val passed = Match.start(game, players = 4, Rules.DEFAULT, seed = 0).say(ann, CatchPhrase.press).say(ann, CatchPhrase.gotIt).say(bea, CatchPhrase.press)
        val buzzed = generateSequence(passed) { it.timeUp() }.first { it.timer == null }
        val next = checkNotNull(buzzed.say(bea, CatchPhrase.guessed).onward)
        val results = checkNotNull(next.say(dee, CatchPhrase.press).say(ann, CatchPhrase.stop).results())

        assertEquals(listOf(1, 0, 0, 0), results.line("Words got across"))
        assertEquals(listOf(0, 1, 0, 0), results.line("Stuck with it"))
        assertEquals(listOf(1, 0, 1, 0), results.line("Words stolen"))
        assertEquals(listOf(0, 0, 0, 1), results.line("Rules broken"))
        assertEquals(listOf("2 rounds", "3 words"), results.totals.map { "$it" })
    }
}
