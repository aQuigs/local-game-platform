package com.sqftware.gamenight.games.spoons

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Contenders
import com.sqftware.gamenight.cards.Fact
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.making
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.cards.sensibleMove
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.Snapshot
import com.sqftware.gamenight.platform.seats
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpoonsContractTest : CardGameContract<SpoonsState>(Spoons) {
    /** Passing cards at random all but never makes four of a kind. */
    override fun choose(snapshot: Snapshot<CardMove, TableView>, random: Random) = checkNotNull(snapshot.sensibleMove(random))

    override fun pack(players: Int, rules: Rules) = pack(jokers = rules[Spoons.jokers])

    @Test
    fun aMoveMakesNoOtherSeatsTapStaleUnlessASpoonIsGrabbedOrARoundDealt() {
        for (playthrough in playthroughs()) {
            for ((before, after) in playthrough.matches.zipWithNext().filter { (before, after) -> (before.state.spooned + after.state.spooned).isEmpty() }) {
                val stale = after.seats.filter { it in before.toAct && after.snapshot(it).offeredSince == after.version }

                assertEquals("${playthrough.description}, version ${after.version}: only its mover", 1, stale.size)
            }
        }
    }
}

/** Seat c deals, so cards go from the deck to c, and on to a and b. */
class SpoonsTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    private fun game(a: String = "2C 3C 4C 5C", b: String = "2D 3D 4D 5D", c: String = "2H 3H 4H 5H", deck: String = "8C 9C") =
        Spoons.deal(listOf(a, b, c).map(::cards), cards(deck))

    private fun SpoonsState.making(seat: Seat, move: CardMove) = Spoons.making(this, seat, move)

    private fun SpoonsState.drawing(seat: Seat, from: PileId = Spoons.passed(seat)) = making(seat, CardMove.Flip(from, Spoons.hand(seat)))

    private fun SpoonsState.passing(seat: Seat, text: String, to: PileId) =
        making(seat, CardMove.Play(Spoons.hand(seat), listOf(table[Spoons.hand(seat)].indexOf(card(text))), to))

    private fun SpoonsState.grabbing(seat: Seat) = making(seat, Spoons.grab)

    private fun SpoonsState.assertPile(expected: String, pile: PileId) = assertEquals(cards(expected), table[pile])

    private fun SpoonsState.assertTold(text: String, seat: Seat) = assertEquals(Notice(text, seat), Spoons.notice(this, a))

    private fun SpoonsState.offered() = contenders.seats.map { Spoons.legalMoves(this, it) }

    private fun SpoonsState.spoonsLeft() = Spoons.facts(this, a).single { it.label == "Spoons left" }.value

    @Test
    fun eachSeatIsDealtFourCardsAndTheFirstDeals() {
        val dealt = Spoons.start(players = 4, Rules.DEFAULT, seed = 1)

        seats(4).forEach { assertEquals(4, dealt.table[Spoons.hand(it)].size) }
        assertEquals(a, dealt.dealer)
        assertEquals(listOf(Fact("Spoons left", "3"), Fact("Dealer", seats = setOf(a))), Spoons.facts(dealt, b))
    }

    @Test
    fun aSeatDrawsAFifthCardThenPassesOneOnAndTheLastSeatDiscards() {
        val dealt = game()
        assertEquals(listOf(emptyList(), emptyList(), listOf(CardMove.Flip(Spoons.deck, Spoons.hand(c)))), dealt.offered())

        val drawn = dealt.drawing(c, from = Spoons.deck)
        assertEquals((0..4).map { CardMove.Play(Spoons.hand(c), listOf(it), Spoons.passed(a)) }, Spoons.legalMoves(drawn, c))

        val around = drawn.passing(c, "2H", to = Spoons.passed(a))
            .drawing(a).passing(a, "3C", to = Spoons.passed(b))
            .drawing(b).passing(b, "5D", to = Spoons.discards)

        around.assertPile("2C 4C 5C 2H", Spoons.hand(a))
        around.assertPile("5D", Spoons.discards)
    }

    @Test
    fun cardsPassedToASlowSeatAreDrawnInTheOrderTheyCame() {
        val waiting = game().drawing(c, Spoons.deck).passing(c, "2H", Spoons.passed(a)).drawing(c, Spoons.deck).passing(c, "3H", Spoons.passed(a))

        waiting.drawing(a).assertPile("2C 3C 4C 5C 2H", Spoons.hand(a))
    }

    @Test
    fun theDiscardsBecomeTheDeckWhenItRunsOut() {
        val dry = game(deck = "8C").drawing(c, Spoons.deck).passing(c, "8C", Spoons.passed(a)).drawing(a).passing(a, "8C", Spoons.passed(b))
        assertEquals(emptyList<CardMove>(), Spoons.legalMoves(dry, c))

        val discarded = dry.drawing(b).passing(b, "8C", Spoons.discards)

        discarded.assertPile("8C", Spoons.deck)
        discarded.assertPile("", Spoons.discards)
        discarded.drawing(c, Spoons.deck)
    }

    @Test
    fun aSeatWithFourOfAKindGrabsASpoonWithoutPassingItsFifthCard() {
        val three = game(c = "7C 7D 7H 2S", deck = "7S 9C")
        assertTrue(Spoons.grab !in Spoons.legalMoves(three, c))

        assertEquals(listOf(Spoons.grab), Spoons.legalMoves(three.drawing(c, Spoons.deck), c))
    }

    @Test
    fun twoSeatsGrabbingAtOnceBothGetASpoon() {
        val bothHaveFour = game(b = "8C 8D 8H 8S", c = "7C 7D 7H 7S")

        assertEquals(Spoons.legalMoves(bothHaveFour, b), Spoons.legalMoves(bothHaveFour.grabbing(c), b))
    }

    @Test
    fun onceASpoonIsGrabbedThatIsAllAnyoneElseCanDo() {
        val grabbed = game(c = "7C 7D 7H 7S").grabbing(c)

        assertEquals(listOf(listOf(Spoons.grab), listOf(Spoons.grab), emptyList()), grabbed.offered())
        grabbed.assertTold("grabs a spoon!", c)
        assertEquals("1", grabbed.spoonsLeft())
        assertTrue(Fact("Spoon", seats = setOf(c)) in Spoons.facts(grabbed, a))
    }

    @Test
    fun theSeatLeftWithoutASpoonIsOutAndAnyOtherDealsTheNextRound() {
        val over = game(c = "7C 7D 7H 7S").grabbing(c).grabbing(b)

        over.assertTold("has no spoon and is out", a)
        assertEquals("0", over.spoonsLeft())
        assertEquals(listOf(emptyList(), listOf(Spoons.nextRound), listOf(Spoons.nextRound)), over.offered())

        val next = over.making(b, Spoons.nextRound)

        assertEquals(listOf(0, 4, 4), seats(3).map { next.table[Spoons.hand(it)].size })
        assertEquals("1", next.spoonsLeft())
        assertNull(Spoons.notice(next, a))
        // The deal would have come to a, which is out
        assertEquals(b, next.dealer)

        val around = next.drawing(b, Spoons.deck).making(b, CardMove.Play(Spoons.hand(b), listOf(0), Spoons.passed(c))).drawing(c)
        around.making(c, CardMove.Play(Spoons.hand(c), listOf(0), Spoons.discards))
    }

    @Test
    fun theLastSeatInWins() {
        val won = game(b = "7C 7D 7H 7S").copy(contenders = Contenders(players = 3, out = listOf(setOf(a)))).grabbing(b)

        assertEquals(Outcome(listOf(setOf(b), setOf(c), setOf(a))), Spoons.outcome(won))
        assertEquals(List(3) { emptyList<CardMove>() }, won.offered())
        won.assertTold("wins the game", b)
    }

    @Test
    fun aSeatWithLivesLeftPlaysOnAfterItLosesARound() {
        val over = game(c = "7C 7D 7H 7S").copy(lives = 2).grabbing(c).grabbing(b)

        over.assertTold("has no spoon", a)
        assertTrue(Fact("Lost", "1 of 2", setOf(a)) in Spoons.facts(over, b))
        assertEquals(List(3) { listOf(Spoons.nextRound) }, over.offered())

        val next = over.making(a, Spoons.nextRound)
        assertEquals(listOf(4, 4, 4), seats(3).map { next.table[Spoons.hand(it)].size })

        val out = game(c = "7C 7D 7H 7S").copy(lives = 2, lost = next.lost).grabbing(c).grabbing(b)
        out.assertTold("has no spoon and is out", a)
        assertEquals(3, Spoons.start(3, Rules.DEFAULT.with(Spoons.livesOption, 3), seed = 1).lives)
    }

    @Test
    fun jokersMakeUpFourOfAKind() {
        assertEquals(listOf(Spoons.grab), Spoons.legalMoves(game(c = "7C 7D *H *S"), c))
        assertTrue(Spoons.grab !in Spoons.legalMoves(game(c = "7C 8D *H *S"), c))
    }
}
