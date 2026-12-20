package com.sqftware.gamenight.games.pickup

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.part

internal val lessons = listOf(
    Lesson("Pick up the most cards. One player throws the whole pack, and it lands all over the table."),
    Lesson(
        "Once the cards have landed, everyone grabs them at once, as fast as they can. Touch a card to take it. You can only take a card with nothing lying on it, so dig for the ones underneath. " +
            "If two of you go for the same card, whoever is quicker gets it.",
        title = "Grabbing cards",
        shows = digging,
    ),
    Lesson("The game ends when the table is clear."),
)

private val digging: Illustration get() {
    val heap = Heap(listOf(Spot(14, 5, 8), Spot(8, 2, 340), Spot(2, 6, 12)))
    val thrown = Pickup.lay(cards("9S JH 5C"), heap, players = Pickup.players.first).next()

    return Illustration(
        listOf(thrown.scene("Take the 9"), thrown.next().scene("Then the jack")),
        "A 9 lies on a jack, and the jack lies on a 5. Only the 9 can be taken. Once it is gone, the jack can be.",
        inOrder = true,
    )
}

/** After the only move that whoever threw the cards can make. */
private fun PickupState.next() = Pickup.choices(this, thrower).single().run { effect(move) }

private fun PickupState.scene(caption: String) = Scene(Pickup.view(this, thrower).part(0..24, 0..16), caption, goes = heap.clear(lying).map(Pickup::card).toSet())
