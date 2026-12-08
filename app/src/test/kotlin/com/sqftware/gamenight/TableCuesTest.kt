package com.sqftware.gamenight

import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.PileView
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.CueSettings
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.Snapshot
import com.sqftware.gamenight.platform.TestCues
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private val me = Seat(0)
private val other = Seat(1)
private val pile = PileId("pile")

/** The table as one of its two seats is shown it: with [cards] played, and a move to make if it is [mine], which [bothMayAct] then have. */
private fun shown(cards: String = "", mine: Boolean = false, bothMayAct: Boolean = false, offeredSince: Int = 0, over: Boolean = false, said: String? = null) = Snapshot(
    version = 0,
    view = TableView(
        listOf(PileView(pile, "Pile", PileLayout.STACK, cards(cards))) + listOf(me, other).map { PileView(PileId("hand", it), "Hand", PileLayout.SPREAD, emptyList()) },
        said?.let { Notice(it) },
    ),
    moves = if (mine) listOf<CardMove>(CardMove.Take(pile, PileId("hand", me))) else emptyList(),
    offeredSince,
    toAct = setOfNotNull(me.takeIf { mine }, other.takeIf { bothMayAct || !mine && !over }),
    outcome = if (over) Outcome(listOf(setOf(me))) else null,
)

class CueTest {
    private fun cue(before: Snapshot<CardMove, TableView>?, now: Snapshot<CardMove, TableView>) = cue(before, now, me)

    @Test
    fun aSeatGivenAMoveAfterHavingNoneIsToldItIsItsTurn() {
        assertEquals(Cue.YOUR_TURN, cue(shown(), shown("7H", mine = true)))
        assertEquals(Cue.YOUR_TURN, cue(before = null, shown(mine = true)))
    }

    @Test
    fun aSeatThatCanMoveOutOfTurnIsToldOnlyOfItsTurn() {
        val slap = shown(mine = true).copy(toAct = setOf(other))

        assertNull(cue(before = null, slap))
        assertEquals(Cue.YOUR_TURN, cue(slap, shown("7H", mine = true)))
        assertEquals(Cue.CARD_MOVED, cue(shown(mine = true), shown("7H", mine = true).copy(toAct = setOf(other))))
    }

    @Test
    fun whereEverySeatMayActAtOnceItIsNobodysTurnUntilOneIsWaitedOn() {
        val everyone = shown(mine = true, bothMayAct = true)

        assertNull(cue(before = null, everyone))
        assertEquals(Cue.CARD_MOVED, cue(shown(), shown("7H", mine = true, bothMayAct = true)))
        assertEquals(Cue.YOUR_TURN, cue(everyone, shown("7H", mine = true)))
    }

    @Test
    fun aSeatThatIsOutOfCardsIsNotOneTheOthersCouldBeWaitingFor() {
        fun hand(seat: Seat, cards: String) = PileView(PileId("hand", seat), "Hand", PileLayout.SPREAD, cards(cards))
        fun withOneOut(now: Snapshot<CardMove, TableView>) = now.copy(view = TableView(listOf(hand(me, "7H"), hand(other, "8H"), hand(Seat(2), ""))))

        assertNull(cue(before = null, withOneOut(shown(mine = true, bothMayAct = true))))
        assertEquals(Cue.YOUR_TURN, cue(before = null, withOneOut(shown(mine = true))))
    }

    @Test
    fun theOneSeatWithACardLeftToPlayIsStillToldItIsItsTurn() {
        val lastCard = shown(mine = true).copy(view = TableView(listOf(PileView(PileId("hand", me), "Hand", PileLayout.SPREAD, cards("7H")))))

        assertEquals(Cue.YOUR_TURN, cue(before = null, lastCard))
    }

    @Test
    fun aCardMovedByAnyoneIsHeardEvenDuringATurn() {
        assertEquals(Cue.CARD_MOVED, cue(shown(), shown("7H")))
        assertEquals(Cue.CARD_MOVED, cue(shown(mine = true), shown("7H")))
        assertEquals(Cue.CARD_MOVED, cue(shown(mine = true), shown("7H", mine = true)))
    }

    @Test
    fun theEndOfAGameIsHeardOnce() {
        assertEquals(Cue.GAME_OVER, cue(shown(), shown("7H", over = true)))
        assertNull(cue(shown("7H", over = true), shown("7H", over = true, said = "wins")))
        assertNull(cue(before = null, shown(over = true)))
    }

    @Test
    fun nothingIsHeardOfWhatMovesNoCard() {
        assertNull(cue(before = null, shown("7H")))
        assertNull(cue(shown("7H"), shown("7H", said = "passes")))
        assertNull(cue(shown(mine = true), shown()))
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class TableCuesTest {
    private class WrittenLink(now: Snapshot<CardMove, TableView> = shown()) : SeatLink<CardMove, TableView> {
        override val seat = me
        override val snapshots = MutableStateFlow(now)

        override fun play(move: CardMove, seen: Int) = Unit
    }

    private val cues = TestCues()
    private var settings = CueSettings()
    private val tableCues = TableCues { settings }
    private val games = MutableStateFlow(emptyList<SeatLink<CardMove, TableView>>())

    private fun TestScope.follow(vararg links: SeatLink<CardMove, TableView>) {
        games.value = links.toList()
        backgroundScope.launch { tableCues.follow(games, cues) }
        runCurrent()
    }

    private fun TestScope.show(link: WrittenLink, now: Snapshot<CardMove, TableView>) {
        link.snapshots.value = now
        runCurrent()
    }

    /** A turn taken after another seat's card, which then ends the game. */
    private fun TestScope.playAGame() {
        val link = WrittenLink()
        follow(link)
        listOf(shown("7H"), shown("7H 8H", mine = true), shown("7H 8H 9H", over = true)).forEach { show(link, it) }
    }

    private fun TestScope.wait(seconds: Int) {
        advanceTimeBy(seconds.seconds)
        runCurrent()
    }

    @Test
    fun everyCueIsHeardAndAllButCardsMovingAreFelt() = runTest {
        playAGame()

        assertEquals(listOf(Cue.CARD_MOVED, Cue.YOUR_TURN, Cue.GAME_OVER), cues.heard)
        assertEquals(listOf(Cue.YOUR_TURN, Cue.GAME_OVER), cues.felt)
    }

    @Test
    fun withSoundOffNothingIsHeard() = runTest {
        settings = CueSettings(sound = false)
        playAGame()

        assertEquals(listOf(0, 2), listOf(cues.heard.size, cues.felt.size))
    }

    @Test
    fun withVibrationOffNothingIsFelt() = runTest {
        settings = CueSettings(vibration = false)
        playAGame()

        assertEquals(listOf(3, 0), listOf(cues.heard.size, cues.felt.size))
    }

    @Test
    fun aPhoneEveryonePlaysAroundTellsNobodyItIsTheirTurn() = runTest {
        settings = CueSettings(reminder = 20.seconds)
        val first = WrittenLink()
        follow(first, WrittenLink())

        show(first, shown(mine = true))
        show(first, shown("7H", mine = true))
        wait(60)

        assertEquals(listOf(Cue.CARD_MOVED), cues.heard)
    }

    @Test
    fun aCardThatGivesASeatItsTurnIsStillHeardOnAPhoneEveryonePlaysAround() = runTest {
        val first = WrittenLink()
        follow(first, WrittenLink())

        show(first, shown("7H", mine = true))

        assertEquals(listOf(Cue.CARD_MOVED), cues.heard)
    }

    @Test
    fun aTurnIsNotToldAgainWhenTheLineIsBackOrTheScreenIsRebuilt() = runTest {
        val link = WrittenLink(shown(mine = true))
        follow(link)

        games.value = emptyList()
        runCurrent()
        games.value = listOf(link)
        runCurrent()
        assertEquals(listOf(Cue.YOUR_TURN), cues.heard)

        follow(link)
        assertEquals(listOf(Cue.YOUR_TURN), cues.heard)
    }

    @Test
    fun aGameThatEndedWhileTheLineWasDownIsHeardToHaveOnceItIsBack() = runTest {
        val link = WrittenLink()
        follow(link)

        games.value = emptyList()
        runCurrent()
        show(link, shown("7H", over = true))
        games.value = listOf(link)
        runCurrent()

        assertEquals(listOf(Cue.GAME_OVER), cues.heard)
    }

    @Test
    fun theNextGameIsFollowedInPlaceOfTheLast() = runTest {
        val last = WrittenLink()
        follow(last)

        games.value = emptyList()
        runCurrent()
        show(last, shown(mine = true))
        assertEquals(emptyList<Cue>(), cues.heard)

        games.value = listOf(WrittenLink(shown(mine = true)))
        runCurrent()
        assertEquals(listOf(Cue.YOUR_TURN), cues.heard)
    }

    @Test
    fun aSeatKeptWaitingOnIsRemindedOnceAnIntervalUntilItMoves() = runTest {
        settings = CueSettings(reminder = 20.seconds)
        val link = WrittenLink(shown(mine = true))
        follow(link)

        wait(19)
        assertEquals(1, cues.heard.size)
        wait(1)
        assertEquals(2, cues.heard.size)
        wait(20)
        assertEquals(List(3) { Cue.YOUR_TURN }, cues.felt)

        show(link, shown())
        wait(100)
        assertEquals(3, cues.heard.size)
    }

    @Test
    fun anotherSeatsMoveDoesNotPutAReminderOffAndAnotherTurnOfItsOwnDoes() = runTest {
        settings = CueSettings(reminder = 20.seconds)
        val link = WrittenLink(shown(mine = true, offeredSince = 1))
        follow(link)

        wait(15)
        show(link, shown("7H", mine = true, offeredSince = 1))
        wait(5)
        assertEquals(2, cues.felt.size)

        wait(15)
        show(link, shown("7H 8H", mine = true, offeredSince = 2))
        wait(15)
        assertEquals(2, cues.felt.size)
        wait(5)
        assertEquals(3, cues.felt.size)
    }

    @Test
    fun nobodyIsRemindedWhereEverySeatMayActAtOnceUntilOneIsWaitedOn() = runTest {
        settings = CueSettings(reminder = 20.seconds)
        val link = WrittenLink(shown(mine = true, bothMayAct = true))
        follow(link)

        wait(600)
        assertEquals(emptyList<Cue>(), cues.heard)

        show(link, shown(mine = true))
        wait(20)
        assertEquals(List(2) { Cue.YOUR_TURN }, cues.heard)
    }

    @Test
    fun nobodyIsRemindedUnlessTheyAskedToBe() = runTest {
        follow(WrittenLink(shown(mine = true)))

        wait(600)

        assertEquals(listOf(Cue.YOUR_TURN), cues.heard)
    }
}
