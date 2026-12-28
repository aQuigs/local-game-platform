package com.sqftware.gamenight.games.explodingkittens

import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.InPlay
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.NO_CLOCK
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.part

internal val recorded: InPlay = MidGame(after = 6)

internal fun lessons(rules: Rules): List<Lesson> = listOfNotNull(
    Lesson("Be the last player who hasn't exploded."),
    Lesson(
        "Everyone is dealt eight cards, and one of them is a Defuse. The deck has one Exploding Kitten fewer than there are players, so everyone but the winner explodes." +
            if (rules[ExplodingKittens.faster]) " A third of its other cards are left out at random, and nobody knows which." else "",
    ),
    Lesson("On your turn, play as many cards as you like, or none. Then draw a card, which ends your turn.", title = "Your turn"),
    Lesson("If you draw an Exploding Kitten, everyone sees it. Defuse it, or you're out.", title = "Exploding Kittens", shows = kittens),
    Lesson("If you're attacked, you can attack too: the next player then takes all the turns that you have left, and two more. A Skip ends only one of them.", title = "What each card does", shows = cards),
    Lesson(
        "Anyone can play a Nope to stop a card that was just played, unless it's a Defuse. A Nope on a Nope lets the card happen after all. " + when (val seconds = rules[ExplodingKittens.clock]) {
            NO_CLOCK -> "Every card waits until all the others have played a Nope or said OK."
            else -> "The others have $seconds seconds to play a Nope or say OK."
        },
        title = "Nope", shows = noping,
    ),
    Lesson("Cats do nothing alone, but cards that are alike work together, whether they are cats or not. Put them on the player that you want a card from.", title = "Playing cards together", shows = together(rules)),
    Lesson("Hold any card for a closer look. Tap the discards to look through them."),
)

private val me = Seat(0)
private val other = Seat(1)

private fun alone(vararg cards: Card): TableView = laid(cards.map { it.pieces.first() }, deck = Deck.KITTENS)

/** My turn, with these cards in hand, and one more player who has [theirs]. The last card of the [deck] is on top. */
private fun example(vararg mine: Card, theirs: List<Card> = listOf(Card.TACOCAT), deck: List<Card> = listOf(Card.TACOCAT)): KittensState {
    val used = mutableMapOf<Card, Int>()
    fun List<Card>.copies() = map { card -> Copy(card, used.merge(card, 1, Int::plus)!! - 1) }

    return KittensState(listOf(mine.toList().copies(), theirs.copies()), deck.copies(), Contenders(2), seed = 1)
}

private fun KittensState.only(pile: PileId): TableView = seen(me).part(setOf(pile))

private val kittens: Illustration get() {
    val drawn = example(Card.DEFUSE, deck = listOf(Card.SKIP, Card.EXPLODING_KITTEN)).draws()
    val defused = drawn.defuses(0)

    return Illustration(
        listOf(
            Scene(drawn.only(kittenPile), "You draw it"),
            Scene(defused.only(kittenPile), "You play a Defuse"),
            Scene(defused.hides(1).only(deckPile), "You hide it in the deck"),
        ),
        "You draw an Exploding Kitten and play a Defuse on it. Then you put the kitten back into the deck wherever you like, and nobody else knows where.", inOrder = true,
    )
}

private val cards: Illustration get() = listOf(
    Card.ATTACK to "Attack: end your turn without drawing. The next player takes two turns.",
    Card.SKIP to "Skip: end your turn without drawing.",
    Card.FAVOR to "Favor: another player gives you a card that they choose.",
    Card.SHUFFLE to "Shuffle: shuffle the deck.",
    Card.SEE_THE_FUTURE to "See the Future: look at the next $SEEN cards of the deck, alone.",
).map { (card, does) -> Scene(alone(card), does) }.captioned()

private val noping: Illustration get() {
    val attack = example(Card.ATTACK, Card.NOPE, theirs = listOf(Card.NOPE)).run { plays(listOf(0), Deed.Alone(Card.ATTACK)) }
    val stopped = attack.nopes(other, 0)
    val again = stopped.nopes(me, 0)

    return Illustration(
        listOf(attack to "You attack", stopped to "Nope!", again to "Yup!").map { (state, says) -> Scene(state.only(playedPile), says) },
        "You attack. Another player stops that with a Nope. You play a Nope on theirs, and so your attack happens after all.", inOrder = true,
    )
}

private fun together(rules: Rules): Illustration = listOfNotNull(
    List(2) { Card.TACOCAT } to "Two alike: take one of that player's cards without seeing which.",
    List(3) { Card.BEARD_CAT } to "Three alike: name a card, and get it if they have one.",
    (listOf(Card.TACOCAT, Card.SKIP, Card.BEARD_CAT, Card.NOPE, Card.FAVOR) to "Five different: take any card from the discards.").takeIf { rules[ExplodingKittens.fives] },
).map { (cards, does) -> Scene(laid(cards.map { it.pieces.first() }, PileLayout.FAN, deck = Deck.KITTENS), does) }.captioned()
