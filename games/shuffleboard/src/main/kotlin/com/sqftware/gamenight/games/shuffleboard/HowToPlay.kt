package com.sqftware.gamenight.games.shuffleboard

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.written

internal fun howToPlayAtATable(rules: Rules) = listOf(
    Lesson(
        "Be the first to ${rules[TableShuffleboard.targetOption]} points. Each side has four weights, and you take turns sliding them down the table, from one end in a round " +
            "and back from the other in the next. With three or four players, " +
            if (rules[freeForAll]) "each plays alone, with four weights of their own color." else "partners stand at opposite ends, so that one of each side slides in a round.",
    ),
    Lesson(
        "On your turn, put your finger on the table, push your weight up it and let go: it goes the way your finger went, and the faster your finger, the farther it slides. " +
            "Lift your finger slowly to leave the weight somewhere else across the table first. If your finger is still on it at the foul line, it goes from there. " +
            "Curve your finger's path as you let go to spin the weight: a spinning weight slides farther, curls a little, and spins off what it hits. " +
            "The table is a little lower in the middle, as real ones are set, so a weight drifts toward the middle as it slows.",
        title = "Sliding a weight",
    ),
    Lesson(
        "A weight scores the number of the zone it lies wholly in, and one that hangs over the end is a hanger, worth $HANGER. But only the side whose weight lies nearest the end " +
            "scores, for each of its weights ahead of every other side's best. A weight that does not wholly cross the far foul line is taken off, and one in the gutter is out.",
        title = "Scoring",
        shows = scoring,
    ),
    Lesson(
        "Once all are slid, the round is scored, and whoever scored slides first in the next. That leaves another side the last weight, the hammer. If nobody scored, the next side slides first.",
        title = "The round",
    ),
)

/** The far end of a bed once a round is scored as the game scores it, with [laid] there, of the side that went first and is of the bed's first color and then the other. */
private fun Shuffleboard.scored(laid: List<Slider>, caption: String, rules: Rules = Rules.DEFAULT): Scene {
    val fresh = start(2, rules, seed = 1).copy(first = 0, opened = 0)
    // With the rest of the round's where they wait, out of play
    val scored = checkNotNull(onward(fresh.lying(laid + fresh.disks.drop(laid.size), Step.STOPPED)))

    return Scene(TableView(view(scored, Seat(0)).piles), caption)
}

private val scoring: Illustration get() {
    val end = TableShuffleboard.bed.long
    // Three weights, and then one more that hangs over the end
    val lying = listOf(Slider(0, Vector(-0.07, end - 0.09)), Slider(1, Vector(0.12, end - 0.24)), Slider(0, Vector(0.04, end - 0.9)))
    val hung = lying + Slider(1, Vector(-0.12, end - 0.01))

    fun shown(weights: List<Slider>) = TableShuffleboard.scored(weights, "${scoring(weights).sumOf(::worth)} points")

    return Illustration(
        listOf(shown(lying), shown(hung)),
        "The far end of the table, with its zones worth 3, 2 and 1. One side has weights on the 3 and the 1, the other one on the 2: only the weight on the 3 scores, " +
            "for ${scoring(lying).sumOf(::worth)}. Then the other side's hanger lies nearest the end, and scores ${scoring(hung).sumOf(::worth)} alone, since its weight on the 2 lies behind the 3.",
    )
}

internal fun howToPlayOnACourt(rules: Rules) = listOf(
    Lesson(
        "Score ${rules[DeckShuffleboard.targetOption]} points to win, with more than any other side. Each side has four discs, yellow or black, and you take turns pushing them down the " +
            "court with a cue, yellow first, all from one end in a frame and from the other end in the next. With three or four players, " +
            if (rules[freeForAll]) "each plays alone, the third with red discs and the fourth with blue." else "partners stand at opposite ends, so that one of each side shoots a frame.",
    ),
    Lesson(
        "On your turn, put your finger on your disc in the kitchen, push it up the court and let go: it goes the way your finger went, and the faster your finger, the farther it " +
            "slides. Draw the disc back first for a longer push, or lift your finger slowly to leave it somewhere else. If your finger is still on it five feet up the court, it goes " +
            "from there.",
        title = "Pushing a disc",
    ),
    Lesson(
        "A disc scores the zone it lies in: 10, 8 or 7, or 10 off the score of its side in the kitchen behind them. ${rules.onALine.tells} " +
            "All sides' discs score in every frame, and a disc may knock any other out of where it lies.",
        title = "Scoring",
        shows = courtScoring(rules),
    ),
    Lesson(
        "A disc that stops short of the far dead line comes off at once, as does one that falls into the alley or slides past the far baseline. One that touches the dead line stays.",
        title = "Dead discs",
    ),
    Lesson(
        "Once all are shot, the frame is scored, and the next is shot from the other end. The side that goes first changes every frame${if (rules[freeForAll]) "" else ", or every two with partners"}, so " +
            "that the last disc, the hammer, goes to each in turn. A tie at ${rules[DeckShuffleboard.targetOption]} or more is played on for ${if (rules[freeForAll]) "a frame more for each player" else "two more frames, or four with partners"}.",
        title = "The frame",
    ),
)

private fun courtScoring(rules: Rules): Illustration {
    val game = DeckShuffleboard
    val end = game.bed.long
    // Yellow on the 10 and a 7, black on an 8, in the kitchen, and on the line between the 8s and the 7s, with its middle in the 8
    val lying = listOf(Slider(0, Vector(0.05, end - 2.6)), Slider(1, Vector(-0.2, end - 1.8)), Slider(0, Vector(0.32, end - 0.9)), Slider(1, Vector(-0.5, end - 0.25)), Slider(1, Vector(0.25, end - 1.42)))
    val worth = { disc: Slider -> game.worth(disc, rules.onALine) }
    val (yellow, black) = listOf(0, 1).map { side -> lying.filter { it.side == side }.sumOf(worth).written }
    val line = worth(lying[4])

    return Illustration(
        listOf(game.scored(lying, "Yellow $yellow, black $black", rules)),
        "The far end of the court, with its zones. Yellow scores $yellow, for its discs on the 10 and a 7. Black scores ${worth(lying[1])} for its disc on an 8, ${worth(lying[3]).written} for the one " +
            "in the kitchen and ${if (line == 0) "nothing" else line.written} for the one on the line between the 8 and the 7, for $black.",
    )
}
