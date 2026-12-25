package com.sqftware.gamenight.games.rummikub

import com.sqftware.gamenight.games.rummikub.Rummikub.NEW_SET
import com.sqftware.gamenight.games.rummikub.Rummikub.done
import com.sqftware.gamenight.games.rummikub.Rummikub.drawn
import com.sqftware.gamenight.games.rummikub.Rummikub.goOut
import com.sqftware.gamenight.games.rummikub.Rummikub.hand
import com.sqftware.gamenight.games.rummikub.Rummikub.handsOption
import com.sqftware.gamenight.games.rummikub.Rummikub.pass
import com.sqftware.gamenight.games.rummikub.Rummikub.pool
import com.sqftware.gamenight.games.rummikub.Rummikub.set
import com.sqftware.gamenight.games.rummikub.Rummikub.startOver
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.NumberTile
import com.sqftware.gamenight.table.Offer
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TileColor
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.without
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RummikubTest : GameContract<RummikubState>(Rummikub) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    override val seeds = 1L..1L

    override fun choose(snapshot: Snapshot, random: Random): Move {
        val any = snapshot.moves.random(random)

        return when {
            random.nextInt(6) > 0 -> checkNotNull(snapshot.sensibleMove(random))
            any is Move.Play -> any.copy(positions = any.positions.shuffled(random).take(random.nextInt(1, checkNotNull(any.most) + 1)).sorted())
            else -> any
        }
    }

    /** Tiles as `"r7 k13 j"`: red, blue, orange or black, and a joker. */
    private fun tiles(text: String) = text.split(" ").filter { it.isNotEmpty() }.map { tile ->
        if (tile == "j") NumberTile(TileColor.RED) else NumberTile(mapOf('k' to TileColor.BLACK, 'r' to TileColor.RED, 'b' to TileColor.BLUE, 'o' to TileColor.ORANGE).getValue(tile[0]), tile.drop(1).toInt())
    }

    private fun worth(text: String) = tiles(text).asSet()?.worth

    /** Ann's turn, with everyone past their first sets. */
    private fun turn(rack: String, vararg sets: String, others: String = "k1", pool: String = "k13", rules: Rules = Rules.DEFAULT) =
        Rummikub.deal(listOf(tiles(rack), tiles(others)), tiles(pool), sets.map(::tiles), setOf(ann, bob), rules)

    private fun opening(rack: String, vararg sets: String) = turn(rack, *sets).copy(opened = setOf(bob))

    private fun RummikubState.moves(seat: Seat = ann) = Rummikub.legalMoves(this, seat)

    private fun RummikubState.make(move: Move, seat: Seat = ann) = Rummikub.making(this, seat, move)

    /** Ann moves [text] from one pile to another, whatever else is there. */
    private fun RummikubState.move(text: String, from: PileId, to: PileId): RummikubState {
        val held = if (from == hand(ann)) hands.getValue(ann) else sets.getValue(from)
        val offered = moves().filterIsInstance<Move.Play>().single { it.from == from && it.to == to }

        return make(offered.copy(positions = tiles(text).map(held::indexOf).sorted()))
    }

    private fun RummikubState.lay(text: String, to: PileId) = move(text, hand(ann), to)

    private fun RummikubState.targets(tile: String) = moves().filterIsInstance<Move.Play>().filter { it.from == hand(ann) && hands.getValue(ann).indexOf(tiles(tile).single()) in it.positions }.map { it.to }.toSet()

    private fun RummikubState.canEnd() = moves().any { it == done || it == goOut }

    private fun RummikubState.allTiles() = hands.values.flatten() + pool + sets.values.flatten() + drawn.values

    private fun List<NumberTile>.counted() = groupingBy { it }.eachCount()

    @Test
    fun theTableAlwaysHoldsTheTilesAndOnlySetsWheneverATurnBeginsThatNeverLeaveIt() = everyMatch { match, told ->
        val state = match.state

        assertEquals(told, Rummikub.tiles(match.seats.size).counted(), state.allTiles().counted())
        assertTrue(told, state.began.sets.values.all { it.asSet() != null })
        if (state.turn != null) assertEquals(told, emptyList<NumberTile>(), state.began.sets.values.flatten().without(state.sets.values.flatten()))
    }

    @Test
    fun aGroupIsThreeOrFourOfOneNumberInDifferentColors() {
        assertEquals(listOf(21, 28, null, null, null), listOf("r7 k7 b7", "r7 k7 b7 o7", "r7 k7", "r7 k7 k7", "r7 k7 b8").map(::worth))
    }

    @Test
    fun aRunIsThreeOrMoreInARowOfOneColorWithTheOneLow() {
        assertEquals(listOf(6, 91, null, null, null), listOf("r3 r1 r2", (1..13).joinToString(" ") { "b$it" }, "r12 r13 r1", "r1 r2 b3", "r1 r2 r4").map(::worth))
    }

    @Test
    fun aJokerStandsForAnyTileAndTheHigherOfTwo() {
        assertEquals(listOf(21, 18, 36, 36, 24, 28), listOf("r7 k7 j", "r5 j r7", "r11 r12 j", "r13 r12 j", "j j r7", "r7 k7 b7 j").map(::worth))
        assertEquals(tiles("j r12 r13"), tiles("r13 j r12").asSet()?.tiles)
        assertEquals(tiles("r5 j r7 r8"), tiles("r8 j r5 r7").asSet()?.tiles)
    }

    @Test
    fun moreThanFourPlayersHaveTheSetOf160Tiles() {
        val bigger = Rummikub.tiles(players = 5).counted()

        assertEquals(106, Rummikub.tiles(players = 4).size)
        assertEquals(160, bigger.values.sum())
        assertEquals(setOf(2, 3), bigger.values.toSet())
    }

    @Test
    fun everyoneDrawsATileThenTheirOwnAndTheHighestGoesFirst() {
        val start = Rummikub.start(2, Rules.DEFAULT, seed = 1).copy(pool = tiles("j k9 r4"))
        assertEquals(listOf(Move.Flip(pool, drawn(ann), "Draw a tile")), start.moves(ann))

        val first = start.make(Move.Flip(pool, drawn(ann), "Draw a tile"))
        assertEquals(emptyList<Move>(), first.moves(ann))

        val both = first.make(Move.Flip(pool, drawn(bob), "Draw a tile"), bob)
        val fourteen = Move.Flip(pool, hand(ann), "Draw 14 tiles")
        assertEquals(listOf(fourteen), both.moves(ann))

        val one = both.make(fourteen)
        assertEquals(emptyList<Move>(), one.moves(ann))

        val dealt = one.make(fourteen.copy(to = hand(bob)), bob)
        assertEquals(bob, dealt.turn)
        assertEquals(listOf(14, 14, 78), dealt.hands.values.map { it.size } + dealt.pool.size)
    }

    @Test
    fun thoseWhoTieForTheHighestDrawAgain() {
        val start = Rummikub.start(3, Rules.DEFAULT, seed = 1).copy(pool = tiles("k2 k3 j k9 r9"))
        val tied = (0..2).fold(start) { state, seat -> Rummikub.play(state, Seat(seat), Move.Flip(pool, drawn(Seat(seat)), "Draw a tile")) }
        val again = checkNotNull(Rummikub.onward(tied))

        assertEquals(setOf(ann, bob), again.drawing)
        assertEquals(tiles("r9 k9 k2 k3"), again.pool)
        assertEquals(emptyList<Move>(), again.moves(Seat(2)))
    }

    @Test
    fun theFirstSetsAreWorthThirtyFromTheRackAlone() {
        val state = opening("r9 k9 b9 o1 r2 r3 r4", "k5 k6 k7")
        assertEquals(setOf(set(2)), state.targets("r9"))

        val short = state.lay("r9 k9 b9", set(2))
        assertFalse(short.canEnd())
        assertEquals(Notice("27 of 30 points"), Rummikub.view(short, ann).notice)

        val open = short.lay("r2 r3 r4", set(3)).make(done)
        assertEquals(setOf(ann, bob), open.opened)
        assertEquals(bob, open.turn)
    }

    /** Why [move] comes to nothing where moves are hidden, or null where it is legal or not offered at all. */
    private fun RummikubState.whyNot(move: Move): String? =
        Rummikub.tries(this, ann).single { it.move.covers(move) }.takeIf { moves().none { legal -> legal.covers(move) } }?.refusal?.invoke(move)

    @Test
    fun withTooLittleLaidItSaysWhyTheTurnCannotEndNorTheOtherSetsBeUsed() {
        val state = opening("r9 k9 b9 o1 r2 r3 r4", "k5 k6 k7")
        val using = listOf(Move.Play(set(1), listOf(0), set(2), most = 2, word = NEW_SET), Move.Play(hand(ann), listOf(0), set(1), most = 7))
        assertEquals(List(2) { "First lay 30 points of your own. You have 0" }, using.map { state.whyNot(it) })
        assertTrue("nothing laid", Rummikub.tries(state, ann).none { it.move == done })

        val short = state.lay("r9 k9 b9", set(2))
        assertEquals("Your first sets need 30 points. You have 27", short.whyNot(done))
        assertEquals("First lay 30 points of your own. You have 27", short.whyNot(Move.Play(set(1), listOf(0), set(2), most = 3)))

        assertEquals("The pink tiles aren't a set yet", short.lay("r2 r3", set(3)).whyNot(done))

        val enough = short.lay("r2 r3 r4", set(3))
        assertNull(enough.whyNot(done))
        assertEquals("You can use these from your next turn", enough.whyNot(Move.Play(set(1), listOf(0), set(2), most = 3)))
    }

    @Test
    fun everyNewSetHasAButton() {
        val short = opening("r9 k9 b9 r2 r3 r4", "k5 k6 k7").lay("r9 k9 b9", set(2))
        val (view, moves) = Rummikub.view(short, ann) to Rummikub.tries(short, ann).map { it.move }
        val offer = (0..2).fold(Offer(view, moves)) { offer, at -> Offer(view, moves, offer.touch(hand(ann), at)) }

        assertEquals(Move.Play(hand(ann), listOf(0, 1, 2), set(3), most = 3, word = NEW_SET), offer.played)
        assertEquals(setOf(set(1), set(2), set(3)), offer.ready.keys)
    }

    @Test
    fun aTileIsOfferedOnlyToSetsItCouldGoWith() {
        val state = turn("r8 k1", "r5 r6 r7", "b8 k8 o8", "b1 b2 b3", "k9 k10 k11")

        assertEquals(setOf(set(1), set(2), set(5)), state.targets("r8"))
        assertEquals(setOf(set(4), set(5)), state.targets("k1"))
    }

    @Test
    fun aRunIsSplitToTakeItsMiddleTileAgain() {
        val start = turn("r6 k1", "r4 r5 r6 r7 r8")
        val split = start.copy(left = mapOf(bob to start.sets)).move("r6 r7 r8", set(1), set(2))
        assertEquals(tiles("r4 r5"), split.sets[set(1)])
        assertFalse(split.canEnd())

        val ended = split.lay("r6", set(1)).make(done)
        assertEquals(listOf(tiles("r4 r5 r6"), tiles("r6 r7 r8")), ended.sets.values.toList())
        assertEquals("what is new to bob", mapOf(set(2) to setOf(0)), Rummikub.view(ended, bob).piles.associate { it.id to it.glow.keys }.filterValues { it.isNotEmpty() })
    }

    @Test
    fun theFourthOfAGroupMakesAnotherSet() {
        val ended = turn("b3 b5 k1", "r4 k4 b4 o4").move("b4", set(1), set(2)).lay("b3 b5", set(2)).make(done)

        assertEquals(listOf(tiles("k4 r4 o4"), tiles("b3 b4 b5")), ended.sets.values.toList())
    }

    @Test
    fun aJokerThatIsReplacedIsPlayedAgainInTheSameTurn() {
        val freed = turn("r7 o1 o2 k1", "r5 r6 j").lay("r7", set(1)).move("j", set(1), set(2))
        assertFalse(freed.canEnd())
        assertTrue(freed.moves().none { it is Move.Play && it.from == set(2) && it.to == hand(ann) })

        assertTrue(freed.lay("o1 o2", set(2)).canEnd())
    }

    @Test
    fun aTurnTakesATileFromTheRack() {
        val moved = turn("k1 k2", "r1 r2 r3 r4").move("r4", set(1), set(2)).move("r4", set(2), set(1))

        assertEquals(tiles("r1 r2 r3 r4"), moved.sets[set(1)])
        assertFalse(moved.canEnd())
    }

    @Test
    fun onlyTilesLaidThisTurnGoBackToTheRack() {
        val laid = turn("r4 k1", "r1 r2 r3").lay("r4", set(1))
        assertEquals(listOf(Move.Play(set(1), listOf(3), hand(ann), most = 1)), laid.moves().filter { it is Move.Play && it.to == hand(ann) })

        assertEquals(tiles("k1 r4"), laid.move("r4", set(1), hand(ann)).hands[ann])
    }

    @Test
    fun startingOverPutsEverythingBack() {
        val state = turn("r4 k1", "r1 r2 r3")

        assertEquals(state, state.lay("r4", set(1)).move("r1", set(1), set(2)).make(startOver))
    }

    @Test
    fun aTileCanBeDrawnOnceEverythingIsPutBackByHand() {
        val back = turn("r4 k1", "r1 r2 r3").lay("r4", set(2)).move("r4", set(2), hand(ann))

        assertEquals(setOf(set(1)), back.make(Move.Flip(pool, hand(ann), "Draw a tile")).sets.keys)
    }

    @Test
    fun aTileIsDrawnOnlyBeforeAnythingIsMovedAndEndsTheTurn() {
        val state = turn("r4 k1", "r1 r2 r3")
        val drawing = Move.Flip(pool, hand(ann), "Draw a tile")
        assertTrue(drawing in state.moves())
        assertFalse(drawing in state.lay("r4", set(1)).moves())

        val drew = state.make(drawing)
        assertEquals(tiles("r4 k1 k13"), drew.hands[ann])
        assertEquals(bob, drew.turn)
    }

    @Test
    fun goingOutWinsWhatTheOthersHold() {
        val out = turn("r4", "r1 r2 r3", others = "j k7").lay("r4", set(1)).make(goOut)

        assertEquals(mapOf(setOf(ann) to 37, setOf(bob) to -37), out.scores)
        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bob))), Rummikub.outcome(out))
    }

    @Test
    fun withNothingLeftToDrawTheLowestRackWinsOnceEveryonePasses() {
        val passed = turn("r4 k1", others = "k7 k8", pool = "").make(pass)
        assertNull(Rummikub.outcome(passed))

        val over = passed.make(pass, bob)
        assertEquals(mapOf(setOf(ann) to 10, setOf(bob) to -10), over.scores)
    }

    @Test
    fun theMostHandsWonWinAGameOfSeveral() {
        val rules = Rules.DEFAULT.with(handsOption, 3)
        val won = turn("r4", "r1 r2 r3", others = "k13 j", rules = rules).lay("r4", set(1)).make(goOut)
        assertNull(Rummikub.outcome(won))
        assertEquals(listOf(nextHand), won.moves(bob))

        val end = won.copy(handsPlayed = 3, won = mapOf(setOf(ann) to 1, setOf(bob) to 2))
        assertEquals(outcomeOf(listOf(setOf(bob), setOf(ann))), Rummikub.outcome(end))
        assertEquals("points break a tie", outcomeOf(listOf(setOf(ann), setOf(bob)), mapOf(0 to "more points")), Rummikub.outcome(end.copy(won = mapOf(setOf(ann) to 1, setOf(bob) to 1))))
    }

    @Test
    fun anEmptiedSetIsWhereTheNextGoes() {
        val state = turn("r4 k1", "r1", "r2 r3")

        fun RummikubState.sets() = Rummikub.view(this, bob).piles.filter { it.layout == PileLayout.JOINED }.map { it.id }
        assertEquals(listOf(set(1), set(2), set(3)), state.sets())
        assertEquals(listOf(set(1), set(2)), state.move("r1", set(1), set(2)).sets())

        val later = state.copy(sets = state.sets - set(1), began = state.began.copy(sets = state.sets - set(1)))
        val emptied = later.lay("r4", set(1)).move("r3", set(2), set(1)).move("r2", set(2), set(1))
        assertEquals(listOf(set(2), set(1)), emptied.sets())
        assertTrue(set(2) in emptied.targets("k1"))
    }

    @Test
    fun whatIsLaidCountsOnceTheTurnIsOverAndWhatIsLeftAtTheEnd() {
        fun laying(position: Int, to: Int) = ann to Move.Play(hand(ann), listOf(position), set(to), word = NEW_SET)

        val results = Rummikub.results(turn("r7 r8 j", others = "k5 j"), players = 2, laying(0, 1), ann to startOver, ann to Move.Play(hand(ann), listOf(0, 1, 2), set(1), word = NEW_SET), ann to goOut)

        assertEquals(listOf(3, 0), results.line("Tiles played"))
        assertEquals(listOf(1, 0), results.line("Jokers played"))
        assertEquals(listOf(0, 35), results.line("Points left over"))
    }
}
