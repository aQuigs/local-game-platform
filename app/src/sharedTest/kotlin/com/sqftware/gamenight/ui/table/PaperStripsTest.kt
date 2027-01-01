package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Paper
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sketch
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Written
import com.sqftware.gamenight.table.letterDice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Strips of paper to pick from, under a drawing. */
@RunWith(AndroidJUnit4::class)
class PaperStripsTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val pad = PileView(PileId("pad", Seat(1)), "Drawing", PileLayout.STACK, listOf(Sketch(0)), kind = PieceKind.PAD)
    private val played = mutableListOf<Move>()

    private fun pick(index: Int) = Move.Play(PileId("titles"), listOf(index), pad.id, word = "Pick it")

    /** Which of them have been read out. */
    private var read by mutableStateOf(emptySet<Int>())

    private fun words(index: Int) = if (index % 2 == 0) "a title with so many words in it that it takes two lines to read, number $index" else "tall chair"

    /** So many on the smallest phone, less its bars, with eight at the table, of which the first cannot be picked. */
    private fun show(count: Int, liked: Set<Int>? = null, likes: Map<Int, Int> = emptyMap()) = compose.show {
        val strips = PileView(PileId("titles"), "Titles", PileLayout.ROW, List(count) { Phrase(words(it), "By Bea, picked by Cy", if (it in read) Paper.GREEN else Paper.WHITE) }, kind = PieceKind.STRIP, liked = liked, likes = likes)
        val toLike = if (liked == null) emptyList() else (1 until count).map { Move.Like(strips.id, it) }
        val seats = List(8) { SeatUi(Seat(it), "Player $it", toAct = it == 0, here = it == 0) }

        DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 560.dp))) {
            GameTable(TableUi(TableView(listOf(pad, strips), facts = seats.map { Fact("Points", "0", setOf(it.seat)) }), seats, mapOf(ann to (1 until count).map(::pick) + toLike)), onMove = { _, move -> played += move })
        }
    }

    private fun strip(index: Int) = compose.onNodeWithTag(pieceTag(PileId("titles"), index))
    private fun heart(index: Int) = compose.onNodeWithContentDescription("Like “${words(index)}”")

    @Test
    fun oneIsPickedAndThenPlayed() {
        show(3)

        strip(2).performClick()
        strip(1).performClick()
        strip(1).assertIsOn()
        assertEquals(emptyList<Move>(), played)

        compose.onNodeWithText("Pick it").performClick()
        assertEquals(listOf<Move>(pick(1)), played)
    }

    @Test
    fun oneThatCannotBePickedIsNot() {
        show(3)

        strip(0).performClick()

        compose.onNodeWithText("Pick it").assertDoesNotExist()
    }

    @Test
    fun aHeartLikesATitleOrNoLongerDoesAndLeavesThePickAlone() {
        show(3, liked = setOf(2))
        strip(1).performClick()

        heart(1).assertIsOff().performClick()
        heart(2).assertIsOn().performClick()

        assertEquals(listOf<Move>(Move.Like(PileId("titles"), 1), Move.Like(PileId("titles"), 2, isLiked = false)), played)
        strip(1).assertIsOn()
        heart(0).assertDoesNotExist()
    }

    @Test
    fun howManyLikeEachIsToldOnceItIs() {
        show(3, likes = mapOf(0 to 2, 2 to 1))

        compose.onNodeWithContentDescription("2 likes").assertIsDisplayed()
        compose.onNodeWithContentDescription("1 like").assertIsDisplayed()
    }

    @Test
    fun aHeartIsAsHighAsItsStrip() {
        show(13, liked = emptySet())

        assertEquals(strip(2).getUnclippedBoundsInRoot().height, heart(2).getUnclippedBoundsInRoot().height)
    }

    @Test
    fun theMostThereAreLeaveRoomForTheDrawingOnASmallPhone() {
        show(13)

        compose.onNodeWithTag(pileTag(pad.id)).assertWidthIsAtLeast(95.dp)
    }

    @Test
    fun noneIsTooLowToReadHoweverManyThereAre() {
        show(13)

        (0 until 13).forEach { strip(it).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(if (it % 2 == 0) 48.dp else 36.dp) }
        (0 until 12).forEach { assertTrue("$it", strip(it).getUnclippedBoundsInRoot().bottom <= strip(it + 1).getUnclippedBoundsInRoot().top) }
        strip(12).performClick().assertIsOn()
    }

    @Test
    fun oneReadOutComesIntoView() {
        show(13)
        strip(11).assertIsNotDisplayed()

        read = setOf(11)

        strip(11).assertIsDisplayed()
    }

    @Test
    fun othersAreThoseThatMostlySayWhatWasNotThere() {
        fun said(vararg words: String) = words.map { Phrase(it) }

        assertTrue("the next category, left blank by the same", areOthers(said("A fish", "—", "—", "COD"), said("A tree", "—", "—", "—")))
        assertFalse("one is set aside", areOthers(said("one", "two", "three"), said("one", "three", "two")))
    }

    /** [piles] on a phone on its side. */
    private fun showOnItsSide(vararg piles: PileView) = compose.show {
        DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(900.dp, 360.dp))) {
            GameTable(TableUi(TableView(piles.toList()), listOf(SeatUi(ann, "Ann", toAct = false, here = true)), emptyMap()), onMove = { _, _ -> })
        }
    }

    private fun word(name: String) = PileView(PileId(name), name, PileLayout.ROW, listOf(Phrase("STONE", "Ann")), kind = PieceKind.STRIP)

    @Test
    fun oneIsUnderThePaperOnAPhoneOnItsSide() {
        val tray = PileView(PileId("tray"), "Tray", PileLayout.ROW, letterDice("STAR EINE QTSG XZVU"), kind = PieceKind.LETTER_DIE)
        val paper = PileView(PileId("paper"), "Words", PileLayout.ROW, listOf(Written("STONE")), kind = PieceKind.PAPER)
        showOnItsSide(tray, paper, word("shown"))

        val (beside, above, under) = listOf(pileTag(tray.id), pileTag(paper.id), pieceTag(PileId("shown"), 0)).map { compose.onNodeWithTag(it).getUnclippedBoundsInRoot() }
        assertTrue("$beside $above", beside.right <= above.left)
        assertTrue("$above $under", above.bottom <= under.top && above.left <= under.left && under.right <= above.right)
    }

    @Test
    fun thoseOfSeveralPilesLieInOneList() {
        val names = listOf("own", "answers", "aside")
        showOnItsSide(*names.map(::word).toTypedArray())

        val lie = names.map { compose.onNodeWithTag(pieceTag(PileId(it), 0)).getUnclippedBoundsInRoot() }
        assertTrue("$lie", lie.zipWithNext().all { (above, under) -> above.bottom <= under.top && above.left == under.left })
    }
}
