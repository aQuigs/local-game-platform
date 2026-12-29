package com.sqftware.gamenight.games.priceisright

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.seats
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceIsRightTest : GameContract<PriceState>(PriceIsRight) {
    override fun choose(snapshot: Snapshot, random: Random): Move? = when (val move = super.choose(snapshot, random)) {
        is Move.Write -> move.copy(text = List(random.nextInt(1, move.most + 1)) { random.nextInt(10) }.joinToString(""))
        else -> move
    }

    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cat = Seat(2)

    private fun costing(dollars: Int, name: String = "Thing for $dollars", kind: Kind = Kind.PRIZE) = Product(kind, dollars * 100, name, "")

    private fun Act.made(move: Move): Act = choices().single { it.move.covers(move) }.effect(move)

    private fun Act.typed(number: Int) = made((choices().single().move as Move.Write).copy(text = "$number"))

    /** With whatever happens by itself before someone has something to do, or it is over. */
    private fun Act.settled(): Act = if (turn == null) onward()?.settled() ?: this else this

    private fun row(price: Int, due: Set<Seat> = seats(3).toSet()) = ContestantsRow(costing(price), seats(3), due, Notice("")).settled() as ContestantsRow

    private fun ContestantsRow.bidding(vararg bids: Int) = bids.fold(this as Act) { act, bid -> act.typed(bid) }.settled() as ContestantsRow

    @Test
    fun theClosestBidWithoutGoingOverWinsThePrize() {
        val row = row(1_000).bidding(1_001, 700, 701)

        assertEquals(mapOf(cat to 1_000), row.winnings)
        assertEquals(cat, row.next)
    }

    @Test
    fun anExactBidWinsABonus() = assertEquals(mapOf(bob to 1_500), row(1_000).bidding(999, 1_000, 1).winnings)

    @Test
    fun noTwoBidTheSameAndNobodyBidsNothing() {
        val row = row(1_000).typed(500)

        for (bid in listOf(500, 0)) assertEquals(bob, row.typed(bid).turn)
        assertEquals("$500 is taken. Bid something else", row.typed(500).ask)
    }

    @Test
    fun onceAllAreOverEveryoneBidsAgainUnderTheLowest() {
        val again = row(1_000).bidding(3_000, 2_000, 4_000)

        assertEquals(ann, again.turn)
        assertEquals(ann, again.typed(2_000).turn)
        assertEquals(bob, again.typed(1_999).turn)
    }

    @Test
    fun aWinnerWhoHasHadTheirTurnsKeepsThePrizeAndTheNextClosestComesOnStage() {
        assertEquals(bob, row(1_000, due = setOf(ann, bob)).bidding(1_001, 700, 701).next)
        assertEquals("the least over, if all of those are", ann, row(1_000, due = setOf(ann, bob)).bidding(1_001, 1_400, 701).next)
    }

    @Test
    fun noPriceIsSeenBeforeItIsTold() {
        val row = row(1_234)
        fun Act.isTold() = "$1,234" in "${set()}$notice"

        assertTrue(!row.isTold() && !row.typed(1).isTold() && row.bidding(1, 2, 3).isTold())
    }

    @Test
    fun everyoneComesOnStageEquallyOftenAndPlaysNoGameTwiceInAFewRounds() {
        for (playthrough in playthroughs().distinctBy { it.players }) {
            val played = playthrough.matches.last().state.played

            assertEquals(setOf(if (playthrough.players == 2) 3 else if (playthrough.players < 5) 2 else 1), played.groupingBy { it.contestant }.eachCount().values.toSet())
            assertEquals(3, played.map { it::class }.distinct().size)
        }
    }

    @Test
    fun ofACrowdFourBidAtATimeAndWhoeverGoesOnStageMakesRoomForSomebodyNew() {
        val states = playthroughs().first { it.players == PriceIsRight.players.last }.matches.map { it.state }.toList()
        val rows = states.mapNotNull { (it.act as? ContestantsRow)?.inLine }.distinct()

        assertEquals(setOf(4), rows.map { it.size }.toSet())
        for ((row, next) in rows.zipWithNext()) assertEquals("three stay, after somebody new", row.filter { it in next }, next.drop(1))
        assertTrue("${rows.size} rounds", rows.size > 5)
    }

    @Test
    fun whoComesOnStageIsAlwaysSaid() {
        for (bids in listOf(intArrayOf(700, 701, 1), intArrayOf(700, 1_000, 1))) {
            assertTrue(ann.named in row(1_000, due = setOf(ann)).bidding(*bids).notice.text)
            assertTrue("Come on up!" in row(1_000).bidding(*bids).notice.text)
        }
    }

    @Test
    fun aPriceIsToldWithWhatItIsOf() {
        assertEquals("Thing for 40: $40. 15 steps left", cliff(50).notice.text)

        val told = plinko().made(flip(Plinko.digit(0))).onward()!!
        assertEquals("Thing for 35: $35. Another chip!", told.notice.text)
        assertTrue("its prize is still on stage", Panel(PanelMake.STAGE, "Thing for 35") in told.set().flatMap { it.pieces })
        assertEquals("Next up: Thing for 45", told.settled().notice.text)
    }

    @Test
    fun whateverIsPricedIsDescribed() {
        fun Act.words() = set().flatMap { it.pieces }.filterIsInstance<Panel>().map { it.words }
        fun described(kind: Kind) = Product(kind, 4_200, "$kind", "The line of a $kind")

        for (act in listOf(Plinko(listOf(Misprint(described(Kind.SMALL), "47")), seed = 1), CliffHangers(listOf(described(Kind.SMALL)), described(Kind.TRIP)), HiLo(listOf(described(Kind.GROCERY)), described(Kind.PRIZE)))) {
            assertEquals(emptyList<String>(), act.products.map { it.line } - act.words().toSet())
        }

        val showcase = Showcases(listOf(ann, bob), listOf(listOf(described(Kind.PRIZE), described(Kind.CAR)), listOf(described(Kind.TRIP))))
        assertFalse("not while it is behind its doors", "The line of a CAR" in showcase.onward()!!.words())
        assertTrue("The line of a CAR" in showcase.settled().words())
    }

    private fun plinko() = Plinko(listOf(Misprint(costing(35), "30"), Misprint(costing(45), "75"), Misprint(costing(50), "55"), Misprint(costing(60), "80")), seed = 1)

    @Test
    fun everyRightDigitWinsItsPrizeAndAChip() {
        val places = listOf(0, 1, 1, 0)
        val priced = places.fold(plinko() as Act) { act, place -> act.made(flip(Plinko.digit(place))).settled() }

        assertEquals(mapOf(ann to 35 + 45), priced.winnings)
        assertTrue(Panel(PanelMake.GREEN_LECTERN, "3", "Chips left") in priced.set().flatMap { it.pieces })
    }

    @Test
    fun aChipWinsWhatItsSlotSaysAndEndsWithinTheBoard() {
        val priced = List(4) { 0 }.fold(plinko() as Act) { act, place -> act.made(flip(Plinko.digit(place))).settled() }
        val dropping = priced.made(flip(Plinko.chip(8))) as Plinko
        assertEquals("not told before it has landed", priced.winnings, dropping.winnings)

        val path = dropping.drops.single().path
        assertEquals(16, path.first())
        assertEquals(priced.winnings.getValue(ann) + listOf(100, 500, 1_000, 0, 10_000, 0, 1_000, 500, 100)[path.last() / 2], dropping.settled().winnings[ann])
    }

    @Test
    fun aMisprintHasExactlyOneDigitRight() {
        for (product in products.filter { it.kind == Kind.SMALL && it.dollars < 100 }) for (seed in 1..20) {
            val shown = Misprint.of(product, Random(seed)).shown

            assertEquals("$product as $shown", 1, shown.indices.count { shown[it] == "${product.dollars}"[it] })
        }
    }

    private fun cliff(vararg guesses: Int) =
        guesses.fold(CliffHangers(listOf(40, 50, 60).map(::costing), costing(5_000)) as Act) { act, guess -> act.typed(guess).settled() }

    @Test
    fun theTripIsWonWhereTheGuessesAreOffByNoMoreThanTheSlopeIsLong() {
        assertEquals(mapOf(ann to 5_150), cliff(50, 40, 55).winnings)
        assertNull(cliff(50, 40, 55).turn)
    }

    @Test
    fun aClimberWhoFallsLeavesThePrizesFromBefore() {
        assertEquals(mapOf(ann to 40), cliff(50, 66).winnings)
        assertNull(cliff(50, 66).turn)
    }

    @Test
    fun aClimberWhoStandsStillIsNotHeard() = assertEquals(listOf(0, 1), listOf(cliff(40), cliff(40, 51)).map { act -> act.set().single { it.id == PileId("prop") }.rolls.single() })

    private val groceries = listOf(100, 900, 300, 800, 200, 700).map { Product(Kind.GROCERY, it, "For $it", "") }

    private fun hiLo(vararg picks: Int) = picks.fold(HiLo(groceries, costing(2_000)) as Act) { act, pick -> act.made(flip(PileId("grocery$pick"))) }.settled()

    @Test
    fun hiLoIsWonOnlyWithTheThreeDearest() {
        assertEquals(mapOf(ann to 2_000), hiLo(5, 1, 3).winnings)
        assertEquals(emptyMap<Seat, Int>(), hiLo(5, 1, 2).winnings)
        assertEquals("$3.00", groceries[2].price)
    }

    private fun wheel(results: Map<Seat, List<Int>>, inLine: List<Seat> = emptyList()) = BigWheel(seed = 1, inLine, results)

    /** With the wheel coming to rest at [sum]. */
    private fun BigWheel.spun(sum: Int) = copy(stop = BigWheel.wheel.indexOf(sum), isSpinning = true).onward() as BigWheel

    @Test
    fun theBestTwoGoOnTheBestFirst() =
        assertEquals(listOf(cat, ann), (wheel(mapOf(ann to listOf(70), bob to listOf(0), cat to listOf(95))).settled() as BigWheel).finalists)

    @Test
    fun onlyThoseWhoAreTiedForAPlaceSpinOff() {
        val tied = wheel(mapOf(ann to listOf(70), bob to listOf(70), cat to listOf(95))).settled() as BigWheel
        assertEquals(listOf(ann, bob), tied.inLine)

        val (first, second) = tied.spun(20) to tied.spun(20).spun(35)
        assertEquals("each spins once", bob, first.turn)
        assertEquals(listOf(cat, bob), (second.settled() as BigWheel).finalists)
        assertEquals(listOf(ann, bob), (first.spun(20).settled() as BigWheel).inLine)
    }

    @Test
    fun twoSpinsAddUpButOverADollarCountForNothing() {
        val once = wheel(emptyMap(), seats(3)).spun(60)
        assertEquals(listOf(BigWheel.again, BigWheel.stay), once.choices().map { it.move })

        assertEquals(listOf(80), once.spun(20).results[ann])
        assertEquals(listOf(0), once.spun(45).results[ann])
        assertEquals(listOf(60), (once.made(BigWheel.stay) as BigWheel).results[ann])
    }

    @Test
    fun aDollarWinsMoneyAndASpinForMore() {
        val perfect = wheel(emptyMap(), seats(3)).spun(60).spun(40)
        assertEquals(mapOf(ann to 1_000), perfect.winnings)
        assertEquals(ann, perfect.turn)
        assertTrue("$1.00" in perfect.set().first { it.id == PileId("lectern0") }.pieces.filterIsInstance<Panel>().map { it.words })

        assertEquals(mapOf(ann to 11_000), perfect.spun(5).winnings)
        assertEquals(bob, perfect.spun(90).turn)
        assertEquals(listOf(100), perfect.spun(90).results[ann])
    }

    @Test
    fun aDollarInASpinOffWinsAsMuch() {
        val perfect = (wheel(mapOf(ann to listOf(70), bob to listOf(70), cat to listOf(95))).settled() as BigWheel).spun(100)
        assertEquals(mapOf(ann to 1_000), perfect.winnings)
        assertEquals(ann, perfect.turn)

        val after = perfect.spun(15)
        assertEquals(mapOf(ann to 11_000), after.winnings)
        assertEquals(listOf(cat, ann), (after.spun(95).settled() as BigWheel).finalists)
    }

    @Test
    fun thoseWhoWaitForTheWheelSetTheirFirstSpinAside() {
        fun Act.setAside() = seats(3).filter { seat -> PriceIsRight.premoves(PriceIsRight.start(3, Rules.DEFAULT, seed = 1).copy(act = this), seat) == listOf(Premove(BigWheel.spin)) }

        val start = wheel(emptyMap(), seats(3))
        assertEquals(listOf(bob, cat), start.setAside())
        assertEquals("while it turns", listOf(bob, cat), start.made(BigWheel.spin).setAside())
        assertEquals(listOf(cat), start.spun(60).made(BigWheel.stay).setAside())
        assertEquals("in a spin-off", listOf(bob), wheel(mapOf(ann to listOf(70), bob to listOf(70), cat to listOf(95))).settled().setAside())
        assertEquals("for the row", emptyList<Seat>(), row(1_000).setAside())
    }

    @Test
    fun aSpinTellsNothingOfTheNext() {
        val pairs = (1L..40_000).map { seed ->
            generateSequence(wheel(emptyMap(), seats(2)).copy(seed = seed)) { (it.copy(sums = emptyList()).made(BigWheel.spin) as BigWheel).copy(isSpinning = false) }.drop(1).take(2).map { it.stop }.toList()
        }

        val times = pairs.groupingBy { it }.eachCount()
        assertEquals("every pair of numbers", 400, times.size)
        assertTrue("$times", times.values.all { it in 50..150 })
    }

    /** Ann and Bob, with showcases for 20,000 and 30,000. */
    private fun showcases() = Showcases(listOf(ann, bob), listOf(20_000, 30_000).map { listOf(costing(it, kind = Kind.CAR)) }).settled()

    @Test
    fun theBetterSpinnerMayPassTheFirstShowcaseOn() {
        assertEquals(listOf(ann, bob), listOf(Showcases.mine, Showcases.yours).map { showcases().made(it).turn })
        assertEquals(listOf(ann, bob), (showcases().made(Showcases.yours).typed(1).settled().typed(1) as Showcases).owners.reversed())
    }

    private fun bids(first: Int, second: Int) = showcases().made(Showcases.mine).typed(first).settled().typed(second).settled().winnings

    @Test
    fun theCloserWithoutGoingOverWinsTheirOwnShowcase() {
        assertEquals(mapOf(ann to 20_000), bids(18_000, 20_000))
        assertEquals(mapOf(bob to 30_000), bids(20_001, 1))
        assertEquals("both are over", emptyMap<Seat, Int>(), bids(20_001, 30_001))
        assertEquals("both are as close", mapOf(ann to 20_000, bob to 30_000), bids(19_000, 29_000))
        assertEquals("however close", mapOf(ann to 20_000, bob to 30_000), bids(19_900, 29_900))
    }

    @Test
    fun withinTwoHundredAndFiftyDollarsBothAreWon() = assertEquals(mapOf(ann to 50_000), bids(19_750, 5))

    @Test
    fun theMostWinningsWin() {
        val over = PriceIsRight.start(3, Rules.DEFAULT, seed = 1).copy(won = listOf(5, 9, 7), isDone = true)

        assertEquals(outcomeOf(listOf(setOf(bob), setOf(cat), setOf(ann))), PriceIsRight.outcome(over))
    }

    @Test
    fun aDeviceThatRemembersSeesNoProductAgainWhileThereAreOthers() {
        val first = PriceIsRight.drew(PriceIsRight.start(4, Rules.DEFAULT, 1, emptyList()))
        val second = PriceIsRight.drew(PriceIsRight.start(4, Rules.DEFAULT, 2, first))

        assertEquals(first.distinct(), first)
        assertEquals(emptySet<String>(), first.toSet() intersect second.toSet())
    }

    @Test
    fun everyProductIsFitToPrint() {
        assertEquals(products.map { it.name }.distinct(), products.map { it.name })
        for (product in products) assertTrue("$product", product.name.length <= 28 && product.line.length <= 70 && product.cents > 0 && (product.kind == Kind.GROCERY || product.cents % 100 == 0))
    }
}
