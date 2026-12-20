package com.sqftware.gamenight.games.twister

import com.sqftware.gamenight.table.Finger
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Mat
import com.sqftware.gamenight.table.Mat.Fingertip
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView

internal val howToPlay get() = listOf(
    Lesson(
        "Twister for two, on one phone lying flat between you, an end toward each of you. Play with one hand: your index, middle, ring and pinky fingers, never your thumb. " +
            "Lift a finger that wasn't called, or run out of time, and you're out: the other player wins.",
    ),
    Lesson(
        "No fingers start on the mat. Each spin is for one of you in turn, and calls one of your fingers and a color. Put that finger on a free dot of that color within ${CALL.inWholeSeconds} seconds. " +
            "If it's already on the mat, move it to another dot of that color, even if it's on that color already. " +
            "Only one finger fits on a dot. Where every dot of the color is covered, the arrow is spun again. " +
            "This call is for the ${mat.call.finger.name.lowercase()} on ${mat.call.dye.word}. A black mark is on each dot with a finger of one player, and a purple one with a finger of the other.",
        title = "A spin",
        shows = spun,
    ),
)

private val held = List(Mat.DOTS) { dot ->
    when (dot) {
        5 -> Fingertip(Seat(0), Finger.INDEX)
        6 -> Fingertip(Seat(0), Finger.RING)
        13 -> Fingertip(Seat(1), Finger.INDEX)
        18 -> Fingertip(Seat(1), Finger.PINKY)
        else -> null
    }
}

private val mat = spin(held, Seat(0), seed = 1, spins = 1)

private val spun: Illustration get() = Illustration(
    listOf(Scene(TableView(Twister.view(TwisterState(mat, spins = 1, isSpinning = false, seed = 1), Seat(0)).piles), "${mat.call.finger.name.lowercase().replaceFirstChar(Char::uppercase)} on ${mat.call.dye.word}")),
    "The arrow of the spinner rests on ${mat.call.dye.word}, in the quarter of the ${mat.call.finger.name.lowercase()}. On the mat below it, four dots are marked, two for each player.",
)
