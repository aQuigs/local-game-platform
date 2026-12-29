package com.sqftware.gamenight.games.risk

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules) = listOf(
    Lesson(if (rules[Risk.thirty]) "Conquer the world. The first to hold 30 of its 42 territories wins." else "Conquer the world. The last player with any territory wins."),
    Lesson("${if (rules[Risk.claim]) "Take turns claiming a territory until they're all taken." else "The territories are dealt out."} Then everyone places the rest of their armies on their own."),
    Lesson(
        "Your turn starts with new armies: one for every three territories you hold, but at least three, and more for each whole continent. Tap your territories to place them.",
        title = "New armies",
    ),
    Lesson(
        "Then attack as often as you like. Tap a territory of yours with two or more armies, and one it borders or has a line to, or drag from one to the other.${if (rules[Risk.fortieth]) " As on the 40th Anniversary map, East Africa and the Middle East don't border each other." else ""} " +
            "You roll up to three dice, or fewer if you tap them first, and the defender up to two.${if (rules[Risk.defense]) " They pick how many after seeing yours." else ""} Your highest is compared with theirs, then the next highest. Each time the lower one loses an army, and you lose ties.",
        title = "Attacking",
        shows = battle,
    ),
    Lesson("Blitz keeps rolling until you win or are down to three armies. When you take a territory, at least as many armies move in as you rolled dice. One always stays behind."),
    Lesson(
        "Last, you can fortify: move armies once to ${if (rules[Risk.anywhere]) "any territory you can get to through your own" else "a territory of yours next to them"}. If you took a territory this turn, you get a card.",
        title = "Fortifying",
    ),
    Lesson(
        "At the start of your turn, you can trade in three cards that are alike or all different for armies. A wild card can be anything. ${if (rules[Risk.rising]) "Each set anyone trades in is worth more than the last." else "Three infantry are worth 4, three cavalry 6, three artillery 8, and one of each 10."} If you hold a territory they show, two more armies go there. With five cards, you have to trade.",
        title = "Cards",
        shows = sets,
    ),
    Lesson("When you take a player's last territory, they're out and you get their cards. If you then have six or more, you trade right away. With two players, a neutral army that never attacks is in your way."),
)

private val battle: Illustration get() {
    val (you, other) = listOf(Seat(0), Seat(1))
    val rolled = RiskState(
        Rules.DEFAULT, mapOf(Territory.PERU to Army(you, 6), Territory.ARGENTINA to Army(other, 3)), List(2) { Reserve() }, deck = emptyList(), you, seed = 0,
        Phase.Rolled(Route(Territory.PERU, Territory.ARGENTINA)), attack = listOf(6, 4, 2), defense = listOf(5, 4),
    )

    return Illustration(
        listOf(rolled to "Your red 6 beats their 5, so the defender loses an army. Your 4 only ties with their 4, so you lose an army. Your 2 has nothing to beat.", rolled.fought(blitz = 0) to "Peru is down to 5 armies, and Argentina to 2.")
            .map { (state, caption) -> Scene(state.seenBy(you).part(0..22, 16..33), caption) },
        "You attack Argentina, which has 3 armies, from Peru, which has 6. You roll 6, 4 and 2, and the defender 5 and 4. Your 6 beats the 5, but your 4 only ties with the 4. So each of you loses an army.",
    )
}

private val sets: Illustration get() {
    val (infantry, cavalry, artillery) = Arm.entries.map { arm -> Territory.entries.filter { it.arm == arm }.map(::RiskCard) }

    return Illustration(
        listOf(
            infantry.take(3) to "Three alike",
            listOf(infantry[0], cavalry[0], artillery[0]) to "One of each",
            listOf(cavalry[0], cavalry[1], RiskCard()) to "Any two and a wild card",
            listOf(infantry[0], infantry[1], artillery[0]) to "Only two alike",
        ).map { (cards, caption) -> Scene(laid(cards.map { it.face }, kind = PieceKind.PICTURE_CARD), caption, isAllowed = cards.isSet) },
        "You can trade three infantry, or one each of infantry, cavalry and artillery, or any two cards with a wild one. You can't trade two infantry and an artillery.",
    )
}
