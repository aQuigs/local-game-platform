package com.sqftware.gamenight.games.coup

import com.sqftware.gamenight.games.coup.Coup.TOO_RICH
import com.sqftware.gamenight.table.Coin
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Be the last player with a card left."),
    Lesson("You have two cards face down that only you may look at. When you lose one, it's turned up for good. If you lose both, you're out. There are three of each card, but four with 7 or 8 players, five with 9 or 10, and so on."),
    Lesson(
        "On your turn, do one of these, or claim to have a card and do what it does. With $TOO_RICH coins or more, you have to launch a coup.",
        title = "Your turn",
        shows = turns,
    ),
    Lesson("You can claim any of these cards on your turn, whether you have it or not. You can bluff!", title = "Claiming a card", shows = claims(rules)),
    Lesson("You can also claim a card to block what someone else does. You can bluff then, too.", title = "Blocking", shows = blocks(rules)),
    Lesson(
        "If you think a claim is a bluff, challenge it: anyone can. Whoever made it turns up a card. If it's the one they claimed, you lose a card of your choice, and they swap theirs for a new one. " +
            "If it isn't, they lose it, and what they claimed it for doesn't happen.",
        title = "Challenging",
        shows = challenge,
    ),
) + if (rules[Coup.reformation]) reformed(rules) else emptyList()

private fun reformed(rules: Rules) = listOf(
    Lesson(
        "Each player is a Loyalist or a Reformist, by turns around the table. Once everyone left is on one side, anyone can be a target. You can always challenge anyone, and still only one player wins.",
        title = "Two sides",
        shows = sides(rules),
    ),
    Lesson("You can also convert someone on your turn. What you pay for it goes to the reserve.", title = "Converting", shows = converting),
    Lesson(
        "On your turn, you can take all the coins in the reserve if you claim that you don't have the Duke. If you're challenged, show your cards. If the Duke isn't among them, you get new ones and the challenger loses a card. " +
            "If it is, you lose it and take nothing. You can also give in, and lose a card of your choice.",
        title = "Embezzling",
    ),
)

private fun sides(rules: Rules): Illustration {
    val barred = listOfNotNull("launch a coup", "assassinate", "steal", "look at a card".takeIf { rules[Coup.inquisitor] })

    return listOf(
        Scene(row(listOf(Print.LOYALIST, Print.REFORMIST)), "Against the other side, you can do everything."),
        Scene(row(listOf(Print.LOYALIST, Print.LOYALIST)), "Against your own side, you can't ${barred.joinToString()} or block foreign aid."),
    ).captioned()
}

private val converting: Illustration get() = listOf(
    Scene(coins(Action.SWITCH.cost), "Pay ${Action.SWITCH.cost} coin to switch sides yourself.", next = row(listOf(Print.REFORMIST))),
    Scene(coins(Action.CONVERT.cost), "Pay ${Action.CONVERT.cost} coins to have another player switch.", next = row(listOf(Print.LOYALIST))),
).captioned()

private val turns: Illustration get() {
    val coup = Action.COUP.cost
    val scenes = listOf(
        Scene(coins(Action.INCOME.coins), "Income: take ${Action.INCOME.coins} coin."),
        Scene(coins(Action.FOREIGN_AID.coins), "Foreign aid: take ${Action.FOREIGN_AID.coins} coins."),
        Scene(coins(coup), "A coup: pay $coup coins, and a player of your choice loses a card."),
    )

    return scenes.captioned()
}

private fun claims(rules: Rules): Illustration {
    val claims = listOf(
        Action.TAX to "takes ${Action.TAX.coins} coins.",
        Action.STEAL to "steals ${Action.STEAL.coins} coins from another player.",
        Action.ASSASSINATE to "costs ${Action.ASSASSINATE.cost} coins, even if blocked, and a player of your choice loses a card.",
        Action.EXCHANGE to "draws ${Action.EXCHANGE.draws} cards from the court, the deck in the middle, and puts ${Action.EXCHANGE.draws} back.",
        Action.SWAP to "draws a card from the court, the deck in the middle, and puts one back.",
        Action.EXAMINE to "can look at another player's card instead, which they choose, and may have them swap it for a new one.",
    )

    val scenes = claims.filter { (action) -> action.claim in Coup.characters(rules) }.map { (action, does) ->
        val card = checkNotNull(action.claim)

        Scene(row(listOf(card)), "The ${card.word} $does", next = if (action.draws > 0) laid(List(action.draws) { null }, deck = Deck.COURT) else action.coins.takeIf { it > 0 }?.let(::coins))
    }

    return scenes.captioned()
}

private fun blocks(rules: Rules): Illustration {
    val blocked = mapOf(Action.FOREIGN_AID to "foreign aid", Action.STEAL to "a Captain stealing from you", Action.ASSASSINATE to "an Assassin sent after you")
        .map { (action, what) -> action.blockers.filter { it in Coup.characters(rules) } to what }
        .map { (blockers, what) -> blockers to "The ${blockers.joinToString(" or the ") { it.word }} blocks $what." }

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
