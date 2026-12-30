package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.then
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.R
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.layout
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Direction
import com.sqftware.gamenight.table.EarlyEnd
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.SideScore
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.ui.theme.GameNightTheme
import com.sqftware.gamenight.ui.theme.insideRail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GameTableTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val bea = Seat(1)
    private val gone = PileId("gone")
    private val readOut = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
    private val played = mutableListOf<Pair<Seat, Move>>()

    private fun deck(seat: Seat) = PileId("deck", seat)

    private fun shown(seat: Seat) = PileId("shown", seat)

    private fun turn(seat: Seat) = Move.Flip(deck(seat), shown(seat))

    private fun view(notice: Notice? = null) = TableView(
        listOf(
            PileView(deck(ann), "Deck", PileLayout.STACK, listOf(null, null, null)),
            PileView(shown(ann), "Played", PileLayout.ROW, listOf(Card(Rank.SEVEN, Suit.HEARTS), Card(Rank.KING, Suit.SPADES))),
            PileView(deck(bea), "Deck", PileLayout.STACK, listOf(null)),
            PileView(shown(bea), "Played", PileLayout.ROW, emptyList()),
            PileView(gone, "Out of play", PileLayout.ASIDE, listOf(null, null)),
        ),
        notice,
    )

    private fun show(view: TableView = view(), here: Set<Seat> = setOf(ann), moves: Map<Seat, List<Move>> = emptyMap()) {
        val seats = listOf(ann to "Ann", bea to "Bea").map { (seat, name) -> SeatUi(seat, name, toAct = seat in moves, here = seat in here) }

        compose.setContent {
            GameNightTheme {
                GameTable(TableUi(view, seats, moves), onMove = { seat, move -> played += seat to move })
            }
        }
    }

    @Test
    fun aPileSaysWhatItHoldsAndShowsOnlyTheFacesInItsView() {
        show()

        compose.onNodeWithContentDescription("Ann: Deck, 3 cards").assertExists()
        compose.onNodeWithContentDescription("Bea: Deck, 1 card").assertExists()
        compose.onNodeWithContentDescription("seven of hearts").assertExists()
        compose.onNodeWithContentDescription("king of spades").assertExists()
        // A deck is drawn as one back however many cards it holds
        compose.onNodeWithTag(pieceTag(deck(ann), 2), useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(pieceTag(deck(ann), 1), useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun aPileNothingIsPickedFromIsReadOutAsOneThingWithTheFacesItShows() {
        show()

        compose.onNodeWithTag(pileTag(deck(ann))).assertContentDescriptionEquals("Ann: Deck, 3 cards")
        compose.onNodeWithTag(pileTag(shown(ann))).assertContentDescriptionEquals("Ann: Played, 2 cards", "seven of hearts", "king of spades")
        compose.onNodeWithTag(pieceTag(shown(ann), 0)).assertDoesNotExist()
    }

    @Test
    fun whatIsCheeredMovesNothingHoweverLongItIs() {
        val middle = PileView(PileId("middle"), "Middle", PileLayout.STACK, listOf(null))
        var notice by mutableStateOf<Notice?>(null)
        compose.show {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 640.dp))) {
                GameTable(TableUi(view(notice).run { copy(piles = piles + middle) }, listOf(SeatUi(ann, "Ann", toAct = false, here = true), SeatUi(bea, "Maximiliana", toAct = false, here = false)), emptyMap()), onMove = { _, _ -> })
            }
        }
        fun lies() = compose.onNodeWithTag(pileTag(middle.id)).fetchSemanticsNode().boundsInRoot
        val before = lies()

        for (text in listOf("cheers", "is out of cards!", "is out of every card she had")) {
            notice = Notice(text, bea, Sound.CHEER)
            assertEquals(text, before, lies())
        }
    }

    @Test
    fun aPartnerIsCalledOne() {
        show(view().copy(partners = setOf(bea)))

        compose.onNodeWithText("Partner").assertExists()
    }

    @Test
    fun bothSidesScoresAreShownThisSeatsOwnFirst() {
        val middle = PileView(PileId("middle"), "Middle", PileLayout.STACK, emptyList())
        show(view().run { copy(piles = piles + middle, scores = listOf(SideScore(setOf(bea), 7), SideScore(setOf(ann), 4))) })

        fun left(words: String) = compose.onNodeWithText(words).fetchSemanticsNode().boundsInRoot.left
        assertTrue(left("Us 4") < left("Them 7"))
    }

    @Test
    fun whatMarksAPileLiesOnItAndIsNotInTheWayOfATouch() {
        val marked = view().run { copy(piles = piles.map { if (it.id == deck(ann)) it.copy(chips = listOf(1, 5)) else it }) }
        show(marked, moves = mapOf(ann to listOf(turn(ann))))

        fun chips(id: PileId) = compose.onNodeWithTag(chipsTag(id), useUnmergedTree = true)
        chips(deck(bea)).assertDoesNotExist()
        chips(deck(ann)).performTouchInput { click(topCenter) }

        assertEquals(listOf(ann to turn(ann)), played)
    }

    @Test
    fun aPileBesideAnotherLiesSidewaysAndIsTouchedThereAndLeavesTheOtherInTheMiddle() {
        val deck = PileId("deck")
        fun beside(direction: Direction, vararg cards: Card) = PileView(PileId("$direction"), "", PileLayout.ROW, cards.toList(), PilePlace.Around(deck, direction))
        val (left, right) = listOf(beside(Direction.LEFT), beside(Direction.RIGHT, *List(13) { Card(Rank.SEVEN, Suit.HEARTS) }.toTypedArray()))
        val take = Move.Take(right.id, left.id)
        show(TableView(listOf(PileView(deck, "Deck", PileLayout.STACK, listOf(null)), left, right)), moves = mapOf(ann to listOf(take)))

        fun bounds(id: PileId) = compose.onNodeWithTag(pileTag(id)).fetchSemanticsNode().boundsInRoot
        val (atLeft, inMiddle, atRight) = listOf(left.id, deck, right.id).map(::bounds)
        assertTrue("$atLeft $inMiddle $atRight", atLeft.right < inMiddle.left && inMiddle.right < atRight.left)
        assertEquals(inMiddle.width, atLeft.height, 1f)
        assertEquals(inMiddle.height, atLeft.width, 1f)
        assertEquals(inMiddle.width, atRight.height, 1f)
        assertEquals(compose.onRoot().fetchSemanticsNode().boundsInRoot.center.x, inMiddle.center.x, 1f)

        compose.onRoot().performTouchInput { click(atRight.centerRight - Offset(2f, 0f)) }
        assertEquals(listOf(ann to take), played)
    }

    @Test
    fun aSeatThatCanOnlyTurnACardHasAControlForIt() {
        show(moves = mapOf(ann to listOf(turn(ann))))

        compose.onNodeWithText("Turn a card").performClick()

        assertEquals(listOf(ann to turn(ann)), played)
    }

    @Test
    fun resignLiesBeforeTheOtherButtonsAndStaysThereAsTheyGo() {
        val resign = EarlyEnd.RESIGNING.ask
        val seats = listOf(ann to "Ann", bea to "Bea").map { (seat, name) -> SeatUi(seat, name, toAct = seat == ann, here = seat == ann) }
        var moves by mutableStateOf(listOf(turn(ann), resign))
        compose.setContent { GameNightTheme { GameTable(TableUi(view(), seats, mapOf(ann to moves)), onMove = { _, _ -> }) } }
        fun left(words: String) = compose.onNodeWithText(words).fetchSemanticsNode().boundsInRoot.left
        val before = left("Resign")

        assertTrue(before < left("Turn a card"))

        moves = listOf(resign)
        compose.onNodeWithText("Turn a card").assertDoesNotExist()
        assertEquals(before, left("Resign"), 1f)
    }

    @Test
    fun theControlThatTurnsACardReadsAsTheGameHasIt() {
        val lay = turn(ann).copy(word = "Lay face down")
        show(moves = mapOf(ann to listOf(lay)))

        compose.onNodeWithText("Turn a card").assertDoesNotExist()
        compose.onNodeWithText("Lay face down").performClick()

        assertEquals(listOf(ann to lay), played)
    }

    @Test
    fun onAPhoneEveryonePlaysAroundACardIsTurnedOnlyByTouchingItsDeck() {
        show(here = setOf(ann, bea), moves = mapOf(ann to listOf(turn(ann)), bea to listOf(turn(bea))))

        compose.onNodeWithText("Turn a card").assertDoesNotExist()
    }

    @Test
    fun whatTheGameSaysAndWhoseTurnItIsAreReadOutAsTheyChange() {
        show(view(Notice("wins the round", bea)), moves = mapOf(bea to listOf(turn(bea))))

        for (said in listOf("Bea wins the round", "Waiting on Bea")) {
            compose.onNodeWithText(said).assert(readOut)
        }
    }

    @Test
    fun whatIsReadOutAsItChangesIsOnScreenEvenWithNothingToSay() {
        show()

        // Anything with no width is left out of what a screen reader is told of, and so is its next change
        val silent = compose.onAllNodes(readOut).fetchSemanticsNodes()
        assertEquals(2, silent.size)
        assertTrue(silent.all { it.size.width > 0 })
    }

    @Test
    fun aTurnThatOnlyAControlShowsIsReadOutToo() {
        show(moves = mapOf(ann to listOf(turn(ann))))

        compose.onNodeWithText("Your turn").assert(readOut)
    }

    @Test
    fun aSeatWithSeveralPilesToTurnACardOfIsToldTheirNamesWhereTheTableShowsThem() {
        val heap = PileId("heap")
        val fromEither = listOf(turn(ann), Move.Flip(heap, shown(ann)))
        val view = view().let { it.copy(piles = it.piles + PileView(heap, "Heap", PileLayout.STACK, listOf(null))) }
        val seats = listOf(SeatUi(ann, "Ann", toAct = true, here = true), SeatUi(bea, "Bea", toAct = false, here = false))
        var moves by mutableStateOf(fromEither)
        compose.setContent { GameNightTheme { GameTable(TableUi(view, seats, mapOf(ann to moves)), onMove = { _, _ -> }) } }

        compose.onNodeWithText("Tap Deck or Heap").assert(readOut)

        moves = fromEither + Move.Flip(shown(ann), heap)
        compose.onNodeWithText("Tap a pile").assert(readOut)
    }

    @Test
    fun touchingAPileASeatMayPlayFromMakesThatSeatsMove() {
        show(moves = mapOf(ann to listOf(turn(ann))))

        compose.onNodeWithTag(pileTag(deck(ann))).performClick()

        assertEquals(listOf(ann to turn(ann)), played)
    }

    @Test
    fun aPileWithNoMoveCannotBeTouched() {
        show(moves = mapOf(ann to listOf(turn(ann))))

        compose.onNodeWithTag(pileTag(deck(bea))).assertHasNoClickAction()
        compose.onNodeWithTag(pileTag(shown(ann))).assertHasNoClickAction()
    }

    @Test
    fun everySeatPlayedOnThisDeviceCanBeTouchedIncludingTheOneAcrossTheTable() {
        show(here = setOf(ann, bea), moves = mapOf(ann to listOf(turn(ann)), bea to listOf(turn(bea))))

        compose.onNodeWithTag(pileTag(deck(bea))).performClick()
        compose.onNodeWithTag(pileTag(deck(ann))).performClick()

        assertEquals(listOf(bea to turn(bea), ann to turn(ann)), played)
    }

    @Test
    fun aSeatTheGameIsWaitingOnIsMarked() {
        show(moves = mapOf(bea to listOf(turn(bea))))

        compose.onNodeWithContentDescription("Waiting on Bea").assertExists()
        compose.onNodeWithContentDescription("Waiting on Ann").assertDoesNotExist()
    }

    @Test
    fun aCardIsReadOutOnceByItsName() {
        show()

        compose.onNodeWithContentDescription("seven of hearts").assertExists()
        compose.onNodeWithText("7").assertDoesNotExist()
    }

    @Test
    fun aNoticeNamesTheSeatItIsAbout() {
        show(view(Notice("wins the round", bea)))

        compose.onNodeWithText("Bea wins the round").assertExists()
    }

    @Test
    fun cardsOutOfPlayAreOnlyCounted() {
        show()

        compose.onNodeWithText("Out of play: 2").assertExists()
    }

    /** A screen of 360 by 640, less its system bars. */
    private val smallPhone = DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 570.dp))

    /** A table of four with stacks in front of each seat, and one of five with rows. */
    private val fullTables = listOf(
        HandTable(4) to War.view(War.start(players = 4, Rules.DEFAULT, seed = 1), ann),
        HandTable(5).let { it to it.view(hand = "3C 7H 7S", others = { Holding(hand = 13, up = "KD 3S 8H") }) },
    )

    @Test
    fun nothingIsCutShortWithStacksAtAFullTableOnASmallPhone() = assertNothingIsCutShort(fullTables[0], fontScale = 1f)

    @Test
    fun nothingIsCutShortWithStacksAtAFullTableOnASmallPhoneInLargeText() = assertNothingIsCutShort(fullTables[0], fontScale = 2f)

    @Test
    fun nothingIsCutShortWithRowsAtAFullTableOnASmallPhone() = assertNothingIsCutShort(fullTables[1], fontScale = 1f)

    @Test
    fun nothingIsCutShortWithRowsAtAFullTableOnASmallPhoneInLargeText() = assertNothingIsCutShort(fullTables[1], fontScale = 2f)

    private fun assertNothingIsCutShort(full: Pair<HandTable, TableView>, fontScale: Float) {
        val (table, view) = full
        val seats = table.players.map { SeatUi(it.seat, it.name, toAct = it.seat == bea, here = it.seat == ann, away = it.seat == Seat(2)) }

        compose.setContent {
            GameNightTheme {
                DeviceConfigurationOverride(smallPhone then DeviceConfigurationOverride.FontScale(fontScale)) {
                    GameTable(TableUi(view, seats, emptyMap()), onMove = { _, _ -> })
                }
            }
        }

        val words = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("every other seat's cards are counted", words.count { it.said == "13" } >= seats.size - 1)
        assertEquals(emptyList<String>(), words.filter { it.isCutShort }.map { it.said })
    }

    @Test
    fun whatIsSaidOfEachSeatIsLargeAndBrokenOnlyBetweenFactsAtAFullTableOnASmallPhone() {
        val five = HandTable(5)
        val seats = five.players.map { SeatUi(it.seat, it.name, toAct = false, here = it.seat == ann) }
        var said by mutableStateOf(listOf("Score" to "1000"))
        compose.show {
            DeviceConfigurationOverride(smallPhone) {
                val facts = five.seats.flatMap { seat -> said.map { (label, value) -> Fact(label, value, setOf(seat)) } }

                GameTable(TableUi(five.view(hand = "3C").copy(facts = facts), seats, emptyMap()), onMove = { _, _ -> })
            }
        }

        fun assertSaid(lines: Int) {
            val far = compose.onAllNodes(hasText("Score", substring = true)).fetchSemanticsNodes().map { it.layout }.filter { it.layoutInput.style.textAlign == TextAlign.Center }
            val wide = with(compose.density) { far.map { (it.getLineRight(0) - it.getLineLeft(0)).toDp() } }

            assertEquals(seats.drop(1).map { lines }, far.map { it.lineCount })
            assertTrue("the first is $wide wide", wide.all { it > 60.dp })
        }

        assertSaid(lines = 1)
        said += listOf("Bid" to "25", "Won" to "20")
        assertSaid(lines = 2)
    }

    @Test
    fun theHandIsLargeEnoughToTouchAtAFullTableOnASmallPhoneWhateverStandsBesideTheName() = assertTheHandIsLargeEnough(fontScale = 1f)

    @Test
    fun theHandIsLargeEnoughToTouchAtAFullTableOnASmallPhoneInLargeTextWhateverStandsBesideTheName() = assertTheHandIsLargeEnough(fontScale = 1.3f)

    private fun assertTheHandIsLargeEnough(fontScale: Float) {
        val five = HandTable(5)
        val view = five.view(hand = "3C 7H 7S")
        val away = setOf(Seat(1), Seat(3))
        fun table(toAct: Set<Seat>, moves: List<Move> = emptyList(), holdup: Holdup? = null) =
            TableUi(view, five.players.map { SeatUi(it.seat, it.name, it.seat in toAct, here = it.seat == ann, it.seat in away) }, mapOf(ann to moves), holdup)

        val states = mapOf(
            "a hint" to table(toAct = away + Seat(2)),
            "a button" to table(toAct = setOf(ann), listOf(five.take)),
            "a hint and a button" to table(toAct = away + Seat(2), holdup = Holdup(words = null, "Back to the lobby", onWayOut = {})),
            "reconnecting" to table(toAct = setOf(ann), holdup = Holdup("Reconnecting…", "Leave", onWayOut = {})),
        )
        var shown by mutableStateOf(states.values.first())
        compose.setContent {
            GameNightTheme {
                DeviceConfigurationOverride(smallPhone then DeviceConfigurationOverride.FontScale(fontScale)) {
                    GameTable(shown, onMove = { _, _ -> }, menu = listOf(MenuItem(R.string.how_to_play) {}))
                }
            }
        }

        val widths = states.mapValues { (_, state) ->
            shown = state
            widthOf(five.hand())
        }
        assertTrue("a card in hand is, in dp, $widths", widths.values.all { it >= 48 })
    }

    @Test
    fun onceTheHandIsGoneTheCardsLeftAreLargeEnoughToTouchAtAFullTableOnASmallPhoneInLargeText() {
        val five = HandTable(5)
        val seats = five.players.map { SeatUi(it.seat, it.name, toAct = it.seat == ann, here = it.seat == ann) }
        val moves = mapOf(ann to listOf(five.play(0, from = five.up())))
        compose.show {
            DeviceConfigurationOverride(smallPhone then DeviceConfigurationOverride.FontScale(1.3f)) {
                GameTable(TableUi(five.view(hand = ""), seats, moves), onMove = { _, _ -> }, menu = listOf(MenuItem(R.string.how_to_play) {}))
            }
        }

        val width = widthOf(five.up())
        assertTrue("a card left is $width dp wide", width >= 48)
    }

    /** In dp, the width of the cards in [pile]. */
    private fun widthOf(pile: PileId): Float {
        val card = compose.onNodeWithTag(pieceTag(pile, 0), useUnmergedTree = true).fetchSemanticsNode()

        return card.size.width / card.layoutInfo.density.density
    }

    @Test
    fun aPlayersCardsStayAsTheyAreWhileTheyAreAway() {
        val five = HandTable(5)
        var away by mutableStateOf(emptySet<Seat>())
        compose.setContent {
            GameNightTheme {
                GameTable(TableUi(five.view(hand = "3C"), five.players.map { SeatUi(it.seat, it.name, toAct = it.seat == bea, here = it.seat == ann, it.seat in away) }, emptyMap()), onMove = { _, _ -> })
            }
        }
        val cards = five.seats.drop(1).map { pieceTag(five.up(it), 0) }
        fun places() = cards.map { compose.onNodeWithTag(it, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot }
        val before = places()

        away = setOf(bea)
        compose.onNodeWithText("Offline").assertExists()

        assertEquals(before, places())
        assertEquals("all in a row", 1, before.distinctBy { it.top }.size)
    }

    @Test
    fun nothingMovesAsAPlayerWithALongNameBesideTheCornerIsWaitedOnAndGoesOffline() {
        val four = HandTable(4)
        val others = four.players.dropLast(1).map { SeatUi(it.seat, it.name, toAct = false, here = it.seat == ann) }
        var last by mutableStateOf(SeatUi(four.seats.last(), "Bartholomew Fitzgerald", toAct = false, here = false))
        compose.show {
            DeviceConfigurationOverride(smallPhone then DeviceConfigurationOverride.FontScale(1.3f)) {
                GameTable(TableUi(four.view(hand = "3C"), others + last, emptyMap()), onMove = { _, _ -> }, menu = listOf(MenuItem(R.string.how_to_play) {}))
            }
        }
        val piles = four.seats.flatMap { listOf(four.hand(it), four.up(it), four.down(it)) } + four.deck + four.pile
        fun places() = piles.map { compose.onNodeWithTag(pileTag(it)).fetchSemanticsNode().boundsInRoot }
        val before = places()

        last = last.copy(toAct = true)
        assertEquals(before, places())

        last = last.copy(away = true)
        compose.onNodeWithText("Offline").assertExists()
        assertEquals(before, places())
    }

    @Test
    fun nothingMovesAsWordsToSayComeAndGoOnASmallPhone() = assertNothingMovesAsWordsComeAndGo(fontScale = 1f, bids + listOf(listOf("Pass") + choices))

    @Test
    fun nothingMovesAsWordsToSayComeAndGoOnASmallPhoneInLargeText() = assertNothingMovesAsWordsComeAndGo(fontScale = 2f)

    @Test
    fun nothingMovesAsWordsToSayComeAndGoOnAPhoneEveryonePlaysAround() = assertNothingMovesAsWordsComeAndGo(fontScale = 1f, shared = true)

    private val choices = listOf("Clubs", "Double", "Spades", "Hearts")
    private val bids = listOf(listOf("Bid 5", "Bid 10", "Bid 25", "Bid 50", "Bid 100"))

    private fun assertNothingMovesAsWordsComeAndGo(fontScale: Float, more: List<List<String>> = emptyList(), shared: Boolean = false) {
        val four = HandTable(4)
        val seats = four.players.map { SeatUi(it.seat, it.name, toAct = true, here = shared || it.seat == ann) }
        val first = listOf("Bid 5", "Bid 10", "Bid 25")
        var words by mutableStateOf(first)
        compose.show {
            DeviceConfigurationOverride(smallPhone then DeviceConfigurationOverride.FontScale(fontScale)) {
                GameTable(TableUi(four.view(hand = ""), seats, seats.associate { seat -> seat.seat to words.map(Move::Say) }), onMove = { _, _ -> }, Modifier.insideRail())
            }
        }
        val piles = four.seats.map(four::up) + four.deck + four.pile
        fun places() = piles.map { compose.onNodeWithTag(pileTag(it)).fetchSemanticsNode().boundsInRoot }
        val before = places()

        for (said in choices.indices.map(choices::drop) + listOf(emptyList()) + more + listOf(first)) {
            words = said
            assertEquals("$said", before, places())
            for (button in said.flatMap { compose.onAllNodesWithText(it, useUnmergedTree = true).fetchSemanticsNodes() }) {
                assertFalse("${button.said} among $said", button.isCutShort)
            }
        }
    }

    @Test
    fun theLastWordsToSayStayPutAsThoseBeforeThemGo() {
        var words by mutableStateOf(choices)
        val seats = listOf(SeatUi(ann, "Ann", toAct = true, here = true), SeatUi(bea, "Bea", toAct = false, here = false))
        compose.show { GameTable(TableUi(view(), seats, mapOf(ann to words.map(Move::Say))), onMove = { _, _ -> }) }
        fun places() = listOf("Spades", "Hearts").map { compose.onNodeWithTag(buttonTag(Move.Say(it))).fetchSemanticsNode().boundsInRoot }
        val before = places()

        words = listOf("Spades", "Hearts")
        assertEquals(before, places())
    }

    private fun words(count: Int) = List(count) { Move.Say("Word number ${it + 1}") }

    /** Those of [says] on the page of words in view, each with its top. */
    private fun onPage(says: List<Move>): List<Pair<Move, Float>> {
        val pages = compose.onNodeWithTag(WORD_PAGES).fetchSemanticsNode().boundsInRoot

        return says.flatMap { say -> compose.onAllNodesWithTag(buttonTag(say)).fetchSemanticsNodes().filter { pages.contains(it.boundsInRoot.center) }.map { say to it.boundsInRoot.top } }
    }

    @Test
    fun moreWordsToSayThanTheCardsLeaveRoomForLieInPagesThatASwipeTurns() {
        val lots = words(60)
        val seats = listOf(SeatUi(ann, "Ann", toAct = true, here = true), SeatUi(bea, "Bea", toAct = false, here = false))
        compose.show { DeviceConfigurationOverride(smallPhone) { GameTable(TableUi(view(), seats, mapOf(ann to lots)), onMove = { _, _ -> }) } }
        fun shown() = onPage(lots)

        assertEquals(lots.first(), shown().first().first)
        assertTrue("as many lines as the middle has room for", shown().distinctBy { it.second }.size > 2)
        assertFalse(lots.last() in shown().map { it.first })

        repeat(lots.size) { compose.onNodeWithTag(WORD_PAGES).performTouchInput { swipeLeft() } }
        assertEquals(lots.last(), shown().last().first)
        assertFalse(lots.first() in shown().map { it.first })

        // The first of the dots under them
        compose.onNodeWithTag(WORD_DOTS).performTouchInput { click(centerLeft + Offset(2f, 0f)) }
        assertEquals(lots.first(), shown().first().first)
    }

    @Test
    fun theHandLiesLowerBeforeTheCardsInTheMiddleShrinkPastMakingOut() {
        val eight = HandTable(8)
        val seats = eight.players.map { SeatUi(it.seat, it.name, toAct = it.seat == ann, here = it.seat == ann) }
        val dealt = eight.view(hand = "3C 4D 5H 6S 7C 8D 9H", up = "", down = 0, others = { Holding(hand = 7, up = "", down = 0) })
        // For all of them to be kept in view, in two rows
        val view = dealt.copy(piles = dealt.piles.map { if (it.id == eight.hand(it.id.seat ?: ann) && it.id.seat != ann) it.copy(isHandled = true) else it })
        compose.show { DeviceConfigurationOverride(smallPhone) { GameTable(TableUi(view, seats, mapOf(ann to words(16))), onMove = { _, _ -> }, Modifier.testTag("table")) } }
        val table = compose.onNodeWithTag("table").fetchSemanticsNode().boundsInRoot
        val deck = compose.onNodeWithTag(pileTag(eight.deck)).fetchSemanticsNode().boundsInRoot
        val card = place(eight.hand(), 0)

        assertTrue("cards in the middle, wider than what counts them", with(compose.density) { deck.width.toDp() } >= 24.dp)
        assertTrue("below the foot", card.bottom > table.bottom)
        assertTrue("its corner in view", table.bottom - card.top >= card.width * 0.6f)
    }

    @Test
    fun theWordsOnEachPageStayPutAsTheHandGrows() {
        val eight = HandTable(8)
        val seats = eight.players.map { SeatUi(it.seat, it.name, toAct = it.seat == ann, here = it.seat == ann) }
        var hand by mutableStateOf("3C")
        compose.show {
            DeviceConfigurationOverride(smallPhone) {
                GameTable(TableUi(eight.view(hand = hand, up = "", down = 0, others = { Holding(hand = 7, up = "", down = 0) }), seats, mapOf(ann to words(16))), onMove = { _, _ -> })
            }
        }
        val before = onPage(words(16)).map { it.first }

        hand = "2S 3S 4S 5S 6S 7S 8S 9S 10S JS QS KS AS 2H 3H 4H 5H 6H 7H 8H 9H 10H JH QH KH AH"
        assertEquals(before, onPage(words(16)).map { it.first })
    }

    @Test
    fun aSeatsFactsGoWithItsNameUnderWordsInPagesAndOverWordsThatFlow() {
        val eight = HandTable(8)
        val seats = eight.players.map { SeatUi(it.seat, it.name, toAct = it.seat == ann, here = it.seat == ann) }
        val view = eight.view(hand = "3C 4D 5H", up = "", down = 0, others = { Holding(hand = 7, up = "", down = 0) }).copy(facts = listOf(Fact("Dealer", seats = setOf(ann))))
        var says by mutableStateOf(words(16))
        compose.show { DeviceConfigurationOverride(smallPhone) { GameTable(TableUi(view, seats, mapOf(ann to says)), onMove = { _, _ -> }) } }
        fun bounds(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot

        assertTrue("under the pages", compose.onNodeWithTag(WORD_PAGES).fetchSemanticsNode().boundsInRoot.bottom <= bounds("Dealer").top)
        assertTrue("over the name", bounds("Dealer").bottom <= bounds(seats.first { it.here }.name).top)

        says = words(3)
        compose.onNodeWithTag(WORD_PAGES).assertDoesNotExist()
        assertTrue("over the words", bounds("Dealer").bottom <= compose.onNodeWithTag(buttonTag(words(3).first())).fetchSemanticsNode().boundsInRoot.top)
    }

    @Test
    fun wordsThatFitTheRoomTheyHaveFlowAsEverSidewaysOrOnATablet() {
        val eight = HandTable(8)
        val seats = eight.players.map { SeatUi(it.seat, it.name, toAct = it.seat == ann, here = it.seat == ann) }
        var size by mutableStateOf(DpSize(640.dp, 360.dp))
        var says by mutableStateOf(words(3))
        compose.show {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) {
                GameTable(TableUi(eight.view(hand = "3C 4D 5H", up = "", down = 0, others = { Holding(hand = 7, up = "", down = 0) }), seats, mapOf(ann to says)), onMove = { _, _ -> })
            }
        }

        for ((each, said) in listOf(DpSize(640.dp, 360.dp) to words(3), DpSize(800.dp, 1280.dp) to words(16))) {
            size = each
            says = said
            compose.onNodeWithTag(WORD_PAGES).assertDoesNotExist()
            for (say in said) compose.onNodeWithTag(buttonTag(say)).assertExists()
        }
    }

    @Test
    fun aPlayTooLongForItsLineWithNoWordsToSayIsStillOfferedSideways() {
        val two = HandTable(2)
        val seats = listOf(SeatUi(ann, "Ann", toAct = true, here = true), SeatUi(bea, "Bartholomew Montgomery", toAct = false, here = false))
        val play = two.play(0, to = two.hand(bea))
        compose.show {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(640.dp, 360.dp)) then DeviceConfigurationOverride.FontScale(1.3f)) {
                GameTable(TableUi(two.view(hand = "3C 4D 5H", up = "", down = 0, others = { Holding(hand = 3, up = "", down = 0) }), seats, mapOf(ann to listOf(play))), onMove = { _, _ -> })
            }
        }

        compose.onNodeWithTag(pieceTag(two.hand(), 0), useUnmergedTree = true).performClick()
        compose.onNodeWithTag(buttonTag(play)).assertExists()
    }

    private fun place(pile: PileId, position: Int) = compose.onNodeWithTag(pieceTag(pile, position), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    @Test
    fun cardsLieOverThoseUnderThemCardForCard() {
        val two = HandTable(2)
        val seats = two.players.map { SeatUi(it.seat, it.name, toAct = false, here = it.seat == ann) }
        compose.show { GameTable(TableUi(two.view(hand = "3C", up = "4D JC", down = 3), seats, emptyMap()), onMove = { _, _ -> }) }

        for (position in 0..1) {
            val over = place(two.up(), position)
            val under = place(two.down(), position)

            assertEquals(under.left, over.left)
            assertTrue("the one under shows above", under.top < over.top && over.top < under.center.y)
        }
        assertTrue("the last lies uncovered", place(two.down(), 2).left >= place(two.up(), 1).right)
    }

    @Test
    fun whatIsOverAFannedHandLiesOnTheCardInItsPlace() {
        val (hand, over) = PileId("hand", bea) to PileId("over", bea)
        show(TableView(listOf(PileView(hand, "Hand", PileLayout.SPREAD, List(4) { null }), PileView(over, "", PileLayout.ROW, listOf(null), PilePlace.Over(hand), gaps = setOf(0, 1, 2)))))

        assertEquals(place(hand, 3).left, place(over, 0).left)
    }

    @Test
    fun theCardsLeftStayWhereTheyAreAsOthersLeaveGaps() {
        val two = HandTable(2)
        val seats = two.players.map { SeatUi(it.seat, it.name, toAct = false, here = it.seat == ann) }
        var view by mutableStateOf(two.view(hand = "", up = "4D JC 2S"))
        compose.show { GameTable(TableUi(view, seats, emptyMap()), onMove = { _, _ -> }, animated = false) }
        val (first, _, last) = (0..2).map { place(two.up(), it) }

        view = two.view(hand = "", up = "4D 2S").withGaps(two.up(), 1)
        assertEquals(listOf(first, last), listOf(place(two.up(), 0), place(two.up(), 1)))

        view = two.view(hand = "", up = "4D").withGaps(two.up(), 1, 2)
        assertEquals(first, place(two.up(), 0))
        val under = place(two.down(), 2)

        view = two.view(hand = "", up = "", down = 1).withGaps(two.down(), 0, 1)
        assertEquals(under, place(two.down(), 0))
    }

    @Test
    fun cardsInTheMiddleLieInFrontOfTheirSeats() {
        val four = HandTable(4)
        val view = four.seats.fold(War.start(players = 4, Rules.DEFAULT, seed = 1)) { state, seat -> War.play(state, seat, Move.Flip(War.deck(seat), War.played(seat))) }.let { War.view(it, ann) }
        val seats = four.players.map { SeatUi(it.seat, it.name, toAct = false, here = it.seat == ann) }
        compose.show { GameTable(TableUi(view, seats, emptyMap()), onMove = { _, _ -> }) }
        fun place(pile: PileId) = compose.onNodeWithTag(pileTag(pile)).fetchSemanticsNode().boundsInRoot
        val played = four.seats.map { place(War.played(it)) }
        val decks = four.seats.map { place(War.deck(it)) }

        assertEquals("in seat order", played.drop(1), played.drop(1).sortedBy { it.left })
        assertEquals("along the far side", 1, played.drop(1).distinctBy { it.top }.size)
        assertTrue("theirs nearer the middle than their decks", (1..3).all { decks[it].bottom <= played[it].top })
        assertTrue("theirs across from this player's", played[1].bottom <= played[0].top && played[0].bottom <= decks[0].top)
    }

    @Test
    fun aPlayersOwnNameHasTheRoomTheirControlsLeave() {
        val name = "Bartholomew the Elder"
        val seats = listOf(SeatUi(ann, name, toAct = false, here = true), SeatUi(bea, "Bea", toAct = true, here = false))

        compose.setContent {
            GameNightTheme {
                DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 700.dp))) {
                    GameTable(TableUi(view(), seats, emptyMap()), onMove = { _, _ -> })
                }
            }
        }

        compose.onNodeWithText("Waiting on Bea").assertExists()
        assertFalse(compose.onNodeWithText(name).fetchSemanticsNode().isCutShort)
    }

    private val SemanticsNode.said get() = config[SemanticsProperties.Text].joinToString()

    /** Whether its one line of words is more than the room it was given, give or take the pixel lost to rounding. */
    private val SemanticsNode.isCutShort: Boolean
        get() {
            val wide = layout.getLineRight(0) - layout.getLineLeft(0)
            val high = layout.getLineBottom(0) - layout.getLineTop(0)

            return layout.lineCount > 1 || layout.isLineEllipsized(0) || wide > size.width + 1 || high > size.height + 1
        }
}
