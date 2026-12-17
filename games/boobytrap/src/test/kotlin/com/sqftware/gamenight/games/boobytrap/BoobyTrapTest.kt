package com.sqftware.gamenight.games.boobytrap

import com.sqftware.gamenight.table.Disc
import com.sqftware.gamenight.table.DiscSize
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.SpringTray
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.settled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BoobyTrapTest : GameContract<BoobyTrapState>(BoobyTrap) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    // A few hundred sweeps a take, and the watcher check plays more from every state
    override val seeds = 1L..2L

    private val loose = 25
    private val held = 0

    /** Where taking disc 28, which is held, springs the trap and pops out five others. */
    private val brink by lazy {
        generateSequence(listOf(0, 1, 2).fold(Pack.slammed(1)) { pack, disc -> pack.take(disc).pack }) { it.take(it.present.indexOf(true)).pack }.first { it.present.indexOf(true) == 28 }
    }

    private fun state(pack: Pack = Pack.slammed(1), players: Int = 2, rules: Rules = Rules.DEFAULT) = BoobyTrapState(players, rules, ann, pack)

    private fun BoobyTrapState.touching(disc: Int) = BoobyTrap.play(this, turn, with(BoobyTrap) { take(disc) })

    private fun BoobyTrapState.saying(word: String) = BoobyTrap.play(this, turn, Move.Say(word))

    private val BoobyTrapState.tray get() = BoobyTrap.view(this, ann).piles.first().pieces.first() as SpringTray

    private val BoobyTrapState.told get() = said?.run { text to seat }

    @Test
    fun theBarSlamsThePiecesTogetherForAllToSee() {
        val dropped = BoobyTrap.start(2, Rules.DEFAULT, seed = 1)

        assertEquals(SpringTray.PULLED, dropped.tray.bar)
        assertEquals(Pack.slammed(1).bar, BoobyTrap.settled(dropped).tray.bar)
    }

    @Test
    fun aLooseOneComesOutAndNothingElseMoves() {
        val taken = state().touching(loose)

        assertEquals(listOf(listOf(DiscSize.MEDIUM), emptyList<DiscSize>()), taken.kept)
        assertEquals(Pack.slammed(1).without(listOf(loose)), taken.pack)
        assertEquals("takes a blue piece" to ann, taken.told)
        assertEquals(bob, taken.turn)
    }

    @Test
    fun oneHeldTightStaysRingedAndIsTakenAnywayOrPassedOn() {
        val touched = state().touching(held)

        assertEquals(Pack.slammed(1), touched.pack)
        assertEquals(held, touched.tray.held)
        assertEquals("finds a yellow piece held tight" to ann, touched.told)
        assertEquals(listOf(Move.Say("Take"), Move.Say("Pass")), BoobyTrap.legalMoves(touched, ann))
        assertEquals(listOf(listOf(DiscSize.SMALL), emptyList<DiscSize>()), touched.saying("Take").kept)
        assertEquals(listOf(Move.Say("Take")), BoobyTrap.legalMoves(state(rules = Rules.DEFAULT.with(BoobyTrap.passingOption, false)).touching(held), ann))
    }

    @Test
    fun onceTheWholeTableHasPassedTwiceInARowTheNextMustTakeWhatTheyTouch() {
        val around = (1..4).fold(state()) { passed, _ -> passed.saying("Pass") }

        assertEquals("must take one" to ann, around.told)
        assertFalse(Move.Say("Pass") in BoobyTrap.legalMoves(around, ann))
        assertEquals(listOf(Move.Say("Take")), BoobyTrap.legalMoves(around.touching(held), ann))
        assertEquals(0, state().saying("Pass").touching(loose).passes)
    }

    @Test
    fun smallestFirstOffersOnlyTheSmallestLeft() {
        val rules = Rules.DEFAULT.with(BoobyTrap.smallestOption, true)

        fun offered(pack: Pack): Map<DiscSize, Int> {
            val state = state(pack, rules = rules)
            val pile = checkNotNull(BoobyTrap.view(state, ann).pile(BoobyTrap.tray))

            return BoobyTrap.legalMoves(state, ann).filterIsInstance<Move.Play>().groupingBy { (pile.pieces[it.positions.single()] as Disc).size }.eachCount()
        }

        assertEquals(mapOf(DiscSize.SMALL to PER_SIZE), offered(Pack.slammed(1)))
        assertEquals(mapOf(DiscSize.MEDIUM to PER_SIZE), offered(Pack.slammed(1).without((0 until PER_SIZE).toList())))
    }

    @Test
    fun piecesAreWorthTheirPointsLessPenaltiesOnEitherScale() {
        val played = state().copy(kept = listOf(DiscSize.entries, emptyList()), springs = listOf(1, 0))

        assertEquals(1 + 2 + 3 - 3, played.score(ann))
        assertEquals(5 + 10 + 20 - 20, played.copy(rules = Rules.DEFAULT.with(BoobyTrap.pointsOption, 5)).score(ann))
    }

    @Test
    fun aSpringCostsThePenaltyAndSendsThePieceAndThosePoppedOutOfPlay() {
        val pulled = state(brink).touching(28).saying("Take")

        // Until the bar jumps, the take looks like a safe one
        assertEquals(brink.bar, pulled.tray.bar)
        assertEquals("takes a blue piece" to ann, pulled.told)
        assertEquals(listOf(listOf(DiscSize.MEDIUM), emptyList<DiscSize>()), pulled.kept)
        assertEquals(emptyList<DiscSize>(), pulled.discard)
        assertEquals(2, pulled.score(ann))

        val sprung = BoobyTrap.settled(pulled)
        val taken = brink.take(28)
        assertEquals(taken.pack.bar, sprung.tray.bar)
        assertEquals(taken.popped.sorted().map { brink.run { SpringTray.Spot(sizeOf(it), xs[it], ys[it]) } }, sprung.tray.popped)
        assertEquals(listOf(DiscSize.MEDIUM, DiscSize.MEDIUM, DiscSize.MEDIUM, DiscSize.LARGE, DiscSize.LARGE, DiscSize.LARGE), sprung.discard)
        assertEquals(listOf(emptyList<DiscSize>(), emptyList()), sprung.kept)
        assertEquals(-3, sprung.score(ann))
        assertEquals("Score -3", BoobyTrap.view(sprung, ann).scoreOf(setOf(ann)))
        assertEquals("springs the trap: -3, and 5 pop out" to ann, sprung.told)
        assertEquals(bob, sprung.turn)
    }

    @Test
    fun theGameEndsWithAsManyPiecesLeftAsPlayers() {
        val three = state(Pack.slammed(1).run { copy(present = List(DISCS) { it in setOf(held, loose, 28) }) })

        assertNull(BoobyTrap.outcome(three))
        assertNotNull(BoobyTrap.outcome(three.touching(loose)))
    }

    @Test
    fun aloneTheTrayIsClearedWithThreeSpringsAtMost() {
        val alone = state(brink, players = 1)
        val pull = { springs: Int -> BoobyTrap.settled(alone.copy(springs = listOf(springs)).touching(28).saying("Take")) }

        assertEquals(listOf(Move.Say("Take")), BoobyTrap.legalMoves(alone.touching(28), ann))
        assertEquals("springs the trap: no springs left, and 5 pop out" to ann, pull(2).told)
        assertNull(BoobyTrap.outcome(pull(2)))
        assertEquals("springs the trap a fourth time, and loses" to ann, pull(3).told)
        assertNotNull(BoobyTrap.outcome(pull(3)))

        val two = state(Pack.slammed(1).run { copy(present = List(DISCS) { it == held || it == loose }) }, players = 1)
        assertEquals("You clear the tray", two.touching(loose).said?.text)
    }
}
