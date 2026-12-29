package com.sqftware.gamenight.games.chess

import com.sqftware.gamenight.table.ChessRole
import com.sqftware.gamenight.table.Chessman
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.later
import com.sqftware.gamenight.table.part
import com.sqftware.gamenight.table.square
import kotlin.random.Random

internal fun lessons(rules: Rules) = listOfNotNull(
    Lesson("Attack another player's king so that it can't get away. That's checkmate, and you win.", shows = checkmate),
    Lesson(
        "The pieces behind the pawns start in a shuffled order, the same for every player, with a bishop on each color and the king somewhere between the rooks.",
        title = "Chess960",
        shows = Illustration(listOf(Scene(Position.shuffled(Random(960)).part("a1", "h2"))), "One of the 960 ways the pieces can start."),
    ).takeIf { rules[Chess.chess960] },
    Lesson(
        "Each piece moves in the directions shown, and can't go past another piece. Only the knight can jump over others. To take another player's piece, land on its square. A pawn moves forward, but takes diagonally.",
        title = "How the pieces move",
        shows = moves,
    ),
    Lesson("White goes first, and each turn is one move. Tap a piece and then the square to move it to, or drag it there.", title = "Your turn"),
    Lesson("A pawn can go two squares on its first move. When a pawn gets to the far side of the board, it becomes a queen, or a rook, bishop or knight if you like.", title = "Pawns"),
    Lesson("If your king is attacked, it's in check, and your next move has to stop that. You can never leave your king in check, or move it into check.", title = "Check"),
    Lesson(
        if (rules[Chess.chess960]) {
            "Once a game, you can move your king onto one of your rooks to castle. They end up where they would in regular chess: the king on the g-file with the rook on the f-file, or the king on the c-file with the rook on the d-file. " +
                "Neither can have moved before, and no other piece can stand where either goes or crosses. The king can't be in check, or cross or land on a square that is attacked."
        } else {
            "Once a game, you can move your king two squares toward one of your rooks, and that rook goes to the other side of the king. Neither the king nor that rook can have moved before, and no piece can stand between them. The king can't be in check, or cross a square that is attacked."
        },
        title = "Castling",
        shows = if (rules[Chess.chess960]) castlingShuffled else castling,
    ),
    Lesson("If another player's pawn goes two squares and lands right beside your pawn, you can take it as if it had gone only one. You can only do this on your very next move.", title = "En passant", shows = enPassant),
    Lesson(
        "The game is a draw if a player can't move but isn't in check, if neither player has enough pieces left to win, if the same position comes up three times, or after 50 moves each with no pawn moved and nothing taken.",
        title = "Draws",
    ),
    Lesson(
        "The first to checkmate either of the others wins, which is decided when that king's player has to move. If two of you attack it, whoever of them moved last wins. You also win if you can take a king. " +
            "If you can't move but aren't in check, you miss your turns until you can.",
        title = "Three players",
        shows = three,
    ),
    Lesson(
        "The pieces move as they always do, along lines that bend in the middle of the board. Through the very middle, a bishop or queen comes out on a square of the other color.",
        title = "Lines with three players",
        shows = lines,
    ),
    Lesson(
        "Once a pawn has left your part of the board, it can move and take in more ways, but it can't go back into your part. It's promoted along either other player's side, and along the side between them.",
        title = "Pawns with three players",
        shows = pawnAbroad,
    ),
)

private val checkmate get() = Illustration(
    listOf(Scene(Position(white("Rd8") + black("Kg8 Pf7 Pg7 Ph7"), PieceColor.BLACK).also { check(it.isCheckmate) }.part("c6", "h8"))),
    "The white rook attacks the black king along the last row. The king can't leave that row, because its own pawns are in the way.",
)

private val moves get() = Illustration(
    ChessRole.entries.reversed().map { role ->
        val prey = if (role == ChessRole.PAWN) black("Pb4 Pd4") else emptyMap()

        Position(white("${role.letter}c3") + prey).run { going(part("a1", "e5")) }
    },
    "Rooks go straight, bishops diagonally, and queens both ways, as far as the way is clear. Kings go one square any way. Knights go two squares straight and one to the side. Pawns go one square forward, and take one square diagonally forward.",
)

private val castling get() = Position(white("Ke1 Rh1"), unmoved = setOf(square("e1"), square("h1"))).run {
    Illustration(listOf(Scene(part("e1", "h1"), next = then("e1", "g1").part("e1", "h1"))), "The king goes two squares toward the rook, and the rook lands on the square that the king crossed.")
}

private val castlingShuffled get() = Position(white("Kb1 Ra1"), unmoved = setOf(square("b1"), square("a1")), isShuffled = true).run {
    Illustration(listOf(Scene(part("a1", "d1"), next = then("b1", "a1").part("a1", "d1"))), "The king moves onto the rook, and they end up where they would in regular chess: the king on c1, and the rook on d1.")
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

private val three get() = Illustration(
    later { listOf(Scene(Position.on(Ground.HEXAGON).seen(0 until Hexagon.print.columns, 0 until Hexagon.print.rows))) },
    "The board is a hexagon, with an army along every other side of it: white, then red and then black, clockwise. Each queen starts left of its king.",
)

private val lines get() = Illustration(
    later { listOf("Rf4", "Bi9", "Ni5").map { Position(white(it), ground = Ground.HEXAGON).run { going(seen(32..167, 32..167)) } } },
    "A rook goes to the middle of the board, where the file it is on bends toward another player's side. A bishop in the very middle goes straight across it, to a square of the other color. A knight goes two squares straight and one to the side, wherever that leads.",
)

private val pawnAbroad get() = Illustration(
    later { listOf(Position(white("Pc7") + red("Bd8 Pb7 Nd6"), ground = Ground.HEXAGON).run { going(seen(2..97, 60..121)) }) },
    "A white pawn in red's part of the board can go one square forward, back or sideways, unless another piece stands there. It can take on every diagonal.",
)

/** As in how a game is written down, but for a pawn, which goes without one there. */
internal val ChessRole.letter get() = if (this == ChessRole.KNIGHT) 'N' else name.first()

private val List<Square>.piles get() = mapTo(HashSet()) { it.pile }

private fun white(text: String) = men(text, PieceColor.WHITE)

private fun black(text: String) = men(text, PieceColor.BLACK)

private fun red(text: String) = men(text, PieceColor.RED)

internal fun men(text: String, color: PieceColor): Map<Square, Chessman> = text.split(" ").filter { it.isNotEmpty() }.associate { man -> square(man.drop(1)) to Chessman(ChessRole.entries.single { it.letter == man.first() }, color) }

/** After a move that the rules allow. */
private fun Position.then(from: String, to: String): Position = after(legal.single { it.from.name == from && it.to.name == to })

/** As white sees it, in these [columns] and [rows] of the board. */
private fun Position.seen(columns: IntRange, rows: IntRange): TableView = Chess.view(ChessState(Seat(0), this), Seat(0)).part(columns, rows)

/** And from one corner to the other. */
private fun Position.part(from: String, to: String): TableView {
    val (near, far) = listOf(from, to).map { board.cell(square(it), PieceColor.WHITE) }

    return seen(near.column..far.column, far.row..near.row)
}

/** Where white's first man can go, on what is [shown] of the board. */
private fun Position.going(shown: TableView): Scene {
    val (takes, goes) = legal.map { it.to }.filter { shown.pile(it.pile) != null }.partition { it in men }

    return Scene(shown, men.values.first().role.word, goes = goes.piles, takes = takes.piles)
}
