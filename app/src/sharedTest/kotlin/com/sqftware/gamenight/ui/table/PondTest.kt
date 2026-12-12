package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Pond
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.ui.theme.GameNightTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PondTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val id = PileId("pond")
    private val chomp = Move.Say("Chomp", at = listOf(id))
    private fun view(head: Pond.Head) = TableView(listOf(PileView(id, "2 marbles left", PileLayout.STACK, listOf(Pond(listOf(Pond.Marble(0, 90), Pond.Marble(-60, 10, isGold = true)), listOf(head, Pond.Head(), Pond.Head(Seat(1), reach = 50, isUp = true), Pond.Head()))), kind = PieceKind.POND)), hasChoices = false)
    private val played = mutableListOf<Move>()

    private fun show(vararg moves: Move, head: Pond.Head = Pond.Head(ann)) = compose.show {
        GameTable(TableUi(view(head), listOf(SeatUi(ann, "Ann", toAct = true, here = true), SeatUi(Seat(1), "Bea", toAct = true, here = false)), mapOf(ann to moves.toList())), onMove = { _, move -> played += move })
    }

    @Test
    fun eachFingerChompsAsItComesDownAnywhereOnThePond() {
        show(chomp)

        val pond = compose.onNodeWithTag(pileTag(id))
        pond.performTouchInput { down(0, Offset(2f, 2f)) }
        assertEquals(listOf<Move>(chomp), played)

        pond.performTouchInput {
            moveBy(0, Offset(40f, 40f))
            down(1, bottomRight)
            up(0)
            up(1)
        }
        assertEquals(listOf<Move>(chomp, chomp), played)
    }

    @Test
    fun thePondSaysWhatIsLeftInItAndHasAButtonForThoseWhoCannotSeeIt() {
        show(chomp)

        compose.onNodeWithContentDescription("2 marbles left").assertExists()
        compose.onNodeWithText("Chomp").performClick()
        assertEquals(listOf<Move>(chomp), played)
    }

    @Test
    fun aTableDrawsTheNewestPondEvenWhereNothingElseHasChanged() {
        val link = WrittenLink(ann, view(Pond.Head(ann)), listOf(chomp))
        compose.setContent { GameNightTheme { TableScreen(listOf(Player(ann, "Ann"), Player(Seat(1), "Bea")), listOf(link), Role.Guest("Bea", onLeave = {})) } }
        val pond = compose.onNodeWithTag(pileTag(id))

        link.snapshots.value = link.snapshots.value.copy(version = 1, view = view(Pond.Head(ann, reach = 50, isUp = true)))
        pond.performTouchInput { down(center) }
        link.snapshots.value = link.snapshots.value.copy(version = 2, view = view(Pond.Head(ann)))
        pond.performTouchInput {
            up()
            down(center)
        }

        assertEquals(listOf<Move>(chomp), link.played)
    }

    @Test
    fun aTouchDoesNothingWhileItsHeadIsOnItsWayOut() {
        show(chomp, head = Pond.Head(ann, reach = 50, isUp = true))

        compose.onNodeWithTag(pileTag(id)).performTouchInput { down(center) }
        assertEquals(emptyList<Move>(), played)
    }

    @Test
    fun aTouchDoesNothingWhileThereIsNothingToDo() {
        show()

        compose.onNodeWithTag(pileTag(id)).performTouchInput { down(center) }
        assertEquals(emptyList<Move>(), played)
    }
}
