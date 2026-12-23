package com.sqftware.gamenight.games.thinice

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.TissueHoop
import com.sqftware.gamenight.table.Tweezers
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.later
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal val howToPlay = listOf(
    Lesson("Don't be holding the tweezers when the marbles break through the tissue."),
    Lesson(
        "When you have the tweezers, touch a marble in the water to pick it up, drag it over the tissue and lift your finger to set it down. " +
            "Once it is down, tap another player to pass them the tweezers, fast: they have to set a marble down before they can pass them on.",
        title = "Your turn",
    ),
    Lesson(
        "Stop, then lift your finger, to set a marble down gently. Lift it while your finger still moves and you drop it, which presses harder. " +
            "The water each marble brings from the channel soaks the tissue gray, and makes it weak there.",
        title = "Setting it down",
        shows = Illustration(
            later { listOf(soaked().played(gently = true).shown("Set down gently"), soaked().played(gently = false).shown("Dropped hard")) },
            "Marbles lie in the sagging middle of a tissue that is gray where it is wet. Set down gently, one more marble joins them and the tissue holds. " +
                "Dropped hard, the tissue tears and the marbles lie on the base under it.",
        ),
    ),
    Lesson(
        "Whoever has the tweezers when the tissue tears gets a letter: I, then C, then E. Spelling ICE puts you out. " +
            "A fresh tissue goes on, started by whoever just got the letter, and the last player left wins.",
        title = "Breaking through",
    ),
)

/** How many marbles lie on the tissue in the pictures, how many ticks each turn has, and how long the last one's are watched. */
internal const val ON_IT = 21
private const val TURN = 30
private const val WATCHED = 20

/** The tissue as two players have set so many marbles on it, each gently at a spot of its own. */
internal fun soaked(marbles: Int = ON_IT): ThinIceState = (0 until marbles).fold(ThinIce.start(2, Rules.DEFAULT, seed = 1)) { state, number ->
    val spot = Vector(sqrt((number * 7 % 10 + 0.5) / 10) * 5.5, 0.0).spun(number * 2.4)
    val played = state.setDown(number, spot, drop = 100).waited(TURN)

    ThinIce.choices(played, played.holds).first().let { it.effect(it.move) }
}

/** A marble more set down in the middle, gently or as hard as any, and all it comes to. */
internal fun ThinIceState.played(gently: Boolean): ThinIceState = setDown(ON_IT, Vector(0.4, -0.3), if (gently) 0 else Tweezers.HARD).waited(WATCHED)

private fun ThinIceState.setDown(number: Int, at: Vector, drop: Int): ThinIceState {
    val slot = TissueHoop.slot(number)
    val gripped = Tweezers(holds, fine(slot.x), fine(slot.y), fine(TissueHoop.MARBLE), number, grips = tweezers.grips + 1)

    return listOf(gripped, gripped.copy(x = fine(at.x), y = fine(at.y), z = fine(TissueHoop.HELD), drop = drop, tick = tick)).fold(this) { state, held ->
        Move.Hold(ThinIce.board, held).let { made -> ThinIce.choices(state, state.holds).single { it.move.covers(made) }.effect(made) }
    }
}

private fun ThinIceState.waited(ticks: Int): ThinIceState = (1..ticks).fold(this) { state, _ -> if (state.isStill) state else ThinIce.timeUp(state) }

private fun fine(centimeters: Double) = (centimeters * TissueHoop.FINE).roundToInt()

private fun ThinIceState.shown(caption: String) = Scene(TableView(ThinIce.view(this, holds).piles), caption)
