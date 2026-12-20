package com.sqftware.gamenight.games.rebound

import com.sqftware.gamenight.table.Alley
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Vector

internal val howToPlay = listOf(
    Lesson("Be the first to $TARGET points. Each side has four pucks, red or blue. With three or four players, two of you are a team and take turns with its pucks."),
    Lesson(
        "On your turn, put your finger on your puck behind the foul line in the right alley, push it up the alley and let go: it goes the way your finger went, " +
            "and the faster your finger, the faster it goes. If you are still holding it when your finger reaches the foul line, you take the shot over. " +
            "The puck bounces off the two rubber cushions at the far end and rolls back down the left alley.",
        title = "Pushing a puck",
    ),
    Lesson(
        "Where a puck stops, it scores the number on the line it is on, or the last line it passed: ${LINES.map { it.second }.sorted().run { dropLast(1).joinToString() + " or " + last() }}. Short of the 10, or in the pit at the end, it scores nothing.",
        title = "Scoring",
        shows = shots,
    ),
    Lesson(
        "Every puck stays where it stops until the round is over, so knock your opponent's into the pit, or your own on to a better line. Once all eight " +
            "are played, the round is scored, and whoever scored more in it goes first in the next, or after a tie, whoever went second. " +
            "If both sides pass $TARGET in the same round, the higher score wins, and if it's a tie, you play another round.",
        title = "The round",
    ),
)

private val shots: Illustration get() {
    val pushed = Move.Shoot(Rebound.board, fast = 3_500, from = Move.Shoot.ALONG / 2, behind = 0)
    val fresh = Rebound.start(2, Rules.DEFAULT, seed = 1).copy(first = 0)
    val shot = generateSequence(Rebound.choices(fresh, fresh.shooter()).single().effect(pushed)) { state -> Rebound.onward(state).takeIf { state.step == Step.ROLL } }.map { it.pucks.single() }.toList()

    // From where it stopped, where it was nearly still
    val trail = shot.reversed().fold(emptyList<Puck>()) { shown, puck -> if (shown.all { (it.at - puck.at).length > 2.5 * Alley.PUCK }) shown + puck else shown }
    val stopped = listOf(LINES[2].first, LINES[0].first, Alley.PIT / 2).map { along -> Vector(-Alley.WIDE / 4, along).let { Puck(Dye.RED, Seat(0), it, isDown = Alley.isInPit(it)) } }

    fun lying(pucks: List<Puck>, caption: String) = Scene(TableView(Rebound.view(fresh.copy(pucks = pucks, step = Step.SCORED), Seat(0)).piles), caption)

    return Illustration(
        listOf(lying(trail, "A puck's path"), lying(stopped, stopped.joinToString(" + ") { "${worth(it)}" })),
        "A puck goes up the right alley, bounces off one cushion and then the other, and comes back down the left alley. On the lines across that alley, one puck is worth ${worth(stopped[0])}, one is worth ${worth(stopped[1])}, and one in the pit is worth nothing.",
    )
}
