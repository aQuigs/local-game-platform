package com.sqftware.gamenight.ui.table

import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Disc
import com.sqftware.gamenight.table.DiscSize
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.SpringTray
import com.sqftware.gamenight.table.SpringTray.Spot
import com.sqftware.gamenight.table.TableView
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SpringTrayTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val id = PileId("tray")
    private val kept = PileId("kept", ann)

    /** Two small ones, one gone, and a large one, of which only the small may be taken, as smallest first has it. */
    private val spots = listOf(Spot(DiscSize.SMALL, 3000, 2000), Spot(DiscSize.SMALL, 9000, 2000), null, Spot(DiscSize.LARGE, 18000, 4000))
    private val takes = listOf(1, 2).map { Move.Play(id, listOf(it), kept, word = "Touch") }
    private val played = mutableListOf<Move>()
    private val view = TableView(
        listOf(
            PileView(id, "3 pieces left", PileLayout.STACK, listOf(SpringTray(spots, bar = 8000)) + spots.filterNotNull().map { Disc(it.size) }, kind = PieceKind.SPRING_TRAY),
            PileView(kept, "", PileLayout.ROW, emptyList(), kind = PieceKind.DISC),
        ),
        holdsTaps = false,
    )

    private fun show() = compose.show {
        GameTable(TableUi(view, listOf(SeatUi(ann, "Ann", toAct = true, here = true), SeatUi(Seat(1), "Bea", toAct = false, here = false)), mapOf(ann to takes)), onMove = { _, move -> played += move })
    }

    private fun tap(spot: Spot?) = compose.onNodeWithTag(pileTag(id)).performTouchInput { click(spot!!.seen(width)) }

    @Test
    fun aTapPicksThePieceItIsOnForTheButtonToTouchIt() {
        show()

        tap(spots[1])
        compose.onNodeWithText("Touch").performClick()

        assertEquals(listOf<Move>(takes[1]), played)
    }

    @Test
    fun aTapOnOneThatMayNotBeTakenPicksNone() {
        show()

        tap(spots[3])
        compose.onNodeWithText("Touch").assertDoesNotExist()
    }
}
