package com.sqftware.gamenight.games.rummy

import com.sqftware.gamenight.cards.Melds
import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.rummy.Rummy.HIGH_ACE_POINTS
import com.sqftware.gamenight.games.rummy.Rummy.JOKER_POINTS
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules): List<Lesson> {
    val isAceHigh = rules[Rummy.acesHighOption]
    val kinds = Melds(isAceHigh)

    return listOfNotNull(
        Lesson("Be the first to reach ${rules[Rummy.targetOption]} points. You score them by getting rid of your whole hand before the other players do."),
        Lesson(
            "You get rid of cards by laying melds on the table. A meld is a set or a run. A set is three or four cards of one rank. A run is three or more cards in a row of one suit. " +
                (if (isAceHigh) "Aces are low or high: A-2-3 is a run and so is Q-K-A, but K-A-2 isn't." else "Aces are low: A-2-3 is a run, but Q-K-A isn't.") +
                if (rules[Rummy.twoPacksOption]) " There are two of every card, but a set can't have the same card twice." else "",
            title = "Melds",
            shows = melds(kinds, isAceHigh),
        ),
        Lesson(
            "Jokers are wild: one stands for any card in a meld, as long as two of the cards there are real. At the end of a run it goes on the high end if it can. A joker left in a hand counts $JOKER_POINTS.",
            title = "Jokers",
            shows = Illustration(listOf(kinds.scene("5H *S 7H", "Joker is the 6"), kinds.scene("*H *S 7H", "One real card")), "The 5 of hearts, a joker and the 7 of hearts are a run. Two jokers and a 7 are no meld."),
        ).takeIf { rules[Rummy.jokersOption] },
        Lesson(
            "Start your turn by drawing from the deck or taking the top discard. Then lay any melds you have. End your turn by discarding a card, though not the one you just took from the discards if you have another. " +
                if (rules[Rummy.discardLast]) "You need a card left to discard, even to go out." else "If a meld uses up your last card, there's no need to discard.",
            title = "Your turn",
            shows = turn,
        ),
        Lesson(
            "Before you discard, you can also add cards one at a time to any meld on the table, yours or not." + if (rules[Rummy.meldFirst]) " You can't add to any until you've laid one of your own this hand." else "",
            title = "Adding to melds",
            shows = kinds.adding(),
        ),
        Lesson(
            "When you get rid of your whole hand, you score for every card the others still hold: 10 for a king, queen or jack, ${if (isAceHigh) HIGH_ACE_POINTS else 1} for an ace, and its number for any other." +
                if (rules[Rummy.doubleOption]) " If you lay your whole hand in one turn, with nothing laid before it, you score double." else "",
            title = "Scoring",
        ),
        Lesson("If the deck runs out, the discards are turned over to make a new one. If that runs out too, nobody scores for the hand."),
    )
}

private fun melds(kinds: Melds, isAceHigh: Boolean): Illustration {
    val shown = listOf("8C 8D 8S" to "A set", "5H 6H 7H" to "A run", "5H 6H 7C" to "Mixed suits", "QS KS AS" to if (isAceHigh) "Ace high" else "Aces are low") + listOfNotNull(("KD AD 2D" to "Ace in middle").takeIf { isAceHigh })

    return Illustration(
        shown.map { (text, caption) -> kinds.scene(text, caption) },
        "The 8s of clubs, diamonds and spades are a set. The 5, 6 and 7 of hearts are a run, but not with a 7 of clubs. The queen, king and ace of spades are ${if (isAceHigh) "a run too, but the king, ace and 2 of diamonds aren't" else "no run"}.",
    )
}

private val turn get() = Illustration(
    listOf(Scene(laid(listOf(null, null, null), PileLayout.STACK), "Draw"), Scene(fan("5H 6H 7H"), "Lay melds"), Scene(fan("KC"), "Discard")),
    "First draw a card, then lay melds, and last discard a card.",
    inOrder = true,
)

private fun Melds.adding() = Illustration(
    listOf(Scene(fan("8H", "5H 6H 7H"), "Added to a run", next = fan("5H 6H 7H 8H"), isAllowed = goesOn(cards("5H 6H 7H"), card("8H")))),
    "An 8 of hearts is added to a run of the 5, 6 and 7 of hearts.",
)

private fun Melds.scene(text: String, caption: String) = Scene(fan(text), caption, isAllowed = isMeld(cards(text)))

private fun fan(vararg piles: String) = TableView(piles.mapIndexed { index, text -> PileView(PileId("pile$index"), "Pile", PileLayout.FAN, cards(text)) })
