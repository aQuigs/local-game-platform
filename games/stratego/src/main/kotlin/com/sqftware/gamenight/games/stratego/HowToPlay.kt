package com.sqftware.gamenight.games.stratego

import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Soldier
import com.sqftware.gamenight.table.SoldierRole
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.later
import com.sqftware.gamenight.table.part
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.square

private val red = Seat(0)

internal fun lessons(rules: Rules): List<Lesson> {
    val lowIsBest = rules[Stratego.lowOption]
    val hasCastle = rules[Stratego.castleOption]
    fun mark(role: SoldierRole) = role.mark(lowIsBest)

    val (high, low, even) = listOf(SoldierRole.COLONEL, SoldierRole.CAPTAIN, SoldierRole.MAJOR)

    return listOf(
        Lesson(if (hasCastle) "With two players, capture the other player's flag. With three or four, be the first to put your own flag on the castle." else "Capture the other player's flag. With three or four players, be the last one still in."),
        Lesson(
            "With two players, you each have ${army.values.sum()} pieces, and can't see which is which of the other player's. First arrange your army. Tap any two pieces to swap them, or drag one onto the other. You can also shuffle them all.",
            title = "Your army",
            shows = roster(army, rules),
        ),
        Lesson(
            "Red goes first. On your turn, move one piece one square forward, backward or sideways, but not into the lakes. Scouts (${mark(SoldierRole.SCOUT)}) can go any distance in a straight line. Flags and bombs never move. " +
                "The dots show where the scout and the sergeant (${mark(SoldierRole.SERGEANT)}) here can go. You can't move a piece back and forth between the same two squares more than three times in a row${if (hasCastle) ", or five with three or four players" else ""}.",
            title = "Your turn",
            shows = steps(rules),
        ),
        Lesson(
            "Move onto one of the other player's pieces to attack it. Both are shown, the ${if (lowIsBest) "lower" else "higher"} number wins, and the other is out. If they match, both are out. A winner is hidden again.",
            title = "Attacking",
            shows = fights(
                fight(high, low, lowIsBest, "The ${mark(high)} wins, and the ${mark(low)} is out."),
                fight(even, even, lowIsBest, "Two ${mark(even)}s are both out."),
            ),
        ),
        Lesson(
            "A bomb blows up any attacker except a miner (${mark(SoldierRole.MINER)}), who takes it away. The spy (${mark(SoldierRole.SPY)}) beats the marshal (${mark(SoldierRole.MARSHAL)}), but only if the spy attacks.",
            title = "Bombs and the spy",
            shows = fights(
                fight(SoldierRole.GENERAL, SoldierRole.BOMB, lowIsBest, "A general attacks a bomb, and is out."),
                fight(SoldierRole.MINER, SoldierRole.BOMB, lowIsBest, "A miner attacks a bomb, and takes it away."),
                fight(SoldierRole.SPY, SoldierRole.MARSHAL, lowIsBest, "The spy attacks the marshal, and wins."),
                fight(SoldierRole.MARSHAL, SoldierRole.SPY, lowIsBest, "The marshal attacks the spy, and wins."),
            ),
        ),
        Lesson("With two players, you also win if the other player can't move. It's a draw if nobody can move, or after ${Stratego.QUIET} turns each without an attack.", title = "Other endings"),
    ) + if (hasCastle) siegeLessons(rules) else lastingLessons(rules)
}

/** Where the armies start with three players and with four. */
internal fun boards(rules: Rules) = Illustration(
    later {
        listOf(3, 4).map { players -> Stratego.start(players, rules, seed = 4).run { copy(ready = seats.toSet()) }.let { Scene(Stratego.view(it, it.red).part(0..199, 0..199), "$players players") } }
    },
    "With three players, the armies are red, green and blue, clockwise around the board. With four, they are red, green, blue and yellow.",
)

/** Red's turn with four armies, with these soldiers and one far off for the others. */
internal fun amongFour(rules: Rules, vararg soldiers: Pair<String, Man>): StrategoState {
    val men = (soldiers.toList() + ("o11" to Man(Seat(3), SoldierRole.SCOUT)) + ("k15" to Man(Seat(2), SoldierRole.SCOUT))).associate { (name, man) -> square(name) to man }
    val none = seats(4).map { emptyList<Nothing>() }

    return StrategoState(red, rules, men, seed = 0, ready = seats(4).toSet(), steps = none, lost = none, said = null)
}

internal fun StrategoState.playing(from: PileId, to: PileId) = Stratego.choices(this, turn).first { (it.move as? Move.Play)?.run { this.from == from && this.to == to } == true }.run { effect(move) }

internal fun StrategoState.settled() = generateSequence(this) { Stratego.onward(it) }.last()

/** How many of each [army] has, the highest first. */
internal fun roster(army: Map<SoldierRole, Int>, rules: Rules): Illustration {
    val ranks = army.entries.sortedByDescending { it.key }
    val lowIsBest = rules[Stratego.lowOption]

    return Illustration(
        ranks.map { (role, count) -> Scene(laid(listOf(Soldier(Dye.RED, role, lowIsBest)), kind = PieceKind.SOLDIER), "${role.word}: $count") },
        "An army has ${ranks.joinToString { (role, count) -> "$count ${role.word.lowercase()}${if (count == 1) "" else "s"}${role.mark(lowIsBest).let { if (it.isEmpty()) "" else " marked $it" }}" }}.",
    )
}

private fun steps(rules: Rules): Illustration {
    val men = mapOf(Square(4, 4) to SoldierRole.SCOUT, Square(8, 4) to SoldierRole.SERGEANT).mapValues { (_, role) -> Man(red, role) }
    val state = StrategoState(red, rules, men, seed = 0, ready = seats(2).toSet())
    val goes = Stratego.choices(state, red).mapNotNull { (it.move as? Move.Play)?.to }

    return Illustration(
        listOf(Scene(Stratego.view(state, red).part(0..9, 0..9), goes = goes.toSet())),
        "A scout between the two lakes can go any distance forward or backward, but only one square to the right, before a lake. A sergeant to the right of them can go one square, but not into the lake.",
    )
}

private fun fights(vararg fights: Scene) = fights.toList().captioned("Red attacks blue.")

/** A red piece that attacks a blue one, and what is left of the two. */
private fun fight(attacker: SoldierRole, other: SoldierRole, lowIsBest: Boolean, says: String): Scene {
    val pieces = listOf(Soldier(Dye.RED, attacker, lowIsBest), Soldier(Dye.BLUE, other, lowIsBest))
    val left = when (attacker.beaten(other)) {
        true -> pieces.take(1)
        false -> pieces.drop(1)
        null -> emptyList()
    }

    return Scene(laid(pieces, kind = PieceKind.SOLDIER), says, next = laid(left, kind = PieceKind.SOLDIER))
}
