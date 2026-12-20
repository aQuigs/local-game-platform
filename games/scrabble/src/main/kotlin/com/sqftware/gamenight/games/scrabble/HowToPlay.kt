package com.sqftware.gamenight.games.scrabble

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules) = listOf(
    Lesson("Score the most points by laying letter tiles on the board to make words."),
    Lesson(
        "Drag tiles from your rack onto the board, all in one line, across or down. The first word goes over the star. After that, yours must join what's there, and every row of letters you make or add to must be a word.",
        title = "Your turn",
        shows = joining,
    ),
    Lesson(
        when (rules[Scrabble.wrongOption]) {
            Scrabble.LOST -> "If you play something that isn't a word, you take your tiles back and lose your turn."
            Scrabble.CHALLENGED -> "You can bluff! What you play counts once everyone else accepts it, word or not. But if someone challenges it and any word you made isn't one, you take your tiles back and lose your turn. If they all are, the challenger misses their next turn."
            else -> "If you play something that isn't a word, you can change it."
        } + " Instead of playing you can pass, or exchange any of your tiles while there are at least seven in the bag.",
    ),
    Lesson(
        "Each word you make or add to scores the points on its tiles. A colored square under a tile you just laid counts its letter or the whole word two or three times, and the star counts the word twice. Laying all seven tiles scores 50 more. You then draw back up to seven. " +
            "A blank tile can be any letter, and scores nothing.",
        title = "Scoring",
        shows = colors,
    ),
    Lesson(
        "The game ends when the bag is empty and someone has played their last tile, or when nobody has scored for two rounds, or three with two players. Everyone loses the points of the tiles they have left, and whoever has none left gets them all. If that ties, whoever was ahead before it wins.",
        title = "The end of the game",
    ),
)

private val you = Seat(0)

private fun word(letters: String, squares: (Int) -> Square) = letters.withIndex().associate { (at, letter) -> squares(at) to Scrabble.TILES.first { it.letter == letter } }

/** With CARD on the board, and SUN laid down from [top]. */
private fun laying(top: Square) =
    ScrabbleState(Rules.DEFAULT, mapOf(setOf(you) to 0), you, bag = emptyList(), racks = mapOf(you to emptyList()), board = word("CARD") { Square(5 + it, 7) }, laid = word("SUN") { top.toward(0, -it) })

private val joining get() = Illustration(
    listOf(Square(9, 7) to "SUN and CARDS are both words.", Square(10, 7) to "SUN doesn't join the word on the board.", Square(9, 8) to "CARDU isn't a word.").map { (top, caption) ->
        val state = laying(top)

        Scene(Scrabble.view(state, you).part(4..10, 6..10), caption, isAllowed = with(Scrabble) { state.words()?.let { state.wrong(it).isEmpty() } == true })
    },
    "CARD is on the board. You can lay SUN down from the end of it, since the S makes CARDS. You can't lay SUN one square farther away, where it joins nothing, or one square up, where its U makes CARDU.",
)

private val colors get() = Illustration(
    listOf(Square(3, 7), Square(5, 5), Square(4, 4), Square(0, 0)).map { square ->
        val (letter, word) = with(Scrabble) { square.letterTimes to square.wordTimes }
        val row = 14 - square.row

        Scene(Scrabble.view(laying(Square(9, 7)), you).part(square.column..square.column, row..row), if (letter > 1) "Letter ×$letter" else "Word ×$word")
    },
    "On DL, a letter counts twice, and on TL three times. On DW, the whole word counts twice, and on TW three times.",
)
