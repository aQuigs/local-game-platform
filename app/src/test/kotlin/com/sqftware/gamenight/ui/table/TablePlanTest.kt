package com.sqftware.gamenight.ui.table

import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.PilePlace
import com.sqftware.gamenight.cards.PileView
import com.sqftware.gamenight.cards.Rank
import com.sqftware.gamenight.cards.Suit
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TablePlanTest {
    private val seven = Card(Rank.SEVEN, Suit.HEARTS)

    private fun hand(seat: Seat, vararg cards: Card?) = PileView(PileId("hand", seat), "Hand", PileLayout.SPREAD, cards.toList())

    private fun down(seat: Seat, count: Int = 3) = PileView(PileId("down", seat), "Down", PileLayout.ROW, List(count) { null })

    private fun up(seat: Seat, count: Int = 3) = PileView(PileId("up", seat), "Up", PileLayout.ROW, List(count) { seven }, PilePlace.Over(PileId("down", seat)))

    private fun played(seat: Seat, count: Int = 1) = PileView(PileId("played", seat), "Played", PileLayout.ROW, List(count) { seven }, PilePlace.InMiddle)

    private fun stack(name: String, seat: Seat? = null) = PileView(PileId(name, seat), name, PileLayout.STACK, List(9) { null })

    private fun plan(vararg piles: PileView, here: Set<Int> = setOf(0), players: Int = 2) =
        TablePlan(TableView(piles.toList()), seats(players).map { SeatUi(it, "P${it.index}", toAct = false, here = it.index in here) })

    private val Group.names get() = spots.map { it.pile.id.name }

    private val ann = Seat(0)
    private val bea = Seat(1)

    @Test
    fun theSeatPlayedHereIsNearAndTheOthersFollowItInTurnAcrossTheTable() {
        val plan = plan(here = setOf(2), players = 4)

        assertEquals(Seat(2), plan.near.seat)
        assertEquals(listOf(3, 0, 1), plan.farTable.map { it.seat?.seat?.index })
    }

    @Test
    fun onlyFarSeatsPlayedHereAreReadFromAcrossTheTable() {
        assertEquals(listOf(true), plan(here = setOf(0, 1)).farTable.map { it.turned })
        assertEquals(listOf(false), plan(here = setOf(0)).farTable.map { it.turned })
    }

    @Test
    fun eachPileLiesWhereItsGameSaysAndOnePileOverAnother() {
        val plan = plan(hand(ann, seven), up(ann), down(ann), played(ann), stack("deck", bea), played(bea), stack("pile"), stack("burned").copy(layout = PileLayout.ASIDE))

        assertEquals("hand", plan.hand?.id?.name)
        assertEquals(listOf(Spot(down(ann), over = up(ann))), plan.nearTable.spots)
        assertEquals(listOf("played"), plan.nearMiddle.names)
        assertEquals(listOf(listOf("deck")), plan.farTable.map { it.names })
        assertEquals(listOf(listOf("played")), plan.farMiddle.map { it.names })
        assertEquals(listOf("pile"), plan.shared.names)
        assertEquals(listOf("burned"), plan.aside.map { it.id.name })
    }

    @Test
    fun aHandIsFannedOnlyWhereItsCardsAreNotSeen() {
        val plan = plan(hand(ann, seven), hand(bea, null, null, null, null, null))

        val fan = plan.farTable.single().spots.single()
        assertTrue(fan.fanned)
        assertEquals(listOf(0, 1, 2), fan.shown)

        assertFalse(plan(hand(bea, seven)).farTable.single().spots.single().fanned)
        assertNull(plan(stack("deck", ann)).hand)
    }

    @Test
    fun aStackShowsItsTop() = assertEquals(listOf(8), Spot(stack("deck")).shown)

    @Test
    fun aCoveredRowHasAPlaceForEveryCardOverOrUnder() {
        assertEquals(3, Spot(down(ann, 3), up(ann, 1)).places)
        assertEquals(3, Spot(down(ann, 1), up(ann, 3)).places)
    }

    @Test
    fun onlyInTheMiddleIsAnEmptyPileNothingToSee() {
        assertTrue(Spot(played(ann, 0)).vacant)
        assertFalse(Spot(played(ann, 1)).vacant)
        assertFalse(Spot(down(ann, 0)).vacant)
    }

    private fun fit(width: Int, height: Int, vararg groups: Group) = groups.toList().fit(width.dp, height.dp, name = 16.dp, most = 72.dp)

    private fun group(vararg spots: Spot) = Group(null, spots.toList())

    private val fan = Spot(hand(bea, null, null, null), fanned = true)
    private val covered = Spot(down(bea), up(bea))
    private val named = Spot(stack("deck"))

    @Test
    fun pilesTakeTheLinesThatLeaveTheirCardsWidest() {
        assertEquals("side by side where it is wide", 1, fit(400, 80, group(fan, covered)).lines)
        assertEquals("one over the other where it is narrow", 2, fit(80, 200, group(fan, covered)).lines)
    }

    @Test
    fun aRowOverlapsOnlyWhereThatLetsItsCardsBeWider() {
        fun step(width: Int, height: Int) = fit(width, height, group(covered)).let { it.card to group(covered).inLines(it.lines).single().step(width.dp, it.card) }

        step(400, 400).let { (card, step) -> assertEquals(card + Gap, step) }
        step(80, 200).let { (card, step) ->
            assertTrue("$step of $card", step < card && step >= card * PEEK)
            assertTrue("wider than three side by side", card * 3 > 80.dp)
        }
    }

    /** A far seat's room in the middle with three others across from a near one on a phone of 411 by 891. */
    @Test
    fun aWarBetweenFourIsFoughtWithCardsAsLargeAsABattle() {
        val stake = stack("stake", bea).copy(place = PilePlace.InMiddle)
        fun fit(staked: Int, turned: Int) = plan(stake.copy(cards = List(staked) { null }), played(bea, turned), players = 4).farMiddle.fit(121.dp, 130.dp, name = 16.dp, most = TableCard)

        assertEquals(Fit(lines = 1, TableCard), fit(staked = 0, turned = 1))
        assertEquals(fit(staked = 0, turned = 1), fit(staked = 3, turned = 2))
    }

    @Test
    fun theMostCrowdedOfSeveralGroupsDecidesForAll() =
        assertEquals(fit(80, 100, group(fan, covered)), fit(80, 100, group(fan, covered), group(), group(fan, Spot(down(bea, 1)))))

    @Test
    fun whateverTheRoomItsPilesFitIt() {
        for (width in 60..400 step 20) {
            for (height in 60..400 step 20) {
                val group = group(named, covered)
                val fit = fit(width, height, group)
                val lines = group.inLines(fit.lines)
                val wide = lines.maxOf { line -> line.spots.fold(Gap * (line.spots.size - 1)) { sum, spot -> sum + fit.card * spot.firstInCards + line.step(width.dp, fit.card) * (spot.places - 1) } }
                val high = lines.fold(Gap * (lines.size - 1)) { sum, line -> sum + fit.card * line.spots.maxOf { it.heightInCards } + if (line.spots.any { it.named }) 16.dp else 0.dp }

                assertTrue("$wide of $width", wide.value <= width + 0.01f)
                assertTrue("$high of $height", high.value <= height + 0.01f)
                assertTrue(fit.card <= 72.dp)
            }
        }
    }
}
