package com.sqftware.gamenight.games.stratego

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.SoldierRole
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.later
import com.sqftware.gamenight.table.part
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.square

private val red = Seat(0)
/** A rival, with teams or without. */
private val green = Seat(1)

/** What is different with three or four players. */
internal fun siegeLessons(rules: Rules): List<Lesson> {
    fun mark(role: SoldierRole) = role.mark(rules[Stratego.lowOption])

    return listOfNotNull(
        Lesson(
            "With three or four players, you carry your own flag to the castle in the middle. Everyone can see where the flags are, but not which piece is which. Turns go clockwise from red. The first to put their own flag on the tower of the castle wins at once.",
            title = "Three or four players",
            shows = boards(rules),
        ),
        Lesson("You and the player across from you are partners. You can't attack each other, and either of your flags on the tower wins for you both.", title = "Partners with four players").takeIf { rules[Stratego.teamsOption] },
        Lesson(
            "Each army has ${besiegers.values.sum()} pieces, with cannons but no bombs or miners. The space with the circle stays empty at first. Whichever piece is in the middle of the back row starts with your flag, so arrange your army with that in mind.",
            title = "Armies for three or four",
            shows = roster(besiegers, rules),
        ),
        Lesson(
            "The wall around the tower is all one space, and only one piece can stand on it at a time. It's next to every space around it. From the wall, a piece that has its own flag can go up the tower. No other piece can.",
            title = "The castle",
            shows = castle(rules),
        ),
        Lesson(
            "A captain (${mark(SoldierRole.CAPTAIN)}) can move two spaces, and turn on the way. A scout (${mark(SoldierRole.SCOUT)}) can go any distance in a straight line over empty spaces, and attack at the end of it, but can't cross a lake or the castle. " +
                "A cannon moves like the others, but only attacks from exactly three spaces away in a straight line. It can shoot over lakes, but not over the castle, a piece or a flag. It beats whatever it hits, and then it's out too. With three players, straight lines bend where the board does.",
            title = "Captains, scouts and cannons",
            shows = reaches(rules),
        ),
        Lesson(
            "A piece with a flag moves only one space a turn. Beat it to take the flag. If both pieces are out, or a cannon hit it, the flag stays there for any piece to pick up. You can also leave a flag behind, to move faster: tap ${Stratego.leave.word} before you move.",
            title = "Taking flags",
            shows = capture(rules),
        ),
        Lesson(
            "Each fight you win counts, even when you're the one attacked, but not a cannon's shot. After ${Siege.ENOUGH}, one of your lost pieces can come back, onto the circle in your home. One can also come back when you beat a piece that has another player's flag, or take a flag that a rival left behind on purpose. " +
                "While a piece is on your circle, nobody can come back, and your wins stay at ${Siege.ENOUGH - 1}.",
            title = "Bringing pieces back",
            shows = comeback(rules),
        ),
        Lesson("If you can't move, you miss your turn. If nobody else has any pieces left, you win. After ${Stratego.QUIET} turns each without an attack, it's a draw.", title = "Other endings for three or four"),
    )
}

private fun boards(rules: Rules) = Illustration(
    later {
        listOf(3, 4).map { players -> Stratego.start(players, rules, seed = 4).run { copy(ready = seats.toSet()) }.let { Scene(Stratego.view(it, it.red).part(0..199, 0..199), "$players players") } }
    },
    "With three players, the armies are red, green and blue, clockwise around the castle. With four, they are red, green, blue and yellow.",
)

private fun castle(rules: Rules) = Illustration(
    later { listOf(besieged(rules, "h8" to Man(red, SoldierRole.MAJOR), flags = listOf("h8", "a8", "h15", "o8")).going("h8", 57..142, 57..142)) },
    "A red piece on the wall has the red flag. It can go to any of the twelve spaces around the wall, or up the tower.",
)

private fun reaches(rules: Rules) = Illustration(
    later {
        listOf(
            besieged(rules, "f4" to Man(red, SoldierRole.CAPTAIN), "g3" to Man(green, SoldierRole.SERGEANT)).going("f4", 40..106, 106..172, SoldierRole.CAPTAIN.word),
            besieged(rules, "d5" to Man(red, SoldierRole.SCOUT), "f5" to Man(green, SoldierRole.SERGEANT)).going("d5", 26..92, 93..159, SoldierRole.SCOUT.word),
            besieged(rules, "h4" to Man(red, SoldierRole.CANNON), "h8" to Man(green, SoldierRole.MARSHAL), "g4" to Man(green, SoldierRole.SERGEANT)).going("h4", 66..132, 104..170, SoldierRole.CANNON.word),
        )
    },
    "A captain goes two spaces, around a corner too, and can attack there. A scout goes up to a rival in line with it, and can attack it. A cannon shoots over a lake at a rival on the wall, three spaces away, but can't attack one right beside it.",
)

private fun capture(rules: Rules) = Illustration(
    later {
        val before = besieged(rules, "f4" to Man(red, SoldierRole.MAJOR), "f5" to Man(green, SoldierRole.CAPTAIN), flags = listOf("h1", "f5", "h15", "o8"))
        val fight = before.playing(square("f4").pile, square("f5").pile)

        listOf(before to "Red's turn", fight to "Red attacks", fight.settled() to "Red has the flag").map { (state, says) -> Scene(Stratego.view(state, red).part(53..106, 106..159), says) }
    },
    "A red major attacks a green captain that has the green flag. It wins, and has the flag.",
    inOrder = true,
)

private fun comeback(rules: Rules) = Illustration(
    later {
        val before = besieged(rules, "g2" to Man(red, SoldierRole.SCOUT), "i1" to Man(red, SoldierRole.MAJOR)).run { copy(lost = listOf(listOf(SoldierRole.GENERAL)) + lost.drop(1), siege = siege?.copy(recruiter = red)) }
        val after = before.playing(Stratego.lost(red), square("h2").pile)

        listOf(Scene(Stratego.view(before, red).part(66..132, 159..199), next = Stratego.view(after, red).part(66..132, 159..199)))
    },
    "A red general comes back onto the circle in the middle of red's home.",
)

/** Red's turn with four armies, with these soldiers and one far off for the others. */
private fun besieged(rules: Rules, vararg soldiers: Pair<String, Man>, flags: List<String> = listOf("h1", "a8", "h15", "o8")): StrategoState {
    val men = (soldiers.toList() + ("o11" to Man(Seat(3), SoldierRole.SCOUT)) + ("k15" to Man(Seat(2), SoldierRole.SCOUT))).associate { (name, man) -> square(name) to man }
    val none = seats(4).map { emptyList<Nothing>() }

    return StrategoState(red, rules, men, seed = 0, ready = seats(4).toSet(), steps = none, lost = none, said = null, siege = Siege(flags.map(::square)))
}

private fun StrategoState.playing(from: PileId, to: PileId) = Stratego.choices(this, turn).first { (it.move as? Move.Play)?.run { this.from == from && this.to == to } == true }.run { effect(move) }

internal fun StrategoState.settled() = generateSequence(this) { Stratego.onward(it) }.last()

/** Where the soldier on [from] can go, on so much of the board. */
private fun StrategoState.going(from: String, columns: IntRange, rows: IntRange, says: String = ""): Scene {
    val table: TableView = Stratego.view(this, red).part(columns, rows)
    val (takes, goes) = with(Stratego) { reached(square(from)) }.filter { table.pile(it.pile) != null }.partition { it in men }

    return Scene(table, says, goes = goes.mapTo(mutableSetOf()) { it.pile }, takes = takes.mapTo(mutableSetOf()) { it.pile })
}
