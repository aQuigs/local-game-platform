package com.sqftware.gamenight.games.euchre

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Fact
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.Suit
import com.sqftware.gamenight.cards.Tricks
import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.making
import com.sqftware.gamenight.cards.nextHand
import com.sqftware.gamenight.cards.partners
import com.sqftware.gamenight.cards.playable
import com.sqftware.gamenight.cards.playing
import com.sqftware.gamenight.cards.sayable
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EuchreContractTest : CardGameContract<EuchreState>(Euchre) {
    override fun pack(players: Int, rules: Rules) = Euchre.packFor(rules)
}

/** The last seat deals, so the first speaks first and leads. */
class EuchreTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)
    private val d = Seat(3)

    /** With hearts trump the first seat holds its five highest cards, so it takes every trick. */
    private val strong = listOf("JH JD AH KH QH", "9C 10C JC QC KC", "9S 10S JS QS KS", "9D 10D QD KD AD")

    private fun dealt(hands: List<String> = strong, turnedUp: String = "9H", rules: Rules = Rules.DEFAULT): EuchreState {
        val held = hands.map(::cards)

        return Euchre.deal(held, Euchre.packFor(rules) - held.flatten().toSet() - card(turnedUp), cards(turnedUp), rules)
    }

    private fun EuchreState.saying(seat: Seat, word: String) = Euchre.making(this, seat, CardMove.Say(word))

    private fun EuchreState.passing(times: Int) = (0..<times).fold(this) { state, pass -> state.saying(Seat(pass % 4), "Pass") }

    private fun EuchreState.discarding(text: String) =
        Euchre.making(this, dealer, CardMove.Play(Tricks.hand(dealer), listOf(held(dealer).indexOf(card(text))), Tricks.undealt))

    private fun EuchreState.playing(text: String) = Euchre.playing(this, text)

    private fun EuchreState.held(seat: Seat) = tricks.table[Tricks.hand(seat)]

    private fun EuchreState.scoring(ours: Int, theirs: Int) = copy(scores = partners.zip(listOf(ours, theirs)).toMap())

    /** Tricks about to be played with hearts trump, in hands as short as a test needs. */
    private fun inHearts(vararg hands: String) = dealt(hands.toList(), turnedUp = "QH").copy(trump = Suit.HEARTS, maker = Maker(a, alone = false))

    /** Nobody is to act but [seat], which may say [words]. */
    private fun EuchreState.assertSays(seat: Seat, vararg words: String) {
        assertEquals(listOf(seat), seats(4).filter { Euchre.legalMoves(this, it).isNotEmpty() })
        assertEquals(words.toList(), Euchre.sayable(this, seat))
    }

    @Test
    fun everySeatIsDealtFiveOfTheNinesAndUpAndOneMoreIsTurnedUp() {
        val start = Euchre.start(players = 4, Rules.DEFAULT, seed = 1)

        assertEquals(24, start.tricks.table.cards.toSet().size)
        assertEquals(List(4) { 5 }, seats(4).map { start.held(it).size })
        assertEquals(listOf(1, 3), listOf(Tricks.turnedUp, Tricks.undealt).map { start.tricks.table[it].size })
        start.assertSays(b, "Order up", "Pass")
    }

    @Test
    fun aSeatOrdersUpTheCardTurnedUpAndTheDealerTakesItAndDiscards() {
        val passed = dealt().passing(1)
        passed.assertSays(b, "Order up", "Pass")
        assertEquals(Notice("passes", a), Euchre.notice(passed, c))

        val ordered = passed.saying(b, "Order up")
        ordered.assertSays(b, "With partner", "Alone")
        assertEquals(Notice("orders it up", b), Euchre.notice(ordered, c))

        val taken = ordered.saying(b, "With partner")
        assertEquals(cards("9D 10D QD KD AD 9H"), taken.held(d))
        assertEquals(listOf(Notice("orders it up", b), Notice("Pick a card to discard")), listOf(c, d).map { Euchre.notice(taken, it) })
        assertEquals(listOf(0, 0, 0, 6), seats(4).map { Euchre.legalMoves(taken, it).size })

        val discarded = taken.discarding("9D")
        assertEquals(cards("10D QD KD AD 9H"), discarded.held(d))
        assertEquals(card("9D"), discarded.tricks.table[Tricks.undealt].last())
        assertEquals(5, Euchre.playable(discarded, a).size)
        assertEquals(
            listOf(Fact("Dealer", seats = setOf(d)), Fact("Trump", "Hearts"), Fact("Maker", seats = setOf(b))),
            Euchre.facts(discarded, a).filter { it.label in setOf("Dealer", "Trump", "Maker") },
        )
    }

    @Test
    fun onceItIsTurnedDownEachSeatMayNameAnotherSuit() {
        val turnedDown = dealt().passing(4)

        assertEquals(cards(""), turnedDown.tricks.table[Tricks.turnedUp])
        turnedDown.assertSays(a, "Clubs", "Diamonds", "Spades", "Pass")

        val named = turnedDown.passing(1).saying(b, "Spades")

        assertEquals(Suit.SPADES, named.trump)
        assertEquals(Notice("names spades", b), Euchre.notice(named, a))
        assertEquals(5, Euchre.playable(named.saying(b, "With partner"), a).size)
    }

    @Test
    fun aDealerWhoIsStuckMustNameASuit() {
        dealt().passing(7).assertSays(d, "Clubs", "Diamonds", "Spades")
    }

    @Test
    fun aDealerWhoIsNotStuckMayPassAndTheNextSeatDeals() {
        val out = dealt(rules = Rules.DEFAULT.with(Euchre.stickTheDealer, false)).passing(8)

        assertEquals(Notice("Everyone passes"), Euchre.notice(out, a))
        assertEquals(List(4) { listOf(nextHand) }, seats(4).map { Euchre.legalMoves(out, it) })

        val next = Euchre.making(out, c, nextHand)

        assertEquals(a, next.dealer)
        next.assertSays(b, "Order up", "Pass")
    }

    @Test
    fun theJackOfTrumpIsHighestAndTheOtherJackOfItsColorIsATrumpAndNext() {
        fun winner(led: String, followed: String) =
            inHearts("$led 9C", "$followed 10C", "9S AC", "10S KC").playing("$led $followed 9S 10S").tricks.winner

        assertEquals(b, winner("JD", "JH"))
        assertEquals(b, winner("AH", "JD"))
        assertEquals(b, winner("AD", "JD"))
        assertEquals(a, winner("AH", "JS"))
        assertEquals(a, winner("AD", "KD"))

        for ((trump, left) in mapOf(Suit.CLUBS to "JS", Suit.SPADES to "JC", Suit.DIAMONDS to "JH", Suit.HEARTS to "JD")) {
            assertEquals(trump, Euchre.order(trump).suit(card(left)))
        }
    }

    @Test
    fun theLeftBowerFollowsTrumpAndNotTheSuitPrintedOnIt() {
        val ready = inHearts("9H 9D", "JD AD KC", "9S", "9C")

        assertEquals(cards("JD").toSet(), Euchre.playable(ready.playing("9H"), b))
        assertEquals(cards("AD").toSet(), Euchre.playable(ready.playing("9D"), b))
    }

    @Test
    fun aMakerWhoPlaysAloneLeavesTheirPartnerOut() {
        val alone = dealt().passing(1).saying(b, "Order up").saying(b, "Alone")

        // The dealer is the partner left out, so nobody takes the card
        assertEquals(cards("9H"), alone.tricks.table[Tricks.turnedUp])
        assertEquals(listOf(a, b, c), alone.tricks.playing)
        assertEquals(Notice("plays alone", b), Euchre.notice(alone, a))
        assertEquals(Fact("Maker", "Alone", setOf(b)), Euchre.facts(alone, a).single { it.label == "Maker" })
        assertEquals(Notice("wins the trick", a), Euchre.notice(alone.playing("JH 9C 9S"), d))

        val byTheDealersFoe = dealt().saying(a, "Order up").saying(a, "Alone").discarding("9H")
        assertEquals(listOf(a, b, d), byTheDealersFoe.tricks.playing)

        val leaderLeftOut = dealt().passing(2).saying(c, "Order up").saying(c, "Alone").discarding("9H")
        assertEquals(b, leaderLeftOut.tricks.turn)
    }

    /** The cards written are played in that order, less those of a seat left out. */
    private fun EuchreState.playingOut(text: String) = playing(text.split(" ").filter { word -> tricks.playing.any { card(word) in held(it) } }.joinToString(" "))

    /** The hand in which [maker] orders up hearts and the first seat takes every trick. */
    private fun marched(maker: Seat, how: String = "With partner", before: EuchreState = dealt()) =
        before.passing(maker.index).saying(maker, "Order up").saying(maker, how).discarding("9H")
            .playingOut("JH 9C 9S 9D JD 10C 10S 10D AH JC JS QD KH QC QS KD QH KC KS AD")

    @Test
    fun theMakersScoreTwoForEveryTrickAndFourIfOneOfThemPlayedAlone() {
        assertEquals(listOf(2, 0), marched(a).scores.values.toList())
        assertEquals(listOf(4, 0), marched(a, "Alone").scores.values.toList())
        assertEquals(Notice("and partner score 2 points", a), Euchre.notice(marched(a), b))
        assertEquals(List(4) { listOf(nextHand) }, seats(4).map { Euchre.legalMoves(marched(a), it) })
    }

    @Test
    fun makersWhoTakeThreeOrFourScoreOneEvenAlone() {
        val hands = listOf("JH AH KH 9C 9S", "10C AC 10S KS QD", "JC QC JS QS KD", "KC 10D JD AS 9D")
        fun over(how: String) = dealt(hands).saying(a, "Order up").saying(a, how).discarding("9H")
            .playingOut("JH QD KD JD AH 10S JS 9D KH 10C JC 10D 9C AC QC KC KS QS AS 9S")

        assertEquals(listOf(1, 0), over("With partner").scores.values.toList())
        assertEquals(listOf(1, 0), over("Alone").scores.values.toList())
        assertEquals(Notice("and partner score 1 point", a), Euchre.notice(over("With partner"), b))
    }

    @Test
    fun makersWhoFallShortAreEuchredForTwo() {
        val over = marched(b)

        assertEquals(listOf(2, 0), over.scores.values.toList())
        assertEquals(Notice("and partner euchre them for 2 points", a), Euchre.notice(over, b))
    }

    @Test
    fun theFirstSideToTenWins() {
        val over = marched(a, before = dealt().scoring(8, 9))

        assertEquals(Outcome(listOf(setOf(a, c), setOf(b, d))), Euchre.outcome(over))
        assertEquals(Notice("and partner win the game", a), Euchre.notice(over, b))
        assertEquals(emptyList<CardMove>(), Euchre.legalMoves(over, a))
        assertNull(Euchre.outcome(marched(a, before = dealt().scoring(7, 9))))
    }

    @Test
    fun whereNobodyPlaysAloneTheHandStartsOnceTrumpIsNamed() {
        val named = dealt(rules = Rules.DEFAULT.with(Euchre.aloneOption, false)).passing(4).saying(a, "Spades")

        assertEquals(Maker(a, alone = false), named.maker)
        assertEquals(Notice("names spades", a), Euchre.notice(named, b))
        assertEquals(5, Euchre.playable(named, a).size)
    }

    @Test
    fun aJokerIsTheHighestTrumpAndFollowsItsSuit() {
        val led = inHearts("9H 9C", "*S 10C", "JH AC", "AH KC").playing("9H")

        assertEquals(cards("*S").toSet(), Euchre.playable(led, b))
        assertEquals(b, led.playing("*S JH AH").tricks.winner)
    }

    @Test
    fun aJokerTurnedUpCountsAsASpade() {
        val joker = dealt(turnedUp = "*S")

        assertEquals(Suit.SPADES, joker.saying(a, "Order up").trump)
        joker.passing(4).assertSays(a, "Clubs", "Diamonds", "Hearts", "Pass")
    }

    @Test
    fun theTableSaysHowManyPointsWin() {
        val five = dealt(rules = Rules.DEFAULT.with(Euchre.targetOption, 5)).scoring(5, 0)

        assertEquals(Outcome(partners), Euchre.outcome(five))
        assertNull(Euchre.outcome(five.copy(rules = Rules.DEFAULT)))
    }
}
