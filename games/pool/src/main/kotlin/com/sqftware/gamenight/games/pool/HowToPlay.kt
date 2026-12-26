package com.sqftware.gamenight.games.pool

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PoolCue
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.PoolTable.Pocket
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.later
import kotlin.math.atan2

internal fun howToPlayBy(rules: Rules) = listOf(
    Lesson("Sink all seven of your balls, the solids or the stripes, and then the 8, before the other player does."),
    Lesson(
        "Drag on the table to aim, slowly to aim finely. Then draw the cue at the side back and push it on through the ball, in one go: the faster you push, the harder it strikes, and a push off its line sends the ball off your aim. " +
            "The button in the corner turns between the view from behind the cue ball and the one from above, whenever you like." +
            if (rules[Pool.lineOption]) " The line shows where the cue ball will be as it hits something." else "",
        title = "Your shot",
    ),
    Lesson(
        "Tap the ball at the side to choose where the cue strikes the cue ball, the white one. High or low, it goes on or comes back after it hits a ball. To the left or the right, it comes off a cushion at another angle.",
        title = "Spin",
        shows = Illustration(
            later { listOf(straight(above = 150).shown("Struck high"), straight(above = 0).shown("In the middle"), straight(above = -450).shown("Struck low")) },
            "Three tables after the same shot sank a ball that lay between two others. Struck high, the cue ball has gone on past them. Struck in the middle, it has stopped between them. Struck low, it has come back.",
        ),
    ),
    Lesson(
        "Whoever breaks shoots from behind the line, and goes on if a ball falls. " +
            (if (rules[Pool.weakOption]) "If none does, four have to reach a cushion, or the other player may have the balls racked again for either to break. " else "") +
            (if (rules[Pool.eightOption]) "The 8 on the break wins, but loses with a scratch. " else "If the 8 falls, whoever is next picks: it comes back on the table, or they rack again and break. ") +
            (if (rules[Pool.groupOption]) "Whoever sinks more of one group on the break has that group. Otherwise the table is still open: " else "The table is still open then: ") +
            "the first solid or stripe that a good shot sinks later gives its player that group.",
        title = "The break",
        shows = Illustration(later { listOf(racked().shown("")) }, "Fifteen balls racked in a triangle at the far end of the table, the 8 in the middle, and the cue ball behind the line at the near end."),
    ),
    Lesson(
        when (rules[Pool.callOption]) {
            Pool.EVERY -> "A shot calls a ball and a pocket, which are ringed: what you aim at, unless you tap another. Sink it there and you shoot again, whatever else falls."
            Pool.ONLY_EIGHT -> "Sink any ball of yours and you shoot again. Only the 8 is called: its pocket is ringed, and you can tap another."
            else -> "Sink any ball of yours and you shoot again. Nothing is called, not even the 8."
        },
        title = "Going on",
        shows = Illustration(later { listOf(called().shown("")) }, "The cue ball is lined up with the 3, which is ringed in gold, and so is the corner pocket that it is sent to.").takeIf { rules[Pool.callOption] == Pool.EVERY },
    ),
    Lesson(fouls(rules), title = "Fouls"),
    Lesson(
        "You lose if you sink the 8 before the rest of yours, " + (if (rules[Pool.callOption] == Pool.NOTHING) "" else "in a pocket you didn't call, ") + (if (rules[Pool.missOption]) "" else "after hitting another ball first, ") + "or with a foul" + when (rules[Pool.endOption]) {
            Pool.IF_SUNK -> "."
            Pool.ALWAYS -> ". So you do if you scratch as you shoot at it, though it stays on the table."
            else -> ", unless you sink it right and only scratch. It then comes back on the table, and the other player goes on."
        },
        title = "The 8",
    ),
)

private fun fouls(rules: Rules): String {
    val tables = listOfNotNull(
        "to hit another ball than yours first, or the 8 while the table is open".takeIf { rules[Pool.missOption] },
        "to sink nothing and drive no ball to a cushion after that hit".takeIf { rules[Pool.cushionOption] },
    )

    return "It is a scratch to sink the cue ball" + (if (tables.isEmpty()) ". " else ", and a table scratch ${tables.joinToString(", or ")}. ") +
        "The other player then has the ball in hand: they put the cue ball down anywhere they like. After a foul on the break" + (if (rules[Pool.scratchOption]) " or a scratch" else "") +
        ", that is only behind the line, and the shot has to pass it." +
        if (rules[Pool.missOption]) "" else " If you hit another ball than yours first, your turn ends whatever falls, and the cue ball stays where it is."
}

/** As if these were all that is left on a table where [seat] has the solids, with the cue ball first. */
internal fun lying(cueBall: Vector, vararg balls: Pair<Int, Vector>, rules: Rules = Rules.DEFAULT, group: Group? = Group.SOLIDS): PoolState = PoolState(
    rules,
    Seat(0),
    listOf(Ball(0, cueBall)) + balls.map { (number, at) -> Ball(number, at) },
    PoolCue(Seat(0)).with(cueBall),
    isBreak = false,
    inHand = null,
    group = group,
)

/** As its shooter says the cue is held. */
internal fun PoolState.hold(cue: PoolCue): PoolState = Move.Hold(Pool.board, cue).let { made -> Pool.choices(this, seat).single { it.move.covers(made) }.effect(made) }

/** The cue held so that the cue ball sends that ball to the [pocket], where nothing is in the way. */
private fun PoolState.aimedAt(ball: Int, pocket: Pocket): PoolCue {
    val at = balls.first { it.number == ball }.at
    val way = at - (pocket.mouth - at).to(2 * PoolTable.BALL) - balls.first { it.number == 0 }.at

    return cue.copy(toward = PoolCue.toward(atan2(way.x, way.y)))
}

internal fun PoolState.shoot(ball: Int, pocket: Pocket, fast: Int = 1750, above: Int = 0): PoolState = hold(aimedAt(ball, pocket).copy(fast = fast, above = above))

/** As the balls roll, up to where they all lie still. */
internal fun PoolState.rolls(): Sequence<PoolState> = generateSequence(this, Pool::onward)

/** A ball that lay between two others sent straight into a pocket, as the cue ball comes to rest, while it is still seen from where it was struck. */
private fun straight(above: Int): PoolState {
    val way = Vector(0.3, 0.95).to(1.0)
    val at = Pocket.UPPER_RIGHT.mouth - way * 0.85
    val beside = Vector(way.y, -way.x) * 0.14

    return lying(at - way * 0.2, 1 to at, 9 to at + beside, 14 to at - beside, rules = Rules.DEFAULT.with(Pool.callOption, Pool.ONLY_EIGHT)).shoot(1, Pocket.UPPER_RIGHT, fast = 1550, above).rolls().last { it.isRolling }
}

private fun called(): PoolState =
    lying(Vector(0.0, 0.25), 3 to Vector(0.3, 0.85), 5 to Vector(-0.42, 0.7), 12 to Vector(-0.1, 1.0), 14 to Vector(0.48, 0.45)).run { hold(aimedAt(3, Pocket.UPPER_RIGHT)) }

private fun racked(): PoolState = Pool.start(2, Rules.DEFAULT, seed = 1)

private fun PoolState.shown(caption: String) = Scene(TableView(Pool.view(this, seat).piles), caption)
