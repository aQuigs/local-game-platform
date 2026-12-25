package com.sqftware.gamenight.games.dominion

import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.listed

private val you = Seat(0)

internal fun lessons(rules: Rules): List<Lesson> = Kingdom.entries.getOrNull(rules[Dominion.kingdom]).let { set ->
    listOfNotNull(
        Lesson("You rule a small land and want a larger one. Everyone starts with the same ten weak cards and buys better ones, which become part of their own deck. Whoever's deck has the most victory points at the end wins."),
        Lesson("You have ${Player.HAND} cards. First play an Action, if you have one, and then buy a card with your Treasures. You may skip either.", "Your turn", turn()),
        Lesson("Then all that you played and all that you still hold goes to your discards, with what you bought, and you draw ${Player.HAND} new cards. When your deck runs out, your discards are shuffled into a new one. That's how you come to draw what you bought."),
        Lesson("These can be bought in every game.", "The basic cards", basics()),
        Lesson(
            "+1 Card draws you a card. +1 Action lets you play one more Action this turn, and +1 Buy lets you buy one more card. A coin with a plus is one more to spend. What a card costs is at its bottom left.",
            "What Actions do",
            listOf(Card.MARKET).run { listOf(Scene(scene(this), "A ${single().title} does all four, and costs ${single().cost}.")) }.captioned(),
        ),
        kingdom(set),
        attacks(set?.cards?.toList() ?: Card.entries),
        Lesson("The game ends with the turn that takes the last Province, or that empties a third pile of any kind, or a fourth with more than ${Card.USUAL} players. All of your cards count, wherever they are. If you're tied, whoever had fewer turns wins.", "The end"),
    )
}

/** An Action and a buy, as the rules have them. */
private fun turn(): Illustration {
    val hand = listOf(Card.SMITHY, Card.DUCHY, Card.ESTATE, Card.ESTATE, Card.ESTATE)
    val before = Realm(Card.entries.associateWith { it.copies(2) }, listOf(Player(hand, deck = listOf(Card.ESTATE, Card.SILVER, Card.GOLD)), Player()), Turn(you), seed = 0)
    val drawn = generateSequence(before.does(Deed.PlaysAction(0))) { Dominion.onward(it) }.last()
    val bought = drawn.does(Deed.Buys(Card.MARKET))
    val paid = drawn.toLay

    return listOf(
        Scene(scene(drawn[you].inPlay), "Your ${Card.SMITHY.title} draws three cards.", next = scene(before[you].deck)),
        Scene(scene(paid.map(drawn[you].hand::get)), "Your Treasures come to ${Count(drawn.worth(paid), "coin", "coins")}, which buys a ${Card.MARKET.title}.", next = scene(bought[you].discard)),
    ).captioned(inOrder = true)
}

private fun basics(): Illustration {
    val (treasures, others) = Card.entries.filter { it.isBasic }.partition { it.isTreasure }
    val (victories, curses) = others.partition { it.isVictory }

    return listOf(
        Scene(scene(treasures), "Treasures pay ${treasures.map { "${it.coins}" }.listed()} coins."),
        Scene(scene(victories), "Victory cards are worth ${victories.map { "${it.points}" }.listed()} points at the end, and do nothing until then."),
        Scene(scene(curses), "A Curse takes a point away."),
    ).captioned()
}

/** What can be bought besides the basic cards. */
private fun kingdom(set: Kingdom?): Lesson {
    val rows = (set ?: Kingdom.FIRST_GAME).cards.sortedBy { it.cost }.chunked(5).map { Scene(scene(it), it.joinToString { card -> card.title }) }

    return Lesson(
        "Ten more kinds of cards can be bought in each game. ${if (set == null) "They are drawn at random from 26, so every game is different." else "These are the rulebook's set called ${set.title}."} Touch and hold a card at the table to read it.",
        "The Kingdom",
        rows.captioned(if (set == null) "Ten that may come up:" else ""),
    )
}

/** What there is to fear among these [cards], if anything, and what helps against it. */
private fun attacks(cards: List<Card>): Lesson? {
    val attacks = cards.filter { it.isAttack }.ifEmpty { return null }
    val moat = Card.MOAT.takeIf { it in cards }

    return Lesson(
        "An Attack does something to everyone else, too.${if (moat == null) "" else " If you have a ${moat.title} in hand, you may show it first, and then that Attack does nothing to you."}",
        "Attacks",
        (attacks.map { it to "everyone else ${it.harm}" } + listOfNotNull(moat?.let { it to "keeps you safe" })).map { (card, does) -> Scene(scene(listOf(card)), "${card.title}: $does") }.captioned(),
    )
}

private val Card.harm: String get() = when (this) {
    Card.BUREAUCRAT -> "puts a Victory card back on their deck"
    Card.MILITIA -> "discards down to 3 cards"
    Card.BANDIT -> "may lose a Silver or a Gold"
    Card.WITCH -> "gains a Curse"
    else -> error("$title is no Attack")
}

private fun scene(cards: List<Card>): TableView = laid(cards.map { it.piece }, deck = Deck.KINGDOM)
