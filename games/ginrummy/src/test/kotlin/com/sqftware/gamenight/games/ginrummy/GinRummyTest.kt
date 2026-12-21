package com.sqftware.gamenight.games.ginrummy

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.Melds
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.ginrummy.GinRummy.deck
import com.sqftware.gamenight.games.ginrummy.GinRummy.discard
import com.sqftware.gamenight.games.ginrummy.GinRummy.done
import com.sqftware.gamenight.games.ginrummy.GinRummy.hand
import com.sqftware.gamenight.games.ginrummy.GinRummy.knock
import com.sqftware.gamenight.games.ginrummy.GinRummy.melds
import com.sqftware.gamenight.games.ginrummy.GinRummy.pass
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.matchFrom
import com.sqftware.gamenight.table.mayResign
import com.sqftware.gamenight.table.movesShown
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.resigning
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.settled
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GinRummyContractTest : CardGameContract<GinRummyState>(GinRummy) {
    /** Cards discarded at random never come to so few points that a seat could knock. This one mostly keeps its melds, and the low cards. */
    override fun choose(snapshot: Snapshot, random: Random): Move {
        val plays = snapshot.moves.filterIsInstance<Move.Play>()
        val (discards, others) = plays.partition { it.to == discard }
        if (discards.isEmpty() || random.nextInt(8) == 0) return snapshot.moves.random(random)
        if (others.isNotEmpty() && random.nextBoolean()) return others.random(random)

        val held = snapshot.view.piles.single { it.id == discards.first().from }.pieces.map { it as Card }
        val melded = Melds().among(held).flatten().toSet()

        return discards.maxBy { (if (it.positions.single() in melded) 0 else 100) + held[it.positions.single()].rank.aceLow }
    }
}

/** Seat a is in turn, and seat b dealt. */
class GinRummyTest {
    private val a = Seat(0)
    private val b = Seat(1)

    private fun rules(knock: Int) = Rules.DEFAULT.with(GinRummy.knockOption, knock)

    private fun game(a: String, b: String = "KS", deck: String = "2C 3S 4D 6S 8C", discard: String = "QD", rules: Rules = movesShown) = GinRummy.deal(listOf(cards(a), cards(b)), cards(deck), cards(discard), rules)

    private fun GinRummyState.make(move: Move) = GinRummy.making(this, turn, move)

    /** Before any meld is laid. */
    private fun GinRummyState.knocking(text: String) = GinRummy.play(this, turn, Move.Play(hand(turn), listOf(table[hand(turn)].indexOf(cards(text).single())), knock, word = "Knock"))

    private fun GinRummyState.laid(seat: Seat) = melds(seat).map { table[it].toSet() }.filter { it.isNotEmpty() }.toSet()

    private fun GinRummyState.drawing(from: PileId = deck) = make(Move.Flip(from, hand(turn)))

    private fun GinRummyState.playing(text: String, to: PileId): GinRummyState {
        val positions = cards(text).map(table[hand(turn)]::indexOf).sorted()

        return make(GinRummy.legalMoves(this, turn).filterIsInstance<Move.Play>().single { it.positions == positions && it.to == to })
    }

    /** What the seat in turn may play to [to], as the cards of each play. */
    private fun GinRummyState.plays(to: PileId): Set<Set<Card>> =
        GinRummy.legalMoves(this, turn).filterIsInstance<Move.Play>().filter { it.to == to }.map { play -> play.positions.map(table[hand(turn)]::get).toSet() }.toSet()

    private fun each(vararg plays: String) = plays.map { cards(it).toSet() }.toSet()

    private fun GinRummyState.says() = GinRummy.legalMoves(this, turn).filterIsInstance<Move.Say>()

    private fun GinRummyState.score(seat: Seat) = scores.getValue(setOf(seat))

    private fun GinRummyState.told() = GinRummy.notice(this, b)

    private fun GinRummyState.shown(seat: Seat) = GinRummy.view(this, seat).piles.associate { it.id to it.pieces }

    @Test
    fun eachSeatIsDealtTenCardsAndOneIsTurnedUp() {
        val start = GinRummy.start(2, Rules.DEFAULT, seed = 1)

        assertEquals(listOf(10, 10, 31, 1, 0), listOf(hand(a), hand(b), deck, discard, knock).map { start.table[it].size })
        assertEquals(start.dealer, Seat(1 - start.turn.index))
    }

    @Test
    fun theFirstCardTurnedUpIsOfferedToEachSeatBeforeOneMustDrawFromTheDeck() {
        val start = GinRummy.start(2, Rules.DEFAULT, seed = 1)
        val first = start.turn
        val offer = listOf(Move.Flip(discard, hand(first)), pass)
        assertEquals(offer, GinRummy.legalMoves(start, first))
        assertEquals(Notice("can take the ${start.table[discard].single()} or pass", first), start.notice)

        val second = start.make(pass)
        assertEquals(listOf(Move.Flip(discard, hand(start.dealer)), pass), GinRummy.legalMoves(second, start.dealer))

        val refused = second.make(pass)
        assertEquals(listOf(Move.Flip(deck, hand(first))), GinRummy.legalMoves(refused, first))
    }

    @Test
    fun afterThatASeatDrawsFromTheDeckOrTheDiscards() {
        val next = game("2H KC").drawing().playing("KC", discard)

        assertEquals(listOf(deck, discard).map { Move.Flip(it, hand(b)) }, GinRummy.legalMoves(next, b))
    }

    @Test
    fun aCardTakenFromTheDiscardsIsNotDiscardedAtOnce() {
        val taken = game("2H 9S KC").drawing(discard)

        assertEquals(each("2H", "9S", "KC"), taken.plays(discard))
        assertEquals(each("2H", "9S", "KC", "8C"), game("2H 9S KC").drawing().plays(discard))
    }

    @Test
    fun aSeatMayKnockOnceWhatIsInNoMeldComesToTenOrLess() {
        // Of the ace, the 9 and the 8, any two but the 9 and 8 come to 10 or less
        assertEquals(each("9H", "8C"), game("7H 7S 7D 3C 4C 5C AD 9H").drawing().plays(knock))
        assertEquals(emptySet<Any>(), game("7H 7S 7D 3C 4C 5C 4H 9H").drawing().plays(knock))
    }

    @Test
    fun aKnockIsHeardAndItsCardIsNotSeen() {
        val knocked = game("7H 7S 7D 3C 4C 5C AD 9H").drawing().knocking("8C")

        assertEquals(Notice("knocks!", a, Sound.KNOCK), knocked.told())
        assertEquals(listOf(null), knocked.shown(b)[knock])
    }

    @Test
    fun theKnockersMeldsAreLaidOneAfterAnotherAndThenTheRestIsSeen() {
        val knocked = game("7H 7S 7D 3C 4C 5C AD 9H", b = "KS QS").drawing().knocking("9H")
        assertEquals(List(2) { emptyList<Move>() }, listOf(a, b).map { GinRummy.legalMoves(knocked, it) })

        val one = GinRummy.onward(knocked)!!
        assertEquals(1, melds(a).count { one.table[it].isNotEmpty() })

        // Neither seat has anything else to lay, so the hand is scored: 1 and 8 to 20
        val over = GinRummy.settled(one)
        assertEquals(each("7H 7S 7D", "3C 4C 5C"), over.laid(a))
        assertEquals(Notice("wins 9 to 20, and scores 11", a), over.told())
        assertEquals(PileLayout.ROW to cards("AD 8C"), GinRummy.view(over, b).piles.single { it.id == hand(a) }.run { layout to pieces })
    }

    @Test
    fun aKnockerIsLeftWithTheLeastItsMeldsCanLeaveIt() {
        // The 7 of hearts is needed in the run
        val knocked = game("7H 7S 7D 7C 8H 9H 2D", b = "KS KH KC", deck = "2C 3S 4D 6S KD").drawing().playing("KD", knock)

        assertEquals(each("7H 8H 9H", "7S 7D 7C"), knocked.laid(a))
    }

    @Test
    fun ofMeldsThatLeaveAKnockerAsLittleSetsAreLaidBeforeRuns() {
        // Either way it is left with 10, but the other seat could lay off a 3 or a 7 on 4 5 6 of hearts
        val knocked = game("4H 5H 6H 5S 5D 9C 10C JC QC KC", b = "3H 7H 2S").copy(stage = Stage.Knocked)

        assertEquals(each("5H 5S 5D", "9C 10C JC QC KC"), GinRummy.settled(knocked).laid(a))
    }

    @Test
    fun theOtherSeatLaysItsMeldsAndLaysOff() {
        val answering = game("7H 7S 7D 3C 4C 5C AD", b = "7C 6C KS KD KH 9D", deck = "2C 3S 4D 6S QH").drawing().playing("QH", knock)
        assertEquals(b, answering.turn)
        assertEquals(Notice("has 1 left", a), answering.told())
        assertEquals(each("KS KD KH"), answering.plays(melds(b)[0]))
        assertEquals(each("7C"), answering.plays(melds(a)[1]))
        assertEquals(listOf(melds(a)[0], melds(a)[1], melds(b)[0]), answering.shown(a).keys.filter { it.name.startsWith("meld") })
        assertEquals(each("6C"), answering.plays(melds(a)[0]))
        assertEquals(emptyList<Move>(), answering.says())

        // The 7 may follow the 6 that goes on the run
        val run = answering.playing("6C", melds(a)[0])
        assertEquals(each("7C"), run.plays(melds(a)[0]))

        assertEquals(listOf<Move>(done), run.playing("KS KD KH", melds(b)[0]).says())

        val over = run.playing("7C", melds(a)[0]).playing("KS KD KH", melds(b)[0])
        assertEquals(Notice("wins 1 to 9, and scores 8", a), over.told())
        assertEquals(8, over.score(a))
    }

    @Test
    fun aSeatThatIsDoneEarlyCountsWhatItCouldHaveLaid() {
        val knocked = game("7H 7S 7D 3C 4C 5C AD", b = "7C KS", deck = "2C 3S 4D 6S QH").drawing().playing("QH", knock)

        assertEquals(16, knocked.make(done).score(a))
    }

    @Test
    fun theOtherSeatUndercutsWithAsLittleLeft() {
        fun against(b: String) = game("7H 7S 7D 3C 4C 5C 8D", b, deck = "2C 3S 4D 6S QH").drawing().playing("QH", knock)

        assertEquals(Notice("undercuts 8 to 8, and scores 25", b), against("5S 3H").told())
        assertEquals(Notice("undercuts 2 to 8, and scores 31", b), against("2S").told())
        assertEquals(31, against("2S").score(b))
    }

    @Test
    fun ginScoresABonusAndNothingIsLaidOffOnIt() {
        val knocked = game("7H 7S 7D 3C 4C 5C", b = "7C KS", deck = "2C 3S 4D 6S QH").drawing().knocking("QH")
        assertEquals(Notice("has gin!", a, Sound.KNOCK), knocked.told())

        assertEquals(Notice("has gin, and scores 42", a), GinRummy.settled(knocked).told())
        assertEquals(Notice("has gin, and scores 42 to win the game", a), GinRummy.settled(knocked.copy(scores = mapOf(setOf(a) to 60, setOf(b) to 0))).told())
    }

    @Test
    fun theWinnerOfAHandDealsTheNext() {
        val won = game("7H 7S 7D 3C 4C 5C", b = "7C KS", deck = "2C 3S 4D 6S QH").drawing().playing("QH", knock)
        assertEquals(a, won.dealer)

        val gathered = GinRummy.play(GinRummy.start(2, Rules.DEFAULT, seed = 1).copy(stage = Stage.Over, dealer = a), b, nextHand)
        assertEquals(52, gathered.table[deck].size)

        val next = GinRummy.onward(gathered)!!
        assertEquals(listOf(a, b), listOf(next.dealer, next.turn))
        assertEquals(10, next.table[hand(a)].size)
    }

    @Test
    fun nobodyScoresOnceTwoCardsAreLeftInTheDeck() {
        val over = game("2H 9S KC", deck = "2C 3S 4D").drawing().playing("KC", discard)

        assertEquals(Notice("The deck ran out: nobody scores"), over.told())
        assertEquals(listOf<Move>(nextHand), GinRummy.legalMoves(over, a))
        assertEquals(b, over.dealer)
    }

    @Test
    fun theUpcardMayBeTheMostToKnockWithAndASpadeDoublesTheHand() {
        val deals = (1L..60).map { GinRummy.start(2, rules(GinRummy.UPCARD), it) }

        for (deal in deals) {
            val upcard = deal.table[discard].single()

            assertEquals(upcard.rank.aceLow.coerceAtMost(10), deal.limit)
            assertEquals(if ("♠" in "$upcard") 2 else 1, deal.worth)
        }
        assertEquals(setOf(1, 2), deals.map { it.worth }.toSet())

        val double = game("7H 7S 7D 3C 4C 5C", b = "7C KS", deck = "2C 3S 4D 6S QH").copy(worth = 2)
        assertEquals(84, double.drawing().playing("QH", knock).score(a))
    }

    @Test
    fun withGinOnlyThereIsNoKnockingWithAnythingLeft() {
        fun knocks(held: String) = game(held, deck = "2C 3S 4D 6S QH").copy(limit = GinRummy.GIN).drawing().plays(knock)

        assertEquals(emptySet<Any>(), knocks("7H 7S 7D 3C 4C 5C AD"))
        assertEquals(each("QH"), knocks("7H 7S 7D 3C 4C 5C"))
    }

    @Test
    fun onlyASeatItselfIsToldWhatItHasUnmatched() {
        val state = game("7H 7S 7D 9D AC", b = "KS 2D")
        val mine = Fact("Unmatched", "10", setOf(a), isSecret = true)

        assertTrue(mine in GinRummy.facts(state, a))
        assertTrue(GinRummy.facts(state, b).none { a in it.seats && it.label == "Unmatched" })
        assertTrue(GinRummy.facts(game("7H 7S 7D 3C 4C 5C AD 9H", b = "KS QS").drawing().playing("9H", knock), b).containsAll(listOf(Fact("Left", "9", setOf(a)), Fact("Left", "20", setOf(b)))))
    }

    @Test
    fun whereMovesAreHiddenNobodyIsToldWhatTheyHaveUnmatched() =
        assertTrue(GinRummy.facts(game("7H 7S 7D 9D AC", rules = Rules.DEFAULT), a).none { it.label == "Unmatched" })

    @Test
    fun theCardJustTakenCountsAsItCannotBeDiscarded() {
        val taken = game("2H 2S 4D", discard = "KD").drawing(discard)

        assertTrue(Fact("Unmatched", "14", setOf(a), isSecret = true) in GinRummy.facts(taken, a))
    }

    @Test
    fun theFirstToEnoughPointsWins() {
        val over = game("2H").copy(scores = mapOf(setOf(a) to 99, setOf(b) to 100))

        assertEquals(outcomeOf(listOf(setOf(b), setOf(a))), GinRummy.outcome(over))
        assertNull(GinRummy.outcome(over.copy(scores = mapOf(setOf(a) to 99, setOf(b) to 99))))
    }

    @Test
    fun aHandThatIsUndercutIsToldAsTheOthers() {
        val start = game("7H 7S 7D 3C 4C 5C 8D", b = "2S", deck = "2C 3S 4D 6S QH").copy(scores = mapOf(setOf(a) to 60, setOf(b) to 80))
        val told = GinRummy.results(start, players = 2, a to Move.Flip(deck, hand(a)), a to Move.Play(hand(a), listOf(7), knock, word = "Knock"), rules = movesShown)

        assertEquals(listOf(0, 1), told.line("Hands won"))
        assertEquals(listOf(1, 0), told.line("Times knocked"))
        assertNull(told.line("Gins"))
        assertEquals(listOf(0, 1), told.line("Undercuts"))
        assertEquals(listOf(null, 31), told.line("Best hand"))
    }

    @Test
    fun whoeverResignsBeforeDrawingLosesTheWholeGame() {
        val start = game("2S 3S 4S 5D")
        val match = GinRummy.matchFrom(start, players = 2)

        assertEquals(listOf(a), match.mayResign)
        assertEquals("with a card to discard", emptyList<Seat>(), GinRummy.matchFrom(start.drawing(), players = 2).mayResign)
        assertEquals(wonBy(setOf(b)), match.resigning(listOf(a)).outcome)
    }
}
