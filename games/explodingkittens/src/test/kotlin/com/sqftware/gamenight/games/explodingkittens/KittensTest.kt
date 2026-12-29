package com.sqftware.gamenight.games.explodingkittens

import com.sqftware.gamenight.cards.positionsOf
import com.sqftware.gamenight.games.explodingkittens.Card.ATTACK
import com.sqftware.gamenight.games.explodingkittens.Card.BEARD_CAT
import com.sqftware.gamenight.games.explodingkittens.Card.CATTERMELON
import com.sqftware.gamenight.games.explodingkittens.Card.DEFUSE
import com.sqftware.gamenight.games.explodingkittens.Card.EXPLODING_KITTEN
import com.sqftware.gamenight.games.explodingkittens.Card.FAVOR
import com.sqftware.gamenight.games.explodingkittens.Card.HAIRY_POTATO_CAT
import com.sqftware.gamenight.games.explodingkittens.Card.NOPE
import com.sqftware.gamenight.games.explodingkittens.Card.SEE_THE_FUTURE
import com.sqftware.gamenight.games.explodingkittens.Card.SHUFFLE
import com.sqftware.gamenight.games.explodingkittens.Card.SKIP
import com.sqftware.gamenight.games.explodingkittens.Card.TACOCAT
import com.sqftware.gamenight.table.Bid
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.settled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Seat a is in turn, and b, c come after them. */
class KittensTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    private val laid = "laid out"

    /** The last card of the [deck] is on top. */
    private fun game(vararg hands: List<Card>, deck: List<Card> = listOf(EXPLODING_KITTEN, SKIP, SHUFFLE, TACOCAT), discards: List<Card> = emptyList(), attacked: Int = 0, seconds: Int? = 3): KittensState =
        dealt(hands.toList(), deck, discards, attacked, seconds)

    private fun KittensState.moves(seat: Seat) = ExplodingKittens.legalMoves(this, seat)

    /** Plays [cards] from the hand of [seat] on that of [on], or for nobody in particular. */
    private fun KittensState.lays(seat: Seat, vararg cards: Card, on: Seat? = null): KittensState {
        val positions = this[seat].map { it.card }.positionsOf(cards.toList())

        return ExplodingKittens.play(this, seat, moves(seat).single { it is Move.Play && it.positions == positions && it.to == (on?.let(::handPile) ?: playedPile) })
    }

    private fun KittensState.says(seat: Seat, word: String) = ExplodingKittens.play(this, seat, moves(seat).single { it is Move.Say && it.word == word })

    private fun KittensState.picks(seat: Seat, card: Card): KittensState {
        val pile = ExplodingKittens.view(this, seat).piles.single { it.id.name.startsWith(laid) && it.pieces.singleOrNull() in card.pieces }

        return ExplodingKittens.play(this, seat, moves(seat).single { it is Move.PointAt && it.pile == pile.id })
    }

    private fun KittensState.draws(seat: Seat) = ExplodingKittens.play(this, seat, Move.Flip(deckPile, handPile(seat)))

    /** With everyone who is asked letting it be. */
    private fun KittensState.letBe(): KittensState = if (stage !is Stage.Pending) this else waitsFor.firstOrNull()?.let { says(it, OKAY).letBe() } ?: ExplodingKittens.settled(this)

    private fun KittensState.cards(seat: Seat) = this[seat].map { it.card }

    @Test
    fun `everyone is dealt seven cards and a Defuse, and all but one could explode`() {
        for (players in ExplodingKittens.players) {
            val state = ExplodingKittens.start(players, Rules.DEFAULT, seed = 5)
            val boxes = Card.boxesFor(players)
            val defuses = state.hands.flatten().plus(state.deck).count { it.card == DEFUSE }

            assertTrue(state.hands.all { hand -> hand.size == 8 && hand.any { it.card == DEFUSE } && hand.none { it.card == EXPLODING_KITTEN } })
            assertEquals(players - 1, state.deck.count { it.card == EXPLODING_KITTEN })
            assertEquals(minOf(6 * boxes, players + 2 * boxes), defuses)
            assertEquals(46 * boxes + defuses - players - 7 * players + players - 1, state.deck.size)
        }
    }

    @Test
    fun `a faster game leaves out a third of what is not dealt, but no kitten`() {
        val usual = ExplodingKittens.start(2, Rules.DEFAULT, seed = 5)
        val faster = ExplodingKittens.start(2, Rules.DEFAULT.with(ExplodingKittens.faster, true), seed = 5)

        assertEquals(35, usual.deck.size)
        assertEquals(24, faster.deck.size)
        assertEquals(1, faster.deck.count { it.card == EXPLODING_KITTEN })
    }

    @Test
    fun `drawing a card ends a turn`() {
        val drawn = game(listOf(DEFUSE), listOf(DEFUSE)).draws(a)

        assertEquals(listOf(DEFUSE, TACOCAT), drawn.cards(a))
        assertEquals(b, drawn.turn)
    }

    @Test
    fun `what is played happens once everyone else with cards has let it be`() {
        val played = game(listOf(SKIP, SKIP), listOf(TACOCAT), listOf(NOPE)).lays(a, SKIP)
        assertEquals(setOf(b, c), played.waitsFor)
        assertEquals(a, played.turn)

        val waiting = played.says(b, OKAY)
        assertEquals(setOf(c), waiting.waitsFor)

        val skipped = waiting.says(c, OKAY)
        assertEquals(b, skipped.turn)
        assertEquals(listOf(SKIP), skipped.discards.map { it.card })
        assertEquals(4, skipped.deck.size)
    }

    @Test
    fun `it also does once the time is up`() {
        val played = game(listOf(SKIP), listOf(TACOCAT)).lays(a, SKIP)

        assertEquals(b, ExplodingKittens.timeUp(played).turn)
        assertEquals(3, ExplodingKittens.timer(played)?.inWholeSeconds?.toInt())
        assertNull(ExplodingKittens.timer(played.copy(seconds = null)))
    }

    @Test
    fun `nobody is asked where nobody else has a card, or every Nope has been seen`() {
        val alone = game(listOf(SKIP), emptyList()).lays(a, SKIP)
        val spent = game(listOf(SKIP), listOf(TACOCAT), discards = List(5) { NOPE }).lays(a, SKIP)

        for (state in listOf(alone, spent)) {
            assertEquals(emptySet<Seat>(), state.waitsFor)
            assertEquals(b, ExplodingKittens.onward(state)?.turn)
        }
    }

    @Test
    fun `a Nope stops what was played, and another lets it happen after all`() {
        val stopped = game(listOf(ATTACK, NOPE), listOf(NOPE), listOf(TACOCAT)).lays(a, ATTACK).says(c, OKAY).lays(b, NOPE)
        assertEquals("everyone is asked anew", setOf(a, c), stopped.waitsFor)
        assertEquals(1, ExplodingKittens.timerFrom(stopped))

        val called = stopped.letBe()
        assertEquals(a, called.turn)
        assertEquals(listOf(ATTACK, NOPE), called.discards.map { it.card })

        val restored = stopped.lays(a, NOPE).letBe()
        assertEquals(b, restored.turn)
        assertEquals(2, restored.attacked)
    }

    @Test
    fun `nobody stops what they played themselves, but whoever said OK still may`() {
        val played = game(listOf(SKIP, NOPE), listOf(NOPE), listOf(TACOCAT)).lays(a, SKIP)

        assertEquals(setOf(b, c), played.waitsFor)
        assertEquals(emptyList<Move>(), played.moves(a))
        assertEquals(a, played.says(b, OKAY).lays(b, NOPE).letBe().turn)
    }

    @Test
    fun `an attacked player takes two turns, and an attack of theirs adds two to what is left`() {
        val attacked = game(listOf(ATTACK), listOf(ATTACK, ATTACK, SKIP), listOf(TACOCAT)).lays(a, ATTACK).letBe()
        assertEquals(b to 2, attacked.turn to attacked.attacked)

        assertEquals("in their first turn", c to 4, attacked.lays(b, ATTACK).letBe().let { it.turn to it.attacked })

        val second = attacked.draws(b)
        assertEquals(b to 1, second.turn to second.attacked)
        assertEquals("in their second", c to 3, second.lays(b, ATTACK).letBe().let { it.turn to it.attacked })
        assertEquals(c to 0, second.draws(b).let { it.turn to it.attacked })
    }

    @Test
    fun `a Skip ends one of two turns`() {
        val skipped = game(listOf(SKIP), listOf(TACOCAT), attacked = 2).lays(a, SKIP).letBe()

        assertEquals(a to 1, skipped.turn to skipped.attacked)
    }

    @Test
    fun `whoever is asked a Favor chooses what they give`() {
        val asked = game(listOf(FAVOR), listOf(DEFUSE, TACOCAT), listOf(NOPE)).lays(a, FAVOR, on = b).letBe()
        assertEquals(setOf(b), asked.waitsFor)
        assertEquals(emptyList<Move>(), asked.moves(a))

        val given = asked.lays(b, TACOCAT, on = a)
        assertEquals(listOf(TACOCAT), given.cards(a))
        assertEquals(listOf(DEFUSE), given.cards(b))
        assertEquals("it is still their turn", a, given.turn)
    }

    @Test
    fun `whoever played their last card on a Nope has none to lose`() {
        for (cards in listOf(arrayOf(FAVOR), arrayOf(TACOCAT, TACOCAT))) {
            val over = game(cards.toList() + NOPE, listOf(NOPE)).lays(a, *cards, on = b).lays(b, NOPE).lays(a, NOPE).letBe()

            assertEquals(Stage.Playing, over.stage)
            assertEquals("has no cards left", over.notice?.text)
        }
    }

    @Test
    fun `two alike steal any card of another player`() {
        val stealing = game(listOf(SHUFFLE, SHUFFLE), listOf(DEFUSE, SKIP), listOf(NOPE)).lays(a, SHUFFLE, SHUFFLE, on = b).letBe()
        val stolen = ExplodingKittens.play(stealing, a, Move.Flip(handPile(b), handPile(a), word = "Take one"))

        assertEquals(1, stolen[a].size)
        assertEquals(1, stolen[b].size)
        assertEquals(setOf(DEFUSE, SKIP), (stolen[a] + stolen[b]).map { it.card }.toSet())
    }

    @Test
    fun `three alike get the card they ask for, if it is there`() {
        val asking = game(listOf(TACOCAT, TACOCAT, TACOCAT), listOf(SKIP, DEFUSE), listOf(NOPE)).lays(a, TACOCAT, TACOCAT, TACOCAT, on = b)
        assertEquals(emptyList<Move>(), asking.moves(c))

        val got = asking.picks(a, DEFUSE).letBe()
        assertEquals(listOf(DEFUSE), got.cards(a))
        assertEquals(listOf(SKIP), got.cards(b))

        val missed = asking.picks(a, FAVOR).letBe()
        assertEquals(emptyList<Card>(), missed.cards(a))
        assertEquals("has no Favor", missed.notice?.text)
    }

    @Test
    fun `five different cards take any from the discards, even one of them`() {
        val five = arrayOf(SKIP, TACOCAT, SHUFFLE, NOPE, BEARD_CAT)
        val taking = game(five.toList() + CATTERMELON, listOf(HAIRY_POTATO_CAT), discards = listOf(DEFUSE)).lays(a, *five).letBe()

        assertEquals(listOf(CATTERMELON, DEFUSE), taking.picks(a, DEFUSE).cards(a))
        assertEquals(listOf(CATTERMELON, NOPE), taking.picks(a, NOPE).cards(a))
        assertEquals(5, taking.picks(a, DEFUSE).discards.size)
        assertTrue(game(five.toList(), listOf(SKIP)).copy(hasFives = false).moves(a).none { it is Move.Play && it.positions.size == 5 })
    }

    @Test
    fun `any five of a hand can be played, and of a very large one, one copy of each`() {
        fun fives(hand: List<Card>) = game(hand, listOf(NOPE)).moves(a).filter { it is Move.Play && it.positions.size == 5 }.map { (it as Move.Play).positions }

        assertEquals(6, fives(listOf(SKIP, TACOCAT, SHUFFLE, DEFUSE, BEARD_CAT, CATTERMELON)).size)
        assertEquals(2, fives(listOf(SKIP, TACOCAT, SHUFFLE, DEFUSE, BEARD_CAT, BEARD_CAT)).size)
        assertEquals(792, fives(nameable + nameable).size)
    }

    @Test
    fun `only its player sees the next three cards, the next first`() {
        val peeking = game(listOf(SEE_THE_FUTURE), listOf(TACOCAT), listOf(TACOCAT)).lays(a, SEE_THE_FUTURE).letBe()
        fun seen(by: Seat) = ExplodingKittens.view(peeking, by).piles.filter { it.id.name.startsWith("$laid ") }.map { it.pieces.single() }

        assertEquals(listOf(TACOCAT, SHUFFLE, SKIP), seen(a).map { piece -> Card.entries.single { piece in it.pieces } })
        assertEquals(emptyList<Any>(), seen(b))

        val done = peeking.says(a, "Done")
        assertEquals(a, done.turn)
        assertEquals(peeking.deck, done.deck)
    }

    @Test
    fun `shuffling changes only the order of the deck`() {
        val deck = Card.deck().map { it.card }.filter { it != NOPE }
        val before = game(listOf(SHUFFLE), listOf(TACOCAT), deck = deck)
        val after = before.lays(a, SHUFFLE).letBe()

        assertNotEquals(before.deck, after.deck)
        assertEquals(before.deck.toSet(), after.deck.toSet())
        assertEquals(a, after.turn)
    }

    private val kittenOnTop = listOf(SKIP, SHUFFLE, TACOCAT, EXPLODING_KITTEN)

    @Test
    fun `a Defuse puts a kitten back wherever its player wants, and ends the turn`() {
        val drawn = game(listOf(TACOCAT, DEFUSE), listOf(NOPE), deck = kittenOnTop).draws(a)
        assertNull("it waits for them", ExplodingKittens.onward(drawn))
        assertEquals(1, drawn.moves(a).size)
        assertEquals("nobody can stop it", emptyList<Move>(), drawn.moves(b))

        val hiding = drawn.lays(a, DEFUSE)
        fun under(state: KittensState) = state.deck.asReversed().indexOfFirst { it.card == EXPLODING_KITTEN }

        assertEquals(0, under(hiding.says(a, "On top")))
        assertEquals(3, under(hiding.says(a, "Bottom")))
        assertEquals(listOf(1, 2), hiding.moves(a).mapNotNull { (it as Move.Say).bid?.count })
        assertEquals(2, under(ExplodingKittens.play(hiding, a, Move.Say("Under 2 cards", bid = Bid(2)))))

        val hidden = hiding.says(a, "On top")
        assertEquals(b, hidden.turn)
        assertEquals(listOf(DEFUSE), hidden.discards.map { it.card })
        assertEquals(4, hidden.deck.size)
    }

    @Test
    fun `a defused kitten ends only one of two turns`() {
        val hidden = game(listOf(DEFUSE), listOf(NOPE), deck = kittenOnTop, attacked = 2).draws(a).lays(a, DEFUSE).says(a, "Bottom")

        assertEquals(a to 1, hidden.turn to hidden.attacked)
    }

    @Test
    fun `the last one left wins, and turns that were still to take are nobody's score`() {
        val drawn = game(listOf(TACOCAT), listOf(NOPE), deck = kittenOnTop, attacked = 2).draws(a)
        assertEquals("they are not asked for what they don't have", "", ExplodingKittens.view(drawn, a).ask)

        val over = ExplodingKittens.settled(drawn)
        assertEquals(setOf(b), over.contenders.stillIn)
        assertEquals(emptySet<Seat>(), over.waitsFor)
        assertEquals(listOf(null, null), listOf(a, b).map { ExplodingKittens.view(over, a).scoreOf(setOf(it)) })
    }

    @Test
    fun `whoever cannot defuse a kitten is out, with their hand, and the next has one turn`() {
        val exploded = checkNotNull(ExplodingKittens.onward(game(listOf(TACOCAT), listOf(NOPE), listOf(SKIP), deck = kittenOnTop, attacked = 2).draws(a)))

        assertEquals(setOf(b, c), exploded.contenders.stillIn)
        assertEquals(b to 0, exploded.turn to exploded.attacked)
        assertEquals(listOf(TACOCAT), exploded.cards(a))
        assertEquals(EXPLODING_KITTEN, exploded.lost.getValue(a).card)
        assertNull(ExplodingKittens.outcome(exploded))
        assertTrue("nobody can take from them", exploded.copy(hands = exploded.hands.toMutableList().also { it[1] = listOf(Copy(FAVOR)) }).moves(b).none { it is Move.Play && it.to == handPile(a) })
    }

    @Test
    fun `the last one left wins`() {
        val over = checkNotNull(ExplodingKittens.onward(game(listOf(TACOCAT), listOf(NOPE), deck = kittenOnTop).draws(a)))

        assertEquals(listOf(setOf(b), setOf(a)), ExplodingKittens.outcome(over)?.places)
    }
}
