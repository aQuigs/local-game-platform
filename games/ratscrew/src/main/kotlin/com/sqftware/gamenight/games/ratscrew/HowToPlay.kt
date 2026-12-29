package com.sqftware.gamenight.games.ratscrew

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.ratscrew.RatScrew.chances
import com.sqftware.gamenight.games.ratscrew.RatScrew.isSlap
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.laid

/** With what becomes of a [wrongSlap]. */
internal fun lessons(rules: Rules, wrongSlap: String): List<Lesson> = listOf(
    Lesson("Win all the cards."),
    Lesson(
        "The whole pack is dealt out face down, and nobody looks at their cards. Take turns turning over your top card onto the pile in the middle.",
        title = "Your turn",
    ),
    Lesson(
        "A face card or an ace is a challenge: the next player has to turn over another face card or ace, and gets only as many cards to do it as shown. " +
            "If they do, the player after them is challenged. If they don't, the challenger touches the pile to take it.",
        title = "Challenges",
        shows = challenges,
    ),
    Lesson(
        "Anyone can slap the pile when the cards on top of it go together, whoever's turn it is. The first to slap takes the pile. If you slap when they don't go together, $wrongSlap",
        title = "Slapping",
        shows = slaps(rules),
    ),
    Lesson("If you run out of cards, you can still slap your way back in. But if you slap wrong with no cards, you're out. With more than ${RatScrew.usualMost} players, you're also out if you have none when someone takes the pile.", title = "Out of cards"),
)

private val challenges: Illustration get() {
    val given = cards("JC QH KS AD").map { it to chances.getValue(it.rank).let { count -> if (count == 1) "1 card" else "$count cards" } }

    return Illustration(
        given.map { (card, count) -> Scene(laid(listOf(card)), count) },
        given.joinToString(prefix = "The next player gets ", postfix = ".") { (card, count) -> "$count after ${card.rank.counted(1)}" },
    )
}

private fun slaps(rules: Rules): Illustration {
    val piles = listOfNotNull(
        "5C 8D 8S" to "Two cards of the same rank in a row.",
        ("8D 3C 8S" to "Two of the same rank with one card between them.").takeIf { rules[RatScrew.sandwiches] },
        ("5C KD QS" to "A king and a queen in a row.").takeIf { rules[RatScrew.marriages] },
        ("KC 6D 4S" to "Two in a row that add up to 10, with aces as 1.").takeIf { rules[RatScrew.tens] },
        ("4C 5D 6S" to "Three in order, up or down, like 4-5-6 or 3-2-A.").takeIf { rules[RatScrew.runs] },
        "5C 8D 9S" to "Nothing that goes together.",
    ).map { (pile, says) -> cards(pile) to says }

    return Illustration(
        piles.map { (pile, says) -> Scene(laid(pile, PileLayout.FAN), says, isAllowed = isSlap(pile.map { it.rank }.reversed(), rules)) },
        piles.joinToString(" ") { (pile, says) -> "${pile.joinToString()}: $says" },
    )
}
