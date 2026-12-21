package com.sqftware.gamenight.games.spoons

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.nextRound
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpoonsContractTest : CardGameContract<SpoonsState>(Spoons) {
    /** Passing cards at random all but never makes four of a kind. */
    override fun choose(snapshot: Snapshot, random: Random) = checkNotNull(snapshot.sensibleMove(random))

    override fun pack(players: Int, rules: Rules) = pack(jokers = rules[Spoons.jokers])

    override val seeds = 1L..2L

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

    private fun SpoonsState.making(seat: Seat, move: Move) = Spoons.making(this, seat, move)

    private fun SpoonsState.drawing(seat: Seat, from: PileId = Spoons.passed(seat)) = making(seat, Move.Flip(from, Spoons.hand(seat)))

    private fun SpoonsState.passing(seat: Seat, text: String, to: PileId) =
        making(seat, Move.Play(Spoons.hand(seat), listOf(table[Spoons.hand(seat)].indexOf(card(text))), to, word = "Pass"))

    private fun SpoonsState.grabbing(seat: Seat) = making(seat, Spoons.grab(seat))

    private fun SpoonsState.assertPile(expected: String, pile: PileId) = assertEquals(cards(expected), table[pile])

    private fun SpoonsState.assertTold(text: String, seat: Seat) = assertEquals(Notice(text, seat), Spoons.notice(this, a))

    private fun SpoonsState.offered() = contenders.seats.map { Spoons.legalMoves(this, it) }

    private fun SpoonsState.pile(id: PileId) = Spoons.view(this, a).piles.single { it.id == id }

    private fun SpoonsState.spoonsLeft() = pile(Spoons.spoons).pieces.size

    @Test
    fun eachSeatIsDealtFourCardsAndTheFirstDeals() {
        val dealt = Spoons.start(players = 4, Rules.DEFAULT, seed = 1)

        seats(4).forEach { assertEquals(4, dealt.table[Spoons.hand(it)].size) }
        assertEquals(a, dealt.dealer)
        assertEquals(3, dealt.spoonsLeft())
        assertEquals(listOf(Fact("Dealer", seats = setOf(a))), Spoons.facts(dealt, b))
    }

    @Test
    fun aSeatDrawsAFifthCardThenPassesOneOnAndTheLastSeatDiscards() {
        val dealt = game()
        assertEquals(listOf(emptyList(), emptyList(), listOf(Move.Flip(Spoons.deck, Spoons.hand(c)))), dealt.offered())

        val drawn = dealt.drawing(c, from = Spoons.deck)
        assertEquals((0..4).map { Move.Play(Spoons.hand(c), listOf(it), Spoons.passed(a), word = "Pass") }, Spoons.legalMoves(drawn, c))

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
        assertEquals(emptyList<Move>(), Spoons.legalMoves(dry, c))

        val discarded = dry.drawing(b).passing(b, "8C", Spoons.discards)

        discarded.assertPile("8C", Spoons.deck)
        discarded.assertPile("", Spoons.discards)
        discarded.drawing(c, Spoons.deck)
    }

    @Test
    fun aSeatWithFourOfAKindGrabsASpoonWithoutPassingItsFifthCard() {
        val three = game(c = "7C 7D 7H 2S", deck = "7S 9C")
        assertTrue(Spoons.grab(c) !in Spoons.legalMoves(three, c))

        assertEquals(listOf(Spoons.grab(c)), Spoons.legalMoves(three.drawing(c, Spoons.deck), c))
    }

    @Test
    fun twoSeatsGrabbingAtOnceBothGetASpoon() {
        val bothHaveFour = game(b = "8C 8D 8H 8S", c = "7C 7D 7H 7S")

        assertEquals(Spoons.legalMoves(bothHaveFour, b), Spoons.legalMoves(bothHaveFour.grabbing(c), b))
    }

    @Test
    fun onceASpoonIsGrabbedThatIsAllAnyoneElseCanDo() {
        val grabbed = game(c = "7C 7D 7H 7S").grabbing(c)

        assertEquals(listOf(listOf(Spoons.grab(a)), listOf(Spoons.grab(b)), emptyList()), grabbed.offered())
        grabbed.assertTold("grabs a spoon!", c)
        assertEquals(listOf("", "Grab a spoon!", ""), listOf(Spoons.view(game(), b), Spoons.view(grabbed, b), Spoons.view(grabbed, c)).map { it.ask })
    }

    @Test
    fun aSpoonGrabbedLiesByWhoHasItAndTheRestStayWhereTheyAre() {
        val grabbed = game(c = "7C 7D 7H 7S").grabbing(c)

        assertEquals(1, grabbed.spoonsLeft())
        assertEquals(setOf(1), grabbed.pile(Spoons.spoons).gaps)
        assertEquals(listOf(0, 0, 1), seats(3).map { grabbed.pile(Spoons.spoon(it)).pieces.size })
    }

    @Test
    fun theSeatLeftWithoutASpoonIsOutOnceTheNextRoundIsDealt() {
        val over = game(c = "7C 7D 7H 7S").grabbing(c).grabbing(b)

        over.assertTold("has no spoon and is out", a)
        assertEquals(0, over.spoonsLeft())
        assertEquals(List(3) { listOf(nextRound) }, over.offered())

        val next = over.making(b, nextRound)

        assertEquals(listOf(0, 4, 4), seats(3).map { next.table[Spoons.hand(it)].size })
        assertEquals(1, next.spoonsLeft())
        assertNull(Spoons.notice(next, a))
        // The deal would have come to a, which is out
        assertEquals(b, next.dealer)

        val around = next.drawing(b, Spoons.deck).making(b, Move.Play(Spoons.hand(b), listOf(0), Spoons.passed(c), word = "Pass")).drawing(c)
        around.making(c, Move.Play(Spoons.hand(c), listOf(0), Spoons.discards, word = "Pass"))
    }

    @Test
    fun theLastSeatInWins() {
        val won = game(b = "7C 7D 7H 7S").copy(contenders = Contenders(players = 3, out = listOf(setOf(a)))).grabbing(b)

        assertEquals(outcomeOf(listOf(setOf(b), setOf(c), setOf(a))), Spoons.outcome(won))
        assertEquals(List(3) { emptyList<Move>() }, won.offered())
        won.assertTold("wins the game", b)
    }

    @Test
    fun aSeatWithLivesLeftPlaysOnAfterItLosesARound() {
        val over = game(c = "7C 7D 7H 7S").copy(lives = 2).grabbing(c).grabbing(b)

        over.assertTold("has no spoon", a)
        assertTrue(Fact("Lost", "1 of 2", setOf(a)) in Spoons.facts(over, b))
        assertEquals(List(3) { listOf(nextRound) }, over.offered())

        val next = over.making(a, nextRound)
        assertEquals(listOf(4, 4, 4), seats(3).map { next.table[Spoons.hand(it)].size })

        val out = game(c = "7C 7D 7H 7S").copy(lives = 2, lost = next.lost).grabbing(c).grabbing(b)
        out.assertTold("has no spoon and is out", a)
        assertTrue(Fact("Out", seats = setOf(a)) in Spoons.facts(out, b))
        assertEquals(3, Spoons.start(3, Rules.DEFAULT.with(Spoons.livesOption, 3), seed = 1).lives)
    }

    @Test
    fun jokersMakeUpFourOfAKind() {
        assertEquals(listOf(Spoons.grab(c)), Spoons.legalMoves(game(c = "7C 7D *H *S"), c))
        assertTrue(Spoons.grab(c) !in Spoons.legalMoves(game(c = "7C 8D *H *S"), c))
    }
}
