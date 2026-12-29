package com.sqftware.gamenight.games.bananagrams

import com.sqftware.gamenight.table.EarlyEnd
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.letterGrid
import com.sqftware.gamenight.table.letterTilesOf
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.words.spelled
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BananagramsTest : GameContract<BananagramsState>(Bananagrams) {
    private val ann = Seat(0)
    private val bea = Seat(1)
    private val cal = Seat(2)
    private val checked = Rules.DEFAULT.with(Bananagrams.rottenOption, false)
    private val cafe = Rules.DEFAULT.with(Bananagrams.peelOption, false)

    override val seeds = 1L..1L

    /** Now and then anything but another tile, which is mostly to resign, or every game would go through all 144. */
    override fun choose(snapshot: Snapshot, random: Random): Move {
        val others = snapshot.moves.filter { it !is Move.Arrange }

        return (if (random.nextInt(30) == 0) others.randomOrNull(random) else null) ?: checkNotNull(snapshot.sensibleMove(random))
    }

    private fun dealt(vararg hands: String, bunch: String = "", rules: Rules = Rules.DEFAULT) =
        BananagramsState(rules, hands.map { Hand(letterTilesOf(it)) }, letterTilesOf(bunch), isSplit = true)

    private fun BananagramsState.make(move: Move, by: Seat = ann) = Bananagrams.play(this, by, move)

    private fun BananagramsState.move(position: Int, from: PileId, to: PileId, by: Seat = ann) = make(Move.Play(from, listOf(position), to, most = 1), by)

    /** Tile by tile from one square on, in the order they are held. */
    private fun BananagramsState.lay(count: Int, column: Int = 2, row: Int = -2, isDown: Boolean = false, by: Seat = ann) =
        (0 until count).fold(this) { state, at -> state.move(0, Bananagrams.hand(by), Bananagrams.pile(if (isDown) Square(column, row - at) else Square(column + at, row), by), by) }

    private fun BananagramsState.ended() = generateSequence(this, Bananagrams::onward).last()

    private fun BananagramsState.says(by: Seat = ann) = Bananagrams.legalMoves(this, by).filterIsInstance<Move.Say>() - EarlyEnd.RESIGNING.ask

    private fun BananagramsState.held(seat: Seat) = hands[seat.index].held.map { it.letter }.joinToString("")

    @Test
    fun everyoneStartsWithAsManyTilesAsTheRulesSay() {
        for ((players, each) in listOf(1 to 21, 2 to 21, 4 to 21, 5 to 15, 6 to 15, 7 to 11, 8 to 11, 9 to 11, 40 to 11)) {
            val state = Bananagrams.start(players, Rules.DEFAULT, seed = 1)

            assertEquals("$players players", List(players) { each }, state.hands.map { it.held.size })
            assertEquals("$players players", if (players <= 8) 144 else if (players == 9) 288 else 720, state.hands.sumOf { it.held.size } + state.bunch.size)
        }
    }

    @Test
    fun nobodySeesTheirTilesUntilSomeoneCallsSplit() {
        val dealt = Bananagrams.start(2, Rules.DEFAULT, seed = 1)
        fun BananagramsState.seen(seat: Seat) = Bananagrams.view(this, seat).piles.single { it.id == Bananagrams.hand(seat) }.pieces

        assertTrue(seats(2).all { seat -> dealt.seen(seat).all { it == null } })
        assertTrue(seats(2).all { seat -> null !in dealt.make(Bananagrams.split, bea).seen(seat) })
    }

    @Test
    fun aTileGoesAnywhereAndBackAgain() {
        val laid = dealt("CAT", "DOG").lay(3)
        val (c, elsewhere) = Bananagrams.pile(Square(2, -2), ann) to Bananagrams.pile(Square(5, -7), ann)

        val moved = laid.move(0, c, elsewhere)
        assertEquals(setOf(Square(5, -7), Square(3, -2), Square(4, -2)), moved.hands.first().grid.laid.keys)
        assertEquals("C", moved.move(0, elsewhere, Bananagrams.hand(ann)).held(ann))
    }

    @Test
    fun whoeverUsesUpTheirTilesHasEveryoneDrawAnother() {
        val dealt = dealt("CAT", "DOG", bunch = "XYZ")
        assertEquals("with tiles left", emptyList<Move>(), dealt.lay(2).says())

        val peeled = dealt.lay(3).also { assertEquals(listOf(Bananagrams.peel), it.says()) }.make(Bananagrams.peel)
        assertEquals(listOf("X", "DOGY", "Z"), listOf(peeled.held(ann), peeled.held(bea), peeled.bunch.joinToString("") { "${it.letter}" }))
    }

    @Test
    fun wordsThatDoNotJoinAreNotDone() {
        val apart = dealt("CATDO", "DOG").lay(3).lay(2, row = -5)

        assertEquals(emptyList<Move>(), apart.says())
        assertEquals("Join all your words", Bananagrams.view(apart, ann).notice?.text)
    }

    @Test
    fun aMoveMadeBeforeAnotherPlayersPeelIsStillGood() {
        fun Match<BananagramsState>.made(move: Move, by: Seat, seen: Int = version) = checkNotNull(play(by, move, seen)) { "$move is not taken" }
        fun first(seat: Seat, square: Square) = Move.Play(Bananagrams.hand(seat), listOf(0), Bananagrams.pile(square, seat), most = 1)

        val split = Match.start(Bananagrams, 2, Rules.DEFAULT, seed = 1).made(Bananagrams.split, ann)
        val done = (0 until 21).fold(split) { match, at -> match.made(first(bea, Square(1 + at % 10, -1 - at / 10)), bea) }
        val peeled = done.made(Bananagrams.peel, bea)
        val laid = peeled.made(first(ann, Square(2, -2)), ann, seen = split.version)

        assertEquals(21, laid.state.hands.first().held.size)
        assertEquals("once its own player has moved", null, laid.play(ann, first(ann, Square(3, -2)), seen = split.version))
    }

    @Test
    fun aDumpedTileCostsThree() {
        val dumped = dealt("QAT", "DOG", bunch = "EEES").move(0, Bananagrams.hand(ann), Bananagrams.bunch)

        assertEquals("ATEEE", dumped.held(ann))
        assertEquals(setOf('Q', 'S'), dumped.bunch.map { it.letter }.toSet())
        assertEquals("DOG", dumped.held(bea))
        assertFalse("with too few left", Bananagrams.legalMoves(dumped, ann).filterIsInstance<Move.Arrange>().any { Bananagrams.bunch in it.to })
    }

    @Test
    fun onceTooFewAreLeftToGoAroundTheFirstDoneWins() {
        val called = dealt("CAT", "DOG", "PIG", bunch = "XY").lay(3).also { assertEquals(listOf(Bananagrams.bananas), it.says()) }.make(Bananagrams.bananas)
        assertEquals("before their words are read", null, Bananagrams.outcome(called))

        val ended = called.ended()
        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bea, cal))), Bananagrams.outcome(ended))
        assertTrue("everyone sees them", Bananagrams.view(ended, bea).piles.any { it.id == Bananagrams.pile(Square(2, -2), ann) && it.pieces == letterTilesOf("C") })
    }

    @Test
    fun aRottenBananaIsOutAndTheOthersPlayOnWithTheirTiles() {
        val called = dealt("CTA", "DOG", "PIG", bunch = "XY").lay(3).make(Bananagrams.bananas)
        val judged = checkNotNull(Bananagrams.onward(called))
        assertEquals("is a rotten banana! CTA isn't a word", Bananagrams.view(judged, bea).notice?.text)
        assertEquals(3, Bananagrams.view(judged, bea).piles.count { Glow.THREATENED in it.glow.values })

        val rest = called.ended()
        assertEquals(null, Bananagrams.outcome(rest))
        assertEquals("ACTXY", rest.bunch.map { "${it.letter}" }.sorted().joinToString(""))
        assertEquals("now enough to peel", listOf(Bananagrams.peel), rest.lay(3, by = bea).says(bea))
        assertEquals(setOf(Move.Point(bea), Move.Point(cal)), Bananagrams.legalMoves(rest, ann).toSet())
    }

    @Test
    fun theLastOneLeftWins() {
        val rotten = dealt("CTA", "DOG").lay(3).make(Bananagrams.bananas).ended()
        assertEquals(outcomeOf(listOf(setOf(bea), setOf(ann))), Bananagrams.outcome(rotten))

        val resigned = dealt("CAT", "DOG").make(EarlyEnd.RESIGNING.ask).make(EarlyEnd.RESIGNING.yes)
        assertEquals(outcomeOf(listOf(setOf(bea), setOf(ann))), Bananagrams.outcome(resigned))
    }

    @Test
    fun theStatsTellOfTheWordsAsTheGameEnds() {
        fun laying(count: Int, row: Int, by: Seat = ann) = List(count) { at -> by to Move.Play(Bananagrams.hand(by), listOf(0), Bananagrams.pile(Square(2 + at, row), by), most = 1) }
        val down = ann to Move.Play(Bananagrams.hand(ann), listOf(0), Bananagrams.pile(Square(5, -2), ann), most = 1)

        val results = Bananagrams.results(dealt("CAT", "DOG", bunch = "SX"), players = 2, *laying(2, row = -2, by = bea).toTypedArray(), *laying(3, row = -2).toTypedArray(), ann to Bananagrams.peel, down, ann to Bananagrams.bananas)

        assertEquals(listOf(1, 0), results.line("Peels called"))
        assertEquals(listOf(4, 2), results.line("Tiles laid"))
        assertEquals(listOf(1, 1), results.line("Words made"))
        assertEquals(listOf(4, 2), results.line("Longest word"))
        assertEquals("which nobody did", null, results.line("Tiles dumped"))
    }

    @Test
    fun wrongWordsAreOnlyShownWhereTheyPutNobodyOut() {
        val called = dealt("CTA", "DOG", bunch = "XYZ", rules = checked).lay(3).make(Bananagrams.peel)
        assertEquals("nobody draws", listOf("", "DOG"), seats(2).map { called.held(it) })
        assertEquals("CTA isn't a word", Bananagrams.view(called, ann).notice?.text)

        val moved = called.move(0, Bananagrams.pile(Square(3, -2), ann), Bananagrams.hand(ann))
        assertTrue(Bananagrams.view(moved, ann).piles.all { it.glow.isEmpty() })
    }

    @Test
    fun withoutPeelingOrAloneTheFirstTilesAreAll() {
        assertEquals(listOf(Bananagrams.bananas), dealt("CAT", "DOG", bunch = "XYZ", rules = cafe).lay(3).says())

        val alone = dealt("CAT", bunch = "XYZ").lay(3).make(Bananagrams.bananas).ended()
        assertEquals(outcomeOf(listOf(setOf(ann))), Bananagrams.outcome(alone))
    }

    @Test
    fun tapsAreHeldWhereOneCannotBeTakenBack() {
        fun BananagramsState.holdsTaps(seconds: Int = 1) = Bananagrams.view(copy(seconds = seconds), ann).holdsTaps
        val dealt = dealt("CAT", "DOG")

        assertFalse("with tiles to move", dealt.holdsTaps())
        assertTrue("as everyone splits", dealt.holdsTaps(seconds = 0))
        assertTrue("with Bananas! to call", dealt.lay(3).holdsTaps())
        assertTrue("with a game to resign", dealt.make(EarlyEnd.RESIGNING.ask).holdsTaps())
    }

    @Test
    fun wordsReadAcrossAndDown() {
        fun wrong(vararg rows: String) = Grid(letterGrid(*rows)).run { wrong.map(laid::spelled) }

        assertEquals(emptyList<String>(), wrong("CAT", "O..", "W.."))
        assertEquals(listOf("TAC", "WOC"), wrong("..W", "..O", "TAC"))
    }

    @Test
    fun theWindowFollowsTheWordsAndGrowsOnlyOnceTheyDoNotFit() {
        val window = Window()
        fun around(columns: IntRange, row: Int = -3) = window.around(columns.map { Square(it, row) }.toSet())

        assertEquals("with room to spare", window, around(1..10))
        assertEquals("at an edge", window.copy(left = -1), around(0..5))
        assertEquals(window.copy(left = 1), around(4..11))
        assertEquals("above", window.copy(top = 1), around(3..5, row = 0))
        assertEquals("with no room", 14, around(0..10).across)

        assertEquals("smaller once they have moved together", 12, around(0..16).around(setOf(Square(3, -3), Square(4, -3))).across)
        for (columns in listOf(0..18, -3..16)) {
            val largest = around(columns)

            assertEquals("$columns", 20, largest.across)
            assertTrue("$columns", columns.all { Square(it, -3) in largest.squares })
        }

        for (columns in listOf(0..10, -3..13, 5..18)) {
            val seen = around(columns).squares.toSet()
            assertTrue("$columns", listOf(columns.first - 1, columns.last + 1).all { Square(it, -3) in seen } && listOf(-2, -4).all { Square(columns.first, it) in seen })
        }
    }

    @Test
    fun anOfferToArrangeStandsForNothingElse() {
        val (hand, square) = Bananagrams.hand(ann) to Bananagrams.pile(Square(0, 0), ann)
        val offer = Move.Arrange(listOf(PiecePlace(hand, 0)), listOf(square, hand))

        assertTrue(offer.covers(Move.Play(hand, listOf(0), square, most = 1)))
        for (other in listOf(Move.Play(hand, listOf(1), square, most = 1), Move.Play(hand, listOf(0), hand, most = 1), Move.Play(hand, listOf(0), Bananagrams.bunch, most = 1), Move.Play(hand, listOf(0), square))) {
            assertFalse("$other", offer.covers(other))
        }
    }
}
