package com.sqftware.gamenight.games.canasta

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.fan
import com.sqftware.gamenight.games.canasta.Canasta.CONCEALED
import com.sqftware.gamenight.games.canasta.Canasta.OUT
import com.sqftware.gamenight.games.canasta.Canasta.RED_THREE
import com.sqftware.gamenight.games.canasta.Canasta.openings
import com.sqftware.gamenight.games.canasta.Canasta.setup
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.table.sizes

internal fun lessons(rules: Rules): List<Lesson> {
    val isAlwaysFrozen = rules[Canasta.alwaysFrozen]

    return listOfNotNull(
        Lesson("Have the most points once someone reaches ${rules[Canasta.targetOption].grouped}, over as many hands as that takes. You score by laying your cards in melds of one rank, and most of all for canastas, which are melds of 7 cards or more."),
        Lesson(
            "With 4 or 6 players, partners sit across from each other and share their melds. With 2 or 3, everyone plays alone. " +
                Canasta.sizes.joinToString(" ") { players -> setup(players).run { "With $players, you start with $hand cards and draw ${if (draws == 1) "one" else "two"} a turn." } },
        ),
        Lesson(
            "A meld is 3 cards or more of one rank. Jokers and twos are wild: a meld needs at least two natural cards, and takes $MOST_WILDS wild ones at most. Your side has one meld of each rank, and it can grow past 7 cards.",
            title = "Melds",
            shows = melds,
        ),
        Lesson(
            "Draw, or take the discard pile. Then lay any melds you like, add to your side's, and discard one card. " +
                "Your side's first melds have to come to so many points in one turn, by its score: " +
                openings.entries.reversed().joinToString { (from, points) -> if (from < 0) "$points below 0" else "$points from ${from.grouped}" } + ". If you fall short, start over.",
            title = "Your turn",
        ),
        Lesson(
            "If you can lay the top discard right away, you may take the whole pile in place of drawing. A wild card or a black three on top can't be taken." +
                if (isAlwaysFrozen) " It always takes two natural cards of the same rank." else "",
            title = "Taking the pile",
            shows = if (isAlwaysFrozen) null else pickups,
        ),
        Lesson(
            "A wild card in the pile, or a red three from the deal, freezes it for everyone, until someone takes it with two natural cards of the top card's rank. It is frozen like that for your side until it has laid its first melds.",
            title = "A frozen pile",
            shows = frozen,
        ).takeUnless { isAlwaysFrozen },
        Lesson(
            "A red three goes down by itself, and you draw another card for it, unless it came with the pile. Each is worth $RED_THREE points, or counts against you if your side has laid no melds. Black threes are only laid as you go out, without wild cards.",
            title = "Threes",
        ),
        Lesson(
            "You go out by getting rid of your last card, laid or discarded, and that ends the hand. Your side needs a canasta first, or two with 2 or 6 players. " +
                "Before you lay anything, you may ask your partner, \"Can I go out?\" You have to do as they say. " +
                "Going out scores $OUT, or $CONCEALED if you lay your whole hand in one turn, with a canasta in it, having laid nothing before nor on your partner's melds. Such a hand needs no minimum.",
            title = "Going out",
        ),
        Lesson(
            "Once the draw pile is out, play goes on for as long as each player takes the discard. " +
                (if (isAlwaysFrozen) "" else "You have to if it fits a meld of yours and the pile isn't frozen. ") + "A red three as the last card ends the hand.",
        ),
        Lesson("Every card laid scores what it is worth, and every card left in a hand counts against its side.", title = "Scoring"),
    )
}

private val melds get() = Illustration(
    listOf(meld("9C 9D 9H 9S 9D 9C 9H"), meld("KC KD KH KS KD 2S *H"), meld("QC QD 2H"), meld("JC 2D *S")),
    "Seven 9s are a natural canasta, worth $NATURAL points. Five kings with a two and a joker are a mixed canasta, worth $MIXED. Two queens and a two are a meld. A jack with a two and a joker is none, as it has only one natural card.",
)

private fun meld(text: String): Scene {
    val meld = Meld(cards(text))
    val isAllowed = meld.fault(atTurnStart = emptyList()) == null
    val says = when {
        !isAllowed -> "Only one natural card"
        meld.isClosed -> "A ${meld.kind} canasta: ${meld.points - meld.cardPoints} points, and its cards"
        else -> "A meld: ${meld.points} points"
    }

    return Scene(fan(text), says, isAllowed = isAllowed)
}

private val pickups get() = Illustration(
    listOf(
        Scene(fan("8S 8C", "KH 4S JC 8H"), "With two of its rank", next = fan("8S 8C 8H")),
        Scene(fan("8S 2C", "KH 4S JC 8H"), "With one and a wild card", next = fan("8S 2C 8H")),
        Scene(fan("8S 8C 8D", "KH 4S JC 8H"), "On a meld of yours", next = fan("8S 8C 8D 8H")),
    ),
    "The 8 of hearts is on top of the pile. You can take it with two 8s from your hand, with an 8 and a wild card, or onto a meld of 8s that your side has.",
)

private val frozen get() = Illustration(
    listOf(
        Scene(fan("8S 8C", "KH 2S JC 8H"), "Two natural 8s take it", isAllowed = true),
        Scene(fan("8S 2C", "KH 2S JC 8H"), "A wild card doesn't", isAllowed = false),
        Scene(fan("8S 8C 8D", "KH 2S JC 8H"), "Nor does a meld", isAllowed = false),
    ),
    "The 8 of hearts is on top of a pile with a two in it. Two 8s from your hand take it. An 8 and a wild card don't, and nor does a meld of 8s that your side has.",
)
