package com.sqftware.gamenight.games.regicide

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.fan
import com.sqftware.gamenight.games.regicide.Regicide.enemy
import com.sqftware.gamenight.games.regicide.Regicide.held
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.part

private val you = Seat(0)

internal fun lessons(): List<Lesson> = listOf(
    Lesson("Work together to defeat 12 enemies. The four jacks come first, then the queens, then the kings. You all win once the last king falls, and you all lose if one of you can't cover a hit."),
    Lesson(
        "An enemy falls once it has taken as much damage as its health. It goes to the discards, or if that was exactly its health, on top of the Tavern, for one of you to draw and fight with. Whoever defeated it attacks the next one right away.",
        title = "Enemies",
        shows = cards("JS QS KS").map { Scene(laid(listOf(it)), "A ${it.rank.word} has ${it.health} health and hits for ${it.value}.") }.captioned(),
    ),
    Lesson(
        "On your turn, play a card. Its number is the damage it deals, and its suit has a power for as much. Cards you play stay on the table until the enemy falls. With two players a full hand is ${held(2)} cards, with three ${held(3)}, and with four ${held(4)}.",
        title = "Attack",
        shows = listOf(
            Scene(laid(cards("7H")), "Hearts put 7 random cards from the discards back under the Tavern, the deck that you draw from."),
            Scene(laid(cards("7D")), "Diamonds draw 7 cards, one at a time around the table, starting with you. A full hand is skipped."),
            Scene(laid(cards("7C")), "Clubs deal double damage, so 14."),
            Scene(laid(cards("7S")), "Spades take 7 off every hit until this enemy falls."),
        ).captioned(),
    ),
    Lesson(
        "An ace counts as 1, and can go with any one other card. Cards of the same number can also go together, if they come to 10 or less. Each suit then has its power for all of it.",
        title = "Cards played together",
        shows = listOf("8D AC", "3H 3S 3D").map { together(cards(it)) }.captioned(),
    ),
    Lesson(
        "If the enemy is still standing after your attack, it hits you. Discard cards that come to as much as the hit or more, where jacks count as 10, queens as 15 and kings as 20. You may be left with no cards.",
        title = "The enemy hits back",
        shows = listOf(hitBack()).captioned(),
    ),
    Lesson("Instead of attacking, you may yield and just take the hit. You can't if everyone else yielded on their last turn, or if you play alone. You all lose if one of you can neither attack nor yield."),
    Lesson(
        "An enemy is immune to the power of its own suit. The card still deals its damage.",
        title = "Immunity",
        shows = listOf(strike("JS", "7S", "The 7 of spades takes nothing off this hit."), strike("JC", "7C", "The 7 of clubs isn't doubled.")).captioned(),
    ),
    Lesson(
        "With three players there is one Jester in the Tavern, and with four there are two. A Jester is played alone and deals no damage, but the enemy doesn't hit back and is no longer immune. Spades played before then count too, but clubs aren't doubled after the fact. Whoever played it picks who goes next.",
        title = "Jesters",
    ),
    Lesson(
        "Alone, you have two Jesters beside the table. Before you attack or take a hit, you can use one to discard your hand and draw 8 new cards. Winning without them is a gold victory, with one silver, and with both bronze.",
        title = "Playing alone",
    ),
    Lesson("Say nothing about the cards in your hand, in the chat either. How many you have is fine to say. After a Jester, you may also say whether you'd like to go next."),
)

/** What [cards] do when they attack at once, in the order it happens. */
private fun together(cards: List<Card>): Scene {
    val attack = Attack.of(cards)

    val does = listOfNotNull(
        "put ${attack.value} back".takeIf { Suit.HEARTS in attack.suits },
        "draw ${attack.value}".takeIf { Suit.DIAMONDS in attack.suits },
        "deal ${attack.damage}",
        "take ${attack.value} off each hit".takeIf { Suit.SPADES in attack.suits },
    )

    return Scene(fan(cards), "These ${does.listed()}.")
}

/** A turn against [foe], for whoever holds [hand]. */
private fun facing(foe: String, hand: String) = Regicide.laidOut(cards("KS KH $foe"), cards("9D 9H 9C 9S"), listOf(cards(hand), cards("5S")))

private fun strike(foe: String, with: String, caption: String) = Scene(facing(foe, "$with 10H 10D").afterPlay().beside(), caption)

private fun hitBack(): Scene {
    val hit = facing("JC", "4H 3D 8S 9H").afterPlay()

    return Scene(hit.held(), "The hit is for ${hit.threat}, so the 3 and the 8 cover it.", next = hit.afterPlay().held())
}

/** Once the first cards that you may play have done all they do. */
private fun RegicideState.afterPlay(): RegicideState = generateSequence(Regicide.choices(this, you).first { it.move is Move.Play }.run { effect(move) }, Regicide::onward).last()

private fun RegicideState.held(): TableView = laid(table[Regicide.hand(you)])

/** The enemy, and what there is to know of it. */
private fun RegicideState.beside(): TableView = places.getValue(enemy).let { cell -> Regicide.view(this, you).part(cell.column until ACROSS, 0 until cell.rows) }
