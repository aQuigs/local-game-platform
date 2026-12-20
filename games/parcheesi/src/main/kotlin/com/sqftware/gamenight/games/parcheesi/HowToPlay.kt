package com.sqftware.gamenight.games.parcheesi

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules): List<Lesson> {
    val hasBonuses = rules[Parcheesi.bonuses]
    val movesTogether = rules[Parcheesi.togetherOption]

    return listOf(
        Lesson("Be the first to get all four of your pawns from START, once around the board and HOME."),
        Lesson(
            "Only a five gets a pawn out of START, onto the ENTER space beside it: a 5 on one die, or two dice that add up to 5. If a five can enter a pawn, it has to.",
            title = "Entering",
            shows = Illustration(
                listOf(listOf(5, 2) to "A 5", listOf(4, 1) to "Or 4 and 1").map { (dice, caption) -> rolling(rules, dice, listOf(START, START, START, START)).scene(caption, near) },
                "With a 5 and a 2, a green pawn can go from START to its ENTER space. With a 4 and a 1 it can too.",
            ),
        ),
        Lesson(
            "Roll both dice. Each moves one of your pawns that many spaces counterclockwise, the same pawn or another. Play both if you can. Land on someone else's lone pawn and it goes back to START." +
                if (hasBonuses) " For that, one of your pawns goes 20 more once the dice are played, or you lose the 20 if none can go all of it." else "",
            title = "Your turn",
            shows = capture(rules),
        ),
        Lesson(
            "Nobody can land on a blue space with someone else's pawn on it. The one exception is a pawn that enters, which sends back a lone pawn on its ENTER space.",
            title = "Safety spaces",
            shows = Illustration(
                listOf(rolling(rules, listOf(2, 6), listOf(5), listOf(7)).scene("Land there", right, isAllowed = false), rolling(rules, listOf(5, 6), listOf(START), listOf(0)).scene("Enter there", near, isAllowed = true)),
                "A green pawn can't land on a blue space where a blue pawn is. It can enter where one is, which sends that back.",
            ),
        ),
        Lesson(
            "Two pawns of one color on a space make a blockade. Nobody can land on it or pass it, not even their owner." +
                if (movesTogether) "" else " The two can't both move on in one turn to make another.",
            title = "Blockades",
            shows = Illustration(
                listOf(
                    rolling(rules, listOf(5, 6), listOf(6, HOME, HOME, HOME), listOf(8, 8)).scene("Pass theirs", right, isAllowed = false),
                    rolling(rules, listOf(5, 6), listOf(6, 8, 8, HOME)).scene("Pass yours", right, isAllowed = false),
                    rolling(rules, listOf(3, 3), listOf(6, 6)).after(6, 9).scene("Move on together", right, isAllowed = movesTogether),
                ),
                "A green pawn can't go past two blue pawns on a space, or past two green ones. When one of two green pawns has gone 3, the other ${if (movesTogether) "can" else "can't"} go 3 to join it.",
            ),
        ),
        Lesson(
            "Roll the same number on both dice and you roll again after you play them." +
                (if (hasBonuses) " Once all your pawns are out of START, you also play the numbers under the dice. If you can't play all four, you play none." else "") +
                if (rules[Parcheesi.penalty]) " A third doublet in a row isn't played: your pawn nearest HOME goes back to START, and your turn is over." else "",
            title = "Doublets",
            shows = Illustration(
                listOf(rolling(rules, listOf(6, 6), listOf(20, 24, 30, 40)).let { Scene(TableView(it.dice())) }),
                if (hasBonuses) "Two dice show 6. Under each is a 1, so there are two 6s and two 1s to play." else "Two dice show 6.",
            ),
        ),
        Lesson(
            "At the end of the lap, a pawn turns onto the red path on its own side, where nobody else can go. Only the exact number gets it HOME." +
                if (hasBonuses) " For that, one of your pawns goes 10 more." else "",
            title = "Getting HOME",
            shows = Illustration(
                listOf(rolling(rules, listOf(3, 6), listOf(HOME - 3)).scene("Roll a 3", path, isAllowed = true), rolling(rules, listOf(4, 6), listOf(HOME - 3)).scene("Roll a 4", path, isAllowed = false)),
                "A green pawn on the fifth space of the red path gets HOME with a 3, but a 4 is too many.",
            ),
        ),
    )
}

/** Of the board: the near side's START and what is above it, the start of the lap at its right, and the end of the near side's red path, by their columns and rows. */
private val near = 113..205 to 135..205
private val right = 135..205 to 111..137
private val path = 69..136 to 113..168

private val you = Seat(0)

/** You have rolled these dice, with your pawns on these spots and those of an opponent across from you on spots that you count too. */
private fun rolling(rules: Rules, dice: List<Int>, yours: List<Int>, theirs: List<Int> = emptyList()): ParcheesiState {
    fun four(spots: List<Int>) = List(4) { spots.getOrElse(it) { START } }

    return with(Parcheesi) { ParcheesiState(seed = 0, rules, you, listOf(four(yours), four(theirs.map { it + 34 })), said = Notice("")).rolled(dice) }
}

private fun ParcheesiState.after(from: Int, to: Int): ParcheesiState = with(Parcheesi) { landed(steps().single { spots[you.index][it.index] == from && it.to == to }) }

private fun ParcheesiState.dice() = Parcheesi.view(this, you).piles.filter { it.place !is PilePlace.Cell }

/** What the dice let your pawns do on a part of the board. */
private fun ParcheesiState.scene(caption: String, part: Pair<IntRange, IntRange>, isAllowed: Boolean? = null): Scene {
    val seen = Parcheesi.view(this, you).part(part.first, part.second)
    val goes = with(Parcheesi) { steps().map { space(you, it.to) } }.filter { space -> seen.piles.any { it.id == space } }

    return Scene(seen.copy(piles = seen.piles + dice()), caption, goes = goes.toSet(), isAllowed = isAllowed)
}

private fun capture(rules: Rules): Illustration {
    val before = rolling(rules, listOf(2, 4), listOf(8), listOf(10))
    val after = before.after(8, 10)
    val spaces = 153..197 to right.second

    return Illustration(
        listOf(before.scene("Go 2", spaces), after.scene("Send it back", spaces)),
        "A green pawn goes 2, onto a blue pawn, which goes back to its START.${if (rules[Parcheesi.bonuses]) " That leaves a 4 and a 20 to play." else ""}",
        inOrder = true,
    )
}
