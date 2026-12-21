package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.SlotScreen
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.next
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** What is seen of a win at the table of every gambling game, be it one that is yet to come. */
@RunWith(AndroidJUnit4::class)
class PayoutTest {
    @get:Rule
    val compose = createComposeRule()

    private val table = HandTable(players = 2)
    private val other = table.seats.last()

    private class Shown(val name: String, val view: TableView)

    private var shown by mutableStateOf<Shown?>(null)

    @Test
    fun whoeverWinsIsSeenToInEveryGamblingGame() {
        compose.show {
            shown?.let { now ->
                key(now.name) { GameTable(TableUi(now.view, table.players.map { SeatUi(it.seat, it.name, toAct = false, here = it.seat == table.me) }, emptyMap()), onMove = { _, _ -> }, animated = true) }
            }
        }

        for (game in Catalog.filter { it.category == GameCategory.GAMBLING }) {
            val own = seeAWin(game) { wins -> wins.any { it.seat == table.me } }.single { it.seat == table.me }
            val sum = middleOf(payoutTag(purse(table.me)))
            val whole = compose.onRoot().fetchSemanticsNode().boundsInRoot.center

            if (isCountedUp) assertTrue("${game.name}: by their own name, as their machine counts it up, not $sum", sum.y > whole.y) else assertEquals("${game.name}: in the middle", whole.x, sum.x, 1f)
            for (bet in own.bets.keys) assertTrue("${game.name}: $bet", middleOf(payoutTag(bet)).y > 0)

            seeAWin(game) { wins -> wins.any { it.seat == other } }
            val theirs = middleOf(payoutTag(purse(other)))

            assertTrue("${game.name}: $theirs is by the name of who won, not $whole", theirs.y < whole.y && theirs.x > 0)
        }
    }

    /** Shows the first win there is like that, as far as its sum is seen. */
    private fun seeAWin(game: Game<*>, like: (List<Win>) -> Boolean): List<Win> {
        val (before, now) = (1L..100).firstNotNullOf { seed -> viewsOf(game, seed).zipWithNext().firstOrNull { (before, now) -> like(wins(before, now, table.me)) } }

        compose.mainClock.autoAdvance = true
        show(null)
        show(Shown(game.name, before))
        compose.mainClock.autoAdvance = false
        show(Shown(game.name, now))
        compose.mainClock.advanceTimeBy(1_000)

        return wins(before, now, table.me)
    }

    private val isCountedUp get() = shown?.view?.piles.orEmpty().any { pile -> pile.pieces.any { it is SlotScreen } }

    private fun show(next: Shown?) {
        compose.runOnUiThread { shown = next }
        compose.waitForIdle()
    }

    private fun <S> viewsOf(game: Game<S>, seed: Long): Sequence<TableView> {
        val random = Random(seed)

        return generateSequence(Match.start(game, table.players.size, Rules.DEFAULT, seed)) { it.next(random) }.take(200).map { it.snapshot(table.me).view }
    }

    private fun middleOf(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center
}
