package com.sqftware.gamenight.games.oldmaid

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.fan
import com.sqftware.gamenight.games.oldmaid.OldMaid.pairedBy
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules): List<Lesson> {
    val isJoker = rules[OldMaid.joker]

    return listOfNotNull(
        Lesson("Don't be left with the Old Maid. " + if (isJoker) "It's a joker, which nothing pairs with." else "One queen is taken out of the pack, so one of the other three can never be paired."),
        Lesson(
            "All the cards are dealt out. Two cards of the same rank${if (rules[OldMaid.colors]) " and color" else ""} are a pair, and pairs go face up in the middle as soon as you have them.",
            title = "Pairs",
            shows = pairs(rules),
        ),
        Lesson(
            (if (rules[OldMaid.chooseOption]) "On your turn, choose a card from the hand of the player before you, which you see only the backs of." else "On your turn, take a card from the hand of the player before you, without seeing which.") +
                " If it makes a pair with one of yours, the pair goes in the middle too.",
            title = "Your turn",
            shows = Illustration(
                listOf(Scene(laid(listOf(null, null, null, null), PileLayout.FAN), "Take one"), Scene(fan("9D 9H"), "Lay a pair")),
                "You take one of the cards in another player's hand, of which you see only the backs. It pairs with a 9 of yours, so you lay the two 9s.",
                inOrder = true,
            ),
        ),
        Lesson("While the next player chooses from your hand, you can poke a card up, move your cards about or close the fan. They see all of it.", title = "Your hand").takeIf { rules[OldMaid.chooseOption] },
        Lesson("Once your hand is empty, you're safe. The player left holding the ${if (isJoker) "joker" else "last queen"} is the Old Maid and loses."),
    )
}

private fun pairs(rules: Rules): Illustration {
    val isByColor = rules[OldMaid.colors]
    val oldMaid = if (rules[OldMaid.joker]) "*S" else "QS"

    fun scene(text: String, caption: String) = Scene(fan(text), caption, isAllowed = cards(text).run { size == 2 && distinctBy { rules.pairedBy(it) }.size == 1 })

    return Illustration(
        listOf(scene("QD QH", "A pair"), scene("5C 5H", if (isByColor) "Two colors" else "A pair"), scene(oldMaid, "The Old Maid")),
        "Two red queens are a pair${if (isByColor) ", but a black 5 and a red 5 aren't" else ", and so are a black 5 and a red 5"}. ${if (rules[OldMaid.joker]) "The joker" else "The queen left over"} has nothing to pair with, and is the Old Maid.",
    )
}
