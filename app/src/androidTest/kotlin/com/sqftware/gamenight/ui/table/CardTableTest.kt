package com.sqftware.gamenight.ui.table

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.PileView
import com.sqftware.gamenight.cards.Rank
import com.sqftware.gamenight.cards.Suit
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.ui.theme.GameNightTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CardTableTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val bea = Seat(1)
    private val gone = PileId("gone")
    private val played = mutableListOf<Pair<Seat, CardMove>>()

    private fun deck(seat: Seat) = PileId("deck", seat)

    private fun shown(seat: Seat) = PileId("shown", seat)

    private fun turn(seat: Seat) = CardMove.Flip(deck(seat), shown(seat))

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

    private fun show(view: TableView = view(), here: Set<Seat> = setOf(ann), moves: Map<Seat, List<CardMove>> = emptyMap()) {
        val seats = listOf(ann to "Ann", bea to "Bea").map { (seat, name) -> SeatUi(seat, name, toAct = seat in moves, here = seat in here) }

        compose.setContent {
            GameNightTheme {
                CardTable(TableUi(view, seats, moves), onMove = { seat, move -> played += seat to move })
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
        // Each deck is drawn as one back however many cards it holds
        compose.onAllNodesWithContentDescription("Face-down card").assertCountEquals(2)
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
        show(view(Notice("takes the cards", bea)))

        compose.onNodeWithText("Bea takes the cards").assertExists()
    }

    @Test
    fun cardsOutOfPlayAreOnlyCounted() {
        show()

        compose.onNodeWithText("Out of play: 2").assertExists()
    }
}
