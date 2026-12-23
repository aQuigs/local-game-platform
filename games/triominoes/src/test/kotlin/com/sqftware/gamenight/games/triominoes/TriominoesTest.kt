package com.sqftware.gamenight.games.triominoes

import com.sqftware.gamenight.games.triominoes.Triominoes.hand
import com.sqftware.gamenight.games.triominoes.Triominoes.pass
import com.sqftware.gamenight.games.triominoes.Triominoes.pile
import com.sqftware.gamenight.games.triominoes.Triominoes.pool
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Triomino
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.movesShown
import com.sqftware.gamenight.table.nextRound
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TriominoesTest : GameContract<TriominoesState>(Triominoes) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    override val seeds = 1L..2L

    /** A tile laid at random seldom fits two sides of a bridge. */
    override val beyondRandomPlay = setOf("triominoes.extend=true")

    /** Tiles as `"012 555"`, each clockwise. */
    private fun tiles(text: String) = text.split(" ").filter { it.isNotEmpty() }.map { tile -> tile.map(Char::digitToInt).let { (a, b, c) -> Triomino(a, b, c) } }

    private fun tile(text: String) = tiles(text).single()

    /** Tiles at [places], of which each corner has a [number]. */
    private fun laid(vararg places: Place, number: (Corner) -> Int) = places.associateWith { place -> place.corners.map(number).let { (a, b, c) -> Triomino(a, b, c, place.isUp) } }

    /** Ann's turn, at a 1-2-3 that points up. */
    private fun turn(rack: String, others: String = "444", pool: String = "555") =
        Triominoes.deal(listOf(tiles(rack), tiles(others)), tiles(pool)).copy(laid = mapOf(Place(0, 0) to tile("123")), turn = ann)

    private fun TriominoesState.moves(seat: Seat = ann) = Triominoes.legalMoves(this, seat)

    private fun TriominoesState.make(move: Move, seat: Seat = ann) = Triominoes.making(this, seat, move)

    private val drawing = Move.Flip(Triominoes.pool, hand(ann), "Draw for −5")

    private fun TriominoesState.draw() = make(drawing)

    private fun TriominoesState.score(seat: Seat = ann) = scores.getValue(setOf(seat))

    private fun playing(position: Int, place: Place) = Move.Play(hand(ann), listOf(position), pile(place))

    private fun List<Triomino>.counted() = groupingBy { it.numbers.sorted() }.eachCount()

    @Test
    fun theTableAlwaysHoldsExactlyTheTilesAndEveryCornerMatches() = everyMatch { match, told ->
        val state = match.state
        val corners = state.laid.flatMap { (place, tile) -> place.corners.zip(tile.numbers) }.groupBy({ it.first }, { it.second })

        assertEquals(told, Triominoes.tiles.counted(), (state.hands.values.flatten() + state.pool + state.laid.values).counted())
        assertTrue(told, corners.values.all { it.distinct().size == 1 })
    }

    @Test
    fun theTableStaysTheRightWayUp() = everyMatch { match, told ->
        for (pile in Triominoes.view(match.state, ann).piles) {
            val (cell, tile) = (pile.place as? PilePlace.Cell ?: continue) to (pile.pieces.firstOrNull() as? Triomino ?: continue)

            assertEquals(told, tile.isUp, cell.shade == Shade.TRIANGLE_UP)
        }
    }

    @Test
    fun everyoneDrawsTheirOwnTiles() {
        for ((players, each) in listOf(2 to 9, 3 to 7, 4 to 7)) {
            val start = Triominoes.start(players, Rules.DEFAULT, seed = 1)
            val last = Seat(players - 1)
            val others = (0 until players - 1).fold(start) { state, seat -> state.make(Move.Flip(pool, hand(Seat(seat)), "Draw $each tiles"), Seat(seat)) }
            assertNull(others.turn)
            assertEquals(emptyList<Move>(), others.moves())

            val all = others.make(Move.Flip(pool, hand(last), "Draw $each tiles"), last)
            assertNotNull(all.turn)
            assertEquals(List(players) { each } + (56 - players * each), all.hands.values.map { it.size } + all.pool.size)
        }
    }

    @Test
    fun theHighestTripleStartsAndScoresTenMore() {
        val state = Triominoes.deal(listOf(tiles("345 111"), tiles("222 000")))
        assertEquals(emptyList<Move>(), state.moves())

        val start = Move.Play(hand(bob), listOf(0), pile(Place(0, 0)))
        assertEquals(listOf(start), state.moves(bob))
        assertEquals(16, state.make(start, bob).score(bob))
    }

    @Test
    fun startingWithThreeZerosScoresForty() = assertEquals(40, Triominoes.deal(listOf(tiles("345 000"), tiles("123")), tiles("555")).make(playing(1, Place(0, 0))).score())

    @Test
    fun withNoTripleTheHighestTileStarts() = assertEquals(12, Triominoes.deal(listOf(tiles("012 345"), tiles("245 344"))).make(playing(1, Place(0, 0))).score())

    @Test
    fun aTileTurnsToMatchTheSideItIsLaidAgainst() {
        // Below 1-2-3 is the side from 3, at its left, to 2
        assertEquals(setOf(playing(0, Place(0, 1)), drawing), turn("324 144").moves().toSet())
        assertEquals(tile("324").copy(isUp = false), turn("432 144").make(playing(0, Place(0, 1))).laid[Place(0, 1)])
        assertFalse("not turned over", turn("234 144").moves().any { it is Move.Play })
    }

    @Test
    fun onlyThePlayerSeesHowATileWouldLie() {
        fun turned(seat: Seat, rules: Rules = movesShown) = Triominoes.view(turn("144 432").copy(rules = rules), seat).piles.filter { it.turned.isNotEmpty() }.associate { it.id to it.turned }

        assertEquals(mapOf(pile(Place(0, 1)) to mapOf(1 to tile("324").copy(isUp = false))), turned(ann))
        assertEquals(emptyMap<PileId, Map<Int, Piece>>(), turned(Seat(1)))
        assertEquals("which would show that it fits", emptyMap<PileId, Map<Int, Piece>>(), turned(ann, Rules.DEFAULT))
    }

    @Test
    fun aTileScoresWhatIsOnIt() = assertEquals(9, turn("324 144").make(playing(0, Place(0, 1))).score())

    @Test
    fun everyCornerThatTouchesHasToMatch() {
        val open = Place(0, 0)
        val around = laid(*(Corner(1, 0).places - open).toTypedArray()) { if (it == Corner(1, 0)) 0 else 5 }

        assertNull(around.fitted(tile("012"), open))
        assertEquals(tile("055"), around.fitted(tile("505"), open))
    }

    private fun Map<Place, Triomino>.earned(place: Place, extending: Boolean = false) = bonus(place, extending)?.points ?: 0

    @Test
    fun aBridgeMatchesASideAndTheCornerAcross() {
        assertEquals(BRIDGE, laid(Place(0, 1), Place(0, -1)) { 1 }.earned(Place(0, 0)))
        assertEquals("no corner across", 0, laid(Place(0, 1)) { 1 }.earned(Place(0, 0), extending = true))
        assertEquals("a corner of the side", 0, laid(Place(0, 1), Place(-2, 0)) { 1 }.earned(Place(0, 0), extending = true))
    }

    @Test
    fun addingToABridgeScoresOnlyByHouseRule() {
        val bridge = laid(Place(0, 1), Place(1, 0)) { 1 }

        fun added(isOn: Boolean) = turn("111 444").copy(laid = bridge, rules = Rules.DEFAULT.with(Triominoes.extendOption, isOn)).make(playing(0, Place(0, 0)))

        assertEquals(listOf("scores 3", "adds to a bridge and scores 43"), listOf(false, true).map { added(it).notice?.text })
        assertEquals(listOf(3, 43), listOf(false, true).map { added(it).score() })
    }

    @Test
    fun aHexagonIsClosedByItsSixthTile() {
        val (one, other) = listOf(Corner(1, 0), Corner(3, 0)).map { it.places.toSet() - Place(1, 0) }

        assertEquals(50, laid(*one.toTypedArray()) { 2 }.earned(Place(1, 0), extending = true))
        assertEquals("two at once", 60, laid(*(one + other).toTypedArray()) { 2 }.earned(Place(1, 0)))
    }

    @Test
    fun whatIsDrawnCostsFiveAndADrawThatFitsIsPlayed() {
        val drew = turn("444", others = "000", pool = "555 324").draw()
        assertEquals(-5, drew.score())
        assertEquals(ann, drew.turn)
        assertEquals(listOf(playing(1, Place(0, 1)), drawing), drew.moves())
    }

    @Test
    fun whoCanPlayMayDrawUpToThreeFirst() {
        val drew = turn("324", others = "000", pool = "555 044 045 055")
        val moves = generateSequence(drew) { it.draw() }.take(4).map { it.moves() }.toList()

        assertEquals(List(3) { listOf(playing(0, Place(0, 1)), drawing) } + listOf(listOf(playing(0, Place(0, 1)))), moves)
    }

    @Test
    fun threeThatDoNotFitCostTwentyFiveAndTheTurn() {
        val drew = turn("444", others = "000", pool = "555 044 045 055").draw().draw().draw()

        assertEquals(-25, drew.score())
        assertEquals(bob, drew.turn)
    }

    @Test
    fun withNothingToDrawASeatPassesForFree() {
        val state = turn("444", others = "324", pool = "")
        assertEquals(listOf(pass), state.moves())
        assertEquals(0 to bob, state.make(pass).run { score() to turn })
    }

    @Test
    fun goingOutScoresTwentyFiveAndWhatTheOthersHold() {
        val out = turn("324", others = "444 111").make(playing(0, Place(0, 1)))

        assertEquals(9 + 25 + 12 + 3, out.score())
        assertEquals(listOf(nextRound), out.moves())
    }

    @Test
    fun whenNobodyCanPlayEveryoneLosesWhatTheyHold() {
        val blocked = turn("324 444", others = "000", pool = "").make(playing(0, Place(0, 1)))

        assertEquals(listOf(9 - 12, 0), listOf(blocked.score(), blocked.score(bob)))
        assertNull(blocked.turn)
    }

    @Test
    fun theRoundInWhichSomeoneHasEnoughIsTheLast() {
        val ending = turn("324", others = "444").let { it.copy(scores = it.scores.mapValues { 360 }) }
        val enough = ending.make(playing(0, Place(0, 1)))

        assertNotNull(Triominoes.outcome(enough))
        assertNull("not before it is over", Triominoes.outcome(ending.copy(scores = ending.scores.mapValues { 500 })))
        assertNull(Triominoes.outcome(turn("324").make(playing(0, Place(0, 1)))))
    }

    @Test
    fun aGameCanBeOneRound() {
        val one = turn("324").copy(rules = Rules.DEFAULT.with(Triominoes.targetOption, 0))

        assertNotNull(Triominoes.outcome(one.make(playing(0, Place(0, 1)))))
    }
}
