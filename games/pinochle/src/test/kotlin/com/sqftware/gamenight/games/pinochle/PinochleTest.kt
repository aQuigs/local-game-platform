package com.sqftware.gamenight.games.pinochle

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.Tricks
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.playable
import com.sqftware.gamenight.cards.playing
import com.sqftware.gamenight.cards.sayable
import com.sqftware.gamenight.games.pinochle.Pinochle.beatOption
import com.sqftware.gamenight.games.pinochle.Pinochle.layDown
import com.sqftware.gamenight.games.pinochle.Pinochle.passingOption
import com.sqftware.gamenight.games.pinochle.Pinochle.places
import com.sqftware.gamenight.games.pinochle.Pinochle.playOn
import com.sqftware.gamenight.games.pinochle.Pinochle.targetOption
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.giveUpHand
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PinochleContractTest : CardGameContract<PinochleState>(Pinochle) {
    override fun pack(players: Int, rules: Rules) = Pinochle.deck

    /** The view says what each meld is, and what the kitty's place and the cards set aside are for by now. */
    override fun asOnTable(pile: PileView) = when {
        pile.id.name.startsWith("meld") -> pile.copy(label = "Meld")
        pile.id == Tricks.undealt -> pile.copy(label = "Kitty")
        pile.label == "To discard" -> pile.copy(label = "To pass")
        else -> pile
    }

    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))
}

class PinochleTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)
    private val d = Seat(3)

    /** Alone, without a meld in spades, and one trick each to play. */
    private fun alone(vararg hands: String = arrayOf("AC", "10C", "KC"), rules: Rules = Rules.DEFAULT) = Pinochle.deal(hands.map(::cards), rules = rules)

    private fun PinochleState.saying(seat: Seat, vararg words: String) = words.fold(this) { state, word -> Pinochle.making(state, seat, Pinochle.legalMoves(state, seat).single { (it as? Move.Say)?.word == word }) }

    /** With the first seat to bid it for 250, and to play this trump. */
    private fun PinochleState.bidding(trump: String = "Spades", bid: String = "Bid 250"): PinochleState {
        val won = tricks.playing.drop(1).fold(saying(a, bid)) { state, seat -> state.saying(seat, "Pass") }

        return won.copy(step = Step.TRUMP).saying(a, trump)
    }

    private fun PinochleState.laying() = tricks.playing.filter { Pinochle.legalMoves(this, it) == listOf(layDown) }.fold(this) { state, seat -> Pinochle.making(state, seat, layDown) }

    private fun PinochleState.playingOn() = laying().run { Pinochle.making(this, a, playOn) }

    private fun PinochleState.playing(text: String) = Pinochle.playing(this, text)

    private fun PinochleState.scoring(vararg points: Int) = copy(scores = scores.keys.zip(points.toList()).toMap())

    private fun PinochleState.told(label: String, seat: Seat = a) = Pinochle.facts(this, seat).filter { it.label == label }.map { it.value }

    private fun PinochleState.held(pile: PileId) = tricks.table[pile]

    private fun PinochleState.cameTo(side: Set<Seat>) = tricks.playing.map { Pinochle.view(this, it).scoreOf(side) }.distinct().single()

    private val withoutPassing = Rules.DEFAULT.with(passingOption, false)

    @Test
    fun theWholePackIsDealtToFourAndAllButTheKittyToThree() {
        fun dealt(players: Int) = Pinochle.start(players, Rules.DEFAULT, seed = 1).run { seats(players).map { held(Tricks.hand(it)).size } + held(Tricks.undealt).size }

        assertEquals(48, Pinochle.deck.size)
        assertEquals(listOf(12, 12, 12, 12, 0), dealt(4))
        assertEquals(listOf(15, 15, 15, 3), dealt(3))

        val first = Pinochle.start(3, Rules.DEFAULT, seed = 1)
        assertEquals("the deal goes around", listOf(b, c), listOf(first, Pinochle.making(first.copy(step = Step.OVER), c, nextHand)).map { it.auction.turn })
    }

    @Test
    fun bidsGoAroundByTensUntilOneIsLeft() {
        val start = alone()
        assertEquals(listOf("Bid 250", "Bid 260", "Bid 270"), Pinochle.sayable(start, a).take(3))
        assertEquals("Pass", Pinochle.sayable(start, a).last())
        assertEquals(emptyList<Move>(), Pinochle.legalMoves(start, b))

        val jumped = start.saying(a, "Bid 250").saying(b, "Bid 300")
        assertEquals("Bid 310", Pinochle.sayable(jumped, c).first())
        val passed = jumped.saying(c, "Pass")
        assertEquals(listOf("Bid 250" to setOf(a), "Bid 300" to setOf(b), "Passed" to setOf(c)), Pinochle.facts(passed, a).filter { it.label in setOf("Bid", "Passed") }.map { "${it.label} ${it.value}".trim() to it.seats })

        val won = passed.saying(a, "Pass")
        assertEquals(Notice("wins the bid at 300", b), Pinochle.notice(won, a))
        assertEquals(listOf(b, listOf("300")), listOf(won.auction.winner, won.told("Bid")))
    }

    @Test
    fun theDealerIsStuckWith250WhereNobodyBids() {
        val stuck = alone().saying(a, "Pass").saying(b, "Pass")

        assertEquals(c, stuck.auction.winner)
        assertEquals(Notice("is stuck with 250", c), Pinochle.notice(stuck, a))
        assertEquals(250, stuck.auction.high)
    }

    @Test
    fun ofThreeTheBidderShowsTheKittyTakesItAndDiscardsAsMany() {
        val start = Pinochle.deal(listOf("AC 9C 9D", "10C", "KC").map(::cards), kitty = cards("AS KS 9S"))
        val won = start.saying(a, "Bid 250").saying(b, "Pass").saying(c, "Pass")
        assertEquals("everyone sees it", listOf(cards("AS KS 9S")), listOf(Pinochle.view(won, b).piles.single { it.label == "Kitty" }.pieces))

        val taken = Pinochle.making(won, a, Pinochle.legalMoves(won, a).single())
        assertEquals("Pick 3 to discard", Pinochle.view(taken, a).ask)

        fun PinochleState.discarding(text: String) = Pinochle.making(this, a, Move.Play(Tricks.hand(a), cards(text).map { held(Tricks.hand(a)).indexOf(it) }.sorted(), Tricks.passed(a), word = "Discard"))
        val some = taken.discarding("9C 9D")
        assertEquals("Pick 1 more to discard", Pinochle.view(some, a).ask)
        assertEquals("To discard" to cards("9C 9D"), Pinochle.view(some, a).pile(Tricks.passed(a))?.run { label to pieces })
        assertEquals("they may come back", 6, Pinochle.making(some, a, Move.Take(Tricks.passed(a), Tricks.hand(a), "Take back")).held(Tricks.hand(a)).size)

        val buried = some.discarding("KS")
        assertEquals("Discards" to List(3) { null }, Pinochle.view(buried, b).pile(Tricks.undealt)?.run { label to pieces })
        assertEquals(Suit.entries.map { it.word }, Pinochle.sayable(buried, a))
        assertEquals(cards("AC AS 9S").toSet(), buried.held(Tricks.hand(a)).toSet())

        // The king counts for the bidder, who alone is told before the hand is over
        val laid = buried.saying(a, "Spades").laying()
        assertEquals("Need 230", Pinochle.view(laid, a).ask)
        val led = Pinochle.making(laid, a, playOn)
        assertEquals(listOf("10 of 240", "0", "0"), led.told("Tricks"))
        assertEquals(List(2) { listOf("0 of 240", "0", "0") }, listOf(b, c).map { led.told("Tricks", it) })
        assertEquals("nor whoever looks on at the same phone", listOf("0", "0"), Pinochle.view(led, a).unpeeked.facts.filter { it.label == "Tricks" }.map { it.value })
        val over = led.copy(tricks = led.tricks.copy(table = led.tricks.table.move(Tricks.hand(a), listOf(1, 2), Tricks.won(a)))).playing("AC 10C KC")
        assertEquals(listOf("60", "0", "0"), over.told("Tricks"))
    }

    @Test
    fun partnersPassFourCardsAndGetFourBack() {
        val hands = listOf("AC 9C 9D 9H JC", "10C", "AS 10S KS QS JS", "KC")
        val named = Pinochle.deal(hands.map(::cards)).bidding()

        assertEquals(listOf("", "", "Pick 4 to pass", ""), seats(4).map { Pinochle.view(named, it).ask })
        fun PinochleState.passing(seat: Seat) = Pinochle.making(this, seat, Move.Play(Tricks.hand(seat), listOf(0, 1, 2, 3), Tricks.passed(seat), word = "Pass"))
        val given = named.passing(c)
        assertEquals(9, given.held(Tricks.hand(a)).size)

        val returned = given.passing(a)
        assertEquals(listOf(cards("JC AS 10S KS QS").toSet(), cards("JS AC 9C 9D 9H").toSet()), listOf(a, c).map { returned.held(Tricks.hand(it)).toSet() })
        assertEquals(Step.MELD, returned.step)
        assertEquals("nothing is passed at a table that does not", Step.MELD, Pinochle.deal(hands.map(::cards), rules = withoutPassing).bidding().step)
    }

    @Test
    fun everyoneLaysDownWhatTheyHoldForAllToSeeAndTakesItUpAgain() {
        val named = alone("AS 10S KS QS JS JD", "KC QC AD AD AD AD", "9H 9H 9H 9H 9H 9H").bidding()
        assertEquals("only those with a meld", listOf(listOf(layDown), listOf(layDown), emptyList()), seats(3).map { Pinochle.legalMoves(named, it) })
        assertEquals(emptyList<String>(), named.told("Meld"))

        val laid = named.laying()
        assertEquals(listOf("Run + Pinochle" to "150 + 40", "Marriage" to "20"), Pinochle.view(laid, c).piles.filter { it.id.name.startsWith("meld") }.map { it.label to it.tally })
        assertEquals(cards("AS 10S KS QS JS JD"), laid.held(places(a).first()))
        assertEquals(listOf("190", "20", "0"), laid.told("Meld"))
        assertEquals("Need 60", Pinochle.view(laid, a).ask)
        assertEquals(listOf(giveUpHand, playOn), Pinochle.legalMoves(laid, a))

        val led = Pinochle.making(laid, a, playOn)
        assertEquals(listOf(6, 6, 6), seats(3).map { led.held(Tricks.hand(it)).size })
        assertEquals(a, led.tricks.turn)
    }

    @Test
    fun aBidOutOfReachOrGivenUpCostsItAndTheOthersKeepTheirMelds() {
        val laid = alone("9C 10C", "KC QC", "KH QH").bidding(bid = "Bid 260").laying()

        assertEquals("not even with every trick", listOf(giveUpHand), Pinochle.legalMoves(laid, a))
        val over = Pinochle.making(laid, a, giveUpHand)
        assertEquals(listOf(-260, 20, 20), over.scores.values.toList())
        assertEquals(Notice("gives up the hand and loses 260", a), Pinochle.notice(over, b))
        assertEquals(List(3) { listOf(nextHand) }, seats(3).map { Pinochle.legalMoves(over, it) })
    }

    @Test
    fun aTenBeatsAKingAndHasToWhereTheTableSaysSo() {
        fun playable(rules: Rules) = Pinochle.playable(alone("KC", "AC 10C QC AS", "9D", rules = rules).bidding().playingOn().playing("KC"), b)

        assertEquals(cards("AC 10C").toSet(), playable(Rules.DEFAULT))
        assertEquals(cards("AC 10C QC").toSet(), playable(Rules.DEFAULT.with(beatOption, false)))
    }

    @Test
    fun onlyACardThatMayFollowSoFarIsSetAside() {
        val melding = alone("KC", "AC 10C QC AS", "9D").bidding()
        assertEquals("before play", List(3) { emptyList<Move>() }, seats(3).map { seat -> Pinochle.premoves(melding, seat).map { it.first } })

        fun PinochleState.setAside(seat: Seat) = Pinochle.premoves(this, seat).map { held(Tricks.hand(seat))[(it.first as Move.Play).positions.single()] }.toSet()
        val leading = alone("KC", "9D", "AC 10C QC AS").bidding().playingOn()
        assertEquals("any while nothing is led, but none for whoever leads", listOf(emptySet(), cards("9D").toSet(), cards("AC 10C QC AS").toSet()), seats(3).map { leading.setAside(it) })
        assertEquals("what beats the king", cards("AC 10C").toSet(), leading.playing("KC").setAside(c))
    }

    @Test
    fun theBidderScoresAllOfItOrLosesTheBid() {
        val hands = arrayOf("AS 10S KS QS JS JD", "9C 9C KC QC 9C 9C", "9D 9D 9D 9D 9D AH")
        fun over(bid: String) = alone(*hands).bidding(bid = bid).playingOn().playing("AS 9C 9D 10S 9C 9D KS 9C 9D QS 9C 9D JS KC 9D JD QC AH")

        // Six tricks: three counters, the king that fell and the ace led to, and the last
        assertEquals(listOf(190 + 60, 0, 0), over("Bid 250").scores.values.toList())
        assertEquals(Notice("makes 250 with 250", a), Pinochle.notice(over("Bid 250"), b))
        assertEquals(listOf(-260, 0, 0), over("Bid 260").scores.values.toList())
        assertEquals(Notice("goes set, 10 short of 260", a), Pinochle.notice(over("Bid 260"), b))
        assertEquals(listOf("-260 (-260)", "0 (0)", "0 (0)"), over("Bid 260").told("Score"))
    }

    @Test
    fun theResultTellsEachScoreAndNotTheBid() {
        val three = alone("9C 10C", "KC QC", "KH QH").bidding(bid = "Bid 260").laying()
        assertEquals(listOf("Score -260", "Score 20"), listOf(a, b).map { Pinochle.making(three, a, giveUpHand).cameTo(setOf(it)) })

        val four = Pinochle.deal(listOf("9C", "KC QC", "9H", "KH QH").map(::cards), rules = withoutPassing).bidding(bid = "Bid 260").laying()
        val over = Pinochle.making(four, a, giveUpHand)
        assertEquals(listOf("Score -260", "Score 40"), listOf(over.cameTo(setOf(a, c)), over.cameTo(setOf(b, d))))
    }

    @Test
    fun noGoalIsToldWhereTheMeldsCoverTheBid() {
        val laid = alone("AS AS 10S 10S KS KS QS QS JS JS", "9C", "9D").bidding().laying()

        assertEquals("Need 0", Pinochle.view(laid, a).ask)
        assertEquals(listOf("0", "0", "0"), Pinochle.making(laid, a, playOn).told("Tricks"))
    }

    @Test
    fun whoeverTakesNothingLosesTheirMeldsButForNinesOfTrump() {
        val over = alone("AS AS", "9S 9S", "KC QC").bidding().copy(step = Step.PLAY).playing("AS 9S KC AS 9S QC")

        assertEquals(listOf(20, 0), listOf(b, c).map { over.scores.getValue(setOf(it)) })
    }

    @Test
    fun aBidderWhoMadeItWinsPastTheTargetWhateverAnotherHas() {
        fun outcome(vararg points: Int, players: Int = 3, target: Int = 1500, bidMade: Boolean = true) =
            Pinochle.deal(List(players) { emptyList() }, rules = Rules.DEFAULT.with(targetOption, target)).bidding().scoring(*points)
                .run { copy(step = Step.OVER, earned = scores.mapValues { if (bidMade) 250 else -250 }) }.run { Pinochle.outcome(this) to Pinochle.notice(this, a) }

        assertNull(outcome(1400, 1490, 0).first)
        assertEquals(listOf(setOf(a), setOf(b), setOf(c)), outcome(1500, 1700, 1600).first?.places)
        assertEquals("won the bid", outcome(1500, 1700, 1600).first?.tiebreaks?.get(0))
        assertEquals(outcomeOf(listOf(setOf(c), setOf(b), setOf(a)), tied = emptySet()), outcome(1400, 1550, 1600).first)
        assertEquals("not after losing the bid", outcomeOf(listOf(setOf(c), setOf(b), setOf(a)), tied = emptySet()), outcome(1500, 1700, 1800, bidMade = false).first)
        assertEquals("nor for second place", outcomeOf(listOf(setOf(c), setOf(a, b)), tied = setOf(1)), outcome(1400, 1400, 1600).first)
        assertEquals(outcomeOf(listOf(setOf(a, c), setOf(b, d)), tied = emptySet()), outcome(1010, 900, players = 4, target = 1000).first)
        assertEquals(null to Notice("It's a tie at 1550, so play another hand"), outcome(1400, 1550, 1550))
    }

    @Test
    fun theStatsTellWhoBidAndMadeIt() {
        val last = alone("AS 10S KS QS JS", "KC", "9D").bidding().playingOn().scoring(1400, 0, 0)
        val one = last.copy(tricks = last.tricks.copy(table = last.tricks.table.move(Tricks.hand(a), listOf(1, 2, 3, 4), Tricks.won(a))), auction = last.auction.copy(bids = mapOf(a to 180)))
        val told = Pinochle.results(one, players = 3, *seats(3).map { it to Move.Play(Tricks.hand(it), listOf(0), Tricks.played(it)) }.toTypedArray())

        assertEquals(listOf(1, 0, 0), told.line("Bids won"))
        assertNull(told.line("Times set"))
        assertEquals(listOf(150, null, null), told.line("Best meld"))
    }
}
