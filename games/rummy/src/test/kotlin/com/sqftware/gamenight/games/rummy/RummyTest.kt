package com.sqftware.gamenight.games.rummy

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.games.rummy.Rummy.deck
import com.sqftware.gamenight.games.rummy.Rummy.discard
import com.sqftware.gamenight.games.rummy.Rummy.hand
import com.sqftware.gamenight.games.rummy.Rummy.melds
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.movesShown
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.showMoves
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RummyContractTest : CardGameContract<RummyState>(Rummy) {
    /** Cards drawn and discarded at random seldom come to a meld, and nobody would get anywhere near the points to win. */
    override fun choose(snapshot: Snapshot, random: Random) = checkNotNull(snapshot.sensibleMove(random))

    override val beyondRandomPlay = setOf("rummy.double=true")

    override fun pack(players: Int, rules: Rules) = pack(if (rules[Rummy.twoPacksOption]) 2 else 1, rules[Rummy.jokersOption])
}

/** Seat a is in turn. */
class RummyTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    private fun game(a: String, b: String = "KS", deck: String = "2C 3S 4D", discard: String = "8S", laid: List<String> = emptyList(), acesHigh: Boolean = false, rules: Rules = Rules.DEFAULT.with(Rummy.acesHighOption, acesHigh)) =
        Rummy.deal(listOf(cards(a), cards(b)), cards(deck), cards(discard), laid.map(::cards), rules)

    private fun RummyState.drawing(from: PileId = deck) = turn!!.let { Rummy.making(this, it, Move.Flip(from, hand(it))) }

    private fun RummyState.playing(text: String, to: PileId) = turn!!.let { seat ->
        Rummy.making(this, seat, Move.Play(hand(seat), cards(text).map(table[hand(seat)]::indexOf).sorted(), to, word = "Lay meld".takeIf { to in melds && table[to].isEmpty() }))
    }

    private fun RummyState.discarding(text: String) = playing(text, discard)

    private fun RummyState.scoring(vararg points: Int) = copy(scores = seats(points.size).associate { setOf(it) to points[it.index] })

    /** What seat a may play to [to], as the cards of each play. */
    private fun RummyState.plays(to: PileId): Set<Set<Card>> =
        Rummy.legalMoves(this, a).filterIsInstance<Move.Play>().filter { it.to == to }.map { play -> play.positions.map(table[hand(a)]::get).toSet() }.toSet()

    private fun each(vararg plays: String) = plays.map { cards(it).toSet() }.toSet()

    /** The melds in [held] alone. */
    private fun meldsIn(held: String, acesHigh: Boolean = false, areShown: Boolean = true) =
        game(held, rules = Rules.DEFAULT.with(Rummy.acesHighOption, acesHigh).with(showMoves, areShown)).copy(drawn = true).plays(melds[0])

    /** What seat a is told of trying to play those cards. */
    private fun RummyState.tells(text: String, to: PileId): String {
        val positions = cards(text).map(table[hand(a)]::indexOf).sorted()

        return Rummy.tries(this, a).single { (it.move as Move.Play).to == to }.let { it.refusal((it.move as Move.Play).copy(positions = positions)) }
    }

    private fun RummyState.assertPile(expected: String, pile: PileId) = assertEquals(cards(expected), table[pile])

    private fun RummyState.assertTold(text: String, seat: Seat?) = assertEquals(Notice(text, seat), Rummy.notice(this, b))

    @Test
    fun twoPlayersAreDealtTenCardsThreeOrFourSevenAndFiveSixWithOneCardTurnedUp() {
        for ((players, each) in mapOf(2 to 10, 3 to 7, 4 to 7, 5 to 6)) {
            val table = Rummy.start(players, Rules.DEFAULT, seed = 1).table

            assertEquals(List(players) { each }, seats(players).map { table[hand(it)].size })
            assertEquals(1, table[discard].size)
            assertEquals(51 - players * each, table[deck].size)
        }
    }

    @Test
    fun aTurnStartsWithADrawFromTheDeckOrTheDiscardPile() {
        val dealt = game("5H 9C")

        assertEquals(listOf(Move.Flip(deck, hand(a)), Move.Flip(discard, hand(a))), Rummy.legalMoves(dealt, a))
        assertEquals(emptyList<Move>(), Rummy.legalMoves(dealt, b))

        val drawn = dealt.drawing(deck)
        drawn.assertPile("5H 9C 4D", hand(a))
        drawn.assertTold("draws a card", a)

        val taken = dealt.drawing(discard)
        taken.assertPile("5H 9C 8S", hand(a))
        taken.assertTold("takes the 8♠", a)
    }

    @Test
    fun aDiscardEndsTheTurn() {
        val over = game("5H 9C").drawing().discarding("5H")

        over.assertPile("8S 5H", discard)
        over.assertTold("discards the 5♥", a)
        assertEquals(b, over.turn)
        assertEquals(listOf(Move.Flip(deck, hand(b)), Move.Flip(discard, hand(b))), Rummy.legalMoves(over, b))
    }

    @Test
    fun aCardTakenFromTheDiscardPileIsNotDiscardedTheSameTurnUnlessItIsAllThatIsLeft() {
        val taken = game("5H 9C").drawing(discard)
        assertEquals(each("5H", "9C"), taken.plays(discard))

        val nextTurn = taken.discarding("5H").drawing().discarding("KS").drawing()
        assertEquals(each("8S", "9C", "3S"), nextTurn.plays(discard))

        val last = game("5H 5C 5D").drawing(discard).playing("5H 5C 5D", melds[0])
        assertEquals(each("8S"), last.plays(discard))
    }

    @Test
    fun aCardLikeTheOneTakenIsDiscardedOnceTheOneTakenIsLaid() {
        val taken = game("7H 7S 7D KC", discard = "7H").drawing(discard)
        assertEquals(each("7S", "7D", "KC"), taken.plays(discard))

        assertEquals(each("7H", "KC"), taken.playing("7H 7S 7D", melds[0]).plays(discard))
    }

    @Test
    fun aSetIsThreeOrFourCardsOfARank() {
        assertEquals(each("7H 7S 7D"), meldsIn("7H KC 7S 7D KD"))
        assertEquals(each("7H 7S 7D", "7H 7S 7C", "7H 7D 7C", "7S 7D 7C", "7H 7S 7D 7C"), meldsIn("7H 7S 7D 7C"))
    }

    @Test
    fun aRunIsThreeOrMoreCardsOfASuitInSequence() {
        assertEquals(each("9H 10H JH", "10H JH QH", "9H 10H JH QH"), meldsIn("QH 10H 9H JH"))
        assertEquals(each(), meldsIn("9H 10H JS QH"))
    }

    @Test
    fun aRunIsOfferedWithNoOtherCardOfARankInIt() {
        assertEquals(each("5H 6H 7H"), meldsIn("5S 5H 6H 7H"))
        assertEquals(each("5H 6H *H"), meldsIn("5H 6H 6S *H") - each("6H 6S *H"))
        assertEquals(listOf(3, 3), Rummy.legalMoves(game("5H 5H 6H 7H").copy(drawn = true), a).filterIsInstance<Move.Play>().filter { it.to == melds[0] }.map { it.positions.size })
    }

    @Test
    fun anAceIsLowUnlessTheHouseRuleLetsItBeHighToo() {
        assertEquals(each("AH 2H 3H"), meldsIn("AH 2H 3H QH KH"))
        assertEquals(each("AH 2H 3H", "QH KH AH"), meldsIn("AH 2H 3H QH KH", acesHigh = true))
        assertEquals(each(), meldsIn("AH 2H KH", acesHigh = true))
    }

    @Test
    fun aJokerStandsForAnyCardOfAMeldWithTwoThatAreNoJokers() {
        assertEquals(each("7H 7S *H"), meldsIn("7H 7S KC *H"))
        assertEquals(each("5H 6H *H"), meldsIn("5H 6H *H"))
        assertEquals(each("5H 7H *H"), meldsIn("5H 7H *H"))
        assertEquals(each("5H 8H *H *S"), meldsIn("5H 8H *H *S"))
        assertEquals(each(), meldsIn("5H 8H *H"))
        assertEquals(each(), meldsIn("7H *H *S"))
    }

    /** One more than a meld needs is laid off on it, which comes to the same and leaves far fewer melds to offer. */
    @Test
    fun aMeldIsLaidWithOnlyTheJokersItNeeds() {
        assertEquals(each("7H 7S 7D", "7H 7S *H", "7H 7D *H", "7S 7D *H"), meldsIn("7H 7S 7D *H"))
        assertEquals(each("7H 7S *H", "7H 7S *S"), meldsIn("7H 7S *H *S"))
    }

    @Test
    fun aPlayerWhoHasToFindTheirMeldsMayLayMoreJokersThanOneNeeds() {
        assertEquals(each("7H 7S *H", "7H 7S *S", "7H 7S *H *S"), meldsIn("7H 7S *H *S", areShown = false))
        assertTrue("no set has five", meldsIn("7H 7S 7D 7C *H", areShown = false).none { it.size > 4 })
    }

    @Test
    fun whoeverTriesWhatIsNotLegalIsToldWhy() {
        val state = game("7H 7S 7D", laid = listOf("7C 8C 9C"), rules = Rules.DEFAULT.with(Rummy.discardLast, true)).copy(drawn = true)
        val last = game("10C", laid = listOf("7C 8C 9C"), rules = Rules.DEFAULT.with(Rummy.discardLast, true)).copy(drawn = true)

        assertEquals("That isn't a meld", state.tells("7H 7S", melds[1]))
        assertEquals("Keep a card to discard", state.tells("7H 7S 7D", melds[1]))
        assertEquals("That can't be added there", state.tells("7H", melds[0]))
        assertEquals("Keep a card to discard", last.tells("10C", melds[0]))
    }

    @Test
    fun aJokerInARunLiesInItsGapOrAtItsHighEndWhileACardExistsThereAndElseAtItsLowEnd() {
        fun laid(text: String, acesHigh: Boolean = false) = game("$text 2S", acesHigh = acesHigh).drawing().playing(text, melds[0]).table[melds[0]]

        assertEquals(cards("5H *H 7H"), laid("7H *H 5H"))
        assertEquals(cards("5H 6H *H"), laid("*H 6H 5H"))
        assertEquals(cards("*H QH KH"), laid("QH KH *H"))
        assertEquals(cards("QH KH *H"), laid("QH KH *H", acesHigh = true))
        assertEquals(cards("*H KH AH"), laid("AH KH *H", acesHigh = true))
        assertEquals(cards("AH 2H *H"), laid("2H AH *H", acesHigh = true))
    }

    @Test
    fun aJokerIsLaidOffAtTheHighEndOfARunIfItCanBeOrAsTheMissingSuitOfASet() {
        fun laidOff(meld: String, joker: String = "*H") = game("$joker 9C 2S", laid = listOf(meld)).drawing().playing(joker, melds[0]).table[melds[0]]

        assertEquals(cards("5H 6H 7H *H"), laidOff("5H 6H 7H"))
        assertEquals(cards("*H JH QH KH"), laidOff("JH QH KH"))
        assertEquals(cards("7H 7S 7D *H"), laidOff("7H 7S 7D"))

        assertEquals(each(), game("*H 9C", laid = listOf("7H 7S 7D 7C")).drawing().plays(melds[0]))
        assertEquals(each(), game("*S 9C", laid = listOf("AH 2H 3H 4H 5H 6H 7H 8H 9H 10H JH QH *H")).drawing().plays(melds[0]))
    }

    @Test
    fun aRunGoesOnFromTheCardAJokerStandsFor() {
        val drawn = game("7H 8H 4H 9C", laid = listOf("5H 6H *H")).drawing()

        assertEquals(each("8H", "4H"), drawn.plays(melds[0]))
        drawn.playing("8H", melds[0]).assertPile("5H 6H *H 8H", melds[0])
    }

    @Test
    fun aJokerLeftInAHandCountsFifteen() {
        game("4C 4H", b = "KS *H").drawing().playing("4C 4H 4D", melds[0]).assertTold("goes out and scores 25", a)
    }

    @Test
    fun theSameCardTwiceNeverMakesASet() {
        assertEquals(each(), meldsIn("7H 7H 7S"))
        assertEquals(each(), meldsIn("7H 7H *H"))
        assertEquals(each("7H 7S 7D"), meldsIn("7H 7H 7S 7D"))
        assertEquals(each("7C"), game("7C 7H 9C", laid = listOf("7H 7S 7D")).drawing().plays(melds[0]))
        assertEquals(each(), game("7C 9C", laid = listOf("7H 7S 7D 7C")).drawing().plays(melds[0]))
    }

    @Test
    fun eachPackBringsFiftyTwoCardsAndTwoJokersIfTheyAreWild() {
        fun cards(vararg on: RuleOption<Boolean>) = Rummy.start(2, on.fold(Rules.DEFAULT) { rules, option -> rules.with(option, true) }, seed = 1).table.cards.size

        assertEquals(listOf(52, 54, 104, 108), listOf(cards(), cards(Rummy.jokersOption), cards(Rummy.twoPacksOption), cards(Rummy.jokersOption, Rummy.twoPacksOption)))
    }

    @Test
    fun aMeldIsLaidFromLowToHighInTheNextEmptyPlaceAndTheTurnGoesOn() {
        val laid = game("7H 9H 5H 8H 2S", laid = listOf("KC KD KH")).drawing().playing("9H 7H 8H", melds[1])

        laid.assertPile("7H 8H 9H", melds[1])
        laid.assertPile("5H 2S 4D", hand(a))
        laid.assertTold("lays 7♥, 8♥, 9♥", a)
        assertEquals(a, laid.turn)

        game("AH QH KH 2S", acesHigh = true).drawing().playing("AH QH KH", melds[0]).assertPile("QH KH AH", melds[0])
    }

    @Test
    fun aCardIsLaidOffOnAnyMeldItKeepsValidAndLiesWhereItBelongs() {
        val drawn = game("5H 9H 10H KS 8C", laid = listOf("6H 7H 8H", "KC KD KH")).drawing()

        assertEquals(each("5H", "9H"), drawn.plays(melds[0]))
        assertEquals(each("KS"), drawn.plays(melds[1]))

        val laidOff = drawn.playing("5H", melds[0]).playing("9H", melds[0]).playing("10H", melds[0]).playing("KS", melds[1])

        laidOff.assertPile("5H 6H 7H 8H 9H 10H", melds[0])
        laidOff.assertPile("KC KD KH KS", melds[1])
        laidOff.assertTold("adds the K♠ to a meld", a)
        assertEquals(a, laidOff.turn)
    }

    @Test
    fun aRunTakesAnAceAtItsHighEndOnlyUnderTheHouseRuleAndNothingAfterIt() {
        fun after(run: String, acesHigh: Boolean) = game("AH 2H 9S", laid = listOf(run), acesHigh = acesHigh).drawing()

        assertEquals(each(), after("JH QH KH", acesHigh = false).plays(melds[0]))
        assertEquals(each("AH"), after("JH QH KH", acesHigh = true).plays(melds[0]))

        val aceOn = after("JH QH KH", acesHigh = true).playing("AH", melds[0])
        aceOn.assertPile("JH QH KH AH", melds[0])
        assertEquals(each(), aceOn.plays(melds[0]))
    }

    @Test
    fun aSeatGoesOutByItsLastCardHoweverItPlaysIt() {
        val ways = listOf(
            game("5H 9C", laid = listOf("9D 9H 9S", "4C 4H 4S")).drawing().playing("9C", melds[0]).playing("4D", melds[1]).discarding("5H"),
            game("4C 4H").drawing().playing("4C 4H 4D", melds[0]),
            game("9C", laid = listOf("9D 9H 9S", "4C 4H 4S")).drawing().playing("4D", melds[1]).playing("9C", melds[0]),
        )

        for (over in ways) {
            over.assertPile("", hand(a))
            over.assertTold("goes out and scores 10", a)
            assertNull(over.turn)
        }
    }

    @Test
    fun goingOutScoresWhatTheOthersHoldAndEverySeatMayCallForTheNextHand() {
        val hands = listOf("5H", "KS QD JC 10D", "AH 2H 9C").map(::cards)
        val over = Rummy.deal(hands, cards("2C 4D"), cards("8S"), listOf(cards("4C 4H 4S"))).scoring(20, 30, 40).drawing().playing("4D", melds[0]).discarding("5H")

        over.assertTold("goes out and scores 52", a)
        assertEquals(listOf("72", "30", "40").mapIndexed { seat, score -> Fact("Score", score, setOf(Seat(seat))) }, Rummy.facts(over, c))
        assertEquals(List(3) { listOf(nextHand) }, seats(3).map { Rummy.legalMoves(over, it) })
        over.assertPile("4C 4H 4S 4D", melds[0])
        assertEquals(cards("KS QD JC 10D"), Rummy.view(over, c).piles.single { it.id == hand(b) }.pieces)
    }

    @Test
    fun theNextHandIsDealtAfreshAndStartedByTheNextSeat() {
        val first = Rummy.start(3, Rules.DEFAULT, seed = 1)
        val shown = seats(3).fold(first.table) { table, seat -> table.turned(hand(seat), Faces.UP) }
        val next = Rummy.making(first.copy(table = shown, turn = null, restocked = true).scoring(1, 2, 3), c, nextHand)

        assertEquals(listOf(a, b), listOf(first.turn, next.turn))
        assertEquals(List(3) { List(7) { null } }, seats(3).map { seat -> Rummy.view(next, Seat((seat.index + 1) % 3)).piles.single { it.id == hand(seat) }.pieces })
        assertEquals(listOf(1, 2, 3), next.scores.values.toList())
        assertEquals(false, next.restocked)
        assertTrue(first.table != next.table)
    }

    @Test
    fun theDiscardsAreTurnedOverOnceWhenTheDeckRunsOutAndTheSecondTimeNobodyScores() {
        val restocked = game("5H 9C", deck = "4D", discard = "6S 7S 8S").drawing().discarding("5H")

        restocked.assertPile("5H", discard)
        restocked.assertPile("8S 7S 6S", deck)
        assertEquals(b, restocked.turn)

        val spent = restocked.drawing().discarding("6S").drawing().discarding("7S").drawing().discarding("8S")

        spent.assertTold("The deck ran out again: nobody scores", null)
        assertEquals(listOf(0, 0), spent.scores.values.toList())
        assertEquals(List(2) { listOf(nextHand) }, seats(2).map { Rummy.legalMoves(spent, it) })
    }

    @Test
    fun theFirstToAHundredWins() {
        val last = game("4C 4H", b = "KS").drawing()

        val over = last.scoring(90, 95).playing("4C 4H 4D", melds[0])
        assertEquals(outcomeOf(listOf(setOf(a), setOf(b))), Rummy.outcome(over))
        assertEquals(emptyList<Move>(), Rummy.legalMoves(over, a))
        over.assertTold("wins the game", a)

        assertNull(Rummy.outcome(last.scoring(89, 95).playing("4C 4H 4D", melds[0])))
    }

    @Test
    fun aSeatSeesEveryMeldAndOneEmptyPlaceForTheNext() {
        val seen = Rummy.view(game("5H 9C", laid = listOf("6H 7H 8H", "KC KD KH")), a).piles.map { it.id }

        assertEquals(listOf(hand(a), hand(b), deck, discard) + melds.take(3), seen)
    }

    /** A table that shows moves is sent the whole list after every move. */
    @Test
    fun aSeatIsNeverOfferedALongListOfMoves() {
        val random = Random(1)
        val everything = listOf(Rummy.acesHighOption, Rummy.jokersOption, Rummy.twoPacksOption, showMoves).fold(Rules.DEFAULT) { rules, option -> rules.with(option, true) }
        var longest = 0

        for (seed in 1L..200L) {
            var now = Rummy.start(Rummy.players.random(random), everything, seed)

            while (true) {
                val seat = now.turn ?: break
                val moves = Rummy.legalMoves(now, seat)
                longest = maxOf(longest, moves.size)
                now = Rummy.play(now, seat, moves.random(random))
            }
        }

        assertTrue("$longest", longest <= 120)
        // The worst there are, or nearly: the biggest hand, all one run, and with every joker
        assertEquals(491, Rummy.legalMoves(game("2H 3H 4H 5H 6H 7H 8H *H *S *H *S", rules = movesShown).copy(drawn = true), a).size)
        assertEquals(56, Rummy.legalMoves(game("2H 3H 4H 5H 6H 7H 8H 9H 10H JH QH").copy(drawn = true), a).size)
    }

    @Test
    fun aSeatMayHaveToLayAMeldBeforeItAddsToOthers() {
        val rules = Rules.DEFAULT.with(Rummy.meldFirst, true)
        val drawn = game("8H 4S 5S 6S KD", laid = listOf("5H 6H 7H"), rules = rules).drawing()
        assertEquals(each(), drawn.plays(melds[0]))

        assertEquals(each("8H"), drawn.playing("4S 5S 6S", melds[1]).plays(melds[0]))
        assertEquals(emptySet<Seat>(), Rummy.start(2, rules, seed = 1).melded)
    }

    @Test
    fun aSeatMayHaveToKeepACardToDiscard() {
        val rules = Rules.DEFAULT.with(Rummy.discardLast, true)
        val drawn = game("8H 9S", deck = "9H", laid = listOf("5H 6H 7H"), rules = rules).drawing().playing("8H", melds[0])
        assertEquals(each("9H"), drawn.plays(melds[0]))

        val last = drawn.playing("9H", melds[0])
        assertEquals("the 9 of spades has to be discarded", each("9S"), last.plays(discard))
        assertNull(last.discarding("9S").turn)
        assertEquals(each(), game("10H", laid = listOf("5H 6H 7H 8H 9H"), rules = rules).copy(drawn = true).plays(melds[0]))
    }

    @Test
    fun theTableSaysHowManyPointsWin() {
        val fifty = game("KH", rules = Rules.DEFAULT.with(Rummy.targetOption, 50)).scoring(50, 0)

        assertEquals(outcomeOf(listOf(setOf(a), setOf(b))), Rummy.outcome(fifty))
        assertNull(Rummy.outcome(fifty.copy(rules = Rules.DEFAULT)))
    }

    @Test
    fun anAceLeftInAHandCountsFifteenWhereAcesAreHighToo() {
        for ((isHigh, points) in mapOf(false to 11, true to 25)) {
            game("4C 4H", b = "KS AH", acesHigh = isHigh).drawing().playing("4C 4H 4D", melds[0]).assertTold("goes out and scores $points", a)
        }
    }

    @Test
    fun goingOutInOneTurnScoresDoubleWhereThatIsTheRule() {
        val double = Rules.DEFAULT.with(Rummy.doubleOption, true)
        game("4C 4H", rules = double).drawing().playing("4C 4H 4D", melds[0]).assertTold("goes out in one turn and scores 20", a)
        game("4C 4H 5H 5C 5D", rules = double).drawing().playing("4C 4H 4D", melds[0]).playing("5H 5C 5D", melds[1]).assertTold("goes out in one turn and scores 20", a)
    }

    @Test
    fun aSeatThatLaidInAnEarlierTurnDoesNotScoreDouble() {
        game("4C 4H 5H 6H", b = "KS QS", deck = "2C 4S 9D 4D", rules = Rules.DEFAULT.with(Rummy.doubleOption, true))
            .drawing().playing("4C 4H 4D", melds[0]).discarding("6H")
            .drawing().discarding("9D")
            .drawing().playing("4S", melds[0]).discarding("5H")
            .assertTold("goes out and scores 20", a)
    }
}
