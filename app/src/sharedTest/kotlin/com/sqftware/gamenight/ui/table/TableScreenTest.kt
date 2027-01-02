package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.back
import com.sqftware.gamenight.closeOverAll
import com.sqftware.gamenight.inDialog
import com.sqftware.gamenight.makeByTouch
import com.sqftware.gamenight.openAtTable
import com.sqftware.gamenight.pixels
import com.sqftware.gamenight.platform.Goal
import com.sqftware.gamenight.platform.LastMove
import com.sqftware.gamenight.platform.Prize
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.Standing
import com.sqftware.gamenight.platform.Tally
import com.sqftware.gamenight.platform.TestStore
import com.sqftware.gamenight.settle
import com.sqftware.gamenight.shoot
import com.sqftware.gamenight.shows
import com.sqftware.gamenight.type
import com.sqftware.gamenight.stillTable
import com.sqftware.gamenight.table.LetterTile
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tiebreaker
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.placedByLowest
import com.sqftware.gamenight.table.wonBy
import com.sqftware.gamenight.ui.NightScores
import com.sqftware.gamenight.ui.theme.GameNightTheme
import kotlin.time.AbstractLongTimeSource
import kotlin.time.DurationUnit
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** What a table lets its player do about the game itself, which depends on whose game it is to run. */
@RunWith(AndroidJUnit4::class)
class TableScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val bea = Seat(1)
    private val players = listOf(Player(ann, "Ann"), Player(bea, "Bea"))
    private val done = mutableListOf<String>()

    private val onePhone = Role.OnePhone(onPlayAgain = { done += "again" }, onPause = { done += "pause" }, onEnd = { done += "end" })
    private val host = Role.Host(onInvite = { done += "invite" }, onPlayAgain = { done += "again" }, onPause = { done += "pause" }, onEnd = { done += "end" }, onVote = { done += "vote" }, onGoOn = { done += "go on" })
    private val guest = Role.Guest("Ann", onLeave = { done += "leave" })

    private fun show(role: Role, over: Boolean, ending: Outcome = wonBy(setOf(bea))!!, scores: @Composable () -> Unit = {}) {
        val link = stillTable(if (role is Role.Guest) bea else ann, players.map { it.seat }, ending.takeIf { over })

        compose.setContent {
            GameNightTheme {
                TableScreen(players, listOf(link), role, scores = scores)
            }
        }

        if (over) {
            awaitTheResult()
        }
    }

    /** Lets the moment pass that the last play of a game is shown for. */
    private fun awaitTheResult() = compose.mainClock.advanceTimeBy(1_500)

    @Test
    fun theLastPlayIsShownForAMomentBeforeTheResultCoversIt() {
        val link = WrittenLink(ann, HandTable(2).view(hand = "3C"))
        compose.setContent { GameNightTheme { TableScreen(players, listOf(link), host) } }

        link.snapshots.value = link.snapshots.value.copy(version = 1, outcome = wonBy(setOf(ann)))
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("Game over").assertDoesNotExist()

        awaitTheResult()
        compose.onNodeWithText("Game over").assertExists()
    }

    /** Ann's link, as [written], on a device that shows her the last move again by the time of the test. */
    private fun replaying(written: WrittenLink) = object : SeatLink by written {
        override val lastMove = LastMove(object : AbstractLongTimeSource(DurationUnit.MILLISECONDS) {
            override fun read() = compose.mainClock.currentTime
        })
        override val onTable = lastMove.over(ann, written.snapshots)
    }

    @Test
    fun theLastMoveIsSeenAgainUntilItIsOverOrTouched() {
        val table = HandTable(2)
        val written = WrittenLink(ann, table.view(hand = "3C 6D", pile = "9C"))
        val link = replaying(written)
        val replay = compose.onNodeWithContentDescription("Replay")
        val sign = compose.onNodeWithText("Replay")
        fun hand() = compose.onAllNodesWithContentDescription("six of diamonds")

        written.snapshots.value = written.snapshots.value.copy(replaysFrom = 0)
        compose.setContent { GameNightTheme { TableScreen(players, listOf(link), host) } }
        replay.assertIsNotEnabled()

        written.snapshots.value = written.snapshots.value.copy(version = 1, view = table.view(hand = "3C", pile = "9C 5H"), moves = listOf(table.play(0)))
        compose.waitForIdle()
        hand().assertCountEquals(0)
        compose.shoot("replay-offered")

        compose.mainClock.autoAdvance = false
        replay.performClick()
        compose.mainClock.advanceTimeBy(300)
        hand().assertCountEquals(1)
        sign.assertExists()
        compose.shoot("replay")
        compose.mainClock.advanceTimeBy(900)
        hand().assertCountEquals(0)
        sign.assertDoesNotExist()

        replay.performClick()
        compose.mainClock.advanceTimeBy(300)
        compose.onNode(SemanticsMatcher("ends it") { it.config.getOrNull(SemanticsActions.OnClick)?.label == "End the replay" }).performClick()
        compose.mainClock.advanceTimeBy(100)
        sign.assertDoesNotExist()
        assertEquals(emptyList<Move>(), written.played)
    }

    @Test
    fun whatAPlayerHasArrangedAndTypedIsAsItWasOnceTheLastMoveIsOver() {
        fun view(letters: String) = TableView(listOf(PileView(PileId("rack", ann), "Rack", PileLayout.SPREAD, letters.map { LetterTile(it, 1) }, kind = PieceKind.LETTER_TILE)), hasKeyboard = true)
        val written = WrittenLink(ann, view("ABC"))
        val orders = HandOrders(TestStore())

        written.snapshots.value = written.snapshots.value.copy(replaysFrom = 0, moves = listOf(Move.Write("Use this word", least = 2, most = 24)))
        compose.setContent { GameNightTheme { TableScreen(players, listOf(replaying(written)), host, orders = orders) } }
        compose.waitForIdle()
        written.snapshots.value = written.snapshots.value.copy(version = 1, view = view("ABD"))
        compose.waitForIdle()
        val arranged = orders.racks[ann].reversed()
        orders.racks[ann] = arranged
        compose.settle()
        compose.type("I")

        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Replay").performClick()
        compose.mainClock.advanceTimeBy(300)
        compose.onNodeWithText("Replay").assertExists()
        compose.mainClock.advanceTimeBy(900)
        compose.onNodeWithText("Replay").assertDoesNotExist()
        assertEquals(arranged, orders.racks[ann])
        compose.onNodeWithTag(TYPED_TAG).assertTextEquals("I")
    }

    @Test
    fun aGameThatIsNotReplayedHasNoMarkForIt() {
        show(host, over = false)

        compose.onNodeWithContentDescription("Replay").assertDoesNotExist()
    }

    @Test
    fun aFinishedGameSaysWhoPlacedWhere() {
        show(onePhone, over = true)

        compose.onNodeWithText("1st Bea").assertExists()
        compose.onNodeWithText("2nd Ann").assertExists()
    }

    @Test
    fun aPlaceWonOnATiebreakerSaysWhichOne() {
        show(onePhone, over = true, ending = placedByHighest(2, Tiebreaker("fewer moves") { if (it == bea) 1 else 0 }) { 0 })

        compose.onNodeWithText("Tiebreaker: fewer moves").assertExists()
    }

    @Test
    fun aSharedPlaceSaysItIsATie() {
        show(onePhone, over = true, ending = wonBy(setOf(ann, bea))!!)

        compose.onNodeWithText("Tied for 1st Ann, Bea").assertExists()
    }

    @Test
    fun theResultSaysWhoHasWonTheNight() {
        show(guest, over = true) { NightScores(Goal(target = 20), listOf(Standing("Bea", Tally(), score = 21, gained = 5), Standing("Ann", Tally(), score = 15))) }

        compose.onNodeWithText("Bea wins the night!").assertExists()
        compose.shoot("night-won")
    }

    @Test
    fun aMillionDollarsFitInTheScoresOfANight() {
        show(guest, over = true) { NightScores(Goal(Prize.MONEY, target = 1_000_000), listOf(Standing("Bea", Tally(), score = 1_120_000, gained = 1_000_000), Standing("Ann", Tally(), score = 112_000, gained = 32_000))) }

        compose.onNodeWithText("First to $1M").assertExists()
        compose.onNodeWithText("+$1,000,000").assertExists()
        compose.shoot("night-money-won")
    }

    @Test
    fun theResultCanBePutAsideToSeeTheTable() {
        show(onePhone, over = true)

        compose.onNodeWithText("See the table").performClick()
        compose.onNodeWithText("Game over").assertDoesNotExist()

        compose.onNodeWithText("Show the result").performClick()
        compose.onNodeWithText("Game over").assertExists()

        compose.onNodeWithText("See the table").performClick()
        compose.back()
        compose.onNodeWithText("Game over").assertExists()
    }

    @Test
    fun theResultIsBroughtBackByOneButtonOnAPhoneWithEverySeat() {
        val won = wonBy(setOf(ann))
        val links = listOf(ann, bea).map { stillTable(it, players.map { player -> player.seat }, won) }
        compose.setContent { GameNightTheme { TableScreen(players, links, onePhone) } }
        awaitTheResult()

        compose.onNodeWithText("See the table").performClick()
        compose.onNodeWithText("Show the result").performClick()
        compose.onNodeWithText("Game over").assertExists()
    }

    @Test
    fun aFinishedGameSaysWhatTheGameSaidOfItsEnd() {
        val link = stillTable(bea, players.map { it.seat }, wonBy(setOf(bea)), Notice("is left holding cards", ann))

        compose.setContent {
            GameNightTheme {
                TableScreen(players, listOf(link), guest)
            }
        }

        awaitTheResult()

        // Once on the table, as it was said, and once over the places it explains
        compose.onAllNodesWithText("Ann is left holding cards").assertCountEquals(2)
    }

    @Test
    fun whatTheGameHasSaidCanBeReadAgainOnceThereIsMoreThanItSaysNowButNotInARace() {
        val (passes, leads) = listOf(Notice("passes", bea), Notice("leads hearts", ann))
        val link = WrittenLink(ann, HandTable(2).view(hand = "3C", notice = passes))
        var told by mutableStateOf(listOf(passes))

        fun assertOpens(touched: SemanticsNodeInteraction) {
            touched.performClick()
            compose.onNodeWithText("Ann leads hearts").assertIsDisplayed()

            compose.closeOverAll()
            compose.onNodeWithText("Ann leads hearts").assertDoesNotExist()
        }

        compose.setContent { GameNightTheme { TableScreen(players, listOf(link), host, told = told) } }
        compose.onNodeWithText("Bea passes").assertHasNoClickAction()

        told = listOf(passes, leads)
        assertOpens(compose.onNodeWithText("Bea passes"))

        told = listOf(leads)
        link.snapshots.value = link.snapshots.value.run { copy(version = 1, view = view.copy(notice = null)) }
        assertOpens(compose.onNodeWithContentDescription("What happened"))

        fun race(move: Move) {
            link.snapshots.value = link.snapshots.value.copy(moves = listOf(move), promptedSince = listOf(1))
        }

        race(HandTable(2).take)
        compose.onNodeWithContentDescription("What happened").assertDoesNotExist()
        race(Move.Say("BS on fives"))
        compose.onNodeWithContentDescription("What happened").assertIsDisplayed()
    }

    @Test
    fun aPickOutlastsAnotherSeatsMoveButNotAChangeInWhatItsOwnSeatMayDo() {
        val table = HandTable(players = 2)
        val moves = listOf(table.play(1), table.play(2), table.play(1, 2))
        val link = WrittenLink(ann, table.view(hand = "3C 7H 7S"), moves)
        val picked = compose.onNodeWithTag(pieceTag(table.hand(), 1), useUnmergedTree = true)

        compose.setContent {
            GameNightTheme {
                TableScreen(players, listOf(link), host)
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        picked.performClick()

        // Bea plays, which changes the table and nothing Ann may do
        link.snapshots.value = Snapshot(version = 1, table.view(hand = "3C 7H 7S", pile = "9C 5H"), moves, offeredSince = 0, toAct = setOf(ann), outcome = null)
        picked.assertIsOn()

        // For a moment Ann may not play what she picked. She picked before seeing what she may do now, so the pick is not kept for her
        link.snapshots.value = link.snapshots.value.copy(version = 2, moves = listOf(table.play(2)), offeredSince = 2)
        picked.assertHasNoClickAction()
        link.snapshots.value = link.snapshots.value.copy(version = 3, moves = moves, offeredSince = 3)
        picked.assertHasNoClickAction()
        compose.mainClock.advanceTimeBy(1_000)
        picked.assertIsOff()
    }

    /** As when Ann calls BS in her own turn, and the cards are turned over. */
    @Test
    fun aPickOutlastsAMomentOfItsSeatsTurnWithNothingToDoButNotALostLine() {
        val table = HandTable(players = 2)
        val call = Move.Say("BS on 6s")
        val link = WrittenLink(ann, table.view(hand = "3C 7H 7S"), listOf(table.play(1), call))
        val picked = compose.onNodeWithTag(pieceTag(table.hand(), 1), useUnmergedTree = true)
        val play = compose.onNodeWithTag(buttonTag(table.play(1)))
        var returning by mutableStateOf(false)

        compose.setContent {
            GameNightTheme {
                TableScreen(players, listOf(link), Role.Guest("Bea", returning, onLeave = {}))
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        picked.performClick()
        compose.onNodeWithText(call.word).performClick()

        link.snapshots.value = link.snapshots.value.copy(version = 1, moves = emptyList(), offeredSince = 1)
        picked.assertIsOn()

        // She has yet to see what came of it
        link.snapshots.value = link.snapshots.value.copy(version = 2, moves = listOf(table.play(1)), offeredSince = 2)
        picked.assertIsOn()
        play.assertIsNotEnabled()
        compose.mainClock.advanceTimeBy(1_000)
        play.assertIsEnabled()

        returning = true
        compose.waitForIdle()
        returning = false
        compose.mainClock.advanceTimeBy(1_000)
        picked.assertIsOff()
    }

    /** Which of the first four cards in the hand at [table] are marked as new. */
    private fun tinted(table: HandTable) = (0..3).filter { position ->
        val card = compose.onNodeWithTag(pieceTag(table.hand(), position), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

        compose.pixels()[(card.left + card.width * 0.08f).toInt(), card.center.y.toInt()].run { blue < red * 0.8f }
    }

    @Test
    fun aCardThatComesIsTintedAgainAsTheLastMoveIs() {
        val table = HandTable(players = 2)
        val written = WrittenLink(ann, table.view(hand = "2C 5C 9C JC"))
        written.snapshots.value = written.snapshots.value.copy(replaysFrom = 0)
        compose.setContent { GameNightTheme { TableScreen(players, listOf(replaying(written)), host) } }
        compose.settle()

        written.snapshots.value = written.snapshots.value.copy(version = 1, view = table.view(hand = "2C 5C 7D 9C JC"))
        compose.settle()
        compose.mainClock.advanceTimeBy(FRESH_MILLIS)
        compose.settle()
        assertEquals("seen for a while", emptyList<Int>(), tinted(table))

        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Replay").performClick()
        compose.mainClock.advanceTimeBy(500)
        assertEquals("before it comes again", emptyList<Int>(), tinted(table))
        compose.mainClock.advanceTimeBy(1_500)
        assertEquals("as it has come again", listOf(2), tinted(table))
        compose.mainClock.advanceTimeBy(FRESH_MILLIS)
        assertEquals("seen for a while again", emptyList<Int>(), tinted(table))
    }

    @Test
    fun aCardThatCameWhileThePhoneWasElsewhereIsTintedUntilItsPlayerMovesOrHasSeenItForAWhile() {
        val table = HandTable(players = 2)
        val link = WrittenLink(ann, table.view(hand = "2C 5C 9C"), listOf(Move.Say("Pass")))
        val orders = HandOrders(TestStore())
        var links by mutableStateOf(listOf(link))

        compose.setContent { GameNightTheme { TableScreen(players, links, onePhone, orders = orders) } }
        compose.settle()
        links = listOf(WrittenLink(bea, HandTable(players = 2, me = bea).view(hand = "KD")))
        compose.settle()
        link.snapshots.value = link.snapshots.value.copy(version = 1, view = table.view(hand = "2C 5C 7D 9C"))
        links = listOf(link)
        compose.settle()
        assertEquals(listOf(2), tinted(table))

        compose.onNodeWithText("Pass").performClick()
        link.snapshots.value = link.snapshots.value.copy(version = 2, view = table.view(hand = "2C 5C 7D 9C", pile = "KC"))
        compose.settle()
        assertEquals(emptyList<Int>(), tinted(table))

        link.snapshots.value = link.snapshots.value.copy(version = 3, view = table.view(hand = "2C 3C 5C 7D 9C", pile = "KC"))
        compose.settle()
        assertEquals(listOf(1), tinted(table))
        compose.mainClock.advanceTimeBy(FRESH_MILLIS)
        compose.settle()
        assertEquals(emptyList<Int>(), tinted(table))
    }

    @Test
    fun aNewButtonCanBeTouchedAtOnceOnlyOnATableThatHoldsNoTaps() {
        val (collect, swap) = listOf(Move.Say("Collect"), Move.Say("Swap hats"))
        val quick = HandTable(players = 2).view(hand = "3C").copy(holdsTaps = false)
        val link = WrittenLink(ann, quick)
        compose.setContent { GameNightTheme { TableScreen(players, listOf(link), host) } }

        link.snapshots.value = link.snapshots.value.copy(version = 1, moves = listOf(collect), offeredSince = 1)
        compose.onNodeWithText("Collect").assertIsEnabled()

        link.snapshots.value = link.snapshots.value.copy(version = 2, view = quick.copy(holdsTaps = true), moves = listOf(swap), offeredSince = 2)
        compose.onNodeWithText("Swap hats").assertIsNotEnabled()
        compose.settle()
        compose.onNodeWithText("Swap hats").assertIsEnabled()
    }

    @Test
    fun aPickThatWasPlayedIsGoneByTheFirstFrameOfTheNextTable() {
        val table = HandTable(players = 2)
        val quick = table.view(hand = "3C 7H").copy(holdsTaps = false)
        val (theirs, own) = listOf(table.play(1, to = table.burned).copy(word = "Throw theirs"), table.play(1).copy(word = "Throw"))
        val link = WrittenLink(ann, quick, listOf(theirs))
        compose.setContent { GameNightTheme { TableScreen(players, listOf(link), host) } }
        compose.makeByTouch(theirs)

        compose.mainClock.autoAdvance = false
        link.snapshots.value = link.snapshots.value.copy(version = 1, view = quick.copy(notice = Notice("now picks their own die", ann)), moves = listOf(own), offeredSince = 1)
        val shown = List(5) {
            compose.mainClock.advanceTimeByFrame()
            compose.shows("Throw")
        }

        compose.onNodeWithText("Throw theirs").assertDoesNotExist()
        assertEquals(List(5) { false }, shown)
    }

    @Test
    fun aPieceOfAPileThatPlaysAtATouchGoesWithNoButtonToPress() {
        val table = HandTable(players = 2)
        val view = table.view(hand = "3C 7H").run { copy(piles = piles.map { if (it.id == table.hand()) it.copy(playsAtTouch = true) else it }) }
        val throws = listOf(table.play(0), table.play(1)).map { it.copy(word = "Throw") }
        val link = WrittenLink(ann, view, throws)
        compose.setContent { GameNightTheme { TableScreen(players, listOf(link), host) } }
        compose.settle()

        compose.onNodeWithTag(pieceTag(table.hand(), 1), useUnmergedTree = true).performClick()
        assertEquals(listOf(throws[1]), link.played)
    }

    @Test
    fun everyPlaceIsGivenAsPeopleSayIt() {
        show(onePhone, over = true, ending = placedByHighest(9) { it.index })

        compose.onNodeWithText("8th Bea").assertExists()
        compose.onNodeWithText("9th Ann").assertExists()
    }

    @Test
    fun aFullTablesResultScrollsOverWhatToDoNextOnAPhoneHeldSideways() {
        val four = List(4) { Player(Seat(it), "Player ${it + 1}") }
        val link = stillTable(bea, four.map { it.seat }, placedByLowest(4) { it.index })

        compose.setContent {
            GameNightTheme {
                DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(640.dp, 340.dp))) {
                    TableScreen(four, listOf(link), guest)
                }
            }
        }

        awaitTheResult()

        compose.onNodeWithText("Leave").assertIsDisplayed()
        compose.onNodeWithText("4th Player 4").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun onOnePhoneAFinishedGameIsDealtAgainOrLeft() {
        show(onePhone, over = true)

        compose.onNodeWithText("Play again").performClick()
        compose.onNodeWithText("Done").performClick()

        assertEquals(listOf("again", "end"), done)
    }

    @Test
    fun aHostDealsAgainOrGoesBackToTheLobby() {
        show(host, over = true)

        compose.onNodeWithText("Play again").performClick()
        compose.onNodeWithText("Back to the lobby").performClick()

        assertEquals(listOf("again", "end"), done)
    }

    @Test
    fun backFromAHostsFinishedGameKeepsTheTableAndGoesToItsLobby() {
        show(host, over = true)

        compose.back()

        assertEquals(listOf("end"), done)
    }

    @Test
    fun theMenuHasAWayOutOfTheGame() {
        show(host, over = false)

        compose.openAtTable("Pause or end game")

        compose.onNodeWithText("Pause or end this game?").assertExists()
    }

    @Test
    fun whoeverRunsAGameUnderWayPausesRestartsOrEndsIt() {
        show(host, over = false)

        compose.back()
        compose.onNodeWithText("Only a paused game can be resumed.").assertExists()
        compose.onNodeWithText("Keep playing").performClick()
        assertEquals(emptyList<String>(), done)

        compose.back()
        compose.onNodeWithText("Pause game").performClick()
        compose.onNodeWithText("Pause or end this game?").assertDoesNotExist()
        assertEquals(listOf("pause"), done)

        compose.back()
        compose.onNodeWithText("Restart game").performClick()
        compose.onNodeWithText("Pause or end this game?").assertDoesNotExist()
        assertEquals(listOf("pause", "again"), done)

        compose.back()
        compose.onNodeWithText("End game").performClick()
        assertEquals(listOf("pause", "again", "end"), done)
    }

    @Test
    fun theWaysOutOfAGameAreStackedFromTheOneThatGoesOnToTheOneThatEndsIt() {
        show(host, over = false)
        compose.back()

        val buttons = listOf("Keep playing", "Pause game", "Restart game", "End game").map { compose.onNodeWithText(it).fetchSemanticsNode().boundsInRoot }

        assertEquals(buttons.sortedBy { it.top }, buttons)
        assertEquals(1, buttons.distinctBy { it.left to it.right }.size)
    }

    @Test
    fun aGuestCannotDealAndWaitsForTheHost() {
        show(guest, over = true)

        compose.onNodeWithText("Waiting for Ann to start").assertExists()
        compose.onNodeWithText("Play again").assertDoesNotExist()
        compose.onNodeWithText("Back to the lobby").assertDoesNotExist()
    }

    @Test
    fun aGuestLeavingAGameUnderWayIsToldItsSeatIsKeptAndHowToComeBack() {
        show(guest, over = false)

        compose.back()
        compose.onNodeWithText("Leave Ann's table?").assertExists()
        compose.onNodeWithText("Your seat is kept until this game ends. To come back, join this table again.").assertExists()
        compose.onNodeWithText("Keep playing").performClick()
        assertEquals(emptyList<String>(), done)

        compose.back()
        compose.onNodeWithText("Leave").performClick()

        assertEquals(listOf("leave"), done)
    }

    @Test
    fun aGuestLeavingAFinishedGameIsAskedButLosesNoGame() {
        show(guest, over = true)

        compose.onNodeWithText("Leave").performClick()
        compose.onNodeWithText("Leave Ann's table?").assertExists()
        compose.onNodeWithText("Your seat is kept", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Stay").performClick()
        assertEquals(emptyList<String>(), done)

        compose.back()
        compose.inDialog("Leave").performClick()

        assertEquals(listOf("leave"), done)
    }
}
