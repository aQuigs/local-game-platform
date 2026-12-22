package com.sqftware.gamenight.games.chess

import com.sqftware.gamenight.table.ChessRole
import com.sqftware.gamenight.table.Chessman
import com.sqftware.gamenight.table.EarlyEnd
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.playingOn
import com.sqftware.gamenight.table.square
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessTest : GameContract<ChessState>(Chess) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    override fun choose(snapshot: Snapshot, random: Random): Move = snapshot.playingOn(random, oneIn = 50)

    /** A position in the notation that chess players write it in: each rank from the last, whose turn it is, who may castle where, and where a pawn has passed. */
    private fun position(written: String): Position {
        val (ranks, turn, castling, passed) = written.split(' ')
        val men = ranks.split('/').flatMapIndexed { index, rank ->
            rank.flatMap { if (it.isDigit()) List(it.digitToInt()) { null } else listOf(it) }.mapIndexedNotNull { column, letter ->
                letter?.let { Square(column, 7 - index) to Chessman(ChessRole.entries.single { role -> role.letter == it.uppercaseChar() }, if (it.isUpperCase()) PieceColor.WHITE else PieceColor.BLACK) }
            }
        }
        val unmoved = castling.filter { it != '-' }.flatMap { right ->
            val rank = if (right.isUpperCase()) 1 else 8
            listOf("e$rank", if (right.lowercaseChar() == 'k') "h$rank" else "a$rank")
        }

        return Position(men.toMap(), if (turn == "w") PieceColor.WHITE else PieceColor.BLACK, unmoved.mapTo(mutableSetOf(), ::square), if (passed == "-") null else square(passed))
    }


    /** As [position], where castling is written as Chess960 is, by the files of the rooks that may. */
    private fun shuffled(written: String): Position {
        val (ranks, turn, castling, passed) = written.split(' ')
        val unshuffled = position("$ranks $turn - $passed")
        val unmoved = castling.filter { it != '-' }.flatMap { file ->
            val row = if (file.isUpperCase()) 0 else 7
            val king = unshuffled.men.entries.single { (square, man) -> square.row == row && man.role == ChessRole.KING }.key

            listOf(king, Square(file.lowercaseChar() - 'a', row))
        }

        return unshuffled.copy(unmoved = unmoved.toSet(), isShuffled = true)
    }

    /** With Ann as white. */
    private fun game(written: String) = ChessState(ann, position(written), said = null)

    private fun game960(written: String) = ChessState(ann, shuffled(written), said = null)

    private fun ChessState.make(move: Move, seat: Seat = turn) = Chess.making(this, seat, move)

    private fun ChessState.go(vararg steps: String) = steps.fold(this) { state, step ->
        val (from, to) = step.split(' ')

        state.make(Chess.legalMoves(state, state.turn).single { it is Move.Play && it.from.name == from && it.to.name == to })
    }

    private fun ChessState.steps(from: String) = Chess.legalMoves(this, turn).filterIsInstance<Move.Play>().filter { it.from.name == from }.mapTo(mutableSetOf()) { it.to.name }

    private fun ChessState.on(name: String) = position.men[square(name)]

    private fun ChessState.taken(seat: Seat) = Chess.view(this, seat).piles.single { it.id == PileId("taken", seat) }.pieces

    private fun wonBy(seat: Seat) = outcomeOf(listOf(setOf(seat), setOf(seat.other)))

    private val draw = wonBy(setOf(ann, bob))

    /** How many ways there are to play on from here for so many moves. */
    private fun Position.ways(moves: Int): Int = legal.sumOf { step ->
        val man = men.getValue(step.from)
        val promotes = man.role == ChessRole.PAWN && step.to.row == man.color.lastRow

        when {
            // The last move need not be made to be counted
            moves == 1 -> if (promotes) Chess.promotions.size else 1
            promotes -> after(step).let { after -> Chess.promotions.keys.sumOf { after.copy(men = after.men + (step.to to man.copy(role = it))).ways(moves - 1) } }
            else -> after(step).ways(moves - 1)
        }
    }

    /** The counts that everyone who has written the rules of chess checks theirs by. Between them these positions have every odd move there is. */
    @Test
    fun thereAreAsManyWaysToPlayOnAsThereShouldBe() {
        val known = mapOf(
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq -" to listOf(20, 400, 8902),
            "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq -" to listOf(48, 2039),
            "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - -" to listOf(14, 191, 2812),
            "r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq -" to listOf(6, 264, 9467),
            "rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ -" to listOf(44, 1486),
        )

        for ((written, counts) in known) {
            assertEquals(written, counts, counts.indices.map { position(written).ways(it + 1) })
        }
    }

    @Test
    fun whiteGoesFirstAndEitherSeatMayBeWhiteAndSeesItsOwnMenNearest() {
        val starts = (1L..20L).map { Chess.start(2, Rules.DEFAULT, it) }

        assertTrue(starts.all { it.turn == it.white })
        assertEquals(setOf(ann, bob), starts.mapTo(mutableSetOf()) { it.white })
        assertEquals(position("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq -"), starts.first().position)

        for (start in starts) {
            val near = Chess.view(start, start.white).piles.single { it.id == PileId("e1") }.place as PilePlace.Cell
            val far = Chess.view(start, start.white.other).piles.single { it.id == PileId("e1") }.place as PilePlace.Cell

            assertEquals(listOf(4 to 7, 3 to 0), listOf(near, far).map { it.column to it.row })
        }
    }

    @Test
    fun aManThatIsTakenIsItsTakersAndTheSquaresOfTheMoveGlow() {
        val taken = game("4k3/8/8/3p4/4P3/8/8/4K3 w - -").go("e4 d5")

        assertEquals(listOf(Chessman(ChessRole.PAWN, PieceColor.BLACK)), taken.taken(ann))
        assertEquals(setOf("e4", "d5"), Chess.view(taken, ann).piles.filter { it.glow[0] == Glow.MOVED }.mapTo(mutableSetOf()) { it.id.name })
    }

    @Test
    fun aPawnTakenInPassingIsTakenFromWhereItStands() {
        val passed = game("4k3/3p4/8/4P3/8/8/8/4K3 b - -").go("d7 d5")
        assertEquals(setOf("e6", "d6"), passed.steps("e5"))

        val taken = passed.go("e5 d6")
        assertNull(taken.on("d5"))
        assertEquals(listOf(Chessman(ChessRole.PAWN, PieceColor.BLACK)), taken.taken(ann))
        assertEquals(setOf("e6"), passed.go("e1 e2", "e8 e7").steps("e5"))
    }

    @Test
    fun thereAreAsManyWaysToPlayOnInChess960AsThereShouldBe() {
        val known = mapOf(
            "bqnb1rkr/pp3ppp/3ppn2/2p5/5P2/P2P4/NPP1P1PP/BQ1BNRKR w HFhf -" to listOf(21, 528, 12189),
            "2nnrbkr/p1qppppp/8/1ppb4/6PP/3PP3/PPP2P2/BQNNRBKR w HEhe -" to listOf(21, 807, 18002),
            "b1q1rrkb/pppppppp/3nn3/8/P7/1PPP4/4PPPP/BQNNRKRB w GE -" to listOf(20, 479, 10471),
            "qbbnnrkr/2pp2pp/p7/1p2pp2/8/P3PP2/1PPP1KPP/QBBNNR1R w hf -" to listOf(22, 593, 13440),
            "1nbbnrkr/p1p1ppp1/3p4/1p3P1p/3Pq2P/8/PPP1P1P1/QNBBNRKR w HFhf -" to listOf(28, 1120),
            "qnbnr1kr/ppp1b1pp/4p3/3p1p2/8/2NPP3/PPP1BPPP/QNB1R1KR w HEhe -" to listOf(29, 899),
        )

        for ((written, counts) in known) {
            assertEquals(written, counts, counts.indices.map { shuffled(written).ways(it + 1) })
        }
    }

    @Test
    fun chess960ShufflesTheMenBehindThePawnsAlikeForBothSides() {
        val ranks = (1L..300).map { seed ->
            val men = Chess.start(2, Rules.DEFAULT.with(Chess.chess960, true), seed).position.men
            val white = (0..7).map { men.getValue(Square(it, 0)).role }
            val rooks = white.indices.filter { white[it] == ChessRole.ROOK }

            assertEquals(white, (0..7).map { men.getValue(Square(it, 7)).role })
            assertEquals("a bishop on each color", listOf(0, 1), white.indices.filter { white[it] == ChessRole.BISHOP }.map { it % 2 }.sorted())
            assertTrue("the king between the rooks", white.indexOf(ChessRole.KING) in rooks.first()..rooks.last())
            white
        }

        assertTrue(ranks.toSet().size > 200)
        assertEquals(Position.START, Chess.start(2, Rules.DEFAULT, seed = 1).position)
    }

    @Test
    fun inChess960AKingCastlesOntoItsRookAndBothEndWhereTheyWouldInChess() {
        val king = Chessman(ChessRole.KING, PieceColor.WHITE)
        val rook = Chessman(ChessRole.ROOK, PieceColor.WHITE)
        fun ChessState.row() = (0..7).map { position.men[Square(it, 0)] }
        val start = game960("4k3/8/8/8/8/8/8/RK5R w AH -")

        assertTrue(start.steps("b1").containsAll(setOf("a1", "h1")))
        assertEquals(listOf(null, null, king, rook, null, null, null, rook), start.go("b1 a1").row())
        assertEquals(listOf(rook, null, null, null, null, rook, king, null), start.go("b1 h1").row())
        assertEquals("a king already where it ends", listOf(rook, null, null, null, null, rook, king, null), game960("4k3/8/8/8/8/8/8/R5KR w AH -").go("g1 h1").row())
        assertEquals("nothing taken", emptyList<Chessman>(), start.go("b1 a1").taken(ann))
        assertEquals("where the king went from and to glow", setOf("b1", "c1"), Chess.view(start.go("b1 a1"), ann).piles.filter { it.glow[0] == Glow.MOVED }.mapTo(mutableSetOf()) { it.id.name })
        assertEquals("a king that stays, its rook", setOf("h1", "f1"), Chess.view(game960("4k3/8/8/8/8/8/8/R5KR w AH -").go("g1 h1"), ann).piles.filter { it.glow[0] == Glow.MOVED }.mapTo(mutableSetOf()) { it.id.name })

        assertEquals("a knight where the king goes", setOf("a2", "b2", "c2"), game960("4k3/8/8/8/8/8/8/RKN4R w AH -").steps("b1"))
        assertEquals("a square the king crosses is attacked", setOf("a1", "a2", "b2", "c1", "c2"), game960("4kr2/8/8/8/8/8/8/RK5R w AH -").steps("b1"))
    }

    @Test
    fun aKingThatCastlesTakesItsRookAlong() {
        val start = game("4k3/8/8/8/8/8/8/R3K2R w KQ -")
        assertTrue(start.steps("e1").containsAll(setOf("c1", "g1")))

        val rook = Chessman(ChessRole.ROOK, PieceColor.WHITE)
        assertEquals(listOf(rook, null), start.go("e1 g1").let { listOf(it.on("f1"), it.on("h1")) })
        assertEquals(listOf(rook, null), start.go("e1 c1").let { listOf(it.on("d1"), it.on("a1")) })
        assertEquals(setOf("d1", "f1", "d2", "e2", "f2"), start.go("e1 e2", "e8 d8", "e2 e1", "d8 e8").steps("e1"))
    }

    @Test
    fun aPawnOnTheLastRowBecomesWhatItsPlayerSays() {
        val arrived = game("8/P6k/8/8/8/8/8/4K3 w - -").go("a7 a8")

        assertEquals(ann, arrived.turn)
        assertEquals(Chess.promotions.values.toList(), Chess.legalMoves(arrived, ann))
        assertEquals(emptyList<Move>(), Chess.legalMoves(arrived, bob))

        val promoted = arrived.make(Chess.promotions.getValue(ChessRole.KNIGHT))
        assertEquals(Chessman(ChessRole.KNIGHT, PieceColor.WHITE), promoted.on("a8"))
        assertEquals(bob, promoted.turn)
    }

    @Test
    fun checkIsSaidAndHasToBeStopped() {
        val check = game("4k3/8/8/8/8/8/3r4/R3K3 b Q -").go("d2 e2")

        assertEquals(Notice("is in check", ann), check.said)
        assertEquals(listOf("e1"), Chess.view(check, bob).piles.filter { Glow.THREATENED in it.glow.values }.map { it.id.name })
        assertEquals(setOf("e1 e2", "e1 d1", "e1 f1"), check.position.legal.mapTo(mutableSetOf()) { "${it.from.name} ${it.to.name}" })
    }

    @Test
    fun checkmateWins() {
        val mate = game("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq -").go("f2 f3", "e7 e5", "g2 g4", "d8 h4")

        assertEquals(wonBy(bob), Chess.outcome(mate))
        assertEquals(Notice("wins by checkmate", bob), mate.said)
        assertEquals(setOf(0), Chess.view(mate, ann).piles.single { it.id == PileId("e1") }.faded)
    }

    @Test
    fun aPlayerWithNoMoveWhoIsNotInCheckDraws() {
        assertEquals(draw, Chess.outcome(game("7k/5K2/8/6Q1/8/8/8/8 w - -").go("g5 g6")))
    }

    @Test
    fun tooFewMenToWinIsADraw() {
        for (left in listOf("8/8/8/3k4/8/8/8/3K4", "8/8/8/3k4/5B2/8/8/4K3", "8/8/8/3k4/5N2/8/8/4K3", "8/8/8/3k4/5B2/8/3b4/4K3")) {
            assertTrue(left, position("$left w - -").isDead)
        }
        for (left in listOf("8/8/8/3k4/5P2/8/8/4K3", "8/8/8/3k4/5R2/8/8/4K3", "8/8/8/3k4/4NN2/8/8/4K3", "8/8/8/3k4/4BB2/8/8/4K3")) {
            assertTrue(left, !position("$left w - -").isDead)
        }
    }

    @Test
    fun theSamePositionThreeTimesIsADraw() {
        val around = arrayOf("e1 e2", "e8 e7", "e2 e1", "e7 e8")
        val twice = game("4k3/p7/8/8/8/8/P7/4K3 w - -").go(*around)

        assertNull(Chess.outcome(twice))
        assertEquals(draw, Chess.outcome(twice.go(*around)))
    }

    @Test
    fun aPositionIsTheSameWhicheverMenHaveMovedOnceTheyCannotCastle() {
        val castled = game("r3k2r/p4p1p/8/8/8/8/P4P1P/R3K2R w KQkq -").go("e1 g1", "e8 g8")
        val around = arrayOf("g1 h1", "g8 h8", "h1 g1", "h8 g8")

        assertEquals(draw, Chess.outcome(castled.go(*around).go(*around)))
    }

    @Test
    fun aPawnPassedByOneThatIsPinnedMightAsWellNotHaveMovedTwo() {
        assertNull(game("4k3/8/8/8/4p3/8/3P4/K3R3 w - -").go("d2 d4").position.passed)
        assertEquals(square("d3"), game("4k3/8/8/8/4p3/8/3P4/K7 w - -").go("d2 d4").position.passed)
    }

    @Test
    fun fiftyMovesEachWithNoPawnMovedAndNothingTakenIsADraw() {
        val late = game("4k3/p7/8/8/8/8/P7/4K3 w - -").copy(quiet = 99)

        assertEquals(draw, Chess.outcome(late.go("e1 e2")))
        assertNull(Chess.outcome(late.go("a2 a3")))
    }

    @Test
    fun eitherPlayerMayOfferADraw() {
        val start = game("4k3/p7/8/8/8/8/P7/4K3 w - -")

        assertEquals(draw, Chess.outcome(start.make(EarlyEnd.DRAW.ask).make(EarlyEnd.DRAW.yes, bob)))
    }
}
