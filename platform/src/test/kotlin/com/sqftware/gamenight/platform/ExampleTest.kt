package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Dwindling
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Recorded
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.taking
import com.sqftware.gamenight.table.waited
import kotlin.time.Duration.Companion.milliseconds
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

    @Test
    fun timeThatTicksGoesByAtItsOwnPaceAndADeadlineComesAsSoonAsAMove() {
        val ticking = object : Game<Countdown.State> by Dwindling {
            override fun timer(state: Countdown.State) = 66.milliseconds
            override fun isDeadline(state: Countdown.State) = false
        }
        val recording = Recording(seats = 2, seed = 0, still = 1, "", listOf(waited(2), Recorded(Seat(0), taking(1), ""), waited(1), Recorded(Seat(1), taking(1), "Bea takes one.")))
        fun Game<*>.pace() = checkNotNull(replay(recording)).steps.map { it.after }

        assertEquals(listOf(66, 66, 0, 66, 2_000), ticking.pace())
        assertEquals(List(5) { 2_000 }, Dwindling.pace())
    }

    @Test
    fun aStepGoesPastTablesThatAreGoneInNoTime() {
        val table = TableView(emptyList())
        val example = Example(table, listOf("Ann"), listOf(2_000, 66, 66, 1_000, 66).map { ExampleStep(table, it) })

        assertEquals(listOf(3, 3, 3, 5, 5), example.steps.indices.map(example::restAfter))
    }
}
