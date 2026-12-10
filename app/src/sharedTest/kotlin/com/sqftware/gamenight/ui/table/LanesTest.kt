package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LanesTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val bea = Seat(1)
    private val cy = Seat(2)
    private val hand = PileId("hand", ann)
    private val everyones = PileId("train")
    private val played = mutableListOf<Move>()

    private fun train(seat: Seat) = PileId("train", seat)

    private fun playing(to: PileId) = Move.Play(hand, listOf(0), to)

    private fun show(vararg moves: Move, beas: List<Domino> = emptyList(), turnedUp: List<Domino>? = null) {
        fun pile(id: PileId, layout: PileLayout, tiles: List<Domino?>, label: String) = PileView(id, label, layout, tiles, kind = PieceKind.DOMINO)

        val view = TableView(
            listOf(
                pile(hand, PileLayout.SPREAD, listOf(Domino(12, 5), Domino(2, 1)), "Hand"),
                turnedUp?.let { pile(PileId("hand", bea), PileLayout.ROW, it, "Hand") } ?: pile(PileId("hand", bea), PileLayout.SPREAD, List(7) { null }, "Hand"),
                pile(PileId("hand", cy), PileLayout.SPREAD, List(4) { null }, "Hand"),
                pile(train(ann), PileLayout.CHAIN, emptyList(), "Train"),
                pile(train(bea), PileLayout.CHAIN, beas, "Train"),
                pile(train(cy), PileLayout.CHAIN, emptyList(), "Train"),
                pile(everyones, PileLayout.CHAIN, emptyList(), "Mexican Train"),
                pile(PileId("engine"), PileLayout.STACK, listOf(Domino(12, 12)), "Engine"),
            ),
            facts = listOf(Fact("Score", "31", setOf(bea))),
        )
        val seats = listOf(SeatUi(ann, "Ann", toAct = true, here = true), SeatUi(bea, "Bea", toAct = false, here = false), SeatUi(cy, "Cy", toAct = false, here = false, away = true))

        compose.show { GameTable(TableUi(view, seats, mapOf(ann to moves.toList())), onMove = { _, move -> played += move }) }
    }

    private fun tile(pile: PileId, position: Int) = compose.onNodeWithTag(pieceTag(pile, position), useUnmergedTree = true)

    private fun top(pile: PileId) = compose.onNodeWithTag(pileTag(pile)).fetchSemanticsNode().boundsInRoot.top

    @Test
    fun aTileGoesToTheChainThatIsTouchedAnywhereAlongItEvenWhereItIsEmpty() {
        val targets = listOf(train(ann), train(bea), everyones)
        show(*targets.map(::playing).toTypedArray(), beas = listOf(Domino(12, 3)))

        tile(hand, 0).performClick()
        targets.forEach { compose.onNodeWithTag(pileTag(it)).performClick() }
        compose.onNodeWithTag(pileTag(train(bea))).performTouchInput { click(centerRight - Offset(2f, 0f)) }
        compose.onNodeWithTag(pileTag(train(bea))).performTouchInput { click(centerLeft + Offset(height / 2f, 0f)) }

        assertEquals((targets + train(bea) + train(bea)).map(::playing), played)
    }

    @Test
    fun theFarSeatsLieInTurnAndThenWhatIsNobodysAndThisSeatsOwn() {
        show()

        val tops = listOf(train(bea), train(cy), everyones, train(ann)).map(::top)
        assertEquals(tops.distinct().sorted(), tops)
    }

    @Test
    fun aLongChainShowsHowItEnds() {
        val long = generateSequence(Domino(12, 5)) { Domino(it.second, (it.second + 5) % 13) }.take(30).toList()
        show(beas = long)

        tile(train(bea), 29).assertIsDisplayed()
        tile(train(bea), 0).assertDoesNotExist()
        val (before, last) = listOf(28, 29).map { tile(train(bea), it).fetchSemanticsNode().boundsInRoot }
        assertTrue("$before $last", last.width > last.height && before.right <= last.left)
    }

    @Test
    fun aHandThatIsTurnedUpLiesInPlaceOfItsChain() {
        show(beas = listOf(Domino(12, 3)), turnedUp = listOf(Domino(4, 4), Domino(9, 1)))

        compose.onNodeWithTag(pileTag(train(bea))).assertDoesNotExist()
        tile(PileId("hand", bea), 1).assertIsDisplayed()
        compose.onNodeWithTag(pileTag(train(cy))).assertIsDisplayed()
    }

    @Test
    fun whoHasGoneOutShowsTheChainTheyDidItOn() {
        show(beas = listOf(Domino(12, 3)), turnedUp = emptyList())

        tile(train(bea), 0).assertIsDisplayed()
    }

    @Test
    fun aScreenReaderIsToldWhoseEachChainIsAndHowItsSeatStands() {
        show(beas = listOf(Domino(12, 3)))

        for (words in listOf("Bea: Train, 1 domino", "Bea, Score\u00A031", "Cy, Offline", "Mexican Train, 0 dominoes")) {
            compose.onNodeWithContentDescription(words).assertExists(words)
        }
    }
}
