package com.sqftware.gamenight.games.twister

import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Finger
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Mat
import com.sqftware.gamenight.table.Mat.Fingertip
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.capitalized

private const val HAND = "Play with one hand: your index, middle, ring and pinky fingers, never your thumb. Lift a finger that wasn't called, or run out of time, and you're out"

internal fun lessons(way: Mats): List<Lesson> = shown(way).run {
    val (finger, color) = spin.call.run { finger.name.lowercase() to dye.word }

    val setting = when (way) {
        Mats.ONE -> "Twister for two, on one phone lying flat between you, an end toward each of you. $HAND: the other player wins."
        Mats.SHARED -> "Twister for up to four, each with your own phone, or anything with a touch screen, lying flat in front of you. Every screen shows the same mat, with everyone's fingers on it. $HAND. The last player left wins."
        Mats.EACH -> "Twister for up to eight, each with a mat to yourself on your own phone, or anything with a touch screen, lying flat in front of you. $HAND. The last player left wins."
    }
    val calls = if (way == Mats.ONE) "Each spin is for one of you in turn, and calls one of your fingers and a color." else "Each spin calls a finger and a color for everyone at once."
    val taken = when (way) {
        Mats.ONE -> ". Where every dot of the color is covered, the arrow is spun again."
        Mats.SHARED -> ", and whoever gets there first has it: a dot that someone beat you to lights up with their name, so find another. Once everyone has landed, or every dot of the color is covered, the arrow is spun again."
        Mats.EACH -> ". Once everyone has landed, the arrow is spun again."
    }
    val marks = when (way) {
        Mats.ONE -> "A black mark is on each dot with a finger of one player, and a purple one with a finger of the other."
        Mats.SHARED -> "Each dot with a finger on it is marked in its player's color."
        Mats.EACH -> "Each dot with a finger on it is marked."
    }

    listOf(
        Lesson(setting),
        Lesson(
            "No fingers start on the mat. $calls Put that finger on a free dot of that color within ${CALL.inWholeSeconds} seconds. " +
                "If it's already on the mat, move it to another dot of that color, even if it's on that color already. " +
                "Only one finger fits on a dot$taken This call is for the $finger on $color. $marks",
            title = "A spin",
            shows = Illustration(
                listOf(Scene(TableView(Twister.view(this, ann).piles), "${capitalized(finger)} on $color")),
                "The arrow of the spinner rests on $color, in the quarter of the $finger. ${if (way == Mats.EACH) "On each of two mats below it, two dots are marked." else "On the mat below it, four dots are marked, two for each player."}",
            ),
        ),
    )
}

private val ann = Seat(0)
private val bea = Seat(1)

/** Two fingers of each of two players down, as the arrow comes to rest. */
private fun shown(way: Mats): TwisterState {
    val anns = mapOf(5 to Fingertip(ann, Finger.INDEX), 6 to Fingertip(ann, Finger.RING))
    val beas = mapOf(13 to Fingertip(bea, Finger.INDEX), 18 to Fingertip(bea, Finger.PINKY))
    val mats = (if (way == Mats.EACH) mapOf(ann to anns, bea to beas) else mapOf(null to anns + beas)).mapValues { (_, tips) -> List(Mat.DOTS, tips::get) }

    return spinning(way, Contenders(2), mats, seed = 1, spins = 1).copy(isSpinning = false)
}
