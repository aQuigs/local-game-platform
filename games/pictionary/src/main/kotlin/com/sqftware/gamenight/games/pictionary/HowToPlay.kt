package com.sqftware.gamenight.games.pictionary

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Two teams race along a board of ${rules[Pictionary.squaresOption]} squares by guessing each other's drawings. You and your teammates take turns drawing."),
    Lesson(
        "When you draw, peek at your word, then start the timer. Your team has one minute to guess it. Don't talk or point, and don't draw letters or numbers. " +
            "Guess out loud! Whoever is drawing taps “They got it!” once someone has it, or close enough. If you aren't in the same room, type your guess instead. " +
            "If your team gets it, roll, move and draw again. If not, it's the other team's turn.",
        title = "A turn",
    ),
    Lesson(
        "The color of your square says what you draw. On AP, All Play, someone from each team draws the same word at once, and the first team to get it takes the turn and rolls. " +
            "To win, reach the last square and get an All Play word there on your own turn.",
        title = "The squares",
        shows = Illustration(
            Category.entries.map { Scene(TableView(listOf(it.square)), it.drawn) },
            Category.entries.joinToString(". ", postfix = ".") { "${it.color.word}, ${it.mark}: ${it.drawn}" },
        ),
    ),
)

private val Category.square get() = PileView(PileId(name), mark, PileLayout.SPREAD, emptyList(), PilePlace.Cell(0, 0, dye = color), kind = PieceKind.BLOCK)

private val Category.drawn get() = if (this == Category.ALL_PLAY) "$called: both teams draw" else called
