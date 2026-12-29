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
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.outlines
import com.sqftware.gamenight.table.playingOn
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.square
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessTest : GameContract<ChessState>(Chess) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cat = Seat(2)

    override fun choose(snapshot: Snapshot, random: Random): Move = snapshot.playingOn(random, oneIn = 50)

    override fun sizes(rules: Rules) = if (rules == Rules.DEFAULT) Chess.players else listOf(2)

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

        return Position(men.toMap(), if (turn == "w") PieceColor.WHITE else PieceColor.BLACK, unmoved.mapTo(mutableSetOf(), ::square), if (passed == "-") emptySet() else setOf(square(passed)))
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

    /** With Ann as white, Bob as red and Cat as black, whose men are each written as "Ke1" is. */
    private fun three(white: String, red: String, black: String, turn: PieceColor = PieceColor.WHITE, unmoved: Set<Square> = emptySet()) =
        ChessState(ann, Position(men(white, PieceColor.WHITE) + men(red, PieceColor.RED) + men(black, PieceColor.BLACK), turn, unmoved, ground = Ground.HEXAGON), said = null)

    private fun ChessState.laidDown() = Chess.view(this, ann).piles.filter { 0 in it.faded }.mapTo(mutableSetOf()) { it.id.name }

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
        val promotes = man.role == ChessRole.PAWN && board.promotes(man.color, step.to)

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
        assertEquals(emptySet<Square>(), game("4k3/8/8/8/4p3/8/3P4/K3R3 w - -").go("d2 d4").position.passed)
        assertEquals(setOf(square("d3")), game("4k3/8/8/8/4p3/8/3P4/K7 w - -").go("d2 d4").position.passed)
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

    /** As the diagrams of George Dekle's rules have them. */
    @Test
    fun withThreeMenGoAsTheRulesPictureThem() {
        fun ChessState.goes(from: String) = steps(from).sorted()

        assertEquals("a4 b4 c4 d4 e4 f1 f10 f11 f12 f2 f3 f9 g4 h4".split(' '), three("Rf4", "", "").goes("f4"))
        assertEquals("c4 c6 d7 e10 j10 j7 k6 k9".split(' '), three("Ni5", "", "").goes("i5"))
        assertEquals("a pawn in the middle takes three ways", "d5 e9 f9 i9".split(' '), three("Pe4", "Nd5", "Pf9 Bi9").goes("e4"))
        assertEquals("b6 b8 c6 c8 d6 d7 d8".split(' '), three("Pc7", "Pb7 Nb8 Nb6 Nd8 Nd6", "").goes("c7"))
        assertEquals("the very middle is crossed to the other color", setOf("a1", "b2", "c3", "d4", "j10", "k11", "l12"), three("Bi9", "", "").steps("i9") - setOf("e10", "f11", "g12", "j5", "k6", "l7"))
    }

    @Test
    fun withThreeEveryLineIsTheSameBothWaysAndEveryArmyHasItsOwnHalfBoard() {
        for (lines in listOf(Hexagon.straight, Hexagon.diagonal)) {
            for ((from, ways) in lines) {
                for (line in ways) {
                    val back = line.lastOrNull()?.let(lines::getValue)?.single { from in it }.orEmpty()
                    assertEquals(from.name, line.dropLast(1).reversed() + listOfNotNull(from.takeIf { line.isNotEmpty() }), back.take(line.size))
                }
            }
        }

        assertEquals(96, Hexagon.squares.toSet().size)
        assertEquals(listOf(20, 20, 20), Hexagon.armies.map { Position.on(Ground.HEXAGON).copy(turn = it).legal.size })
        assertEquals(PrintedBoard.CHESS_FOR_THREE.outlines.keys, Hexagon.squares.mapTo(mutableSetOf()) { it.name })
    }

    @Test
    fun withThreeEachSeesItsOwnMenNearestAndAllGoClockwise() {
        val start = Chess.start(3, Rules.DEFAULT, seed = 5)
        val near = seats(3).map { seat -> Chess.view(start, seat).piles.filter { (it.pieces.singleOrNull() as? Chessman)?.color == start.color(seat) }.map { it.place } }

        assertEquals(near[0].toSet(), near[1].toSet())
        assertEquals(near[0].toSet(), near[2].toSet())
        assertEquals(listOf(PieceColor.WHITE, PieceColor.RED, PieceColor.BLACK), List(3) { start.color(Seat((start.white.index + it) % 3)) })
        assertEquals(List(3) { Seat((start.white.index + it) % 3) }, listOf(start, start.go("e2 e4"), start.go("e2 e4", "d7 d6")).map { it.turn })
    }

    @Test
    fun withThreeAPawnIsPromotedAlongEverySideButItsOwn() {
        fun along(army: PieceColor) = Hexagon.squares.filter { Hexagon.promotes(army, it) }.mapTo(mutableSetOf()) { it.name }

        assertEquals("a8 b8 c8 d8 i8 j8 k8 l8 l5 l6 l7 l9 l10 l11 l12 k12 j12 i12 e12 f12 g12 h12".split(' ').toSet(), along(PieceColor.WHITE))
        assertEquals(listOf(22, 22), listOf(PieceColor.RED, PieceColor.BLACK).map { along(it).size })
        assertEquals(ann, three("Pl10 Ke1", "Kd8", "Ke12").go("l10 l11").turn)
    }

    @Test
    fun withThreeEitherOfTheOthersMayTakeAPawnInPassingUntilItsOwnNextTurn() {
        val passed = three("Ke1 Pe2", "Kd8 Pd4", "Kk12 Pf4").go("e2 e4")
        assertTrue("e3" in passed.steps("d4"))
        assertNull(passed.go("d4 e3").on("e4"))

        val waited = passed.go("d8 d7")
        assertTrue("e3" in waited.steps("f4"))
        assertEquals(listOf(Chessman(ChessRole.PAWN, PieceColor.WHITE)), waited.go("f4 e3").taken(cat))
        assertEquals(emptySet<Square>(), waited.go("k12 k11").position.passed)
    }

    @Test
    fun withThreeAPawnThatStepsAsideWhereAnotherPassedDoesNotTakeIt() {
        val passed = three("Ke1 Pe2", "Kd8 Pd3 Pf4", "Kh12").go("e2 e4")

        assertEquals(Chessman(ChessRole.PAWN, PieceColor.WHITE), passed.go("d3 e3").on("e4"))
        assertNull(passed.go("f4 e3").on("e4"))
        assertEquals("nobody could take it", emptySet<Square>(), three("Ke1 Pe2", "Kd8 Pd3", "Kh12").go("e2 e4").position.passed)
    }

    @Test
    fun withThreeAnyKingCastles() {
        val start = three("Ke1", "Kd8 Ra8 Rl8", "Ke12", PieceColor.RED, unmoved = setOf(square("d8"), square("a8"), square("l8")))
        assertTrue(start.steps("d8").containsAll(setOf("b8", "j8")))

        assertEquals(Chessman(ChessRole.ROOK, PieceColor.RED), start.go("d8 b8").on("c8"))
        assertEquals(Chessman(ChessRole.ROOK, PieceColor.RED), start.go("d8 j8").on("i8"))

        val shuffled = start.run { copy(position = position.copy(isShuffled = true)) }.go("d8 a8")
        assertEquals(listOf(ChessRole.KING, ChessRole.ROOK), listOf("b8", "c8").map { shuffled.on(it)?.role })
    }

    @Test
    fun withThreeTheFirstCheckmateWinsForWhoeverMovedLastToMakeIt() {
        val start = three("Ke1 Rl10 Ri11", "Kd8 Bc4", "Kh12").go("l10 l12")
        assertNull("black has yet to answer", Chess.outcome(start))

        val byWhite = start.go("d8 d7")
        assertEquals(wonBy(setOf(ann), players = 3), Chess.outcome(byWhite))
        assertEquals(Notice("wins by checkmate", ann), byWhite.said)
        assertEquals("only the king in checkmate is laid down", setOf("h12"), byWhite.laidDown())

        assertEquals(Notice("wins by checkmate", bob), start.go("c4 d5").said)
    }

    @Test
    fun withThreeAKingLeftInCheckMayBeTaken() {
        // White's bishop goes out of the way of red's rook, and it is red's turn before black's
        val open = three("Ke1 Bf10", "Kd8 Rf9", "Kf12").go("f10 g9")
        assertEquals(listOf("f12"), Chess.view(open, ann).piles.filter { Glow.THREATENED in it.glow.values }.map { it.id.name })

        val taken = open.go("f9 f12")
        assertEquals(setOf(bob), taken.winners)
        assertEquals(Notice("wins by taking a king", bob), taken.said)

        val withCheck = three("Kd1", "Kd8", "Kf12 Ra8", PieceColor.BLACK).go("a8 d8")
        assertTrue(withCheck.position.isCheck)
        assertEquals("a king that is only in check still stands", emptySet<String>(), withCheck.laidDown())

        val inCheck = three("Kf10 Qc6 Ri5 Rk5", "Kl9 Bl6", "Kj9").go("k5 l5")
        assertEquals("even out of what would be checkmate", setOf(bob), inCheck.go("l6 j9").winners)
        assertTrue("or with a man that is pinned", "a1" in three("Kf11 Rc3 Rj11 Bl6", "Kd8 Bd4", "Ka1").go("c3 d3").steps("d4"))
    }

    @Test
    fun withThreeWhoeverCannotMoveIsPassedOver() {
        val passed = three("Ka1", "Kd8 Qb3", "Kh12", PieceColor.BLACK).go("h12 h11")

        assertNull(Chess.outcome(passed))
        assertEquals(bob, passed.turn)
        assertEquals(Notice("can't move", ann), passed.said)
        assertEquals("once the queen has gone, white can move again", ann, passed.go("b3 b5", "h11 h12").turn)
    }

    @Test
    fun withThreeThereIsNoDrawToOffer() {
        val start = Chess.start(3, Rules.DEFAULT, seed = 1)

        assertTrue(Chess.legalMoves(start, start.turn).all { it is Move.Play })
    }

    @Test
    fun aGameFromBeforeThreeCouldPlayStillKnowsWhichPawnHasPassed() {
        val old = """{"men":[],"passed":{"column":5,"row":5}}"""

        assertEquals(setOf(square("f6")), Json { allowStructuredMapKeys = true }.decodeFromString(Position.serializer(), old).passed)
    }
}
