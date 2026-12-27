package com.sqftware.gamenight.games.familyfeud

import com.sqftware.gamenight.games.familyfeud.FamilyFeud.ENOUGH
import com.sqftware.gamenight.games.familyfeud.FamilyFeud.FAST
import com.sqftware.gamenight.games.familyfeud.FamilyFeud.GOAL
import com.sqftware.gamenight.games.familyfeud.FamilyFeud.RUSHES
import com.sqftware.gamenight.games.familyfeud.FamilyFeud.STRIKES
import com.sqftware.gamenight.games.familyfeud.FamilyFeud.TO_ANSWER
import com.sqftware.gamenight.games.familyfeud.FamilyFeud.times
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.part
import com.sqftware.gamenight.table.replayed

internal val howToPlay = listOf(
    Lesson("Two families guess what 100 people said in a survey. The more people gave an answer, the more points it's worth. The surveys are made up, and the points are our guess at what 100 Americans would say."),
    Lesson(
        "One player from each family comes to the podium. Whoever buzzes in first answers first. The top answer wins the podium, or else the higher of the two. " +
            "If neither answer is on the board, the others answer in turn, one family and then the other, and the first answer that's on the board wins. The winner decides: their family plays the board, or passes it to the other family.",
        title = "A round",
        shows = round,
    ),
    Lesson(
        "The family that plays answers one at a time, with ${TO_ANSWER.inWholeSeconds} seconds each. No helping! An answer that isn't on the board is a strike. If the family finds every answer, the points are theirs. " +
            "But after $STRIKES strikes, the other family can steal the points with one answer. They talk it over, and the first of them to send an answer speaks for them all.",
    ),
    Lesson(
        "Once the board is open, the family with the points can give them up, if the others said something that should have counted. " +
            "There are ${times.size} rounds. Round 3 is worth double, and round 4 triple. The first family to $GOAL wins, or whoever is ahead after the last round.",
    ),
    Lesson(
        "Two of the winners then play Fast Money: $FAST surveys in ${RUSHES[0].inWholeSeconds} seconds for one, and the same $FAST in ${RUSHES[1].inWholeSeconds} for the other, who can't give the same answers. With $ENOUGH points together, they win that too.",
        title = "Fast Money",
    ),
)

private val round: Illustration get() {
    val played = checkNotNull(FamilyFeud.replayed(recorded)).map { it.first.match.state }

    fun first(caption: String, isIt: FeudState.() -> Boolean) = Scene(played.first(isIt).view(Seat(0)).part(0 until PrintedBoard.STUDIO.columns, 0 until 80), caption)

    return Illustration(
        listOf(
            first("1. Buzz in") { phase == Phase.BUZZING },
            first("2. Answer") { phase == Phase.PLAYING && round.open.size == 2 },
            first("3. Strikes") { phase == Phase.JUDGED && round.strikes == STRIKES },
            first("4. The steal") { phase == Phase.SETTLED },
        ),
        "A question stands over a board of closed answers. As the red family finds answers, they open with their points. After three wrong answers, three red strikes light up. The blue family steals all the points with one right answer, and the rest of the board opens.",
    )
}
