package com.sqftware.gamenight.games.tsuro

import com.sqftware.gamenight.games.tsuro.Tsuro.hand
import com.sqftware.gamenight.games.tsuro.Tsuro.pile
import com.sqftware.gamenight.games.tsuro.Tsuro.theirs
import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.settled
import com.sqftware.gamenight.table.square
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TsuroTest : GameContract<TsuroState>(Tsuro) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cat = Seat(2)

    private val withoutCat = Contenders(3).without(setOf(cat))

    private val everyEnd = 0 until ENDS

    /** The tile whose paths join these ends, turned so that they do. */
    private fun tile(paths: String) = (0 until Tile.COUNT).flatMap { number -> (0..3).map { Tile(number, it) } }.first { tile -> paths.split(" ").all { tile.across(it[0].digitToInt()) == it[1].digitToInt() } }

    /** Straight across both ways, around to the next place on the same side, and to the nearest side at each corner. */
    private val straight = tile("05 14 27 36")
    private val loops = tile("01 23 45 67")
    private val corners = tile("07 12 34 56")

    /** Sends whoever comes in from the left at the lower place back there, and lets who comes from the bottom on. */
    private val turnsBack = tile("05 67 12 34")

    /** Ann's turn, with each stone at a spot, and each hand of tiles as given. */
    private fun turn(vararg stones: Spot, hands: List<List<Tile>> = stones.map { listOf(straight) }, pile: List<Tile> = emptyList(), rules: Rules = Rules.DEFAULT, laid: Map<Square, Tile> = emptyMap(), dragon: Seat? = null) =
        TsuroState(rules, 1, ann, hands.map { held -> held.map { it.number } }, pile.map { it.number }, laid, stones.withIndex().associate { (index, spot) -> Seat(index) to spot }, dragon = dragon, phase = Phase.Laying)

    /** With [tile] laid and the stones on their ways. */
    private fun TsuroState.lay(tile: Tile = straight) =
        Tsuro.play(this, turn, Move.Play(hand(turn), listOf(hands[turn.index].indexOf(tile.number)), facing.pile, word = "Lay it", turn = tile.degrees)).let { laid ->
            assertEquals("the tile lies there first", stones, laid.stones)
            checkNotNull(Tsuro.onward(laid))
        }

    /** Once all that happens by itself has. */
    private fun TsuroState.settled() = Tsuro.settled(this)

    private fun at(name: String, end: Int) = Spot(square(name), end)

    private fun held(state: TsuroState) = state.hands.map { it.size }

    @Test
    fun theTilesAreEveryWayToJoinEightEnds() {
        val ways = (0 until Tile.COUNT).map { number -> (0..3).map { quarters -> everyEnd.map(Tile(number, quarters)::across) } }

        assertEquals("35 tiles, no two alike however they are turned", 35, ways.distinctBy { it.toSet() }.size)
        assertEquals("7 x 5 x 3 ways", 105, ways.flatten().distinct().size)
        assertTrue(ways.flatten().all { across -> everyEnd.all { across[it] != it && across[across[it]] == it } })
    }

    @Test
    fun aTurnedTileTakesItsPathsAlong() {
        val turned = tile("02 14 57 36").let { it.copy(quarters = it.quarters + 1) }

        assertEquals(listOf(5, 7, 4, 6), listOf(0, 1, 2, 3).map(turned::across))
    }

    @Test
    fun eachPlaceIsOneOfTheSquareBeyondToo() {
        for (spot in BOARD.squares.flatMap { square -> everyEnd.map { Spot(square, it) } }) {
            assertEquals(spot, spot.beyond.beyond)
            assertEquals(1, spot.square.beside.count { it == spot.beyond.square })
        }
        assertEquals(at("a2", 5), at("a1", 0).beyond)
        assertEquals(at("b1", 6), at("a1", 3).beyond)
    }

    @Test
    fun thereAreTwoMarksOnEachSquareAlongTheEdge() {
        assertEquals(48, MARKS.distinct().size)
        assertTrue(MARKS.all { it.isOnBoard && !it.beyond.isOnBoard })
    }

    @Test
    fun everyStoneThatTouchesTheTileFollowsItsPath() {
        val state = turn(at("a1", 5), at("a1", 6), at("f6", 0), pile = listOf(loops)).lay()

        assertEquals(mapOf(ann to at("a2", 5), bob to at("b1", 6), cat to at("f6", 0)), state.stones)
        assertEquals(setOf(ann, bob), (state.phase as Phase.Walking).walks.keys)
    }

    @Test
    fun aStoneGoesOnOverTilesThatLieThereAlready() {
        val state = turn(at("a1", 5), at("f6", 0), laid = mapOf(square("a2") to straight, square("a3") to straight)).lay()

        assertEquals(at("a4", 5), state.stones[ann])
        assertEquals(3, (state.phase as Phase.Walking).walks.getValue(ann).crossed)
    }

    @Test
    fun nobodyMayLeaveTheBoardWhileATileKeepsThemOnIt() {
        val state = turn(at("a1", 5), at("f6", 0), hands = listOf(listOf(loops, straight), listOf(straight)))
        fun legal(state: TsuroState) = Tsuro.legalMoves(state, ann).map { (it as Move.Play).positions.single() }.toSet()

        assertEquals("the loops lead back to the edge whichever way they lie", setOf(1), legal(state))
        assertEquals("even to where another stone waits", setOf(1), legal(state.copy(stones = mapOf(ann to at("a1", 5), bob to at("a1", 4)))))
        assertEquals("That takes you off the board", Tsuro.tries(state, ann).first().run { refusal(move) })
        assertEquals("with nothing else, any way will do", 4, Tsuro.legalMoves(turn(at("a1", 5), at("f6", 0), hands = listOf(listOf(loops), listOf(straight))), ann).size)
    }

    @Test
    fun byAHouseRuleAnyoneMayLeaveTheBoardByChoice() {
        val state = turn(at("a1", 5), at("a1", 4), at("f6", 0), hands = List(3) { listOf(loops, straight) }, rules = Rules.DEFAULT.with(Tsuro.leaving, true))
        assertEquals("either tile, any way", 8, Tsuro.legalMoves(state, ann).size)

        val left = state.copy(stones = state.stones - bob, contenders = Contenders(3).without(setOf(bob))).lay(loops).settled()
        assertEquals(listOf(setOf(cat), setOf(ann), setOf(bob)), Tsuro.outcome(left)?.places)
    }

    @Test
    fun runningIntoAnotherStoneIsAllowedAndSendsBothOff() {
        val state = turn(at("b2", 4), at("b2", 5), at("f6", 0), hands = listOf(listOf(loops, straight), listOf(straight), listOf(straight)))
        assertTrue(Tsuro.legalMoves(state, ann).any { (it as Move.Play).positions == listOf(0) })

        val met = state.lay(loops)
        assertEquals(setOf(Ending.MET), (met.phase as Phase.Walking).walks.values.map { it.ending }.toSet())
        assertEquals(listOf(setOf(cat), setOf(ann, bob)), Tsuro.outcome(met.settled())?.places)
    }

    @Test
    fun theLastOnTheBoardWinsAndThoseBeforeArePlacedByWhenTheyWent() {
        val going = turn(at("a2", 5), at("a2", 6), hands = listOf(listOf(turnsBack), emptyList(), emptyList())).copy(contenders = withoutCat).lay(turnsBack)

        assertNull("not before the stones are seen to go", Tsuro.outcome(going))
        assertEquals(listOf(setOf(ann), setOf(bob), setOf(cat)), Tsuro.outcome(going.settled())?.places)
    }

    @Test
    fun theLastTwoToLeaveTogetherShareTheWin() {
        val over = turn(at("a1", 5), at("a1", 4), hands = List(3) { listOf(loops) }).copy(contenders = withoutCat).lay(loops).settled()

        assertEquals(listOf(setOf(ann, bob), setOf(cat)), Tsuro.outcome(over)?.places)
        assertEquals(setOf(0), Tsuro.outcome(over)?.tied)
    }

    @Test
    fun whoeverLaidATileDrawsOne() {
        val state = turn(at("a1", 5), at("f6", 0), hands = List(2) { List(3) { straight } }, pile = listOf(corners, loops)).lay().settled()

        assertEquals(listOf(3, 3), held(state))
        assertEquals(corners.number, state.hands[0].last())
        assertEquals(bob, state.turn)
    }

    @Test
    fun theFirstWhoCannotDrawTakesTheDragonAndKeepsIt() {
        val first = turn(at("a1", 5), at("f6", 0), at("a6", 0)).copy(hands = List(3) { List(2) { straight.number } }).lay().settled()
        assertEquals(ann, first.dragon)

        assertEquals(ann, first.lay().settled().dragon)
        assertNull("not among two", turn(at("a1", 5), at("f6", 0), hands = List(2) { List(2) { straight } }).lay().settled().dragon)
    }

    /** Bob, sent off by Ann, had two tiles. */
    private fun sendingBobOff(dragon: Seat?, rules: Rules = Rules.DEFAULT) =
        turn(at("a1", 5), at("a1", 6), at("f6", 0), hands = listOf(listOf(turnsBack, straight), listOf(loops, corners), List(2) { straight }), rules = rules, dragon = dragon)

    @Test
    fun whoeverHasTheDragonDrawsFirstOnceThereAreTilesAgain() {
        val state = sendingBobOff(dragon = cat).lay(turnsBack).settled()

        assertEquals("Cat, then Ann, and then nobody can", listOf(2, 0, 3), held(state))
        assertEquals("Ann is the first who can't", ann, state.dragon)
    }

    @Test
    fun theDragonPassesFromWhoeverIsOut() {
        assertEquals("to Cat, who draws first and gives it up, for Ann to take", ann, sendingBobOff(dragon = bob).lay(turnsBack).settled().dragon)
        assertNull("back beside the board where nobody lacks a tile", Tsuro.onward(sendingBobOff(dragon = bob).copy(hands = List(3) { List(4) { turnsBack.number } }).lay(turnsBack))?.dragon)
    }

    @Test
    fun whoeverSendsOthersOffMaySwapTilesForTheirs() {
        val state = Tsuro.onward(sendingBobOff(dragon = null, rules = Rules.DEFAULT.with(Tsuro.bonus, true)).lay(turnsBack))!!
        assertEquals(Phase.Swapping(listOf(loops.number, corners.number)), state.phase)
        assertEquals(emptyList<Move>(), Tsuro.legalMoves(state, bob) + Tsuro.legalMoves(state, cat))

        val swapped = Tsuro.making(state, ann, Move.Swap(hand(ann), 0, theirs, 1))
        assertEquals(listOf(corners.number), swapped.hands[0])
        assertEquals("the rest goes back", 0, Tsuro.making(swapped, ann, Tsuro.done).settled().pile.size)
    }

    @Test
    fun noTileIsEverLostAndWhoeverIsToLayOneHasOne() = everyMatch { match, told ->
        val state = match.state
        val swapping = (state.phase as? Phase.Swapping)?.theirs.orEmpty()

        assertEquals(told, (0 until Tile.COUNT).toList(), (state.hands.flatten() + state.pile + state.laid.values.map { it.number } + swapping).sorted())
        if (state.phase == Phase.Laying) assertTrue("$told: no tile to lay", state.hands[state.turn.index].isNotEmpty())
    }

    @Test
    fun onlyItsHolderSeesATile() {
        val view = Tsuro.view(turn(at("a1", 5), at("f6", 0), pile = listOf(loops)), ann)
        val backs = listOf(hand(bob), pile).flatMap { view.pile(it)!!.pieces }.map { (it as Token).picture }

        assertEquals(setOf(Tile.COUNT), backs.map { it % 1000 }.toSet())
    }
}
