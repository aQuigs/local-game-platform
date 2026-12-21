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
import com.sqftware.gamenight.games.kings.Kings
import com.sqftware.gamenight.games.perfection.Perfection
import com.sqftware.gamenight.games.phase10.Phase10
import com.sqftware.gamenight.makeByTouch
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
import kotlin.random.Random
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
    private val hand = Kings.hand(ann)
    private val dealt = Kings.start(players = 2, Rules.DEFAULT, seed = 1)
    private val legal = Kings.legalMoves(dealt, ann)
    private val link = Match.start(Kings, players = 2, Rules.DEFAULT, seed = 1).hosted().first()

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
        val (card, side) = dealt.table[hand].indices.flatMap { card -> Kings.sides.map { card to it } }.first { (card, side) -> Move.Play(hand, listOf(card), side) !in legal }
        fun held() = compose.onNodeWithTag(pieceTag(hand, card), useUnmergedTree = true)

        sit()

        // The second changes nothing that can be seen but the card
        repeat(2) {
            compose.touchPiece(hand, card)
            held().assertIsOn()
            touch(side)

            // Beside the player's name, and at the pile it was tried on
            compose.onAllNodesWithText("That can't go there").assertCountEquals(2)
            held().assertIsOff()
        }
    }

    /** On a table that holds no taps back, where what can be touched is the same all along. */
    @Test
    fun aShapeThatDoesNotFitIsPutDownEachTime() {
        val link = Match.start(Perfection, players = 2, Rules.DEFAULT, seed = 1).hosted().onEach { it.play(Move.Say("Start"), seen = 0) }.first()
        val wrong = runBlocking { link.snapshots.first() }.run { moves.first { it !in raced } } as Move.Play
        fun shape() = compose.onNodeWithTag(pieceTag(wrong.from, 0), useUnmergedTree = true)

        compose.show { TableScreen(HandTable(2).players, listOf(link), Role.Guest("Bea", onLeave = {})) }
        compose.settle()

        repeat(3) {
            compose.touchPiece(wrong.from, 0)
            shape().assertIsOn()
            touch(wrong.to)
            shape().assertIsOff()
        }
    }

    @Test
    fun aPileThatDoesNotGoWhereItIsTriedIsPutDown() {
        val (pile, other) = Kings.sides.flatMap { from -> (Kings.sides - from).map { from to it } }.first { (from, to) -> Move.Take(from, to) !in legal }
        fun tried() = runBlocking { link.snapshots.first() }.version

        sit()
        touch(pile)
        touch(other)
        assertEquals(1, tried())

        touch(other)
        assertEquals("the other is picked up", 1, tried())
    }

    @Test
    fun cardsLaidTogetherAreAnsweredEachTime() {
        val random = Random(1)
        val link = Match.start(Phase10, players = 2, Rules.DEFAULT, seed = 1).hosted().first()
        fun now() = runBlocking { link.snapshots.first() }

        compose.show { TableScreen(HandTable(2).players, listOf(link), Role.Guest("Bea", onLeave = {})) }
        compose.makeByTouch(now().moves.first { it is Move.Flip })

        repeat(20) {
            val seen = now()
            val lay = seen.moves.filterIsInstance<Move.Play>().first { it.word.orEmpty().startsWith("Lay") }

            compose.makeByTouch(lay.copy(positions = lay.positions.shuffled(random).take(random.nextInt(1, 5)).sorted()))
            compose.waitForIdle()
            assertEquals(seen.version + 1, now().version)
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
