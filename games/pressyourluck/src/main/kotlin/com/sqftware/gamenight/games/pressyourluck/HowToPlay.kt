package com.sqftware.gamenight.games.pressyourluck

import com.sqftware.gamenight.games.pressyourluck.PressYourLuck.FIRST_SPINS
import com.sqftware.gamenight.games.pressyourluck.PressYourLuck.MOST_WHAMMIES
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.SlideBoard
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.part

internal fun lessons(questions: Int): List<Lesson> = listOf(
    Lesson("Answer questions to earn spins on the Big Board, and win cash and prizes there. But stop on a Whammy, and you lose everything you have. There are two rounds, and the second is worth more. The most money at the end wins."),
    Lesson(
        "Each round starts with $questions questions. Buzz in if you know the answer, and type it. Everyone else then picks one of three answers. " +
            "The right answer earns you $FIRST_SPINS spins if you buzzed in, and 1 if you picked it. If nobody buzzes in, everyone picks. " +
            "If someone types a right answer that the game doesn't know, any of the others can say so.",
        title = "Questions",
    ),
    Lesson(
        "Press your luck, and a light jumps around the board. Tap to stop it, and you get what it's on. It stops by itself after ${SlideBoard.LONGEST / 1_000} seconds. " +
            "It goes another way every time, so there's nothing to learn by heart. What a prize is worth counts as money.",
        title = "The Big Board",
        shows = board,
    ),
    Lesson("Your fourth Whammy puts you out of the game, and you lose the spins you have left.", title = "$MOST_WHAMMIES Whammies"),
    Lesson(
        "On your turn, you can pass all your spins to whoever has the most money of the others. They have to take those spins, and can't pass them on. But any spin that they win is their own, and so are the rest of yours once they hit a Whammy. If everyone else is out, you can stop, and keep what you have.",
        title = "Passing",
    ),
    Lesson("In the first round, whoever has the fewest spins goes first. In the second, it's whoever has the least money. If spins are passed to you after your turn, you take them at once. If your turn is still to come, you take them then.", title = "Turns"),
)

private val board: Illustration get() {
    val first = Seat(0)
    val dealt = PressYourLuck.start(players = 2, Rules.DEFAULT, seed = 1, had = emptyList())
    val running = dealt.copy(phase = Phase.READY, turn = first, line = dealt.seats, contestants = listOf(Contestant(money = 1_200, earned = 3), Contestant(money = 900, earned = 2))).after(PressYourLuck.spin)

    fun stopped(wanted: (Slide) -> Boolean) = generateSequence(0) { it + STEP }.map { running.after(PressYourLuck.stop.copy(after = it)) }.first { wanted(checkNotNull(it.slide)) }
    fun LuckState.shown(caption: String) = Scene(view(first).part(0 until PrintedBoard.STUDIO.columns, 0 until BOARD), caption)

    val cash = stopped { it.isCash && it.hasSpin }
    val bigBucks = stopped { it.name == "Big Bucks" }
    val choice = stopped { it.goesTo.size > 1 }
    val whammy = stopped { it.isWhammy }

    return listOf(
        cash.shown("You get ${checkNotNull(cash.slide).worth.dollars}, and one more spin."),
        bigBucks.shown("The light goes from Big Bucks to the fourth square, which always has the most cash."),
        choice.shown("You pick one of the squares that are lit."),
        whammy.shown("The Whammy takes all ${checkNotNull(whammy.taken).dollars}."),
    ).captioned("The Big Board has 18 squares, and one of them is lit.")
}

private const val STEP = 60

private fun LuckState.after(move: Move): LuckState = PressYourLuck.choices(this, checkNotNull(turn)).first { it.move.covers(move) }.effect(move)
