package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.seats
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TricksTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)
    private val plain = CardOrder()

    private fun dealt(vararg hands: String) = Tricks(Tricks.table(hands.map(::cards), undealt = emptyList(), label = "Left"), seats(hands.size), leader = a)

    private fun Tricks.moves(seat: Seat, order: CardOrder, barred: (Card) -> Boolean = { false }) = choices(seat, order, barred) { it }.map { it.move }

    private fun Tricks.playable(seat: Seat, order: CardOrder = plain, barred: (Card) -> Boolean = { false }) =
        moves(seat, order, barred).map { table[Tricks.hand(seat)][(it as Move.Play).positions.single()] }

    /** The cards written are played in that order, each by whoever's turn it is. A trick is collected before the next is led. */
    private fun Tricks.playing(text: String, order: CardOrder = plain) = cards(text).fold(this) { before, card ->
        val tricks = if (before.winner == null) before else before.collected()
        val seat = checkNotNull(tricks.turn)

        tricks.played(Move.Play(Tricks.hand(seat), listOf(tricks.table[Tricks.hand(seat)].indexOf(card)), Tricks.played(seat)), order)
    }

    @Test
    fun theLeaderPlaysAnythingAndTheOthersInTurnFollowSuitIfTheyCan() {
        val led = dealt("5C KH", "3D 9C 2C", "QS JH")

        assertEquals(cards("5C KH"), led.playable(a))
        assertEquals(emptyList<Card>(), led.playable(b))

        val followed = led.playing("5C")

        assertEquals(cards("9C 2C"), followed.playable(b))
        assertEquals(cards("QS JH"), followed.playing("9C").playable(c))
    }

    @Test
    fun aBarredCardIsPlayedOnlyForWantOfAnyOther() {
        val led = dealt("5C KH QH", "KD", "2D")

        assertEquals(cards("5C"), led.playable(a) { it.suit == Suit.HEARTS })
        assertEquals(cards("5C KH QH"), led.playable(a) { true })
        // Following suit comes first, so a barred card of the suit led is all there is to play
        assertEquals(cards("9H"), dealt("5H", "9H 3C").playing("5H").playable(b) { it.suit == Suit.HEARTS })
    }

    @Test
    fun theHighestTrumpWinsOrFailingAnyTheHighestCardOfTheSuitLed() {
        fun winner(played: String, order: CardOrder = plain) = played.split(" ").let { dealt(*it.toTypedArray()) }.playing(played, order).winner

        assertEquals(b, winner("5C 9C AH"))
        assertEquals(c, winner("5C 9C 2H", CardOrder(Suit.HEARTS)))
        assertEquals(b, winner("5C 9H 2H", CardOrder(Suit.HEARTS)))
        assertEquals(a, winner("5H 4H AC", CardOrder(Suit.HEARTS)))
    }

    @Test
    fun ofTwoCardsAlikeTheFirstPlayedWins() {
        val led = dealt("5C AC", "9C AH", "5D AC").playing("5C 9C 5D").collected()

        assertEquals("b leads, and c plays before a", listOf(b, c), listOf(led.leader, led.playing("AH AC AC", CardOrder(Suit.CLUBS)).winner))
    }

    @Test
    fun aDutySaysWhatASeatOwesPastFollowingSuit() {
        fun owed(duty: Duty, led: String, hand: String) = CardOrder(Suit.HEARTS, duty = duty).let { dealt(led, hand).playing(led, it).playable(b, it) }

        for ((led, hand, owed) in listOf(
            Triple("9C", "5C KC 2H", listOf("5C KC", "5C KC", "KC")),
            Triple("AC", "5C KC 2H", listOf("5C KC", "5C KC", "5C KC")),
            Triple("AC", "5D 2H 3H", listOf("5D 2H 3H", "2H 3H", "2H 3H")),
            Triple("AC", "5D 2S", listOf("5D 2S", "5D 2S", "5D 2S")),
            Triple("9H", "5H KH AC", listOf("5H KH", "KH", "KH")),
        )) {
            assertEquals("$hand on $led", (listOf(hand) + owed).map(::cards), Duty.entries.map { owed(it, led, hand) })
        }

        val order = CardOrder(Suit.HEARTS, duty = Duty.WIN)
        assertEquals("a trick already trumped takes a higher trump", cards("9H"), dealt("AC", "5H", "4H 9H 2D").playing("AC 5H", order).playable(c, order))
    }

    @Test
    fun aGameMayReadACardAsOfAnotherSuitAndHeight() {
        val jackOfDiamonds = card("JD")
        val order = CardOrder(Suit.HEARTS, { if (it == jackOfDiamonds) Suit.HEARTS else it.suit }, { if (it == jackOfDiamonds) 100 else it.rank.ordinal })

        assertEquals(cards("JD"), dealt("5H 3C", "JD AD").playing("5H", order).playable(b, order))
        assertEquals(cards("JD AC"), dealt("5D 3C", "JD AC").playing("5D", order).playable(b, order))
        assertEquals(b, dealt("AH", "JD").playing("AH JD", order).winner)
    }

    @Test
    fun aFinishedTrickLiesOnTheTableUntilItsWinnerCollectsItAndThenLeadsTheNext() {
        val finished = dealt("5C KH", "9C 2H", "3C AS").playing("5C 9C 3C")

        assertEquals(b, finished.winner)
        assertEquals(listOf(emptyList(), listOf(Move.Say("Collect", seats(3).map(Tricks::played))), emptyList()), seats(3).map { finished.moves(it, plain) })
        assertEquals(cards("5C"), finished.table[Tricks.played(a)])
        assertEquals(listOf(0, 1, 0), seats(3).map(finished::taken))

        val next = finished.collected()

        assertNull(next.winner)
        assertEquals(cards("2H"), next.playable(b))
        assertEquals(cards("5C 9C 3C"), next.table[Tricks.won(b)])
        assertEquals(emptyList<Card>(), next.table[Tricks.played(a)])
        assertEquals(listOf(0, 1, 0), seats(3).map(next::taken))

        val over = next.playing("2H AS KH")

        assertTrue(over.over)
        assertEquals("the next deal gathers the last trick", emptyList<Move>(), seats(3).flatMap { over.moves(it, plain) })
        assertNull(over.turn)
        assertEquals(cards("KH 2H AS"), over.captured(a))
        assertEquals(listOf(1, 1, 0), seats(3).map(over::taken))
    }

    @Test
    fun aSuitIsBrokenOnceACardOfItIsPlayedAndTheFirstTrickEndsWithItsLastCard() {
        val dealt = dealt("5C KS", "9H 2S")

        assertFalse(dealt.playing("5C").isBroken { it.suit == Suit.HEARTS })
        assertTrue(dealt.playing("5C 9H").isBroken { it.suit == Suit.HEARTS })
        assertTrue(dealt.playing("5C 9H KS").isBroken { it.suit == Suit.HEARTS })
        assertEquals(listOf(true, true, false, false), listOf("", "5C", "5C 9H", "5C 9H KS").map { dealt.playing(it).firstTrick })
    }

    @Test
    fun aSeatThatSitsOutIsPassedOver() {
        val two = dealt("5C KH", "9C 2H", "3C AS").copy(playing = listOf(a, c))

        assertEquals(c, two.playing("5C").turn)
        assertEquals(a, two.playing("5C 3C").winner)
        assertEquals(1, two.playing("5C 3C").taken(a))
    }

    @Test
    fun aHandIsDealtFromTheWholePackLessTheCardsLeftOut() {
        val table = Tricks.table(List(3) { emptyList() }, standardDeck(), "Left")
        fun dealt(from: Table, seed: Long) = Tricks.dealt(from, seats(3), each = 17, leader = b, Random(seed), without = setOf(card("2D")))

        val first = dealt(table, seed = 1)
        val again = dealt(first.played(first.moves(b, plain).first() as Move.Play, plain).table, seed = 2)

        for (hand in listOf(first, again)) {
            assertEquals(listOf(17, 17, 17), seats(3).map { hand.table[Tricks.hand(it)].size })
            assertEquals(cards("2D"), hand.table[Tricks.undealt])
        }
        assertEquals(first, dealt(table, seed = 1))
        assertEquals(b, first.turn)
    }
}
