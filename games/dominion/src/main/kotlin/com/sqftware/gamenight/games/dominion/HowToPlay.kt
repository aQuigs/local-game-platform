package com.sqftware.gamenight.games.dominion

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("You rule a small land and want a larger one. Everyone starts with the same ten weak cards and buys better ones, which become part of their own deck. Whoever's deck has the most victory points at the end wins."),
    kingdom(Kingdom.entries.getOrNull(rules[Dominion.kingdom])),
)

/** What can be bought besides the basic cards, which are the same in every game. */
private fun kingdom(set: Kingdom?): Lesson {
    val shown = (set ?: Kingdom.FIRST_GAME).cards.sortedBy { it.cost }.chunked(5).map { Scene(scene(it), it.joinToString { card -> card.title }) }

    return Lesson(
        "Ten more kinds of cards can be bought in each game. ${if (set == null) "They are drawn at random from 26, so every game is another." else "These are the ${set.title} set."} Touch and hold a card to read it.",
        "The Kingdom",
        shown.captioned(if (set == null) "Ten that may come up:" else ""),
    )
}

private fun scene(cards: List<Card>): TableView = laid(cards.map { it.piece }, deck = Deck.KINGDOM)
