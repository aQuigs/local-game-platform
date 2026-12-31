package com.sqftware.gamenight.ui.table

import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.settle
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Cards picked into places that say which each is, as Kickback's goals. */
@RunWith(AndroidJUnit4::class)
class NumberedRowTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val row = PileId("row", ann)
    private val offer = PileId("offer", ann)
    private val cards = listOf(Print.TWO_PAIR, Print.STRAIGHT, Print.FLUSH).map(::PrintedCard)
    private val view = TableView(
        listOf(
            PileView(row, "Row", PileLayout.ROW, cards.take(2), PilePlace.InMiddle, gaps = setOf(2, 3), deck = Deck.GOALS, tags = mapOf(0 to Tag("Required"), 1 to Tag("Your pick", Dye.YELLOW)), isNumbered = true, heading = "In any order"),
            PileView(offer, "Offer", PileLayout.ROW, cards.drop(1), PilePlace.InMiddle, deck = Deck.GOALS, tags = mapOf(0 to Tag("✓ Picked", Dye.YELLOW), 1 to Tag("Optional", Dye.WHITE))),
        ),
    )
    private val link = WrittenLink(ann, view, List(2) { Move.PointAt(offer, it) })

    private fun play(link: SeatLink = this.link) {
        compose.show { TableScreen(HandTable(players = 2).players, listOf(link), Role.Guest("Bea") {}) }
        compose.settle()
    }

    private fun piece(pile: PileId, at: Int) = compose.onNodeWithTag(pieceTag(pile, at), useUnmergedTree = true)

    @Test
    fun eachPlaceSaysWhichItIsOverItsCardAndAnEmptyOneToo() {
        play()
        val places = listOf("1st", "2nd", "3rd", "4th").map { compose.onNodeWithText(it, useUnmergedTree = true).getUnclippedBoundsInRoot() }

        assertTrue("$places", places.zipWithNext().all { (one, next) -> one.right < next.left })
        assertTrue("clear of the cards", places.all { it.bottom <= piece(row, 0).getUnclippedBoundsInRoot().top })
    }

    @Test
    fun aHeadingIsOverAllOfItsRow() {
        play()
        val heading = compose.onNodeWithText("In any order", useUnmergedTree = true).getUnclippedBoundsInRoot()

        assertTrue(heading.bottom <= compose.onNodeWithText("1st", useUnmergedTree = true).getUnclippedBoundsInRoot().top)
    }

    @Test
    fun aWordIsNoWiderThanItsCardAndClearOfTheRowUnderIt() {
        play()

        for ((pile, position) in listOf(row to 0, row to 1, offer to 0, offer to 1)) {
            val tag = compose.onNodeWithTag(tagTag(pile, position), useUnmergedTree = true)
            tag.assertTextEquals(checkNotNull(view.piles.first { it.id == pile }.tags[position]).text)
            assertTrue(tag.getUnclippedBoundsInRoot().width <= piece(pile, position).getUnclippedBoundsInRoot().width)
        }

        val foot = compose.onNodeWithTag(tagTag(row, 0), useUnmergedTree = true).getUnclippedBoundsInRoot().bottom
        assertTrue(foot <= piece(offer, 0).getUnclippedBoundsInRoot().top)
    }

    @Test
    fun aSignLiesInTheMiddleOfTheFootOfItsCardAndClearOfTheRowUnderIt() {
        val signs = mapOf(0 to Tag("✓", Dye.GREEN), 1 to Tag("🔒"), 2 to Tag("↩", Dye.BLUE))
        play(WrittenLink(ann, TableView(listOf(row, offer).map { PileView(it, it.name, PileLayout.ROW, cards, PilePlace.InMiddle, deck = Deck.GOALS, tags = signs) })))

        for ((position, sign) in signs) {
            val drawn = compose.onNodeWithTag(tagTag(row, position), useUnmergedTree = true).assertContentDescriptionEquals(sign.text).getUnclippedBoundsInRoot()
            val card = piece(row, position).getUnclippedBoundsInRoot()

            assertEquals((card.left + card.right).value / 2, (drawn.left + drawn.right).value / 2, 1f)
            assertTrue("$drawn on $card", drawn.top < card.bottom && drawn.bottom > card.bottom && drawn.bottom <= piece(offer, position).getUnclippedBoundsInRoot().top)
        }
    }

    @Test
    fun aTouchOnOneOnOfferPicksItAtOnce() {
        play()
        piece(offer, 1).performClick()

        assertEquals(listOf(Move.PointAt(offer, 1)), link.played)
    }
}
