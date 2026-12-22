package com.sqftware.gamenight.games.shuffleboard

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Vector

internal fun howToPlayAtATable(rules: Rules) = listOf(
    Lesson(
        "Be the first to ${rules[TableShuffleboard.targetOption]} points. Each side has four weights, and you take turns sliding them down the table, from one end in a round " +
            "and back from the other in the next. With three or four players, partners stand at opposite ends, so that one of each side slides in a round.",
    ),
    Lesson(
        "On your turn, put your finger on the table, push your weight up it and let go: it goes the way your finger went, and the faster your finger, the farther it slides. " +
            "Lift your finger slowly to leave the weight somewhere else across the table first. If your finger is still on it at the foul line, it goes from there.",
        title = "Sliding a weight",
    ),
    Lesson(
        "A weight scores the number of the zone it lies wholly in, and one that hangs over the end is a hanger, worth $HANGER. But only the side whose weight lies nearest the end " +
            "scores, for each of its weights ahead of the other side's best. A weight that does not wholly cross the far foul line is taken off, and one in the gutter is out.",
        title = "Scoring",
        shows = scoring,
    ),
    Lesson(
        "Once all eight are slid, the round is scored, and whoever scored slides first in the next. That leaves the other side the last weight, the hammer. If nobody scored, the hammer changes hands.",
        title = "The round",
    ),
)

private val scoring: Illustration get() {
    val game = TableShuffleboard
    val fresh = game.start(2, Rules.DEFAULT, seed = 1)
    val end = game.bed.long
    // Three weights, and then one more that hangs over the end
    val lying = listOf(Slider(0, Vector(-0.07, end - 0.09)), Slider(1, Vector(0.12, end - 0.24)), Slider(0, Vector(0.04, end - 0.9)))
    val hung = lying + Slider(1, Vector(-0.12, end - 0.01))

    fun shown(weights: List<Slider>) = Scene(TableView(game.view(fresh.copy(disks = weights + fresh.disks.drop(weights.size), slid = weights.size, step = Step.SCORED, along = end), Seat(0)).piles), "${scoring(weights).sumOf(::worth)} points")

    return Illustration(
        listOf(shown(lying), shown(hung)),
        "The far end of the table, with its zones worth 3, 2 and 1. One side has weights on the 3 and the 1, the other one on the 2: only the weight on the 3 scores, " +
            "for ${scoring(lying).sumOf(::worth)}. Then the other side's hanger lies nearest the end, and scores ${scoring(hung).sumOf(::worth)} alone, since its weight on the 2 lies behind the 3.",
    )
}
