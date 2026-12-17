package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.TableView
import org.junit.Assert.assertEquals
import org.junit.Test

/** How an [Example] is sent a step at a time. */
class ExampleTest {
    private val ace = Card(Rank.ACE, Suit.SPADES)
    private val king = Card(Rank.KING, Suit.HEARTS)

    private fun pile(name: String, vararg cards: Card) = PileView(PileId(name), name, PileLayout.STACK, cards.toList())

    private fun replayed(vararg tables: TableView) = Example(tables.first(), listOf("Ann"), tables.toList().zipWithNext { before, after -> step(before, after, after = 1_000, said = "") })

    @Test
    fun aStepHasOnlyThePilesThatChangedAndComesToExactlyTheTableAfterIt() {
        val dealt = TableView(listOf(pile("a", ace), pile("b"), pile("c", king)))
        val played = TableView(listOf(pile("a"), pile("b", ace), pile("c", king), pile("d")), notice = Notice("Ann plays"))
        val cleared = TableView(listOf(pile("a"), pile("c", king)))
        val example = replayed(dealt, played, cleared)

        assertEquals(listOf(listOf("a", "b", "d"), emptyList()), example.steps.map { step -> step.view.piles.map { it.id.name } })
        assertEquals(listOf(emptyList(), listOf("b", "d")), example.steps.map { step -> step.gone.map { it.name } })
        assertEquals(listOf(dealt, played, cleared), example.views)
    }

    @Test
    fun aStepWherePilesChangePlaceHasThemAll() {
        val dealt = TableView(listOf(pile("a", ace), pile("b")))
        val swapped = TableView(listOf(pile("b"), pile("a", king)))
        val example = replayed(dealt, swapped)

        assertEquals(swapped.piles, example.steps.single().view.piles)
        assertEquals(listOf(dealt, swapped), example.views)
    }
}
