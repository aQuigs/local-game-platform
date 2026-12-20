package com.sqftware.gamenight.games.chess

import com.sqftware.gamenight.table.ChessRole
import com.sqftware.gamenight.table.Chessman
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.part
import com.sqftware.gamenight.table.square

internal val howToPlay = listOf(
    Lesson("Attack the other player's king so that it can't get away. That's checkmate, and you win.", shows = checkmate),
    Lesson(
        "Each piece moves in the directions shown, and can't go past another piece. Only the knight can jump over others. To take one of the other player's pieces, land on its square. A pawn moves forward, but takes diagonally.",
        title = "How the pieces move",
        shows = moves,
    ),
    Lesson("White goes first, and each turn is one move. Tap a piece and then the square to move it to, or drag it there.", title = "Your turn"),
    Lesson("A pawn can go two squares on its first move. When a pawn gets to the far side of the board, it becomes a queen, or a rook, bishop or knight if you like.", title = "Pawns"),
    Lesson("If your king is attacked, it's in check, and your next move has to stop that. You can never leave your king in check, or move it into check.", title = "Check"),
    Lesson(
        "Once a game, you can move your king two squares toward one of your rooks, and that rook goes to the other side of the king. Neither the king nor that rook can have moved before, and no piece can stand between them. The king can't be in check, or cross a square that is attacked.",
        title = "Castling",
        shows = castling,
    ),
    Lesson("If the other player's pawn goes two squares and lands right beside your pawn, you can take it as if it had gone only one. You can only do this on your very next move.", title = "En passant", shows = enPassant),
    Lesson(
        "The game is a draw if a player can't move but isn't in check, if neither player has enough pieces left to win, if the same position comes up three times, or after 50 moves each with no pawn moved and nothing taken.",
        title = "Draws",
    ),
)

private val checkmate get() = Illustration(
    listOf(Scene(Position(white("Rd8") + black("Kg8 Pf7 Pg7 Ph7"), PieceColor.BLACK).also { check(it.isCheck && it.legal.isEmpty()) }.part("c6", "h8"))),
    "The white rook attacks the black king along the last row. The king can't leave that row, because its own pawns are in the way.",
)

private val moves get() = Illustration(
    ChessRole.entries.reversed().map { role ->
        val prey = if (role == ChessRole.PAWN) black("Pb4 Pd4") else emptyMap()

        Position(white("${role.letter}c3") + prey).run {
            val shown = part("a1", "e5")
            val (takes, goes) = legal.map { it.to }.filter { shown.pile(it.pile) != null }.partition { it in men }

            Scene(shown, role.word, goes = goes.piles, takes = takes.piles)
        }
    },
    "Rooks go straight, bishops diagonally, and queens both ways, as far as the way is clear. Kings go one square any way. Knights go two squares straight and one to the side. Pawns go one square forward, and take one square diagonally forward.",
)

private val castling get() = Position(white("Ke1 Rh1"), unmoved = setOf(square("e1"), square("h1"))).run {
    Illustration(listOf(Scene(part("e1", "h1"), next = then("e1", "g1").part("e1", "h1"))), "The king goes two squares toward the rook, and the rook lands on the square that the king crossed.")
}

private val enPassant: Illustration get() {
    val before = Position(white("Pd5") + black("Pc7"), PieceColor.BLACK)
    val beside = before.then("c7", "c5")

    return Illustration(
        listOf(Scene(before.part("b5", "d7"), "Before"), Scene(beside.part("b5", "d7"), "Black moves"), Scene(beside.then("d5", "c6").part("b5", "d7"), "White takes")),
        "A black pawn goes two squares and lands beside a white pawn. The white pawn takes it by going diagonally to the square that the black pawn crossed.",
        inOrder = true,
    )
}

/** As in how a game is written down, but for a pawn, which goes without one there. */
internal val ChessRole.letter get() = if (this == ChessRole.KNIGHT) 'N' else name.first()

private val List<Square>.piles get() = mapTo(HashSet()) { it.pile }

private fun white(text: String) = men(text, PieceColor.WHITE)

private fun black(text: String) = men(text, PieceColor.BLACK)

private fun men(text: String, color: PieceColor): Map<Square, Chessman> = text.split(" ").associate { man -> square(man.drop(1)) to Chessman(ChessRole.entries.single { it.letter == man.first() }, color) }

/** After a move that the rules allow. */
private fun Position.then(from: String, to: String): Position = after(legal.single { it.from.name == from && it.to.name == to })

/** As white sees it from one corner to the other. */
private fun Position.part(from: String, to: String): TableView {
    val white = Seat(0)
    val (near, far) = listOf(from, to).map { board.cell(square(it), isTurned = false) }

    return Chess.view(ChessState(white, this), white).part(near.column..far.column, far.row..near.row)
}
