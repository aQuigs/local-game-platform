package com.sqftware.gamenight.games.war

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Win all the cards. Everyone starts with an equal share of ${if (rules[War.decks] == 1) "the pack" else "${rules[War.decks]} packs"}, face down."),
    Lesson(
        "Each round, everyone turns over their top card. The highest card wins the round and all its cards. ${if (rules[War.jokers]) "Jokers are highest, then aces" else "Aces are high"}. " +
            "When your deck runs out, the cards you have won become your new deck. If you run out of those too, you're out. The last player with cards wins.",
        title = "Each round",
        shows = round(rules),
    ),
    Lesson(
        "If the highest cards tie, it's war! ${if (rules[War.everyoneOption]) "Everyone lays ${rules.stake} face down and turns" else "The tied players each lay ${rules.stake} face down and turn"} over one more. " +
            "The highest of those wins everything on the table.${if (rules[War.executionOption]) " Or the winner of the war executes the other players' cards from it, which then leave the game." else ""} If you run short of cards, the last one you have is the one you turn over.",
        title = "War",
        shows = war(rules),
    ),
)

private val Rules.stake get() = when (this[War.stakeOption]) {
    1 -> "a card"
    2 -> "two cards"
    else -> "three cards"
}

private fun round(rules: Rules): Illustration {
    val (highest, word) = if (rules[War.jokers]) "*S" to "a joker" else "AS" to "an ace"
    val turned = fought(rules, listOf("7D", highest, "KC").map(::cards))

    return Illustration(turned.map { Scene(it, if (it.piles.single().glow.isEmpty()) "" else "Wins them all") }, "Three players turn over a 7, $word and a king. Whoever has $word wins all three cards.")
}

private fun war(rules: Rules): Illustration {
    val stake = cards("3C 8D 6S").take(rules[War.stakeOption])
    val isForAll = rules[War.everyoneOption]
    // Each from the bottom of a deck, so the last is turned over first
    val laid = fought(rules, listOf("9D" to "QS", "KC" to "QH", "10S" to "5C").map { (last, first) -> cards(last) + stake + cards(first) })
    val captions = listOf("Two players tie with queens, so it's war.", "The king is the highest, and wins everything.", if (isForAll) "The third player fights too." else "The third player didn't tie, so stays out of it.")

    return Illustration(
        laid.zip(captions) { table, caption -> Scene(table, caption) },
        "Two players turn over a queen, and a third player a 5. ${if (isForAll) "All three" else "The two with queens"} lay ${rules.stake} face down and turn over one more: a 9${if (isForAll) ", a king and a 10" else " and a king"}. The king wins every card on the table.",
    )
}

/** What each player has laid once a battle with these [decks] is over, as it lay before that turned it all up, with the card that won lit. */
private fun fought(rules: Rules, decks: List<List<Card>>): List<TableView> {
    val over = generateSequence(War.deal(decks, rules = rules)) { state -> if (state.ended == null) War.choices(state, state.toFlip.first()).first().run { effect(move) } else null }.last()

    return decks.indices.map { index ->
        val laid = over.table[War.played(Seat(index))]
        val seen = laid.mapIndexed { at, card -> card.takeIf { at % (rules[War.stakeOption] + 1) == 0 } }

        TableView(listOf(PileView(PileId("played"), "Played", PileLayout.FAN, seen, glow = if (over.winner == Seat(index)) mapOf(laid.lastIndex to Glow.WON) else emptyMap())))
    }
}
