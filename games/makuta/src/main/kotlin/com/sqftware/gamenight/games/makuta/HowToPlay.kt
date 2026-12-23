package com.sqftware.gamenight.games.makuta

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.part

internal val lessons = listOf(
    Lesson("Makuta has taken over the island of Mata Nui. Lead your hero, a Toa, across it to his temple and defeat him. The first to do it wins."),
    Lesson(
        "On your turn, roll your die and move your Toa that many spaces up, down, left or right, never onto the same space twice. You can stop early on a token, a portal or a gate, or at the start where tokens lie. " +
            "You can't pass a Rahi, which is a wild creature, or stop where another Toa stands.",
        title = "Moving",
        shows = move,
    ),
    Lesson(
        "Stop on a portal at the edge of the island to lay the next board, turned so that a portal of it meets yours. Toa cross from board to board only where two portals meet. " +
            "A board that would leave no portal open goes to the bottom of the pile while another can be laid instead.",
        title = "Laying the island",
    ),
    Lesson(
        "Stop on a Kanohi, a Turaga or a key to take it. You can carry 3 keys, 4 Kanohi and 2 Turaga. With one more, put one of them face down on the start, where anyone who stops there may pick a kind and take one of those at random.",
        title = "Taking tokens",
    ),
    Lesson(
        "Kanohi are masks. Hau and Pakari add to your roll in a challenge. Kakama and Kaukau give you another die, but you can't carry both. Miru flies you to any space that a path joins to the start instead of rolling, " +
            "and Akaku lets you stop on another Toa to take one of their tokens and roll again. Miru and Akaku go to the start once they are used. " +
            "Turaga are elders. The one beside your Toa above adds 10 in a challenge, and any other adds 5.",
        title = "Kanohi and Turaga",
    ),
    Lesson(
        "Stopping on a Rahi starts a challenge against the strength on its face. Roll, and the fewest Kanohi and Turaga it takes are added. " +
            "Beat the Rahi, or roll the highest your die has while carrying nothing, to take whatever lies under it and go again. " +
            "If you lose, the player on your left puts one of your tokens under the Rahi. If you lose or tie, you step back.",
        title = "Challenging a Rahi",
        shows = Illustration(
            listOf(challenge(Toa.TAHU, 4, Mask.HAU, Rahi(Beast.NUI_JAGA, 8)), challenge(Toa.TAHU, 5, Elder.VAKAMA, Rahi(Beast.MUAKA, 14))),
            "A roll of 4 with Kanohi Hau, which adds 5, beats a Rahi of 8. For Tahu, a roll of 5 with Turaga Vakama, who adds 10, beats a Rahi of 14.",
        ),
    ),
    Lesson(
        "On a gate of Makuta's lair, you may turn its lock over, for everyone to see. If you carry three keys that match the three symbols on it, you may go on to challenge Makuta.",
        title = "Opening the lair",
        shows = Illustration(
            listOf(
                opening(listOf(Key.ONE, Key.TWO, Key.THREE), "These keys match the three symbols on the lock."),
                opening(listOf(Key.ONE, Key.TWO, Key.ANY), "A yellow key matches any symbol."),
                opening(listOf(Key.ONE, Key.TWO, Key.FOUR), "The last key isn't on the lock."),
            ),
            "A lock with one, two and three spokes opens to the keys of one, two and three spokes. A yellow key can stand for any of them. The key of four spokes doesn't fit.",
        ),
    ),
    Lesson(
        "Roll the white die to turn Makuta's temple. The color that faces you is his power, from ${powers.min()} to ${powers.max()}. Then roll and add your Kanohi and Turaga: beat his power to win. " +
            "If you don't, the player on your left takes one of your tokens to the start and moves your Toa to any empty space that a path joins to the start.",
        title = "Challenging Makuta",
    ),
)

private val move: Illustration get() {
    val roll = 3
    val start = Makuta.start(Makuta.players.first, Rules.DEFAULT, seed = 1).copy(turn = Seat(0), toa = Toa.entries.take(Makuta.players.first))
    val reached = with(Makuta) { start.reach(landing, roll) }
    // As a map of the island, it would be dragged about in place of the page
    val view = Makuta.view(start.copy(phase = Phase.Moving(reached, roll)), Seat(0)).run { copy(piles = piles.map { if (it.kind == PieceKind.SECTION) it.copy(kind = PieceKind.MODEL) else it }) }

    return Illustration(
        listOf(Scene(view.part(0..72, 0..72), "With a $roll, you can go to any green dot, such as the Rahi in the middle or the portal at the edge.", goes = reached.keys.map(Makuta::pile).toSet())),
        "The Toa stand on the start. With a roll of $roll, one can stop early on the Rahi two spaces away, or go $roll spaces, to an empty space or to the portal at the edge of the board.",
    )
}

/** One Toa's [roll] and what they carry against [rahi], and whether that beats it. */
private fun challenge(toa: Toa, roll: Int, held: Held, rahi: Rahi): Scene {
    val bonus = held.bonus(toa)
    val isWon = Phase.Fought(landing, roll, listOf(held), roll + bonus, rahi.strength, isTop = false).isWon
    val dice = laid(listOf(Dice.WHITE.showing(roll)), kind = PieceKind.DIE).piles

    return Scene(TableView(dice + tokens(held)), "$roll + $bonus ${if (isWon) "beats" else "loses to"} ${rahi.strength}. ${held.title} adds $bonus${if (held is Elder) " for ${toa.title}" else ""}.", next = TableView(tokens(rahi)))
}

private fun opening(keys: List<Key>, caption: String) = Scene(TableView(tokens(Lock.H) + tokens(*keys.toTypedArray())), caption, isAllowed = Lock.H.opensTo(keys))

private fun tokens(vararg discs: Disc) = laid(discs.map { it.face }, PileLayout.ROW, PieceKind.TOKEN).piles
