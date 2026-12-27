package com.sqftware.gamenight.games.wheeloffortune

import com.sqftware.gamenight.games.wheeloffortune.WheelOfFortune.GIVEN
import com.sqftware.gamenight.games.wheeloffortune.WheelOfFortune.LEAST_WON
import com.sqftware.gamenight.games.wheeloffortune.WheelOfFortune.TO_SOLVE
import com.sqftware.gamenight.games.wheeloffortune.WheelOfFortune.VOWEL_PRICE
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson(
        "Solve the puzzle on the board. You're told only what it's about and how long each word is. There are ${rules[WheelOfFortune.puzzlesOption]} puzzles, each a round of its own, and then a bonus round. " +
            "The most money wins.",
    ),
    Lesson(
        "On your turn, spin the wheel and call a consonant. You earn what you spun for each time it's in the puzzle. Or buy a vowel, for ${VOWEL_PRICE.dollars} of what you've earned in this round. " +
            "If your letter is in the puzzle, you go again. If it isn't, your turn is over. Once only vowels are left, they're free.",
        title = "Your turn",
        shows = turn,
    ),
    Lesson(
        "Bankrupt takes everything you've earned in this round, and your turn. Lose a Turn takes only your turn. The wheel is the one from 1990, and the most it can bring for a letter goes up with each round: " +
            "${WHEELS.take(rules[WheelOfFortune.puzzlesOption]).joinToString(", then ") { wheel -> wheel.mapNotNull { it.sum }.max().dollars }}." +
            if (rules[WheelOfFortune.puzzlesOption] > 2) " From the third round on, there are two Bankrupts." else "",
        title = "Bankrupt and Lose a Turn",
    ),
    Lesson(
        "In the first ${WHEELS.count { wheel -> wheel.any { it.isFreeSpin } }} rounds, a Free Spin lies on the wheel until someone wins it. Whenever you lose your turn, you can use yours to go on, or keep it for later. It doesn't bring back what Bankrupt took.",
        title = "The Free Spin",
        shows = freeSpin,
    ),
    Lesson(
        "Think you know it? Solve it on your turn, by typing the letters that are missing. You keep what you've earned in this round, ${LEAST_WON.dollars} at the least, and nobody else does. If you're wrong, your turn is over.",
        title = "Solving",
    ),
    Lesson(
        "After the last puzzle, whoever has the most plays the bonus round, or of those who tie, whoever solved a puzzle last. They spin for a prize that nobody sees, and get the letters ${GIVEN.toList().joinToString()}. " +
            "They pick 3 more consonants and a vowel, and have ${TO_SOLVE.inWholeSeconds} seconds to solve it, with as many tries as they like.",
        title = "The bonus round",
    ),
)

private val puzzle = Puzzle("Living Things", "TWO TIRED TURTLES")

/** Once the wheel has come to rest at the wedge numbered [stop]. */
private fun spunTo(stop: Int) =
    checkNotNull(WheelOfFortune.onward(WheelState(seed = 0, listOf(puzzle, puzzle), prize = 0, number = 0, turn = Seat(0), kept = listOf(0, 0), phase = Phase.SPINNING, stop = stop, notice = Notice(""))))

/** All but the board. */
private fun WheelState.wheel(caption: String) = Scene(view(Seat(0)).part(0 until PrintedBoard.STUDIO.columns, 40 until PrintedBoard.STUDIO.rows), caption)

private val freeSpin: Illustration
    get() = listOf(spunTo(WHEELS.first().indexOfFirst { it.isFreeSpin }).wheel("Land on it and call a letter that's in the puzzle, and you win both the money and the Free Spin."))
        .captioned("A round green token that says Free Spin lies on one of the sums of money around the wheel.")

private val turn: Illustration get() {
    val spun = spunTo(2)
    val called = spun.after(WheelOfFortune.call('T'))
    val bought = called.after(WheelOfFortune.buy).after(WheelOfFortune.call('E'))
    val solved = bought.after(WheelOfFortune.toSolve).run { after(WheelOfFortune.solve(line).copy(text = puzzle.text.filterIndexed { at, _ -> line[at] == '_' })) }

    val scenes = listOf(
        spun.wheel("Spin: every consonant that you find now is worth ${spun.spun.dollars}."),
        called.shown("Call T. There are ${puzzle.text.count { it == 'T' }}, for ${called.earned[0].dollars}."),
        bought.shown("Buy an E for ${(called.earned[0] - bought.earned[0]).dollars}."),
        solved.shown("Solve it, and keep ${solved.kept[0].dollars}."),
    )

    return scenes.captioned("A wheel has sums of money around it, and a board has a square for each letter of the puzzle.")
}

/** Once [move] has been made, with every letter that it lit turned. */
private fun WheelState.after(move: Move): WheelState {
    val made = WheelOfFortune.choices(this, turn).first { it.move.covers(move) }.effect(move)

    return generateSequence(made) { state -> WheelOfFortune.onward(state).takeIf { state.phase == Phase.TURNING } }.last()
}

/** Only the squares around the puzzle, or its letters are too small to read. */
private fun WheelState.shown(caption: String) = Scene(view(Seat(0)).part(6 until 72, 8 until 24), caption)
