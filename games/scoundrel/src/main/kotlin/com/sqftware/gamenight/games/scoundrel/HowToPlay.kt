package com.sqftware.gamenight.games.scoundrel

import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.fan
import com.sqftware.gamenight.games.scoundrel.Scoundrel.equalOption
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.written

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Get through a dungeon of ${dungeon.size} cards with as much health left as you can. You start with $FULL_HEALTH, and can never have more."),
    Lesson("Each card is as strong as its number. A jack is ${card("JC").strength}, a queen ${card("QC").strength}, a king ${card("KC").strength} and an ace ${card("AC").strength}.", title = "The cards", shows = suits),
    Lesson(
        "Tap the dungeon to turn up a room of $ROOM cards. Face $TO_FACE of them, one at a time, in any order. The last one stays for the next room. " +
            "Or avoid the room before you face any of it, and all $ROOM go to the bottom of the dungeon. You can't avoid two rooms in a row. The last room has only two cards, and you have to face both.",
        title = "Rooms",
        shows = rooms,
    ),
    Lesson(
        "Play a monster onto the discards to fight it barehanded, and you lose its full strength in health. Play it onto your weapon, and the weapon's number is taken off that. The monster then stays on the weapon.",
        title = "Monsters",
        shows = hits,
    ),
    Lesson(
        "Once a weapon has slain a monster, it only works on monsters ${if (rules[equalOption]) "no stronger" else "weaker"} than the last one it slew. A new weapon replaces the old one and all it has slain.",
        title = "Weapons",
        shows = slays(rules),
    ),
    Lesson("Only the first potion you drink in a room heals you. Any other is wasted."),
    Lesson(
        "If you make it through, you score the health you have left. If that's $FULL_HEALTH and the last card you faced was a potion, add its number. If you die, you lose a point for each point of strength of the monsters still in the dungeon, not counting those in the room.",
        title = "Scoring",
    ),
    Lesson("With friends, everyone goes through the same dungeon, and the highest score wins. Tap a player's name to look at their cards. Any you haven't turned up yourself lie face down there."),
)

private val suits get() = Illustration(
    listOf(Scene(laid(cards("KS 4C")), "Monsters"), Scene(laid(cards("7D")), "A weapon"), Scene(laid(cards("5H")), "A potion")),
    "Spades and clubs are monsters, diamonds are weapons, and hearts are potions that heal you.",
)

private val rooms: Illustration get() {
    val first = Delve(cards("9C 5H KS 6D 3C 10S 8D"))
    val left = first.turnedUp().facing(0).facing(1).facing(3)

    return Illustration(
        listOf(Scene(first.turnedUp().roomAlone(), "A room"), Scene(left.roomAlone(), "Three faced"), Scene(left.turnedUp().roomAlone(), "The next room")),
        "Four cards lie in a row. Once three of them are faced, one is left, and three new ones fill the gaps around it.",
        inOrder = true,
    )
}

private val hits: Illustration get() {
    val (jack, weapon) = card("JC") to card("7D")
    val room = Delve(emptyList(), room = listOf(jack), weapon = listOf(weapon))
    val slain = room.facing(0, isSlain = true)

    return Illustration(
        listOf(
            Scene(laid(listOf(jack)), "Barehanded: ${room.facing(0).last?.changed?.written}"),
            Scene(fan(listOf(weapon), listOf(jack)), "By weapon: ${slain.last?.changed?.written}", next = fan(slain.weapon)),
        ),
        "Barehanded, you lose 11 to a jack. With a 7 of diamonds as your weapon you lose 4, and the jack lies on the 7 after that.",
    )
}

private fun slays(rules: Rules): Illustration {
    val used = Delve(emptyList(), weapon = cards("7D 9S"))
    fun on(monster: Card, caption: String) = Scene(fan(listOf(monster)), caption, isAllowed = used.canSlay(monster, rules[equalOption]))

    return Illustration(
        listOf(Scene(fan(used.weapon), "Your weapon"), on(card("8C"), "An 8"), on(card("9C"), "A 9"), on(card("QS"), "A queen")),
        "A 7 of diamonds that has slain a 9 can slay an 8${if (rules[equalOption]) " or another 9, but not a queen" else ", but not another 9 or a queen"}.",
    )
}
