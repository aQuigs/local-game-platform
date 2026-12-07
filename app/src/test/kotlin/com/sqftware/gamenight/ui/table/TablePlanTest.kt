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
        assertEquals(listOf(3, 0, 1), plan.farTable.groups.map { it.seat?.seat?.index })
    }

    @Test
    fun onlyFarSeatsPlayedHereAreReadFromAcrossTheTable() {
        assertEquals(listOf(true), plan(here = setOf(0, 1)).farTable.groups.map { it.turned })
        assertEquals(listOf(false), plan(here = setOf(0)).farTable.groups.map { it.turned })
    }

    @Test
    fun eachPileLiesWhereItsGameSaysAndOnePileOverAnother() {
        val plan = plan(hand(ann, seven), up(ann), down(ann), played(ann), stack("deck", bea), played(bea), stack("pile"), stack("burned").copy(layout = PileLayout.ASIDE))

        assertEquals("hand", plan.hand?.pile?.id?.name)
        assertEquals(listOf(Spot(down(ann), over = up(ann))), plan.nearTable.groups.single().spots)
        assertEquals(listOf("played"), plan.nearMiddle.groups.single().names)
        assertEquals(listOf(listOf("deck")), plan.farTable.groups.map { it.names })
        assertEquals(listOf(listOf("played")), plan.farMiddle.groups.map { it.names })
        assertEquals(listOf("pile"), plan.shared.groups.single().names)
        assertEquals(listOf("burned"), plan.aside.map { it.id.name })
    }

    @Test
    fun aHandIsFannedOnlyWhereItsCardsAreNotSeen() {
        val plan = plan(hand(ann, seven), hand(bea, null, null, null, null, null))

        val fan = plan.farTable.groups.single().spots.single()
        assertTrue(fan.fanned)
        assertEquals(listOf(0, 1, 2), fan.shown)

        assertFalse(plan(hand(bea, seven)).farTable.groups.single().spots.single().fanned)
        assertNull(plan(stack("deck", ann)).hand)
    }

    @Test
    fun aHandIsInRankOrderWhileItsCardsKeepThePositionsMovesName() {
        val nine = seven.copy(rank = Rank.NINE)

        assertEquals(listOf(1, 3, 2, 0), plan(hand(ann, nine, seven.copy(suit = Suit.CLUBS), seven.copy(suit = Suit.SPADES), seven)).hand?.shown)
        assertEquals("cards nobody owns stay as they were laid", listOf(0, 1), plan(hand(ann).copy(id = PileId("run"), cards = listOf(nine, seven))).shared.groups.single().spots.single().shown)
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

    private fun fit(width: Int, height: Int, vararg groups: Group) = Strip(groups.toList()).let { it.fit(width.dp * groups.size + Gap * 2 * (groups.size - 1), height.dp, name = 16.dp, middle = 72.dp) }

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

    /** As on a phone of 411 by 891. */
    @Test
    fun aWarBetweenFourIsFoughtWithCardsAsLargeAsABattle() {
        val stake = stack("stake", bea).copy(place = PilePlace.InMiddle)
        fun fit(staked: Int, turned: Int) = plan(stake.copy(cards = List(staked) { null }), played(bea, turned), players = 4).farMiddle.fit(387.dp, 130.dp, name = 16.dp, TableCard)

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

    /** What a phone of 360 by 640 leaves of its height for the cards on the table, under five names and over a hand. */
    @Test
    fun cardsInTheMiddleAreTheLargestOnTheTableHoweverSmallThePhone() {
        for ((height, name) in listOf(260 to 16, 225 to 21)) {
            for (players in 2..5) {
                val seated = seats(players).flatMap { listOf(hand(it, if (it == ann) seven else null), up(it), down(it)) }
                val plan = plan(*seated.toTypedArray(), stack("deck"), stack("pile"), players = players)
                val middle = plan.middleCard(336.dp, height.dp, name.dp)
                fun card(strip: Strip) = strip.fit(336.dp, strip.height(336.dp, name.dp, middle), name.dp, middle).card

                assertTrue("$middle with $players", middle >= 40.dp)
                assertEquals(middle.value, card(plan.shared).value, 0.01f)
                assertTrue("a far seat's are ${card(plan.farTable)}", card(plan.farTable) < middle)
                assertTrue("this seat's are ${card(plan.nearTable)}", card(plan.nearTable) < middle)
                assertTrue("all of it fits", plan.strips.sumOf { it.height(336.dp, name.dp, middle).value.toDouble() } <= height)
            }
        }
    }

    @Test
    fun onceThereIsNoHandTheCardsAtItsSeatAreAsLargeAsThoseInTheMiddle() {
        val plan = plan(hand(ann), up(ann), down(ann), stack("deck"))
        val middle = plan.middleCard(336.dp, 400.dp, 16.dp)

        assertEquals(middle, plan.nearTable.fit(336.dp, 400.dp, 16.dp, middle).card)
    }
}
