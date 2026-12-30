package com.sqftware.gamenight.ui.table

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.drag
import com.sqftware.gamenight.games.chinesecheckers.ChineseCheckers
import com.sqftware.gamenight.games.solitaire.Solitaire
import com.sqftware.gamenight.platform.hosted
import com.sqftware.gamenight.settle
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.touchPiece
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A game whose players are to find its moves for themselves, from the table to its rules and back. */
@RunWith(AndroidJUnit4::class)
class HiddenMovesTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val dealt = Solitaire.start(players = 2, Rules.DEFAULT, seed = 1)
    private val link = Match.start(Solitaire, players = 2, Rules.DEFAULT, seed = 1).hosted().first()

    private fun sit() {
        compose.show { TableScreen(HandTable(2).players, listOf(link), Role.Guest("Bea", onLeave = {})) }
        compose.settle()
    }

    private fun touch(pile: PileId) {
        compose.onNodeWithTag(pileTag(pile)).performClick()
        compose.settle()
    }

    @Test
    fun aCardThatDoesNotGoWhereItIsTriedComesBackEachTime() {
        val (from, positions, to) = (Solitaire.tries(dealt, ann).map { it.move } - Solitaire.legalMoves(dealt, ann).toSet()).filterIsInstance<Move.Play>().first()
        fun held() = compose.onNodeWithTag(pieceTag(from, positions.last()), useUnmergedTree = true)

        sit()

        // The second changes nothing that can be seen but the card
        repeat(2) {
            compose.touchPiece(from, positions.last())
            held().assertIsOn()
            touch(to)

            // Beside the player's name, and at the pile it was tried on
            compose.onAllNodesWithText("That can't go there").assertCountEquals(2)
            held().assertIsOff()
        }
    }

    @Test
    fun aMarbleDraggedToWhereItCannotGoGoesBackAtOnce() {
        val start = Match.start(ChineseCheckers, players = 2, Rules.DEFAULT, seed = 1)
        val wrong = start.state.run { ChineseCheckers.tries(this, turn).map { it.move } - ChineseCheckers.legalMoves(this, turn).toSet() }.first() as Move.Play
        val links = start.hosted()
        fun place() = compose.onNodeWithTag(pieceTag(wrong.from, 0), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

        compose.show { TableScreen(HandTable(2).players, links, Role.OnePhone(onPlayAgain = {}, onPause = {}, onEnd = {})) }
        compose.settle()
        val before = place()
        compose.drag(before.center, compose.onNodeWithTag(pileTag(wrong.to)).fetchSemanticsNode().boundsInRoot.center)
        compose.mainClock.advanceTimeBy(300)

        compose.onAllNodesWithText("That can't go there").assertCountEquals(2)
        assertEquals(before, place())
    }
}
