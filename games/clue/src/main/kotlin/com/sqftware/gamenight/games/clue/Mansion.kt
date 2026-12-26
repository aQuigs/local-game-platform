package com.sqftware.gamenight.games.clue

import com.sqftware.gamenight.table.PictureCard
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.SquareBoard
import com.sqftware.gamenight.table.Token
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** One of the suspects, weapons or rooms. A crime is one of each. */
@Serializable
sealed interface ClueCard {
    val name: String
    val word: String

    val card get() = PictureCard(Deck.indexOf(this), word)
    val token get() = Token(Deck.indexOf(this), word)
}

/** In turn from the one that starts. [mark] is where that is on the plan of the mansion. */
@Serializable
enum class Suspect(override val word: String, internal val mark: Char) : ClueCard {
    SCARLET("Miss Scarlet", 's'),
    MUSTARD("Colonel Mustard", 'm'),
    WHITE("Mrs. White", 'w'),
    GREEN("Mr. Green", 'g'),
    PEACOCK("Mrs. Peacock", 'p'),
    PLUM("Professor Plum", 'u'),
}

@Serializable
enum class Weapon(override val word: String) : ClueCard {
    KNIFE("Knife"),
    CANDLESTICK("Candlestick"),
    REVOLVER("Revolver"),
    ROPE("Rope"),
    PIPE("Lead Pipe"),
    WRENCH("Wrench"),
}

/** [mark] is what it is on the plan of the mansion, and its cell is where in it things stand. */
@Serializable
enum class Room(override val word: String, internal val mark: Char, column: Int, row: Int, columns: Int, rows: Int) : ClueCard {
    STUDY("Study", 'S', 0, 1, 7, 3),
    HALL("Hall", 'H', 9, 2, 6, 4),
    LOUNGE("Lounge", 'L', 17, 1, 7, 4),
    LIBRARY("Library", 'Y', 0, 7, 7, 3),
    BILLIARD_ROOM("Billiard Room", 'B', 0, 13, 6, 4),
    DINING_ROOM("Dining Room", 'D', 16, 10, 8, 5),
    CONSERVATORY("Conservatory", 'C', 0, 20, 6, 4),
    BALLROOM("Ballroom", 'A', 8, 18, 8, 5),
    KITCHEN("Kitchen", 'K', 18, 19, 6, 5),
    ;

    @Transient
    internal val cell = PilePlace.Cell(column, row, Shade.BARE, columns, rows)

    val pile get() = PileId(name)

    /** Where its secret passage leads, if it has one. */
    val passage: Room? get() = passages[this]

    private companion object {
        val passages = listOf(STUDY to KITCHEN, LOUNGE to CONSERVATORY).flatMap { (one, other) -> listOf(one to other, other to one) }.toMap()
    }
}

/** As their pictures lie in order. All but the rooms are also tokens. */
val Deck: List<ClueCard> = Suspect.entries + Weapon.entries + Room.entries
val Tokens: List<ClueCard> = Deck.filter { it !is Room }

/** The board: squares of hallway between rooms. Whatever is on it is in a room or on a square, by the pile that makes it. */
object Mansion {
    /** Each letter is a room, or if it is small where a suspect starts, each dot a square, and each arrow one with a door that way. */
    private val plan = """
        SSSSSS-.-HHHHHH-s-LLLLLL
        SSSSSSS..HHHHHH..LLLLLLL
        SSSSSSS..HHHHHH..LLLLLLL
        SSSSSSS..HHHHHH..LLLLLLL
        -.....^.>HHHHHH..LLLLLLL
        u........HHHHHH..LLLLLLL
        -YYYYY...HHHHHH..^.....-
        YYYYYYY....^^..........m
        YYYYYYY<.#####...v.....-
        YYYYYYY..#####..DDDDDDDD
        -YYYYY...#####..DDDDDDDD
        -v.^.....#####..DDDDDDDD
        BBBBBB...#####.>DDDDDDDD
        BBBBBB...#####..DDDDDDDD
        BBBBBB...#####..DDDDDDDD
        BBBBBB<............DDDDD
        BBBBBB...v....v........-
        -.......AAAAAAAA...v....
        p.......AAAAAAAA..KKKKK-
        -CCCC<.>AAAAAAAA<.KKKKKK
        CCCCCC..AAAAAAAA..KKKKKK
        CCCCCC..AAAAAAAA..KKKKKK
        CCCCCC..AAAAAAAA..KKKKKK
        CCCCCC-...AAAA...-KKKKKK
        ---------gAAAAw---------
    """.trimIndent().lines()

    private val arrows = mapOf('^' to (0 to 1), 'v' to (0 to -1), '<' to (-1 to 0), '>' to (1 to 0))
    private val board = SquareBoard(PrintedBoard.MANSION.columns, PrintedBoard.MANSION.rows)

    private val marks: Map<Square, Char> = board.squares.associateWith { plan[board.cell(it, isTurned = false).row][it.column] }

    /** The hallway, by pile. */
    val squares: Map<PileId, Square> = marks.filterValues { it == '.' || it.isLowerCase() || it in arrows }.keys.associateBy { it.pile }

    val starts: Map<Suspect, PileId> = Suspect.entries.associateWith { suspect -> marks.entries.first { it.value == suspect.mark }.key.pile }

    /** The room that each square with a door is in front of. */
    val doors: Map<PileId, Room> = marks.entries.mapNotNull { (square, mark) ->
        arrows[mark]?.let { (across, up) -> square.pile to Room.entries.first { it.mark == marks[square.toward(across, up)] } }
    }.toMap()

    /** The squares next to each, and those in front of each room. */
    private val beside: Map<PileId, List<PileId>> =
        squares.mapValues { (_, square) -> arrows.values.map { (across, up) -> square.toward(across, up).pile }.filter { it in squares } } + doors.keys.groupBy { doors.getValue(it).pile }

    fun cell(square: Square): PilePlace.Cell = board.cell(square, isTurned = false, Shade.BARE)

    /** Where exactly so many [steps] lead, past none that is [taken] and nowhere twice. Into a room they need not be all of them, but not into the one they started in. */
    fun reach(from: PileId, steps: Int, taken: Set<PileId>): Set<PileId> = buildSet {
        val walked = (taken + from).toMutableSet()

        fun walk(at: PileId, left: Int) {
            if (left == 0) {
                add(at)
                return
            }

            doors[at]?.pile?.takeIf { it != from }?.let(::add)
            for (next in beside.getValue(at)) {
                if (walked.add(next)) {
                    walk(next, left - 1)
                    walked -= next
                }
            }
        }

        walk(from, steps)
    }
}
