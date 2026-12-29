package com.sqftware.gamenight.games.stratego

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.SoldierRole
import com.sqftware.gamenight.table.later
import com.sqftware.gamenight.table.part
import com.sqftware.gamenight.table.square

/** What is different with three or four players without a castle. */
internal fun lastingLessons(rules: Rules): List<Lesson> = listOfNotNull(
    Lesson("Everyone plays against everyone else by the same rules, with a smaller army. Turns go clockwise from red. The last player still in wins.", title = "Three or four players", shows = boards(rules)),
    Lesson("You and the player across from you are partners. You can't attack each other. Once both of the others are out, you both win, even if one of you is out too.", title = "Partners with four players").takeIf { rules[Stratego.teamsOption] },
    Lesson("You're out when someone captures your flag, or when it's your turn and you can't move. Your pieces stay where they are, and can still be attacked.", title = "Going out", shows = goingOut(rules)),
    Lesson("Each army has ${smallArmy.values.sum()} pieces. With three players, straight lines bend where the board does.", title = "Armies for three or four", shows = roster(smallArmy, rules)),
)

private fun goingOut(rules: Rules) = Illustration(
    later {
        val green = mapOf("a8" to SoldierRole.FLAG, "a9" to SoldierRole.BOMB, "b8" to SoldierRole.BOMB, "a6" to SoldierRole.SCOUT, "b10" to SoldierRole.MAJOR, "c9" to SoldierRole.CAPTAIN).map { (name, role) -> name to Man(Seat(1), role) }
        val fight = amongFour(rules, "a7" to Man(Seat(0), SoldierRole.SERGEANT), *green.toTypedArray()).playing(square("a7").pile, square("a8").pile)

        listOf(fight to "Red attacks", fight.settled() to "Green is out").map { (state, says) -> Scene(Stratego.view(state, Seat(0)).part(0..66, 53..133), says) }
    },
    "A red sergeant attacks a green piece on the back row, which is the flag. Green is out, and the rest of the green pieces stay where they are, faded.",
    inOrder = true,
)
