package com.sqftware.gamenight.games.pool

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PoolCue
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.PoolTable.Pocket
import com.sqftware.gamenight.table.PoolTable.Reach
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.legalMoves
import kotlin.math.atan2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NineBallTest : PoolContract<Nine>(NineBall) {
    // Far too rare: a weak break, the 9 sunk on one, and shots too soft for a cushion
    override val beyondRandomPlay = setOf("pool.nine.weak=false", "pool.nine.break=false", "pool.cushion=false")

    private val pushOut = Move.Say("Push out")
    private val shootIt = Move.Say("I shoot")
    private val handBack = Move.Say("They shoot")

    private fun lying(vararg balls: Pair<Int, Vector>, rules: Rules = Rules.DEFAULT, kept: Nine = Nine(), cueBall: Vector = straight) = NineBall.lying(cueBall, *balls, rules = rules, kept = kept)

    private val PoolState<Nine>.says get() = NineBall.legalMoves(this, seat).filterIsInstance<Move.Say>()

    @Test
    fun theRackIsADiamondWithTheOneInFrontAndTheNineOnTheFootSpot() {
        for (seed in 1L..20L) {
            val state = NineBall.start(2, Rules.DEFAULT, seed)

            assertEquals((1..9).toList(), state.left)
            assertEquals(1, state.balls.minBy { it.at.y }.number)
            assertEquals(0.0, (state.at(9) - footSpot).length, 0.001)
        }
    }

    @Test
    fun theLowestBallIsMarkedAndAimedAt() {
        val after = lying(3 to atPocket, 4 to away, 7 to between, 9 to footSpot).sink(3)

        assertEquals(4, after.table.marked(null)?.number)
        assertEquals(4, after.table.sighted(after.cue).second)
    }

    @Test
    fun whoeverSinksAnythingOffTheLowestGoesOn() {
        val own = lying(3 to atPocket, 9 to away).sink(3)
        assertEquals(ann to listOf(9), own.seat to own.left)

        val other = lying(3 to between, 6 to atPocket, 9 to away).sink(3)
        assertEquals("sinks the 6", other.said?.text)
        assertEquals(ann to listOf(3, 9), other.seat to other.left)
    }

    @Test
    fun theNineWinsWheneverItFallsOffTheLowest() {
        assertEquals("as the last", ann, lying(9 to atPocket).sink(9).winner)
        assertEquals("early", ann, lying(3 to between, 9 to atPocket, 5 to away).sink(3).winner)
    }

    @Test
    fun anotherBallFirstIsAFoulThatBringsBackTheNine() {
        val after = lying(9 to atPocket, 3 to away).sink(9)

        assertEquals("fouls: hits the 9 first, and the 9 comes back", after.said?.text)
        assertEquals(footSpot, after.at(9))
        assertEquals(bob to Reach.ANYWHERE, after.seat to after.inHand)
    }

    @Test
    fun anotherBallFirstOnlyEndsTheTurnWhereThatIsNoTableScratch() {
        val after = lying(9 to atPocket, 3 to away, rules = Rules.DEFAULT.with(Pool.missOption, false)).sink(9)

        assertNull(after.foul)
        assertNull(after.winner)
        assertEquals(bob to null, after.seat to after.inHand)
        assertEquals(footSpot, after.at(9))
    }

    @Test
    fun threeFoulsInARowLoseUnlessThatIsNotPlayed() {
        val twice = Nine(fouls = listOf(2, 1))
        fun fouled(rules: Rules) = lying(9 to atPocket, 3 to away, rules = rules, kept = twice).sink(9)

        assertEquals(bob to listOf(3, 1), fouled(Rules.DEFAULT).let { it.winner to it.kept.fouls })
        assertNull(fouled(Rules.DEFAULT.with(NineBall.threeOption, false)).winner)
        assertEquals("a good shot between them starts anew", listOf(0, 1), lying(3 to atPocket, 9 to away, kept = twice).sink(3).kept.fouls)
        assertEquals("and the other's are their own", listOf(1, 1), lying(3 to atPocket, 9 to away, kept = Nine(fouls = listOf(0, 1))).scratch(3).kept.fouls)
    }

    @Test
    fun theNineOnTheBreakWinsOrComesBackAndSoItDoesWithAScratch() {
        val broken = breaking(1 to between, 9 to atPocket)
        assertEquals(ann, broken.sink(1).winner)

        val spotted = broken.copy(rules = Rules.DEFAULT.with(NineBall.breakOption, false)).sink(1)
        assertNull(spotted.winner)
        assertEquals("and whoever broke goes on", ann to footSpot, spotted.seat to spotted.at(9))
        assertEquals("sinks the 9 on the break, and the 9 comes back", spotted.said?.text)

        val scratched = breaking(9 to atPocket).scratch(9)
        assertNull(scratched.winner)
        assertEquals(bob to footSpot, scratched.seat to scratched.at(9))
    }

    @Test
    fun aWeakBreakIsAFoulUnlessThatIsNotPlayed() {
        fun weak(rules: Rules) = NineBall.start(2, rules, 1).breaks(1_500)

        val foul = weak(Rules.DEFAULT)
        assertEquals("fouls: drives fewer than four balls to a cushion", foul.foul)
        assertEquals(Reach.ANYWHERE to emptyList<Move.Say>(), foul.inHand to foul.says)
        assertNull(weak(Rules.DEFAULT.with(NineBall.weakOption, false)).foul)
    }

    @Test
    fun onlyTheShotAfterAGoodBreakMayBeAPushOut() {
        val broken = breaking(1 to atPocket, 2 to away, 9 to footSpot)

        assertEquals(listOf(pushOut), broken.sink(1).says)
        assertEquals(emptyList<Move.Say>(), broken.sink(1).sink(2).says)
        assertEquals("after a foul", emptyList<Move.Say>(), broken.scratch(1).says)
        assertEquals(emptyList<Move.Say>(), broken.copy(rules = Rules.DEFAULT.with(NineBall.pushOption, false)).sink(1).says)
    }

    @Test
    fun aPushOutNeedHitNothingAndTheOtherSaysWhoShootsNext() {
        val offered = lying(3 to atPocket, 9 to away, cueBall = Vector(0.0, 0.0), kept = Nine(pushOut = PushOut.OFFERED))
        val called = offered.say(pushOut)
        assertNull("none has to be hit first", called.table.first)
        assertEquals(emptyList<Move.Say>(), called.says)

        val fouledBefore = called.copy(kept = called.kept.copy(fouls = listOf(2, 0)))
        val pushed = fouledBefore.hold(called.cue.copy(toward = 180_000, fast = 500)).settled()
        assertNull(pushed.foul)
        assertEquals("starts the count anew", listOf(0, 0), pushed.kept.fouls)
        assertEquals(bob to listOf(handBack, shootIt), pushed.seat to pushed.says)

        for ((said, next) in listOf(shootIt to bob, handBack to ann)) {
            val on = pushed.say(said)
            assertEquals(next, on.seat)
            assertTrue(on.isAiming)
            assertEquals("no second one", emptyList<Move.Say>(), on.says)
        }
    }

    @Test
    fun aPushOutBringsBackTheNineAndIsAFoulWithAScratch() {
        val called = Nine(pushOut = PushOut.CALLED)
        val sunk = lying(9 to atPocket, 3 to away, kept = called).sink(9)
        assertNull(sunk.winner)
        assertEquals(footSpot, sunk.at(9))
        assertEquals(PushOut.PLAYED, sunk.kept.pushOut)
        assertEquals("what has to be hit first shows as they decide", 3, sunk.table.first)

        val scratched = lying(9 to atPocket, 3 to away, kept = called).scratch(9)
        assertEquals("scratches", scratched.foul)
        assertEquals(listOf(1, 0) to PushOut.NONE, scratched.kept.fouls to scratched.kept.pushOut)
    }

    @Test
    fun aCallIsAskedOfNoneOrOnlyTheNineOrAll() {
        val rules = Rules.DEFAULT.with(NineBall.callOption, Pool.ONLY_LAST)
        val early = lying(3 to between, 9 to atPocket, 5 to away, rules = rules)
        assertNull("not called as long as another has to be hit", early.table.called(early.cue))
        assertEquals("sinks the 9 without calling it, and the 9 comes back", early.sink(3).said?.text)
        assertEquals(bob to footSpot, early.sink(3).let { it.seat to it.at(9) })
        assertEquals(ann, early.run { copy(cue = cue.copy(ball = 9, pocket = Pocket.UPPER_RIGHT.ordinal)) }.sink(3).winner)
        assertNull("nor is anything in a push out", early.copy(kept = Nine(pushOut = PushOut.CALLED)).run { table.called(cue.copy(ball = 9)) })
        assertEquals("called by itself once it is the lowest", ann, lying(9 to atPocket, rules = rules).sink(9).winner)

        val all = lying(3 to between, 6 to atPocket, 9 to away, rules = Rules.DEFAULT.with(NineBall.callOption, Pool.EVERY))
        assertEquals(bob, all.sink(3).seat)
        for (toward in listOf(0, 180_000, PoolCue.toward(all.at(9).minus(straight).let { atan2(it.x, it.y) }))) assertEquals("whatever is aimed at", 3, all.table.called(all.cue.copy(toward = toward))?.ball)
        assertEquals(ann, all.run { copy(cue = cue.copy(ball = 6, pocket = Pocket.UPPER_RIGHT.ordinal)) }.sink(3).seat)

        val way = (Pocket.UPPER_RIGHT.mouth - straight).to(1.0)
        val nine = Pocket.UPPER_RIGHT.mouth - way * 0.02
        val both = lying(3 to nine - way * (2 * PoolTable.BALL + 0.004), 9 to nine, rules = all.rules).sink(3)
        assertNull("the 9 falls too, but is not called", both.winner)
        assertEquals(ann to "sinks the 3, and the 9 comes back", both.seat to both.said?.text)
    }

    /** What a hard break comes to, which no rule asks but how real it looks: the 9 seldom falls, and a ball or two mostly do. */
    @Test
    fun aHardBreakSpreadsTheRack() {
        val broken = (1L..200L).map { NineBall.start(2, Rules.DEFAULT, it).breaks(PoolCue.FASTEST) }

        assertTrue("${broken.map { it.pocketed.size }}", broken.map { it.pocketed.size }.average() in 0.3..2.5)
        assertTrue(broken.count { it.winner != null } in 1..20)
    }
}
