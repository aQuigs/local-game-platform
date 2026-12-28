package com.sqftware.gamenight.games.paperfootball

import com.sqftware.gamenight.exact.hypot
import com.sqftware.gamenight.table.Desk
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.later

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Flick a paper ball across a desk to score the most points in ${rules[PaperFootball.turnsOption]} turns each."),
    Lesson(
        "Flick the ball with your finger: swipe it toward the far edge of the desk, and the faster you swipe, the farther it goes. You have $TRIES tries a turn, each from where the ball stopped. " +
            "If it falls off the desk, that try is gone and the ball goes back to where you flicked it from.",
        title = "Your turn",
    ),
    Lesson(
        "Stop the ball with a point of it hanging over the far edge for a touchdown, worth $TOUCHDOWN.",
        title = "Touchdown",
        shows = Illustration(later { listOf(Scene(TableView(PaperFootball.view(touchdown, Seat(0)).piles))) }, "A folded paper triangle lies at the far edge of a desk, with a point of it hanging over the edge."),
    ),
    Lesson(
        "After a touchdown, kick the ball once through the other player's fingers for ${Shot.EXTRA.worth} more. On your last try you can kick a field goal from where the ball is instead, worth ${Shot.FIELD_GOAL.worth}. " +
            "A kick must go between the fingers and over the thumbs.",
        title = "Kicking",
        shows = Illustration(later { listOf(Scene(TableView(PaperFootball.view(kicked, Seat(0)).piles))) }, "The other player holds up two fingers behind the far edge of the desk, with their thumbs touching. The paper ball flies between the fingers, over the thumbs."),
    ),
)

/** As far over the edge as it stays. */
private val touchdown by lazy { PaperFootball.start(2, Rules.DEFAULT, seed = 1).copy(turn = Seat(0)).flicked().map { it.last() }.dropWhile { it.points.sum() == 0 }.takeWhile { it.points.sum() > 0 }.last() }

/** As near as any good kick comes to the middle of the goal. */
private val kicked by lazy {
    checkNotNull(PaperFootball.onward(touchdown)).flicked()
        .filter { it.last().points.sum() > TOUCHDOWN }.flatten()
        .minBy { hypot(it.at.y - Desk.GOAL, it.at.z - (THUMBS + FINGERTIPS) / 2) }
}

/** Each flick straight ahead, from the softest on, as the ball goes and until what comes of it. */
private fun PaperFootballState.flicked(): Sequence<List<PaperFootballState>> = (Move.Flick.SLOWEST..Move.Flick.FASTEST step 20).asSequence().map { ahead ->
    val away = PaperFootball.choices(this, turn).first().effect(Move.Flick(PaperFootball.desk, ahead = ahead))

    generateSequence(away) { state -> PaperFootball.onward(state).takeUnless { state.isDone || state.speed == null } }.toList()
}
