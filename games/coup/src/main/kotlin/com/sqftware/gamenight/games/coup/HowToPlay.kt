package com.sqftware.gamenight.games.coup

import com.sqftware.gamenight.games.coup.Coup.DRAWN
import com.sqftware.gamenight.games.coup.Coup.TOO_RICH
import com.sqftware.gamenight.table.Coin
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid

internal val lessons: List<Lesson> get() = listOf(
    Lesson("Be the last player with a card left."),
    Lesson("You have two cards face down that only you may look at. When you lose one, it's turned up for good. If you lose both, you're out. There are three of each card, but four with 7 or 8 players, five with 9 or 10, and so on."),
    Lesson(
        "On your turn, do one of these, or claim to have a card and do what it does. With $TOO_RICH coins or more, you have to launch a coup.",
        title = "Your turn",
        shows = turns,
    ),
    Lesson("You can claim any of these cards on your turn, whether you have it or not. You can bluff!", title = "Claiming a card", shows = claims),
    Lesson("You can also claim a card to block what someone else does. You can bluff then, too.", title = "Blocking", shows = blocks),
    Lesson(
        "If you think a claim is a bluff, challenge it: anyone can. Whoever made it turns up a card. If it's the one they claimed, you lose a card of your choice, and they swap theirs for a new one. " +
            "If it isn't, they lose it, and what they claimed it for doesn't happen.",
        title = "Challenging",
        shows = challenge,
    ),
)

private val turns: Illustration get() {
    val coup = Action.COUP.cost
    val scenes = listOf(
        Scene(coins(Action.INCOME.coins), "Income: take ${Action.INCOME.coins} coin."),
        Scene(coins(Action.FOREIGN_AID.coins), "Foreign aid: take ${Action.FOREIGN_AID.coins} coins."),
        Scene(coins(coup), "A coup: pay $coup coins, and a player of your choice loses a card."),
    )

    return scenes.captioned()
}

private val claims: Illustration get() {
    fun claim(action: Action, does: String) = checkNotNull(action.claim).let { card ->
        Scene(row(listOf(card)), "The ${card.word} $does", next = if (action == Action.EXCHANGE) laid(List(DRAWN) { null }, deck = Deck.COURT) else action.coins.takeIf { it > 0 }?.let(::coins))
    }

    val scenes = listOf(
        claim(Action.TAX, "takes ${Action.TAX.coins} coins."),
        claim(Action.STEAL, "steals ${Action.STEAL.coins} coins from another player."),
        claim(Action.ASSASSINATE, "costs ${Action.ASSASSINATE.cost} coins, even if blocked, and a player of your choice loses a card."),
        claim(Action.EXCHANGE, "draws $DRAWN cards from the court, the deck in the middle, and puts $DRAWN back."),
    )

    return scenes.captioned()
}

private val blocks: Illustration get() {
    val blocked = mapOf(Action.FOREIGN_AID to "foreign aid", Action.STEAL to "a Captain stealing from you", Action.ASSASSINATE to "an Assassin sent after you")
        .map { (action, what) -> action.blockers to "The ${action.blockers.joinToString(" or the ") { it.word }} blocks $what." }

    return Illustration(blocked.map { (cards, what) -> Scene(row(cards), what) }, blocked.joinToString(" ") { (_, what) -> what })
}

private val challenge: Illustration get() {
    val shown = listOf(
        Print.DUKE to "You challenge someone's Duke, and they turn it up: you lose a card.",
        Print.CAPTAIN to "You challenge someone's Duke, but they turn up another card: they lose that card.",
    )

    return Illustration(shown.map { (card, then) -> Scene(row(listOf(card)), then) }, shown.joinToString(" ") { (_, then) -> then })
}

private fun row(cards: List<Print>) = laid(cards.map(::PrintedCard), deck = Deck.COURT)

private fun coins(count: Int) = laid(List(count) { Coin }, PileLayout.FAN, kind = PieceKind.COIN)
