package com.sqftware.gamenight.games.spades

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.Tricks
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.collecting
import com.sqftware.gamenight.cards.playable
import com.sqftware.gamenight.cards.playing
import com.sqftware.gamenight.cards.sayable
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.partners
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpadesContractTest : CardGameContract<SpadesState>(Spades) {
    /** Nobody who bids nil plays to keep it. */
    override val statsBeyondRandomPlay = setOf("Nils made")

    override fun pack(players: Int, rules: Rules) = Spades.packFor(rules)

    /** Bids left to chance come to twice the tricks there are, so that both sides would lose points forever. */
    override fun choose(snapshot: Snapshot, random: Random): Move {
        val modest = snapshot.moves.filter { it == Spades.bidding(2) || it == Spades.bidding(3) }

        return (if (modest.isEmpty() || random.nextInt(50) == 0) snapshot.moves else modest).random(random)
    }
}

class SpadesTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)
    private val d = Seat(3)

    /** Two tricks: the first seat's, then the second's. */
    private val twoTricks = listOf("AC 3H", "2C KH", "3C 5H", "4C 6H")

    private fun dealt(hands: List<String> = twoTricks, rules: Rules = Rules.DEFAULT) =
        hands.map(::cards).let { Spades.deal(it, standardDeck() - it.flatten().toSet(), rules) }

    private fun SpadesState.bidding(vararg words: String) = words.foldIndexed(this) { index, state, word -> Spades.making(state, Seat(index), Spades.bidding(word.toIntOrNull() ?: 0)) }

    private fun SpadesState.playing(text: String) = Spades.playing(this, text)

    private fun SpadesState.playingBoth() = playing("AC 2C 3C 4C 3H KH 5H 6H")

    private fun SpadesState.scoring(ours: Int, theirs: Int) = copy(scores = partners.zip(listOf(ours, theirs)).toMap())

    private fun SpadesState.bags(ours: Int) = copy(bags = partners.zip(listOf(ours, 0)).toMap())

    private fun scores(vararg bids: String) = dealt().bidding(*bids).playingBoth().scores.values.toList()

    @Test
    fun everySeatIsDealtThirteenAndTheSeatAfterTheDealerBidsFirst() {
        val start = Spades.start(players = 4, Rules.DEFAULT, seed = 1)

        assertEquals(List(4) { 13 }, seats(4).map { start.tricks.table[Tricks.hand(it)].size })
        assertEquals(listOf("Bid nil") + (1..13).map { "Bid $it" }, Spades.sayable(start, b))
        assertEquals(Notice("How many tricks will you take?"), Spades.notice(start, b))
        assertEquals(listOf(emptyList<Move>(), emptyList()), listOf(a, c).map { Spades.legalMoves(start, it) })
        assertNull(Spades.notice(start, a))
    }

    @Test
    fun eachSeatBidsInTurnForAllToSeeAndThenTheFirstLeads() {
        val bid = dealt().bidding("3", "Nil", "2", "5")

        assertEquals(listOf("3", "Nil", "2", "5"), Spades.facts(bid, a).filter { it.label == "Bid" }.map(Fact::value))
        assertEquals(cards("AC 3H").toSet(), Spades.playable(bid, a))
    }

    @Test
    fun aSpadeWinsATrickAndLeadsOnlyOnceOneIsPlayedOrForWantOfAnythingElse() {
        fun dealt(vararg hands: String) = dealt(hands.toList()).bidding("1", "1", "1", "1")

        val unbroken = dealt("AC 3S KD", "2C", "2S 5H", "4C")
        assertEquals(cards("AC KD").toSet(), Spades.playable(unbroken, a))
        assertEquals(Notice("wins the trick", c), Spades.notice(unbroken.playing("AC 2C 2S 4C"), a))

        val broken = dealt("2C", "3C", "4S KS 9D", "AC").playing("2C 3C 4S AC")
        assertEquals(cards("KS 9D").toSet(), Spades.playable(broken, c))

        val onlySpades = dealt("AS KS", "2C", "3C", "4C")
        assertEquals(cards("AS KS").toSet(), Spades.playable(onlySpades, a))

        assertEquals(listOf("You can't lead a spade yet", "", ""), listOf(unbroken to a, broken to c, onlySpades to a).map { (state, seat) -> Spades.view(Spades.collecting(state), seat).ask })
    }

    @Test
    fun aSideScoresTenForEachTrickItBidsAndOneForEachOver() {
        val hands = listOf("AC KC QC", "2C 5C 8C", "3C 6C 9C", "4C 7C 10C")
        fun over(bid: String) = dealt(hands).bidding(bid, "1", "1", "1").playing("AC 2C 3C 4C KC 5C 6C 7C QC 8C 9C 10C")

        assertEquals(listOf(30, -20), over(bid = "2").scores.values.toList())
        assertEquals(listOf(21, -20), over(bid = "1").scores.values.toList())
        assertEquals(listOf(-40, -20), over(bid = "3").scores.values.toList())
        assertEquals(listOf(1, 0), over(bid = "1").bags.values.toList())
    }

    @Test
    fun aNilKeptWinsAHundredAndABrokenOneCostsItBesideThePartnersBid() {
        assertEquals(listOf(10 + 100, 10 + 100), scores("1", "1", "Nil", "Nil"))
        // The trick that breaks a nil is a bag, and no help to its partner's bid
        assertEquals(listOf(-10 + 1 - 100, 10 + 100), scores("Nil", "1", "1", "Nil"))
        assertEquals(listOf(-100 + 100 + 1, 10 + 100), scores("Nil", "1", "Nil", "Nil"))
    }

    @Test
    fun partnersMakeTheirBidTogether() {
        val hands = listOf("AC 3H", "2C 4H", "3C KH", "4C 6H")

        val over = dealt(hands).bidding("1", "1", "1", "2").playing("AC 2C 3C 4C 3H 4H KH 6H")

        assertEquals(listOf(20, -30), over.scores.values.toList())
        assertEquals(Notice("and partner miss their bid", b), Spades.notice(over, a))
        assertEquals(List(4) { listOf(nextHand) }, seats(4).map { Spades.legalMoves(over, it) })
    }

    @Test
    fun theTenthBagCostsAHundredAndTheCountStartsAgain() {
        val over = dealt().bags(ours = 9).scoring(200, 0).bidding("Nil", "1", "Nil", "Nil").playingBoth()

        assertEquals(200 + 1 - 100, over.scores.getValue(setOf(a, c)))
        assertEquals(0, over.bags.getValue(setOf(a, c)))
    }

    @Test
    fun theTableIsToldHowBothSidesDid() {
        fun told(vararg bids: String) = Spades.notice(dealt().bidding(*bids).playingBoth(), a)

        assertEquals(Notice("Both sides make their bids"), told("1", "1", "Nil", "Nil"))
        assertEquals(Notice("Both sides miss their bids"), told("2", "1", "Nil", "1"))
        assertEquals(Notice("and partner miss their bid", a), told("1", "1", "1", "Nil"))
        // A nil that is broken is a bid missed, even where its partner's is made
        assertEquals(Notice("and partner miss their bid", a), told("Nil", "1", "1", "Nil"))
    }

    @Test
    fun aSideIsToldHowNearItsBidItIsAndThenWhatTheHandCameTo() {
        fun SpadesState.told(label: String) = Spades.facts(this, a).filter { it.label == label }.map { it.value to it.seats }

        val bid = dealt().bidding("1", "1", "2", "Nil")
        assertEquals(listOf("1 of 3", "0 of 1").zip(partners), bid.playing("AC 2C 3C 4C").told("Tricks"))
        assertEquals(listOf("50", "-20").zip(partners), bid.scoring(50, -20).told("Score"))
        assertEquals(listOf("20 (-30)", "90 (+110)").zip(partners), bid.scoring(50, -20).playingBoth().told("Score"))
        assertEquals("the bags make room for the change", listOf(2, 0), listOf(bid, bid.playingBoth()).map { it.told("Bags").size })
    }

    @Test
    fun theTrickThatBreaksANilIsToldAndIsNoneOfItsSidesBid() {
        val broken = dealt().bidding("Nil", "1", "2", "1").playing("AC 2C 3C 4C")

        assertEquals(Notice("breaks their nil!", a), Spades.notice(broken, b))
        assertEquals(listOf(Fact("Bid", "Nil, broken", setOf(a)), Fact("Tricks", "0 of 2", setOf(a, c))), Spades.facts(broken, b).filter { a in it.seats && it.label in setOf("Bid", "Tricks") })
    }

    @Test
    fun theNextSeatDealsTheNextHandAndTheScoresAreKept() {
        val next = Spades.making(dealt().bidding("1", "1", "1", "1").playingBoth(), d, nextHand)

        assertEquals(a, next.dealer)
        assertEquals(emptyMap<Seat, Int>(), next.bids)
        assertEquals(listOf(-20, -20), next.scores.values.toList())
        assertEquals(14, Spades.sayable(next, b).size)
    }

    @Test
    fun theSideThatReachesTheTargetWithMorePointsWinsAndSidesLevelPlayOn() {
        fun over(ours: Int, theirs: Int, target: Int = 500) = dealt(rules = Rules.DEFAULT.with(Spades.targetOption, target)).scoring(ours, theirs).bidding("1", "1", "Nil", "Nil").playingBoth()

        assertNull(Spades.outcome(over(380, 380)))
        assertNull(Spades.outcome(over(400, 400)))
        assertEquals(outcomeOf(listOf(setOf(b, d), setOf(a, c)), tied = emptySet()), Spades.outcome(over(400, 420)))
        assertEquals(Notice("and partner win the game", b), Spades.notice(over(400, 420), a))
        assertEquals("It's a tie at", Spades.notice(over(490, 490), a)?.text?.take(13))
        assertEquals(outcomeOf(listOf(setOf(a, c), setOf(b, d)), tied = emptySet()), Spades.outcome(over(200, 0, target = 300)))
        assertEquals(emptyList<Move>(), Spades.legalMoves(over(400, 420), a))
    }

    @Test
    fun aTableWithoutNilBidsAtLeastOne() {
        val start = Spades.start(players = 4, Rules.DEFAULT.with(Spades.nilOption, false), seed = 1)

        assertEquals((1..13).map { "Bid $it" }, Spades.sayable(start, b))
        assertEquals(1, Spades.making(start, b, Spades.bidding(1)).bids[b])
    }

    @Test
    fun bagsMayCostNothing() {
        val dealt = dealt(rules = Rules.DEFAULT.with(Spades.bagsOption, false)).bags(ours = 9).scoring(200, 0)
        val over = dealt.bidding("Nil", "1", "Nil", "Nil").playingBoth()

        assertEquals(200 + 1, over.scores.getValue(setOf(a, c)))
        assertEquals(emptyList<Fact>(), Spades.facts(dealt, a).filter { it.label == "Bags" })
    }

    @Test
    fun spadesMayLeadAtAnyTime() {
        val dealt = dealt(listOf("AC 3S KD", "2C", "2S 5H", "4C"), Rules.DEFAULT.with(Spades.breakFirst, false)).bidding("1", "1", "1", "1")

        assertEquals(cards("AC 3S KD").toSet(), Spades.playable(dealt, a))
    }

    @Test
    fun jokersAreTheHighestSpadesWithTheRedOneOnTop() {
        fun dealt(vararg hands: String) = dealt(hands.toList()).bidding("1", "1", "1", "1")

        assertEquals(d, dealt("2S", "AS", "*S", "*H").playing("2S AS *S *H").tricks.winner)
        assertEquals("a joker follows spades", cards("*H").toSet(), Spades.playable(dealt("2S", "*H 5H", "3S", "4S").playing("2S"), b))
        assertEquals("and is no heart", cards("5H").toSet(), Spades.playable(dealt("2H", "*H 5H", "3H", "4H").playing("2H"), b))
        assertEquals("nor leads before a spade is played", cards("5H").toSet(), Spades.playable(dealt("*H 5H", "2C", "3C", "4C"), a))
        assertEquals("but breaks them", cards("3S 5H").toSet(), Spades.playable(dealt("*H 3S 5H", "2C", "3C", "4C KC").let { Spades.playing(it.copy(tricks = it.tricks.copy(leader = d)), "4C *H 2C 3C") }, a))
    }

    @Test
    fun eachNilIsToldAsItsBiddersAlone() {
        val start = dealt(listOf("AC", "2C", "3C", "4C")).scoring(0, 450).bidding("Nil", "1", "1", "Nil")
        val plays = seats(4).map { it to Move.Play(Tricks.hand(it), listOf(0), Tricks.played(it)) }
        val told = Spades.results(start, players = 4, *plays.toTypedArray())

        assertEquals(listOf(1, 0, 0, 0), told.line("Nils broken"))
        assertEquals(listOf(0, 0, 0, 1), told.line("Nils made"))
        assertEquals(listOf(0, 1, 1, 0), told.line("Tricks bid"))
        assertEquals(listOf(null, 90, null, 90), told.line("Best hand"))
    }
}
