package com.sqftware.gamenight.games.scattergories

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.clock
import com.sqftware.gamenight.table.seats

internal fun lessons(rules: Rules): List<Lesson> {
    val rounds = rules[Scattergories.rounds]
    val anew = if (rounds == 1) "" else if (rules[Scattergories.newLists]) "Each round has a new letter and a new list. " else "Each round has a new letter for the same list. "

    return listOfNotNull(
        Lesson("Think of answers that start with the same letter, one for each of twelve categories, that nobody else will think of. The most points after ${if (rounds == 1) "a round" else "$rounds rounds"} wins, and a tie is played off in one more."),
        Lesson("${anew}Fill in the lines in any order, until ${clock(rules[Scattergories.time])} is up or everyone has tapped “I'm done.”", title = "Your sheet", shows = sheet(rules)),
        Lesson("An answer scores a point, unless someone else has the same, or a plural of it: then neither does. Two that are only nearly the same both score, unless they're voted out.", title = "Points", shows = points),
        Lesson("A, an and the don't count as the first word. You can use an answer once a round.", title = "What counts", shows = faults),
        Lesson("To use the letter of a last name, write that first.", title = "People", shows = people),
        Lesson("Tap an answer that you doubt, or one that the app was wrong to cross out. Everyone votes, whoever wrote it too. In a tie, the writer's vote is dropped, and if it's still a tie, nothing changes.", title = "Doubts", shows = doubt),
        if (rules[Scattergories.alliteration]) Lesson("A name or a title scores a point for each of its words that starts with the letter.", title = "Alliteration points", shows = alliteration) else null,
    )
}

private val Ann = Seat(0)

private val list = listOf(
    Category("Something in a kitchen"), Category("A person's name", isName = true), Category("An animal"), Category("Something round"), Category("A drink"), Category("Something in the sky"),
    Category("A place to swim"), Category("Something you fold"), Category("A sport"), Category("Something heavy"), Category("A color"), Category("Something you lose"),
)

/** A round where each player wrote these, down the list from its first line. */
private fun round(vararg sheets: List<String>, rules: Rules = Rules.DEFAULT) = ScattergoriesState(
    rules,
    lists = listOf(list),
    letters = listOf('B'),
    scores = seats(sheets.size).associate { setOf(it) to 0 },
    roller = Ann,
    sheets = sheets.map { sheet -> list.indices.map { sheet.getOrElse(it) { "" } } },
)

private fun PileView.alone() = TableView(listOf(this))

private fun sheet(rules: Rules) = Illustration(
    listOf(Scene(round(listOf("BLENDER", "", "BEAR", "BALL", "", "", "BEACH", "", "BASEBALL"), rules = rules).copy(stage = Stage.WRITE).sheet(Ann).alone())),
    "A sheet with twelve categories, each with a line for an answer that starts with B. Five are filled in, as an animal is with “bear,” and the others are still empty.",
)

private val points = Illustration(
    listOf(Scene(round(listOf("BOWL"), listOf("BLENDER"), listOf("BOWLS")).copy(stage = Stage.READ).answers().alone())),
    "For something in a kitchen, one player wrote “bowl” and another “bowls,” which score nothing. A third wrote “blender,” and gets a point.",
)

private val faults = Illustration(
    listOf(Scene(round(listOf("", "", "A BEAR"), listOf("", "", "THE LION"), listOf("BUG", "", "BUG")).copy(stage = Stage.READ, at = 2).answers().alone())),
    "For an animal that starts with B, “a bear” scores a point, “the lion” starts with the wrong letter, and “bug” is used already on another line.",
)

private val people = Illustration(
    listOf(Scene(round(listOf("", "BELL LUCY"), listOf("", "LUCY BELL")).copy(stage = Stage.READ, at = 1).answers().alone())),
    "For a person's name that starts with B, “Bell Lucy” scores a point, and “Lucy Bell” starts with the wrong letter.",
)

private val doubt = Illustration(
    listOf(Scene(round(listOf("BIG OLD SPOON"), listOf("BLENDER")).copy(stage = Stage.VOTE, doubted = Entry(Ann, 0)).answers().alone())),
    "For something in a kitchen, “big old spoon” is in doubt, so everyone votes on whether it counts.",
)

private val alliteration = Illustration(
    listOf(Scene(round(listOf("", "BABY BOB"), listOf("", "BOB"), rules = Rules.DEFAULT.with(Scattergories.alliteration, true)).copy(stage = Stage.READ, at = 1).answers().alone())),
    "For a person's name, “Baby Bob” scores 2 points, and “Bob” scores 1.",
)
