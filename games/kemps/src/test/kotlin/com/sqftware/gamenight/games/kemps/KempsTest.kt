package com.sqftware.gamenight.games.kemps

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.isFor
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.settled
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KempsContractTest : CardGameContract<KempsState>(Kemps) {
    /** Calls come from what is seen of how the others handle their cards, which no snapshot has, so whoever plays here now and then sees a signal. */
    override fun next(match: Match<KempsState>, random: Random): Pair<Seat, Move>? {
        val state = match.state
        val signals = if (state.stage == Stage.PLAYING) state.everyone.filter { Kemps.fourIn(state.table[Kemps.hand(it)]) != null } else emptyList()
        val seen = signals.randomOrNull(random)?.takeIf { random.nextInt(3) == 0 }
        val caller = state.everyone.random(random)
        if (seen != null && caller != seen) return caller to (if (caller in state.side(seen)) Kemps.kemps else Kemps.stop)

        // Once everyone has passed, someone may think again
        return (1..20).firstNotNullOfOrNull { super.next(match, random) } ?: (caller to Kemps.legalMoves(state, caller).random(random))
    }

    /** Collects what it has most of, passes where nothing helps, or the deck would never be gone through, and seldom calls, or no hand would come to anything. */
    override fun choose(snapshot: Snapshot, random: Random): Move? {
        val held = snapshot.view.piles.filter { it.id.seat != null }.flatMap { it.pieces }.filterIsInstance<Card>()
        val calm = snapshot.moves - setOf(Kemps.kemps, Kemps.stop)

        fun worth(card: Card?) = held.count { it.rank == card?.rank }
        fun worth(take: Move.Flip) = worth(snapshot.view.pile(take.from)?.pieces?.single() as? Card)

        if (random.nextInt(200) == 0) return snapshot.moves.random(random)

        return calm.filterIsInstance<Move.Play>().minByOrNull { worth(held[it.positions.single()]) }
            ?: calm.filterIsInstance<Move.Flip>().maxByOrNull(::worth)?.takeIf { worth(it) > 0 }
            ?: calm.firstOrNull { it is Move.Say }
    }

    override val seeds = 1L..2L

    override fun asOnTable(pile: PileView) = pile.copy(isHandled = false, playsAtTouch = false, gaps = emptySet())
}

/** Seats a and c are partners, and so are b and d. */
class KempsTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)
    private val d = Seat(3)

    private fun hand(
        a: String = "2C 3C 4C 5C", b: String = "2D 3D 4D 5D", c: String = "2H 3H 4H 5H", d: String = "2S 3S 4S 5S",
        middle: String = "8C 9C 10C JC", deck: String = "8D 9D 10D JD", rules: Rules = Rules.DEFAULT,
    ) = Kemps.laidOut(listOf(a, b, c, d).map(::cards), cards(middle), cards(deck), rules)

    /** Before anything that then happens by itself. */
    private fun KempsState.making(seat: Seat, move: Move) = Kemps.play(this, seat, move)

    private fun KempsState.taking(seat: Seat, at: Int) = making(seat, Move.Flip(Kemps.middle[at], Kemps.hand(seat)))

    private fun KempsState.putting(seat: Seat, text: String, at: Int) = making(seat, Move.Play(Kemps.hand(seat), listOf(table[Kemps.hand(seat)].indexOf(card(text))), Kemps.middle[at]))

    private fun KempsState.offers(seat: Seat) = Kemps.legalMoves(this, seat)

    private fun KempsState.settled() = Kemps.settled(this)

    private fun KempsState.allPassing() = everyone.fold(this) { state, seat -> state.making(seat, Kemps.pass) }

    private fun KempsState.lettersOf(seat: Seat) = letters.getValue(side(seat))

    @Test
    fun nothingIsDealtUntilEveryoneIsReady() {
        val talking = Kemps.start(4, Rules.DEFAULT, seed = 1)
        assertEquals(List(4) { listOf(Kemps.ready) }, seats(4).map { talking.offers(it) })

        val three = listOf(a, b, c).fold(talking) { state, seat -> state.making(seat, Kemps.ready) }
        assertNull(Kemps.onward(three))
        assertTrue(three.offers(a).isEmpty())

        val dealt = three.making(d, Kemps.ready).settled()
        assertEquals(List(4) { Kemps.HAND }, seats(4).map { dealt.table[Kemps.hand(it)].size })
        assertTrue(Kemps.middle.all { dealt.table[it].size == 1 })
    }

    @Test
    fun partnersAloneTalkInPrivateUntilTheCardsAreDealt() {
        val talking = Kemps.start(4, Rules.DEFAULT, seed = 1)
        assertEquals(listOf(setOf(c), setOf(d), setOf(a), setOf(b)), seats(4).map { Kemps.view(talking, it).confides })

        val dealt = seats(4).fold(talking) { state, seat -> state.making(seat, Kemps.ready) }.settled()
        assertTrue(seats(4).all { Kemps.view(dealt, it).confides.isEmpty() })
    }

    @Test
    fun everyoneSeesEveryHandHandledFromTheDealUntilItIsShown() {
        fun KempsState.handled() = seats(4).map { seat -> Kemps.view(this, seat).piles.filter { it.isHandled }.map { it.id.seat }.toSet() }.distinct()

        assertEquals(listOf(emptySet<Seat>()), Kemps.start(4, Rules.DEFAULT, seed = 1).handled())
        assertEquals(listOf(setOf(a, b, c, d)), hand().taking(a, 0).handled())
        assertEquals(listOf(setOf(a, b, d)), hand().making(a, Kemps.kemps).settled().handled())
    }

    @Test
    fun aCardIsTakenBeforeAnotherIsPutInItsPlaceByThatSeatAlone() {
        val taken = hand().taking(a, 1)
        assertEquals(cards("2C 3C 4C 5C 9C"), taken.table[Kemps.hand(a)])
        assertTrue(taken.offers(b).none { it is Move.Play })
        assertNull(Kemps.onward(taken))

        val put = taken.putting(a, "3C", 1)
        assertEquals(cards("3C"), put.table[Kemps.middle[1]])
        assertEquals(cards("2C 4C 5C 9C"), put.table[Kemps.hand(a)])
    }

    @Test
    fun severalCardsAreTakenAtOnceAndAsManyPutBackWhereTheyWere() {
        val taken = hand().taking(a, 0).taking(a, 2)
        assertEquals(6, taken.table[Kemps.hand(a)].size)
        assertEquals("Put 2 cards back", Kemps.view(taken, a).ask)
        assertEquals(setOf(Kemps.middle[0], Kemps.middle[2]), taken.offers(a).filterIsInstance<Move.Play>().map { it.to }.toSet())
        assertTrue(Kemps.pass !in taken.offers(a))

        val put = taken.putting(a, "2C", 2)
        assertEquals(cards("2C"), put.table[Kemps.middle[2]])
        assertEquals(setOf(Kemps.middle[0]), put.offers(a).filterIsInstance<Move.Play>().map { it.to }.toSet())

        assertTrue(put.putting(a, "3C", 0).gaps.isEmpty())
    }

    /** Or a tap on a call could come too soon after it is offered, or land on the call beside it. */
    /** One that is not raced for cannot be touched for longer, and which card to give up is often settled before another is taken. */
    @Test
    fun aCardIsPutBackAsQuicklyAsOneIsTaken() {
        for (state in listOf(hand(), hand().taking(a, 0))) assertTrue(Kemps.choices(state, a).all { it.prompt != null })
    }

    @Test
    fun nothingThatOthersDoMovesACallOrTakesItAway() {
        val calls = listOf(Kemps.stop, Kemps.kemps)
        val taken = hand().taking(a, 0)
        val put = taken.putting(a, "2C", 0)
        val passed = put.making(b, Kemps.pass)

        for (state in listOf(hand(), taken, put, passed.making(a, Kemps.pass))) assertEquals(listOf(Kemps.pass) + calls, state.offers(c).filter { it is Move.Say })
        for (state in listOf(passed, passed.taking(a, 0))) assertEquals(calls, state.offers(b).filter { it is Move.Say } - Kemps.pass)
        assertEquals(calls, hand().allPassing().offers(b).filter { it is Move.Say })
    }

    @Test
    fun fourNewCardsComeOnceEveryonePassesAndATakenCardHasEveryoneThinkAgain() {
        val three = listOf(a, b, c).fold(hand()) { state, seat -> state.making(seat, Kemps.pass) }
        assertNull(Kemps.onward(three))
        assertTrue(three.taking(d, 0).putting(d, "2S", 0).passed.isEmpty())

        // None are up until the old ones are gone, or a reach for one of those would take one that nobody has seen
        val bare = checkNotNull(Kemps.onward(three.making(d, Kemps.pass)))
        assertEquals(listOf(Kemps.stop, Kemps.kemps), bare.offers(a))

        val next = bare.settled()
        assertEquals(cards("8D 9D 10D JD").toSet(), Kemps.middle.flatMap { next.table[it] }.toSet())
        assertTrue(Kemps.pass in next.offers(a))
    }

    @Test
    fun noNewCardsComeWhileOneIsHeldThatIsYetToBePutBack() {
        val taken = listOf(b, c, d).fold(hand().taking(a, 0)) { state, seat -> state.making(seat, Kemps.pass) }

        assertNull(Kemps.onward(taken))
        assertTrue(taken.putting(a, "2C", 0).passed.isEmpty())
    }

    @Test
    fun aHandWithNoCardsLeftToTurnUpGivesNobodyALetter() {
        val over = hand(deck = "").allPassing().settled()

        assertEquals(Stage.SHOWN, over.stage)
        assertEquals(listOf(0, 0), over.letters.values.toList())
        assertEquals("Nobody wants the last cards. No letters.", Kemps.notice(over, a)?.text)
    }

    @Test
    fun aRightKempsGivesTheOthersALetterAndAWrongOneYourOwnSide() {
        val called = hand(c = "9S 9C 9D 9H").making(a, Kemps.kemps)
        assertEquals("calls “Kemps!” for {2}", Kemps.notice(called, b)?.text)
        assertTrue(called.offers(b).isEmpty())

        val right = called.settled()
        assertEquals(listOf(0, 1), listOf(a, b).map { right.lettersOf(it) })
        assertEquals("{2} has four 9s! A letter for {1} and {3}.", Kemps.notice(right, a)?.text)

        // Nobody may call their own
        val wrong = hand(a = "9S 9C 9D 9H", c = "2H 3H 4H 5H").making(a, Kemps.kemps).settled()
        assertEquals(listOf(1, 0), listOf(a, b).map { wrong.lettersOf(it) })
        assertEquals("{2} doesn't have four of a kind. A letter for {0} and {2}.", Kemps.notice(wrong, a)?.text)
    }

    @Test
    fun stoppingGivesALetterToTheSideThatHasItOrElseToYourOwn() {
        val right = hand(b = "9S 9C 9D 9H").making(a, Kemps.stop).settled()
        assertEquals(listOf(0, 1), listOf(a, b).map { right.lettersOf(it) })

        val wrong = hand(c = "9S 9C 9D 9H").making(a, Kemps.stop).settled()
        assertEquals(listOf(1, 0), listOf(a, b).map { wrong.lettersOf(it) })
    }

    @Test
    fun onlyTheCardsThatACallIsAboutAreShown() {
        val shown = hand().making(a, Kemps.kemps).settled()
        val seen = Kemps.view(shown, b).piles.associate { it.id to it.pieces }

        assertEquals(cards("2H 3H 4H 5H"), seen[Kemps.hand(c)])
        assertEquals(List(4) { null }, seen[Kemps.hand(d)])
    }

    @Test
    fun fourOfAKindCountsWhileAFifthCardIsHeld() {
        assertEquals(Rank.NINE, Kemps.fourIn(cards("9S 9C 9D 9H KH")))
        assertNull(Kemps.fourIn(cards("9S 9C 9D KS KH")))
    }

    @Test
    fun theFirstSideToSpellTheWordLoses() {
        val rules = Rules.DEFAULT.with(Kemps.wordOption, 3)
        val last = hand(c = "9S 9C 9D 9H", rules = rules).run { copy(letters = letters + (side(b) to 2)) }
        val over = last.making(a, Kemps.kemps).settled()

        assertEquals(listOf(setOf(a, c), setOf(b, d)), Kemps.outcome(over)?.places)
        assertTrue(Fact("KEM", seats = setOf(b, d)) in Kemps.facts(over, b))
    }

    @Test
    fun aNewHandBeginsWithTalkAndKeepsTheLetters() {
        val next = hand(c = "9S 9C 9D 9H").making(a, Kemps.kemps).settled().making(a, nextHand)

        assertEquals(Stage.TALKING, next.stage)
        assertEquals(1, next.lettersOf(b))
        assertTrue(next.everyone.all { next.table[Kemps.hand(it)].isEmpty() })
    }

    @Test
    fun aCallStandsWhateverElseGoesOnMeanwhile() {
        val match = Match.start(Kemps, 4, Rules.DEFAULT, seed = 1)
        val dealt = seats(4).fold(match) { now, seat -> checkNotNull(now.play(seat, Kemps.ready, now.version)) }.settled()
        val taken = checkNotNull(dealt.play(b, Move.Flip(Kemps.middle[0], Kemps.hand(b)), dealt.version))

        assertTrue(taken.accepts(a, Kemps.kemps, dealt.version))
        assertTrue(taken.accepts(a, Move.Flip(Kemps.middle[1], Kemps.hand(a)), dealt.version))
        assertFalse(taken.accepts(a, Move.Flip(Kemps.middle[0], Kemps.hand(a)), dealt.version))
        assertFalse(taken.accepts(a, Kemps.pass, dealt.version))
    }

    @Test
    fun itIsPlayedInPairs() = assertEquals(listOf(4, 6, 8), (1..10).filter(Kemps::isFor))
}
