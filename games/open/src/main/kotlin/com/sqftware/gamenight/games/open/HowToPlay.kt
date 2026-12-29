package com.sqftware.gamenight.games.open

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.numeral

internal fun lessons(rules: Rules) = listOf(
    Lesson(
        "Play any card game you know, with ${rules[OpenPlay.decks].let { if (it == 1) "a deck" else "${numeral(it)} decks" }}${if (rules[OpenPlay.jokers]) " and the jokers" else ""}. " +
            "The app keeps the cards and you keep the rules: nobody has a turn, and anyone can do anything at any time.",
    ),
    Lesson(
        "Touch the deck to draw a card. To play one, pick it from your hand, then choose where it goes: on the table, in front of you, on the cards you keep, back on the deck, or to another player. The others see what you put on the table or in front of you, but not what you keep, put back or give away.",
        title = "Your cards",
        shows = places,
    ),
    Lesson(
        "Pick a card from the table, or one you have laid in front of you, to put it in your hand. You can also take everything on the table, to your hand or to the cards you keep.",
        title = "Taking cards back",
    ),
    Lesson(
        "Use the buttons to turn a card from the deck onto the table, deal to everyone, or gather all the cards and shuffle them. When you're done, end the game. Nobody wins or loses: that's up to you.",
        title = "The buttons",
    ),
)

/** A card of your hand once it is in each place, as another player sees it there. */
private val places: Illustration get() {
    val (you, other) = listOf(Seat(0), Seat(1))
    val state = OpenPlay.deal(listOf(cards("QH"), emptyList()), deck = emptyList())
    val captions = mapOf(OpenPlay.middle to "On the table", OpenPlay.laid(you) to "In front", OpenPlay.kept(you) to "Kept", OpenPlay.deck to "On the deck")

    return Illustration(
        captions.map { (to, caption) ->
            val played = OpenPlay.choices(state, you).first { it.move == Move.Play(OpenPlay.hand(you), listOf(0), to) }.run { effect(move) }

            Scene(laid(OpenPlay.view(played, other).piles.first { it.id == to }.pieces), caption)
        },
        "The others see a card that you play on the table or lay in front of you. On the cards you keep and on the deck it is face down, so they see only its back.",
    )
}
