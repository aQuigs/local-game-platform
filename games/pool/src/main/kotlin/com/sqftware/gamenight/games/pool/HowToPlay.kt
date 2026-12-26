package com.sqftware.gamenight.games.pool

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.PoolTable.Pocket
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.later

internal fun howToPlayEightBall(rules: Rules) = with(EightBall) {
    listOf(
        Lesson("Sink all seven of your balls, the solids or the stripes, and then the 8, before the other player does."),
        yourShot(rules),
        spin(beside = 9 to 14),
        Lesson(
            "Whoever breaks shoots from behind the line, and goes on if a ball falls. " +
                (if (rules[weakOption]) "If none does, four have to reach a cushion, or the other player may have the balls racked again for either to break. " else "") +
                (if (rules[eightOption]) "The 8 on the break wins, but loses with a scratch. " else "If the 8 falls, whoever is next picks: it comes back on the table, or they rack again and break. ") +
                (if (rules[groupOption]) "Whoever sinks more of one group on the break has that group. Otherwise the table is still open: " else "The table is still open then: ") +
                "the first solid or stripe that a good shot sinks later gives its player that group.",
            title = "The break",
            shows = rack("Fifteen balls racked in a triangle at the far end of the table, the 8 in the middle, and the cue ball behind the line at the near end."),
        ),
        Lesson(
            when (rules[callOption]) {
                Pool.EVERY -> "A shot calls a ball and a pocket, which are ringed: what you aim at, unless you tap another. Sink it there and you shoot again, whatever else falls."
                Pool.ONLY_LAST -> "Sink any ball of yours and you shoot again. Only the 8 is called: its pocket is ringed, and you can tap another."
                else -> "Sink any ball of yours and you shoot again. Nothing is called, not even the 8."
            },
            title = "Going on",
            shows = Illustration(
                later {
                    val table = lying(Vector(0.0, 0.25), 3 to Vector(0.3, 0.85), 5 to Vector(-0.42, 0.7), 12 to Vector(-0.1, 1.0), 14 to Vector(0.48, 0.45), kept = Eight(Group.SOLIDS))
                    listOf(shown(table.run { hold(aimedAt(3, Pocket.UPPER_RIGHT)) }))
                },
                "The cue ball is lined up with the 3, which is ringed in gold, and so is the corner pocket that it is sent to.",
            ).takeIf { rules[callOption] == Pool.EVERY },
        ),
        fouls(
            rules,
            wrong = "another ball than yours first, or the 8 while the table is open",
            after = "After a foul on the break" + (if (rules[scratchOption]) " or a scratch" else "") + ", that is only behind the line, and the shot has to pass it.",
        ),
        Lesson(
            "You lose if you sink the 8 before the rest of yours, " + (if (rules[callOption] == Pool.NOTHING) "" else "in a pocket you didn't call, ") + (if (rules[Pool.missOption]) "" else "after hitting another ball first, ") + "or with a foul" + when (rules[endOption]) {
                EightBall.IF_SUNK -> "."
                EightBall.ALWAYS -> ". So you do if you scratch as you shoot at it, though it stays on the table."
                else -> ", unless you sink it right and only scratch. It then comes back on the table, and the other player goes on."
            },
            title = "The 8",
        ),
    )
}

internal fun howToPlayNineBall(rules: Rules) = with(NineBall) {
    listOfNotNull(
        Lesson(
            "Nine balls are played in order: every shot has to hit the lowest one on the table first" + (if (rules[callOption] == Pool.NOTHING) ", which is ringed" else "") + ". Whoever sinks the 9 wins, so the game can be over long before the 9 is the last ball left.",
        ),
        yourShot(rules),
        spin(beside = 5 to 7),
        Lesson(
            "Whoever breaks shoots from behind the line, has to hit the 1 first, and goes on if a ball falls. " +
                (if (rules[weakOption]) "If none does, four have to reach a cushion, or it is a foul. " else "") +
                if (rules[breakOption]) "The 9 on the break wins." else "If the 9 falls on the break, it comes back on the table.",
            title = "The break",
            shows = rack("Nine balls racked in a diamond at the far end of the table, the 1 in front and the 9 in the middle, and the cue ball behind the line at the near end."),
        ),
        Lesson(
            "Only the ball you hit first has to be the lowest. Whatever falls then counts, " + when (rules[callOption]) {
                Pool.EVERY -> "if you called it: a shot calls a ball and a pocket, which are ringed, the lowest unless you tap another. Sink it there and you shoot again. A 9 that falls uncalled comes back on the table."
                Pool.ONLY_LAST -> "and you shoot again. Only the 9 has to be called: tap it, and then its pocket if another is ringed than you mean. A 9 that falls without that comes back on the table."
                else -> "and you shoot again: nothing has to be called, and a lucky 9 wins too."
            },
            title = "Sinking the 9 early",
            shows = Illustration(
                later {
                    val table = early()
                    listOf(shown(table, "Aimed at the 2"), shown(table.run { hold(cue.copy(fast = 1300)) }.rolls().last { it.isRolling }, "The 9 falls"))
                },
                "On the left, the cue is lined up with the 2, the lowest ball, which is ringed and lies in front of the 9 and a corner pocket. On the right, the 2 has knocked the 9 into the pocket.",
            ),
        ),
        Lesson(
            "Right after a break without a foul, whoever shoots may call a push out, as when the lowest ball is hidden. The cue ball then need not hit a thing: roll it to where the next shot is not too easy, nor too hard. " +
                "The other player looks at it and says who shoots from there. Sinking the cue ball is still a foul, and a 9 that falls comes back.",
            title = "Push out",
            shows = Illustration(
                later {
                    listOf(shown(hidden(PushOut.OFFERED), "The 1 hidden"), shown(hidden(PushOut.CALLED).run { hold(cue.copy(toward = 75_000, fast = 700)) }.rolls().last(), "Pushed out"))
                },
                "On the left, the 1, which is ringed, is hidden from the cue ball behind the 6. On the right, the cue ball has rolled aside, and nothing is between it and the 1.",
            ),
        ).takeIf { rules[pushOption] },
        fouls(
            rules,
            wrong = "another ball than the lowest first",
            after = "Balls that fell stay down, but the 9 comes back." + if (rules[threeOption]) " Three fouls in a row lose the game." else "",
        ),
    )
}

private fun yourShot(rules: Rules) = Lesson(
    "Drag on the table to aim, slowly to aim finely. Then draw the cue at the side back and push it on through the ball, in one go: the faster you push, the harder it strikes." +
        when (rules[Pool.strayOption]) {
            Pool.OFF -> ""
            Pool.LOW -> " A push off its line sends the ball a little off your aim."
            else -> " A push off its line sends the ball off your aim."
        } +
        " The button in the corner turns between the view from behind the cue ball and the one from above, whenever you like." +
        if (rules[Pool.lineOption]) " The line shows where the cue ball will be as it hits something." else "",
    title = "Your shot",
)

/** What spin does, with the 1 sunk from between two others. */
private fun <T : Kept> Pool<T>.spin(beside: Pair<Int, Int>): Lesson {
    // As the cue ball comes to rest, while it is still seen from where it was struck
    fun straight(above: Int): PoolState<T> {
        val way = Vector(0.3, 0.95).to(1.0)
        val at = Pocket.UPPER_RIGHT.mouth - way * 0.85
        val aside = Vector(way.y, -way.x) * 0.14

        return lying(at - way * 0.2, 1 to at, beside.first to at + aside, beside.second to at - aside, rules = Rules.DEFAULT.with(callOption, Pool.NOTHING)).shoot(1, Pocket.UPPER_RIGHT, fast = 1550, above).rolls().last { it.isRolling }
    }

    return Lesson(
        "Drag the dot on the ball at the side to where the cue is to strike the cue ball, the white one. It goes slower than your finger, and Center puts it back. High or low, it goes on or comes back after it hits a ball. To the left or the right, it comes off a cushion at another angle.",
        title = "Spin",
        shows = Illustration(
            later { listOf(shown(straight(above = 150), "Struck high"), shown(straight(above = 0), "In the middle"), shown(straight(above = -450), "Struck low")) },
            "Three tables after the same shot sank a ball that lay between two others. Struck high, the cue ball has gone on past them. Struck in the middle, it has stopped between them. Struck low, it has come back.",
        ),
    )
}

private fun <T : Kept> Pool<T>.rack(told: String) = Illustration(later { listOf(shown(start(2, Rules.DEFAULT, seed = 1))) }, told)

/** What a scratch and a table scratch are, by what is [wrong] to hit, and what comes [after] either. */
private fun fouls(rules: Rules, wrong: String, after: String): Lesson {
    val tables = listOfNotNull("to hit $wrong".takeIf { rules[Pool.missOption] }, "to sink nothing and drive no ball to a cushion after that hit".takeIf { rules[Pool.cushionOption] })

    return Lesson(
        "It is a scratch to sink the cue ball" + (if (tables.isEmpty()) ". " else ", and a table scratch ${tables.joinToString(", or ")}. ") +
            "The other player then has the ball in hand: they put the cue ball down anywhere they like. $after" +
            if (rules[Pool.missOption]) "" else " If you hit $wrong, your turn ends whatever falls, and the cue ball stays where it is.",
        title = "Fouls",
    )
}

/** The cue lined up with the 2, which will knock the 9 into a corner. */
private fun early(): PoolState<Nine> = with(NineBall) {
    val way = Vector(0.55, 0.85).to(1.0)
    val nine = Pocket.UPPER_RIGHT.mouth - way * 0.1
    val two = nine - way * (2 * PoolTable.BALL + 0.03)

    lying(two - way * 0.3, 2 to two, 9 to nine, 4 to Vector(0.05, 1.05), 7 to Vector(0.0, 0.75)).run { hold(aimedAt(2, Pocket.UPPER_RIGHT)) }
}

/** The 1 behind the 6 right after the break. */
private fun hidden(pushOut: PushOut): PoolState<Nine> = with(NineBall) {
    lying(Vector(0.0, 0.0), 1 to Vector(0.02, 0.6), 6 to Vector(0.0, 0.25), 9 to Vector(-0.3, 0.7), 3 to Vector(0.35, 0.95), kept = Nine(pushOut = pushOut)).run { hold(cue.copy(toward = 1_900)) }
}

private fun <T : Kept> Pool<T>.shown(state: PoolState<T>, caption: String = "") = Scene(TableView(view(state, state.seat).piles), caption)
