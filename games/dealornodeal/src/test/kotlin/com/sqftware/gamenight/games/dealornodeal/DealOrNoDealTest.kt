package com.sqftware.gamenight.games.dealornodeal

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DealOrNoDealTest : GameContract<DealState>(DealOrNoDeal) {
    /** Mostly turning offers down, for some turns to come to the last two cases. */
    override fun choose(snapshot: Snapshot, random: Random) = DealOrNoDeal.noDeal.takeIf { it in snapshot.moves && random.nextInt(8) > 0 } ?: checkNotNull(snapshot.sensibleMove(random))

    private val ann = Seat(0)
    private val bob = Seat(1)

    /** Ann is on stage, and for both of them case 1 has a penny, case 2 a dollar, and so on up to the million in case 26. */
    private fun start(rules: Rules = Rules.DEFAULT) = DealOrNoDeal.start(2, rules, seed = 1).copy(turn = ann, stages = List(2) { Stage(DealOrNoDeal.sums) })

    /** As if Bob were done, so that Ann stays on stage. */
    private fun alone() = start().run { copy(stages = listOf(stage, stage.copy(won = 100))) }

    private fun DealState.played(move: Move, seat: Seat = turn) = DealOrNoDeal.play(this, seat, move)

    private fun DealState.onward() = checkNotNull(DealOrNoDeal.onward(this))

    /** With every offer turned down on the way to opening these. */
    private fun DealState.opening(numbers: Iterable<Int>) = numbers.fold(this) { state, number -> state.ready().played(DealOrNoDeal.open(number)) }

    private fun DealState.ready(): DealState = when (phase) {
        Phase.ENTERING, Phase.CALLING -> checkNotNull(DealOrNoDeal.onward(this)).ready()
        Phase.OFFERED -> played(DealOrNoDeal.noDeal).ready()
        else -> this
    }

    private fun DealState.panel(id: String) = DealOrNoDeal.view(this, bob).piles.single { it.id.name == id }

    @Test
    fun theBankerCallsAfterAsManyCasesAsOnTheShow() {
        val states = (2..25).runningFold(alone().played(DealOrNoDeal.pick(1))) { state, number -> state.opening(listOf(number)) }

        assertEquals(listOf(6, 11, 15, 18, 20, 21, 22, 23, 24), states.filter { it.phase == Phase.CALLING }.map { it.stage.opened.size })
    }

    @Test
    fun aSumThatIsFoundGoesDarkWhileItsCaseStandsOpen() {
        val opened = start().played(DealOrNoDeal.pick(1)).opening(listOf(26))

        assertEquals(setOf(0), opened.panel("sum25").faded)
        assertEquals(emptySet<Int>(), opened.panel("sum0").faded)
        assertEquals(listOf(Panel(PanelMake.OPEN_CASE, "$1,000,000")), opened.panel("case26").pieces)
        assertTrue(opened.opening(listOf(2)).let { DealOrNoDeal.view(it, bob).piles }.none { it.id == DealOrNoDeal.case(26) })
    }

    @Test
    fun theStagePassesToTheNextSeatAfterEachCall() {
        val turnedDown = start().played(DealOrNoDeal.pick(1)).opening(2..7).ready()
        assertEquals(bob to Phase.PICKING, turnedDown.turn to turnedDown.phase)
        assertEquals(26, turnedDown.stage.closed.size)

        val back = turnedDown.played(DealOrNoDeal.pick(3)).opening(4..9).ready()
        assertEquals(ann to Phase.OPENING, back.turn to back.phase)
        assertEquals((2..7).toList(), back.stage.opened)
        assertEquals(5, back.stage.left)
    }

    @Test
    fun theStageIsEmptyBetweenTwoContestantsForNoCaseToSeemToPassFromOneToTheOther() {
        val offered = checkNotNull(DealOrNoDeal.onward(start().played(DealOrNoDeal.pick(1)).opening(2..7)))
        val entering = offered.played(DealOrNoDeal.noDeal)

        assertEquals(bob to Phase.ENTERING, entering.turn to entering.phase)
        assertTrue(DealOrNoDeal.view(entering, bob).piles.flatMap { it.pieces }.none { (it as Panel).make == PanelMake.CASE })
    }

    @Test
    fun whoeverIsDoneIsPassedOver() {
        val dealt = start().played(DealOrNoDeal.pick(1)).opening(2..7).onward().played(DealOrNoDeal.deal).played(DealOrNoDeal.dealForSure).onward()
        val bobs = dealt.played(DealOrNoDeal.comeOn, bob).ready().played(DealOrNoDeal.pick(1)).opening(2..7).ready()

        assertEquals(bob to Phase.OPENING, bobs.turn to bobs.phase)
    }

    @Test
    fun whoeverDealsWinsTheOfferAndTheirCaseIsOpened() {
        val offered = checkNotNull(DealOrNoDeal.onward(start().played(DealOrNoDeal.pick(1)).opening(2..7)))
        assertEquals(listOf<Move>(DealOrNoDeal.deal, DealOrNoDeal.noDeal), DealOrNoDeal.legalMoves(offered, ann))

        val asked = offered.played(DealOrNoDeal.deal)
        assertEquals(offered, asked.played(DealOrNoDeal.neverMind))

        val sure = asked.played(DealOrNoDeal.dealForSure)
        assertEquals("shut for a moment more", listOf(Panel(PanelMake.CASE, "1")), sure.panel("podium").pieces)

        val sold = sure.onward()
        assertEquals(listOf(offered.stage.offers.single(), null), sold.stages.map { it.won })
        assertEquals(listOf(Panel(PanelMake.OPEN_CASE, "$.01")), sold.panel("podium").pieces)
        assertEquals(listOf(Panel(PanelMake.PLAIN, offered.stage.offers.single().money, lead = "Deal")), sold.panel("offer").pieces)
        assertEquals(listOf<Move>(DealOrNoDeal.comeOn), DealOrNoDeal.legalMoves(sold, bob))
    }

    @Test
    fun offersGrowFromAFractionOfWhatACaseHoldsToNearlyAllOfIt() {
        val calling = (2..25).runningFold(alone().played(DealOrNoDeal.pick(26))) { state, number -> state.opening(listOf(number - 1)) }.filter { it.phase == Phase.CALLING }
        val shares = calling.map { state -> checkNotNull(DealOrNoDeal.onward(state)).stage.offers.last().toDouble() / (state.stage.closed + 26).map { state.stage.sum(it).toLong() }.average() }

        assertTrue("$shares", shares.first() in 0.05..0.2 && shares.last() in 0.85..1.05)
    }

    @Test
    fun theLastTwoCasesCanBeTraded() {
        val last = alone().played(DealOrNoDeal.pick(1)).opening(2..25).ready()
        assertEquals(listOf(DealOrNoDeal.keep(last.stage), DealOrNoDeal.trade(last.stage)), DealOrNoDeal.legalMoves(last, ann))
        assertEquals(listOf(Panel(PanelMake.CASE, "26")), last.panel("case26").pieces)

        val kept = last.played(DealOrNoDeal.keep(last.stage))
        assertNull("nothing tells what it has before it opens", kept.stage.won)
        assertEquals(1, kept.onward().stage.won)
        assertEquals(100_000_000, last.played(DealOrNoDeal.trade(last.stage)).onward().stage.won)
    }

    @Test
    fun whoeverWinsJustWhatTheyTurnedDownIsNotShownToHaveDealt() {
        val last = alone().played(DealOrNoDeal.pick(1)).opening(2..25).ready().run { copy(stages = stages.with(ann, stage.copy(offers = listOf(1)))) }
        val over = last.played(DealOrNoDeal.keep(last.stage)).onward()

        assertEquals(1, over.stage.won)
        assertTrue(DealOrNoDeal.view(over, bob).piles.none { it.id.name == "offer" })
    }

    @Test
    fun aFriendWhoIsTheBankerMakesTheOffers() {
        val calling = start(Rules.DEFAULT.with(DealOrNoDeal.bankerOption, true)).played(DealOrNoDeal.pick(1)).opening(2..7)
        assertNull(DealOrNoDeal.onward(calling))

        val offers = DealOrNoDeal.legalMoves(calling, bob)
        assertEquals(4, offers.size)

        val offered = calling.played(offers.first(), bob)
        assertEquals(Phase.OFFERED, offered.phase)
        assertEquals(offers.first(), Move.Say(offered.stage.offers.single().money))
    }

    @Test
    fun aFriendWhoIsTheBankerMayTypeAnyOfferUpToAMillion() {
        val naming = start(Rules.DEFAULT.with(DealOrNoDeal.bankerOption, true)).played(DealOrNoDeal.pick(1)).opening(2..7).played(DealOrNoDeal.other, bob)
        fun offered(dollars: String) = naming.played(DealOrNoDeal.ownOffer.copy(text = dollars), bob)

        assertEquals(listOf(true, false), listOf(bob, ann).map { DealOrNoDeal.view(naming, it).hasKeyboard })
        assertEquals(listOf(100, 1_234_500, 100_000_000), listOf("1", "12345", "1000000").map { offered(it).stage.offers.single() })
        assertEquals(List(2) { "It has to be $1 to $1,000,000" }, listOf("0", "1000001").map { DealOrNoDeal.view(offered(it), bob).ask })
        assertEquals(Phase.CALLING, naming.played(DealOrNoDeal.neverMind, bob).phase)
    }

    @Test
    fun onePlayerPlaysOnAgainstTheAppsBankerAndIsToldWhatTheyWon() {
        val alone = DealOrNoDeal.start(1, Rules.DEFAULT.with(DealOrNoDeal.bankerOption, true), seed = 1).copy(stages = listOf(Stage(DealOrNoDeal.sums)))
        val back = alone.played(DealOrNoDeal.pick(1)).opening(2..7).ready()
        assertEquals(ann to Phase.OPENING, back.turn to back.phase)

        val won = back.opening(8..25).ready().let { it.played(DealOrNoDeal.trade(it.stage)) }.onward()
        assertEquals(won.notice, checkNotNull(DealOrNoDeal.onward(won)).notice)
    }

    @Test
    fun theMostMoneyWinsOnceEveryoneIsDone() {
        val over = start().run { copy(turn = bob, stages = listOf(500, 700).map { stage.copy(won = it) }, phase = Phase.OPENED) }
        assertNull(DealOrNoDeal.outcome(over))

        assertEquals(outcomeOf(listOf(setOf(bob), setOf(ann))), DealOrNoDeal.outcome(checkNotNull(DealOrNoDeal.onward(over))))
    }
}
