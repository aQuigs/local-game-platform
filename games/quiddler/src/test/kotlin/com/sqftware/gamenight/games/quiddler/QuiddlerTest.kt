package com.sqftware.gamenight.games.quiddler

import com.sqftware.gamenight.cards.DeckGameContract
import com.sqftware.gamenight.cards.positionsInOrder
import com.sqftware.gamenight.games.quiddler.Quiddler.bonusOption
import com.sqftware.gamenight.games.quiddler.Quiddler.deck
import com.sqftware.gamenight.games.quiddler.Quiddler.discards
import com.sqftware.gamenight.games.quiddler.Quiddler.hand
import com.sqftware.gamenight.games.quiddler.Quiddler.places
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.matchFrom
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuiddlerContractTest : DeckGameContract<QuiddlerState, ScannedCard>(Quiddler) {
    override fun pack(players: Int, rules: Rules) = packFor(players)

    override fun choose(snapshot: Snapshot, random: Random) = snapshot.sensibleMove(random)
}

class QuiddlerTest {
    private val everyone = seats(3)
    private val ann = everyone[0]
    private val bea = everyone[1]
    private val cal = everyone[2]

    private val spare = "A A A A A A A A"

    /** The first of these seats has drawn, and has as many cards as it takes to. */
    private fun holding(vararg hands: String, rules: Rules = Rules.DEFAULT) = Quiddler.laidOut(hands.map(::cards), deck = cards(spare), discards = cards("Z"), rules = rules).copy(hasDrawn = true)

    private fun QuiddlerState.making(move: (Seat) -> Move) = Quiddler.making(this, turn!!, move(turn!!))

    private fun QuiddlerState.drawing() = making { draw(it, deck) }

    /** Spells [word], its letters written apart, as the next word of the seat in turn. */
    private fun QuiddlerState.laying(word: String) = making { seat -> lay(seat, *table[hand(seat)].positionsInOrder(cards(word)).toIntArray(), word = places(seat).indexOfFirst { table[it].isEmpty() }) }

    private fun QuiddlerState.discarding(letters: String) = making { discard(it, table[hand(it)].indexOf(card(letters))) }

    /** A turn from its draw, if that is still to come, to its discard. */
    private fun QuiddlerState.playing(discard: String, vararg words: String) = words.fold(if (hasDrawn) this else drawing()) { state, word -> state.laying(word) }.discarding(discard)

    private fun QuiddlerState.words(seat: Seat) = with(Quiddler) { spelled(seat) }

    private fun QuiddlerState.discardable() = Quiddler.legalMoves(this, turn!!).count { (it as? Move.Play)?.to == discards }

    private fun QuiddlerState.told(seat: Seat) = Quiddler.notice(this, seat)?.text

    private fun QuiddlerState.pointsOf(seat: Seat) = scores.getValue(setOf(seat))

    @Test
    fun thereAreTwoOfThePublishersDecks() {
        val pack = packFor(players = 8)

        assertEquals(118, pack.size)
        assertEquals(2 * 118, packFor(players = 9).size)
        assertEquals(31, pack.distinct().size)
        assertEquals(listOf(2, 13, 15, 9, 14), cards("A J Q QU Z").map { it.points })
        assertTrue(pack.groupingBy { it }.eachCount().values.all { it % 2 == 0 })
    }

    @Test
    fun eachHandIsOfOneMoreCardAndStartsWithTheNextSeat() {
        var state = Quiddler.start(3, Rules.DEFAULT, seed = 1)

        for (hand in 1..Quiddler.HANDS) {
            assertEquals(listOf(hand + 2, hand + 2, hand + 2, 1), (everyone.map(::hand) + discards).map { state.table[it].size })
            assertEquals(everyone[(hand - 1) % 3], state.turn)

            state = state.copy(turn = null)
            if (hand < Quiddler.HANDS) state = Quiddler.making(state, bea, nextHand)
        }
        assertNotNull(Quiddler.outcome(state))
    }

    @Test
    fun aTurnIsToDrawFromEitherPileAndThenToDiscard() {
        val dealt = holding("X Y V", "A B C").copy(hasDrawn = false)
        assertEquals(listOf(deck, discards).map { Move.Flip(it, hand(ann)) }, Quiddler.legalMoves(dealt, ann))

        val taken = Quiddler.making(dealt, ann, Move.Flip(discards, hand(ann)))
        assertEquals(cards("X Y V Z"), taken.table[hand(ann)])
        assertEquals("even the card just taken", 4, taken.discardable())
        assertEquals(bea, taken.discarding("Z").turn)
    }

    @Test
    fun aWordIsSpelledInTheOrderItsCardsWereTouched() {
        val laid = holding("T QU E I X", "A").laying("QU I E T")

        assertEquals(listOf("QUIET"), laid.words(ann))
        assertEquals(cards("X"), laid.table[hand(ann)])
    }

    @Test
    fun whatIsNoWordStaysInTheHandAndOnlyItsPlayerIsTold() {
        val held = holding("T C A X", "A")
        val refused = held.laying("T C A")

        assertEquals(held.table, refused.table)
        assertEquals("“TCA” isn't in the word list", refused.told(ann))
        assertEquals(Quiddler.view(held, bea), Quiddler.view(refused, bea))
        assertNull("until they lay another", refused.laying("C A T").told(ann))
    }

    @Test
    fun aCardIsAlwaysLeftToDiscard() {
        val play = Quiddler.legalMoves(holding("C A T S", "A"), ann).filterIsInstance<Move.Play>().single { it.isSpelled }

        assertEquals(3, play.most)
        assertTrue("two cards are no word and a discard", Quiddler.legalMoves(holding("H E", "A"), ann).none { (it as Move.Play).isSpelled })
    }

    @Test
    fun wordsAreOnlyLaidToGoOutWithAllButTheLastCard() {
        val first = holding("C A T H E X", "A").laying("C A T")
        assertEquals("the rest have to be words too", 0, first.discardable())

        val back = Quiddler.making(first, ann, Move.Take(places(ann)[0], hand(ann)))
        assertEquals(listOf(emptyList<String>(), 6), listOf(back.words(ann), back.discardable()))

        val out = first.laying("H E").discarding("X")
        assertEquals(listOf(ann, bea), listOf(out.out, out.turn))
        assertEquals("goes out with CAT and HE! One more turn for everyone else", out.told(bea))
    }

    @Test
    fun anyWordIsTakenBackAndTheNextGoesInItsPlace() {
        val state = holding("H E C A T A T O X", "A").laying("H E").laying("C A T").laying("A T")
        val back = Quiddler.making(state, ann, Move.Take(places(ann)[0], hand(ann)))

        assertEquals(listOf("CAT", "AT"), back.words(ann))
        assertEquals(listOf("HO", "CAT", "AT"), back.laying("H O").words(ann))
    }

    @Test
    fun othersSeeTheWordsOnceTheirPlayerDiscards() {
        val laid = holding("C A T X", "A A A").laying("C A T")
        fun QuiddlerState.seen(by: Seat) = Quiddler.view(this, by).pile(places(ann)[0])?.pieces

        assertEquals(cards("C A T"), laid.seen(by = ann))
        assertEquals(listOf(null, null, null), laid.seen(by = bea))
        assertEquals(cards("C A T"), laid.discarding("X").seen(by = bea))
    }

    @Test
    fun everyCardGoesBackToTheDeckBeforeTheNextDeal() {
        val gathered = Quiddler.play(Quiddler.start(3, Rules.DEFAULT, seed = 1).copy(turn = null), ann, nextHand)

        assertEquals(118, gathered.table[deck].size)
        assertEquals("nobody has a move until they are dealt", emptyList<Move>(), everyone.flatMap { Quiddler.legalMoves(gathered, it) })
    }

    @Test
    fun wordsAreFaceDownInAnyTurnOfAnyHand() {
        val later = holding("C A T X", "V V V", "V V V").playing("X").playing("V").playing("V").drawing().laying("C A T")
        assertEquals(listOf(null, null, null), Quiddler.view(later, bea).pile(places(ann)[0])?.pieces)

        val next = Quiddler.making(later.playing("A").playing("V").playing("V"), ann, nextHand)
        assertEquals(2, next.hand)
        val again = next.copy(table = next.table.move(hand(ann), listOf(0, 1), places(ann)[0]))
        assertEquals(listOf(null, null), Quiddler.view(again, bea).pile(places(ann)[0])?.pieces)
    }

    @Test
    fun aWatcherSeesNoWordThatIsGone() {
        val laid = holding("C A T X", "A A A").laying("C A T")
        val match = Quiddler.matchFrom(laid, players = 2)
        fun Match<QuiddlerState>.words() = watching.view.piles.filter { it.id in places(ann) }.map { it.pieces }
        assertEquals(listOf(listOf(null, null, null)), match.words())

        val back = checkNotNull(match.play(ann, Move.Take(places(ann)[0], hand(ann)), match.version))
        assertEquals(emptyList<List<Piece?>>(), back.words())
    }

    @Test
    fun whatAHandComesToIsToldOnceItsPlayerIsDoneWithIt() {
        fun QuiddlerState.told() = everyone.map { seat -> Quiddler.facts(this, cal).single { it.label == "Score" && seat in it.seats }.value }
        val laid = holding("C A T X", "D O G V", "V V V").laying("C A T")
        assertEquals(listOf("0", "0", "0"), laid.told())
        assertNotNull("where the next word goes", Quiddler.view(laid, ann).pile(places(ann)[1]))

        val out = laid.discarding("X")
        assertEquals(listOf("0 (+13)", "0", "0"), out.told())
        assertNull(Quiddler.view(out, ann).pile(places(ann)[1]))
        assertEquals("less the A just drawn", listOf("0 (+13)", "0 (+${5 + 2 + 6 - 2})", "0"), out.playing("V", "D O G").told())
    }

    @Test
    fun everyoneElseHasOneMoreTurnToLayWhatTheyCan() {
        val out = holding("C A T X", "D O G V", "V V V").laying("C A T").discarding("X").drawing()

        val bea = out.laying("D O G")
        assertEquals("with a card to spare", 2, bea.discardable())

        val last = bea.discarding("V")
        assertEquals("lays DOG", last.told(ann))

        val over = last.playing("V")
        assertEquals(listOf(null, "has no words"), listOf(over.turn, over.told(ann)))
        assertEquals(List(3) { listOf(nextHand) }, everyone.map { Quiddler.legalMoves(over, it) })
    }

    @Test
    fun cardsLeftCountAgainstTheRestButNeverBelowNothingAndThenTheBonusesCome() {
        // 13 points in CAT, 7 in EAT with 12 left, and 6 left alone
        val over = holding("C A T Z", "E A T X", "A A").playing("Z", "C A T").playing("A", "E A T").playing("A")
        assertEquals("as long, and as many", listOf(13, 0, 0), everyone.map { over.pointsOf(it) })

        val both = holding("C A T Z", "H E A T X", "A A").playing("Z", "C A T").playing("A", "H E A T").playing("A")
        assertEquals("four letters less an X, and the longest", listOf(13, 2 + 7 + 5 - 12 + Quiddler.BONUS, 0), everyone.map { both.pointsOf(it) })
    }

    @Test
    fun theLongestWordIsByItsLettersAndLightsUp() {
        val over = holding("QU I E T Z", "T R A S H A", "A").playing("Z", "QU I E T").playing("A", "T R A S H").playing("A")
        assertEquals("five letters each", listOf(emptyList<Bonus>(), emptyList()), listOf(ann, bea).map { with(Quiddler) { over.bonuses(it) } })

        val longer = holding("QU I E T Z", "R A S H A", "A").playing("Z", "QU I E T").playing("A", "R A S H").playing("A")
        assertEquals(listOf(Bonus.LONGEST), with(Quiddler) { longer.bonuses(ann) })
        assertEquals(setOf(Glow.WON), Quiddler.view(longer, cal).pile(places(ann)[0])?.glow?.values?.toSet())
    }

    @Test
    fun theMostWordsGetABonusAndTwoPlayersHaveOneBonusAlone() {
        fun bonuses(choice: Int, vararg more: String): List<List<Bonus>> {
            val rules = Rules.DEFAULT.with(bonusOption, choice)
            val laid = holding("H E A T Z", "C A S T A", *more, rules = rules).playing("Z", "H E", "A T").playing("A", "C A S T")
            val over = more.fold(laid) { state, _ -> state.playing("A") }

            return listOf(ann, bea).map { with(Quiddler) { over.bonuses(it) } }
        }

        assertEquals(listOf(listOf(Bonus.MOST), listOf(Bonus.LONGEST)), bonuses(bonusOption.default, "A"))
        assertEquals(listOf(emptyList(), listOf(Bonus.LONGEST)), bonuses(Bonus.LONGEST.ordinal))
        assertEquals(listOf(listOf(Bonus.MOST), emptyList()), bonuses(Bonus.MOST.ordinal))
        assertEquals(Bonus.LONGEST.ordinal, Rules.DEFAULT.fitted(Quiddler.options, players = 2)[bonusOption])
    }

    @Test
    fun aDeckThatRunsOutIsMadeOfTheDiscardsButTheTopOne() {
        val last = Quiddler.laidOut(listOf(cards("X Y V"), cards("A B C")), deck = cards("Q"), discards = cards("A E I O U Z"))
        val drawn = last.drawing()

        assertEquals(listOf(cards("A E I O U"), cards("Z")), listOf(drawn.table[deck].sortedBy { it.name }, drawn.table[discards]))
    }
}
