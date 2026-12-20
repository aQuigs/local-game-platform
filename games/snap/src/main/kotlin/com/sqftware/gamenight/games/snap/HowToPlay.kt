package com.sqftware.gamenight.games.snap

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.snap.Snap.decks
import com.sqftware.gamenight.games.snap.Snap.jokers
import com.sqftware.gamenight.games.snap.Snap.poolOption
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Win all the cards."),
    Lesson(
        "${if (rules[decks] == 1) "The whole pack is" else "Two packs are"} dealt out face down, and nobody looks at their cards. " +
            "Take turns turning over your top card onto a pile of your own. When your deck runs out, that pile is shuffled and becomes your new deck.",
        title = "Your turn",
    ),
    Lesson(
        "When the top cards of any two piles have the same rank, press Snap! The first to do it wins both piles." + if (rules[jokers]) " The jokers are in too, and match each other." else "",
        title = "Snap!",
        shows = snaps(rules),
    ),
    Lesson(
        if (rules[poolOption]) {
            "If you snap when nothing matches, your face-up pile goes to a pool in the middle, or your next card if you have none face up. The pool can be matched and won like any other pile."
        } else {
            "If you snap when nothing matches, you give every other player a card."
        },
    ),
    Lesson(
        "If you run out of cards, you're out. The last player with cards wins. If nothing can match anymore, the player with the most cards wins.",
        title = "Out of cards",
    ),
)

private fun snaps(rules: Rules): Illustration {
    fun tops(turned: String, caption: String): Scene {
        val piles = cards(turned).map(::listOf)
        val state = Snap.deal(decks = piles.map { emptyList() }, faceUp = piles, rules)
        val view = Snap.view(state, Seat(0))

        return Scene(view.copy(piles = view.piles.filter { it.pieces.isNotEmpty() }), caption, isAllowed = Snap.isContested(state))
    }

    return Illustration(
        listOfNotNull(tops("8C 3D 8H", "The 8s match. Snap!"), tops("*H 3D *S", "The jokers match. Snap!").takeIf { rules[jokers] }, tops("8C 3D 9H", "Nothing matches.")),
        "With 8♣, 3♦ and 8♥ on top of three piles, snap the 8s. With 8♣, 3♦ and 9♥, nothing matches.",
    )
}
