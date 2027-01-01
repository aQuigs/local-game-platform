package com.sqftware.gamenight.games.boggle

import com.sqftware.gamenight.games.boggle.Boggle.points
import com.sqftware.gamenight.table.DieShape
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.later
import com.sqftware.gamenight.table.replayed
import com.sqftware.gamenight.words.LetterGrid

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson(
        "Find as many words as you can in the tray of letters before the sand runs out, in three minutes. " +
            (if (rules[Boggle.uprightOption]) "Every letter lands right side up. " else "") +
            if (rules[Boggle.pointsOption] == Boggle.ONE_ROUND) "Whoever has the most points wins. You can also play alone."
            else "Once someone has ${rules[Boggle.pointsOption]} points, whoever has the most wins. You can also play alone, and get there in as few rounds as you can.",
    ),
    Lesson(
        "Each letter of a word must touch the one before it, side by side or corner to corner. A word can't use the same die twice, and has at least three letters. " +
            "So in this tray, you can't write RARE, because it needs the R twice, or HAD, because the H and the A don't touch.",
        title = "Finding words",
        shows = traced,
    ),
    Lesson(
        "Drag across the letters to write a word down, or tap them one by one. Nobody else sees your list. To take a word off it, tap the word, then Remove. " +
            (if (rules[Boggle.realOption]) "Only real words stay on it: one that isn't is crossed off as you write it. " else "") +
            rules[Boggle.secondsOption].let { if (it == 0) "" else "Each one that isn't a word takes $it seconds off your own time, so yours is up before everyone else's. " } +
            "If everyone's done, time is up early.",
        title = "Writing them down",
    ),
    Lesson(
        "When time is up, every word is read out, with who found it. One that more than one player found is crossed off${if (rules[Boggle.realOption]) "" else ", and so is one that isn't a word"}. " +
            "The rest score: 1 point for three or four letters, 2 for five, 3 for six, 5 for seven, and 11 for eight or more." +
            (if (rules[Boggle.realOption]) 0 else rules[Boggle.penaltyOption]).let { if (it == 0) "" else " A word that isn't one costs everyone who wrote it ${Boggle.told(it)}." },
        title = "Points",
        shows = lists,
    ),
)

/** Once every word of it is found, but before time is up. */
private val round = checkNotNull(Boggle.replayed(recorded)).last().first.match.state

private val traced = Illustration(
    listOf(trace(2, 7, 3, 6, 10), trace(6, 9, 6, 5), trace(7, 9, 4)),
    "A tray has four rows of four letters. SHORT is allowed, since each of its letters touches the next. RARE is not, since it uses the same R twice. HAD is not, since the H and the A don't touch.",
)

private val lists = Illustration(
    later { generateSequence(Boggle.timeUp(round), Boggle::onward).last().run { listOf(list(Seat(0)), list(Seat(1))) } },
    "One player's list has GATHER, SHORT, BEAR and TRADE, and another's has BEAR and THREAD. BEAR is crossed off both lists, since both players found it.",
)

/** The word that these dice of the tray spell, by their places, with a ring around each. */
private fun trace(vararg path: Int): Scene {
    val grid = LetterGrid(round.tray)
    val word = grid.spelled(path.toList())
    val dice = round.tray.mapIndexed { at, die ->
        val place = PilePlace.Cell(at % LetterGrid.SIDE, at / LetterGrid.SIDE, Shade.BLUE_TRAY)
        // The tray itself is drawn whole, with no ring around any of its dice
        val cube = OddDie(DieShape.CUBE, Dye.WHITE, die.letters)

        PileView(PileId("die$at"), die.letters, PileLayout.STACK, listOf(cube), place, kind = PieceKind.DIE, glow = if (at in path) mapOf(0 to Glow.WON) else emptyMap())
    }

    return Scene(TableView(dice), word, isAllowed = grid.path(word) != null)
}

private fun BoggleState.list(seat: Seat) = Scene(TableView(listOfNotNull(Boggle.view(this, seat).pile(Boggle.paper))), "${points(seat)} points")
