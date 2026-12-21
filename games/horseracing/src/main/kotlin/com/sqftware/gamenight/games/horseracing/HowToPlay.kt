package com.sqftware.gamenight.games.horseracing

import com.sqftware.gamenight.table.HorseRace.Companion.LANES
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.table.part
import kotlin.random.Random

internal fun lessons(rules: Rules): List<Lesson> {
    val (goal, ending, smallest, placing) = HorseRacing.limits.howToPlay(rules, round = "race")

    return listOf(
        goal,
        Lesson("Eight new horses run every time. Bet on any of them, then say Race. They run once everyone has said so.", title = "Each race"),
        Lesson("Win is for the horse that comes in first. Place also pays if it comes in second, and Show if it is second or third.", title = "Betting on one horse", shows = straight(rules)),
        Lesson(
            "Tap the numbers of the horses that you think come in first, second and so on, up to four. Then bet that they do, in exactly that order or in any order. Tap a pick to take it back.",
            title = "Betting on several",
            shows = exotic(rules),
        ),
        Lesson(
            "Next to each bet is what it pays. At 5-2 you win 5 chips for every 2 you bet, and get your bet back. The likelier it is to win, the less it pays. No bet wins more than ${Odds.MOST_WON.toInt().grouped}.",
            title = "The odds",
        ),
        placing.copy(title = "Placing bets"),
        smallest,
        ending.copy(title = "Cashing out"),
    )
}

private val you = Seat(0)

/** A race that has been run, where [betting] says what is bet on it by how the horses came in. */
private fun ran(rules: Rules, picks: List<Int> = emptyList(), betting: (order: List<Int>) -> List<Bet>): HorseRacingState = HorseRacing.start(players = 1, rules, seed = 0).run {
    val run = field.run(race, Random(0))
    val bets = betting(run.order)

    copy(
        last = run,
        stage = Stage.SETTLED,
        picks = mapOf(you to List(HorseRacing.picked) { picks.getOrNull(it)?.let(run.order::get) }),
        stakes = bets.fold(stakes) { all, bet -> all.put(you, bet, stakes.worths.first()) },
    )
}

/** Every bet on one of the first three that wins. */
private fun straight(rules: Rules): Illustration {
    val state = ran(rules) { order -> straightBets.filter { it.wins(order) } }
    val (first, second, third) = checkNotNull(state.last).order.map(state.field.horses::get)
    val rows = Board.numberCell(0).row..Board.numberCell(LANES - 1).row

    return listOf(Scene(HorseRacing.view(state, you).part(4..235, rows), "$first came in first, $second second and $third third, so these six bets win.")).captioned()
}

/** The first two picked in the right order, and then the other way around. */
private fun exotic(rules: Rules): Illustration {
    fun picking(vararg picks: Int) = HorseRacing.view(ran(rules, picks.toList()) { order -> listOf(Kind.QUINELLA, Kind.EXACTA).map { kind -> Bet(kind, picks.map(order::get)) } }, you)
        .part(4..235, Board.pickCell(0).row..Board.spotCell(Kind.EXACTA).run { row + rows })

    return listOf(
        Scene(picking(0, 1), "Picked in the order they came in, the first two win both."),
        Scene(picking(1, 0), "Picked the other way around, they win only the Quinella, which takes any order."),
    ).captioned()
}

/** What a bet of this kind is on. */
internal val Kind.told: String get() = when (this) {
    Kind.WIN -> "First"
    Kind.PLACE -> "First or second"
    Kind.SHOW -> "First, second or third"
    else -> "The first ${listOf("two", "three", "four")[picks - 2]} in ${if (isInOrder) "exact" else "any"} order"
}
