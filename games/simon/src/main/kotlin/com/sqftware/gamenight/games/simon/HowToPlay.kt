package com.sqftware.gamenight.games.simon

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lenses
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView

internal fun lessons(rules: Rules): List<Lesson> {
    val mode = Mode.entries[rules[Simon.game]]
    val missed = "Press a wrong lens, or take more than ${TO_PRESS.inWholeSeconds} seconds over one, and Simon razzes you"

    return when (mode) {
        Mode.SAYS -> listOf(
            Lesson("Repeat the lights and tones that Simon plays. There is one more each time."),
            Lesson(
                "Press START, and Simon plays a signal: a lens lights up with a tone of its own. Press it back. Then Simon plays it again and adds one, and you repeat both, and so on. It speeds up after the 5th, 9th and 13th signal. " +
                    "With more players, you take turns, each repeating one sequence.",
                title = mode.word,
                shows = growing("Simon plays $first. Press $first.", "Simon plays $first and $second. Press $first, then $second.", "Then Simon adds another, and so on."),
            ),
            Lesson("$missed. Whoever is razzed loses, and everyone else wins. At skill level ${Simon.skill.said(rules[Simon.skill])}, repeat ${rules[Simon.skill]} signals and Simon salutes you: everyone wins.", title = "How it ends"),
        )
        Mode.ADDS -> listOf(
            Lesson("Repeat a sequence of lights and tones from memory, and make it longer. The last player left wins."),
            Lesson(
                "Press START, and Simon plays one signal: a lens lights up with a tone of its own. That's the only one it plays. " +
                    "Press it back, then add a signal of your own on any lens. The next player repeats both and adds one, and so on around the table, each from memory.",
                title = mode.word,
                shows = growing("Simon plays $first. Press $first, then add one, such as $second.", "The next player presses $first and $second, then adds one.", "The player after that presses all three, and adds another."),
            ),
            Lesson("$missed: you're out, and the next player presses START for a new sequence. Repeat all $LONGEST signals, and Simon salutes everyone still in.", title = "How it ends"),
        )
        Mode.COLORS -> listOf(
            Lesson("Press your own lenses back when it's their turn, and be the last player with any left."),
            Lesson(
                "For up to 4 players: each has lenses of their own, the ones nearest them. One each for 3 or 4 players, though with 3 the fourth is left out, two each for 2, and all four alone. " +
                    "Press START, and Simon plays a signal: a lens lights up with a tone of its own. Its owner presses it back. Then Simon plays it again and adds one, and each signal is pressed back by its owner, in order. " +
                    "With more than 4 players, you play ${Mode.SAYS.word}.",
                title = mode.word,
                shows = growing("Simon plays $first. Whoever has $first presses it.", "Simon plays $first and $second. Whoever has $first presses it, then whoever has $second.", "Then Simon adds another, and so on."),
            ),
            Lesson(
                "Press yours out of turn and Simon razzes you: that lens is out. If nobody presses the next within ${TO_PRESS.inWholeSeconds} seconds, its lens is out. Then Simon starts a new sequence by itself with the lenses left. " +
                    "Lose all your lenses and you're out. Alone, you play down to one. Reach $LONGEST signals, and Simon salutes everyone still in.",
                title = "Losing a lens",
            ),
        )
    }
}

/** By the lens of each. */
private val signals = listOf(0, 1, 1)
private val first = Lenses.DYES[signals[0]].word
private val second = Lenses.DYES[signals[1]].word

/** Simon as it plays the first of the [signals], and then more and more of them in a row, as [said]. */
private fun growing(vararg said: String): Illustration {
    val playing = TableView(Simon.view(Simon.start(2, Rules.DEFAULT, seed = 1).copy(phase = Phase.PLAYING, sequence = signals.take(1)), Seat(0)).piles)
    val rows = (2..signals.size).map { many ->
        TableView(signals.take(many).mapIndexed { at, lens -> PileView(PileId("signal$at"), "${at + 1}", PileLayout.SPREAD, emptyList(), PilePlace.Cell(at, 0, dye = Lenses.DYES[lens]), kind = PieceKind.BLOCK) })
    }

    return Illustration((listOf(playing) + rows).zip(said) { table, caption -> Scene(table, caption) }, "Simon is round, with four lenses, and the $first one is lit. ${said.joinToString(" ")}")
}
