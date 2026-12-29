package com.sqftware.gamenight.games.stratego

import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Point
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.cellAt
import com.sqftware.gamenight.table.cellFor
import com.sqftware.gamenight.table.outlines
import com.sqftware.gamenight.table.square

/** Where armies meet: its spaces, and how they lie to each other. */
internal interface Field {
    /** Where a soldier may stand. */
    val spaces: Collection<Square>

    /** What lies each way from a space, the nearest first, with the lakes between. */
    val lines: Map<Square, List<List<Square>>>

    /** Where one step goes from it. */
    val beside: Map<Square, List<Square>>

    /** The wall of a castle, all of which is one space, and the tower in it, if there is one. */
    val wall: Square? get() = null
    val tower: Square? get() = null
}

/** The usual one, for two. */
internal object Meadow : Field {
    private val ways = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
    private val lakes = listOf(2, 3, 6, 7).flatMap { column -> listOf(4, 5).map { Square(column, it) } }

    override val spaces = board.squares.toSet() - lakes
    override val lines = spaces.associateWith { from -> ways.map { (across, up) -> from.line(across, up).takeWhile { it in board }.toList() }.filter { it.isNotEmpty() } }
    override val beside = nearest(lines)
}

/** The first space on each of the [lines] from one, but for a lake. */
private fun nearest(lines: Map<Square, List<List<Square>>>) = lines.mapValues { (_, each) -> each.map { it.first() }.filter { it in lines }.distinct() }

/** How many spaces an army has abreast. */
internal const val FILES = 7

/** How wide a flag is that a soldier holds, in cells of the board. */
private const val FLAG = 7

/** Spaces that each lie in line with those before and after them. One that [isLoop] goes on from its end to its start. */
private class Track(private val spaces: List<Square>, private val isLoop: Boolean = false) {
    /** What lies each way from [space] on it. */
    fun lines(space: Square): List<List<Square>> {
        val at = spaces.indexOf(space)
        if (at < 0) return emptyList()
        val (before, after) = spaces.take(at).reversed() to spaces.drop(at + 1)

        return if (isLoop) listOf(after + before.reversed(), before + after.reversed()) else listOf(before, after)
    }
}

/**
 * One for an army on each side of its [print], laid out as in Jumbo's Stratego 4, around a castle or else a lake. The armies go clockwise, and each has a [homes] of
 * three rows of seven, from the left of the row at its back. A soldier is as wide as [man], in cells of the board. One on the wall stands [far] from the
 * middle, in thousandths of the board.
 */
internal class Ground private constructor(val print: PrintedBoard, private val homes: List<List<Square>>, tracks: List<Track>, private val man: Int, private val far: Int) : Field {
    override val spaces = print.outlines.keys.map(::square).toSet()
    override val wall = WALL.takeIf { it in spaces }
    override val tower = TOWER.takeIf { it in spaces }
    override val lines = spaces.associateWith { space -> tracks.flatMap { it.lines(space) }.filter { it.isNotEmpty() } }
    override val beside = nearest(lines).let { if (wall == null || tower == null) it else it + (wall to it.getValue(wall) + tower) }

    fun home(army: Int): List<Square> = homes[army]

    /** The space where an army's flag starts. */
    fun flag(army: Int): Square = homes[army][FILES / 2]

    /** The one that its soldiers come back to, and that is empty until then. */
    fun camp(army: Int): Square = homes[army][FILES + FILES / 2]

    private val cells by lazy {
        homes.indices.map { army ->
            spaces.associateWith { if (it == wall) print.cellAt(Point(500, 500 + far), man, man).copy(shade = Shade.OUTLINED) else print.cellFor(army, it.name, man) }
        }
    }

    /** Where a soldier on [space] then lies. On the wall, that is in front of the tower. */
    fun cell(space: Square, army: Int): PilePlace.Cell = cells[army].getValue(space)

    /** Where a flag stands there, with so many others there before it: in a corner, or in the middle of a space with nothing else on it. */
    fun flagCell(space: Square, army: Int, before: Int, isAlone: Boolean): PilePlace.Cell {
        val cell = cell(space, army)
        // Down the right first, for the rest of a number to be seen
        val (right, down) = listOf(1 to 0, 1 to 1, 0 to 0, 0 to 1)[before]

        // A space and what stands on it are never as large as each other
        return if (isAlone) bare(cell.column + 1, cell.row + 1, cell.columns - 2, cell.rows - 2) else bare(cell.column + (cell.columns - FLAG) * right, cell.row + (cell.rows - FLAG) * down, FLAG, FLAG)
    }

    companion object {
        private val WALL = square("h8")
        private val TOWER = square("h9")

        /** Its lines bend where the board does. Without a castle, what they run into in the middle is as good as a lake. */
        private fun forThree(print: PrintedBoard): Ground {
            // By how far a space is from the left of an army's home and from its back
            fun at(army: Int, file: Int, row: Int) = Square(army % 3 * 8 + file, row)

            val tracks = (0..2).flatMap { army ->
                fun ahead(file: Int, rows: Int) = List(rows) { at(army, file, it) }
                // Into the home of the next army around, whose right is at this one's left
                fun home(file: Int, rows: Int) = List(rows) { at(army + 1, file, rows - 1 - it) }
                val pond = at(army, 0, 5)

                List(4) { row -> List(FILES) { at(army, it, row) } } +
                    (2..4).map { ahead(it, 6) + WALL } +
                    listOf(ahead(0, 6) + home(6, 5), ahead(1, 6) + home(5, 6), listOf(pond, at(army, 1, 5), at(army, 2, 5), WALL), listOf(pond, at(army + 1, 5, 5), at(army + 1, 4, 5), WALL))
            }
            val around = listOf(
                (0..2).flatMap { army -> (6 downTo 0).map { at(army, it, 4) } + at(army, 7, 4) },
                (0..2).flatMap { army -> (4 downTo 2).map { at(army, it, 5) } },
            )

            return Ground(
                print,
                homes = List(3) { army -> List(3 * FILES) { at(army, it % FILES, it / FILES) } },
                tracks = tracks.map { Track(it) } + around.map { Track(it, isLoop = true) },
                man = 11,
                far = 64,
            )
        }

        private fun forFour(print: PrintedBoard): Ground {
            val (last, middle) = 14 to 6..8
            val lakes = listOf(4, last - 4).flatMap { at -> middle.flatMap { listOf(Square(at, it), Square(it, at)) } }.toSet()
            val open = print.outlines.keys.map(::square).toSet() - WALL - TOWER + lakes

            // Each row and column, which the castle cuts in two
            val tracks = (0..last).flatMap { at ->
                listOf<(Int) -> Square>({ Square(it, at) }, { Square(at, it) }).flatMap { on ->
                    if (at in middle) listOf((0 until middle.first).map(on) + WALL, (last downTo middle.last + 1).map(on) + WALL) else listOf((0..last).map(on).filter { it in open })
                }
            }

            return Ground(
                print,
                homes = List(4) { army -> List(3 * FILES) { place -> generateSequence(Square(4 + place % FILES, place / FILES)) { Square(it.row, last - it.column) }.elementAt(army) } },
                tracks = tracks.map { Track(it) },
                man = 12,
                far = 70,
            )
        }

        private val withCastle = mapOf(3 to lazy { forThree(PrintedBoard.STRATEGO_FOR_THREE) }, 4 to lazy { forFour(PrintedBoard.STRATEGO_FOR_FOUR) })
        private val withLake = mapOf(3 to lazy { forThree(PrintedBoard.STRATEGO_LAKE_FOR_THREE) }, 4 to lazy { forFour(PrintedBoard.STRATEGO_LAKE_FOR_FOUR) })

        fun of(armies: Int, hasCastle: Boolean): Ground = (if (hasCastle) withCastle else withLake).getValue(armies).value
    }
}
