package com.sqftware.gamenight.games.pool

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.PoolCue
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.PoolTable.Pocket
import com.sqftware.gamenight.table.PoolTable.Reach
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.sensibleMove
import kotlin.math.PI
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PoolTest : GameContract<PoolState>(Pool) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    // Far too rare: an 8 sunk on the break, a scratch at the end, and shots too soft for a cushion
    override val beyondRandomPlay = setOf("pool.eight=true", "pool.end=1", "pool.end=2", "pool.weak=false", "pool.cushion=false")

    override fun choose(snapshot: Snapshot, random: Random) = snapshot.sensibleMove(random)

    /** A ball that waits before the upper right pocket, and where from the cue ball sends it straight in. */
    private val atPocket = Vector(0.45, 1.0)
    private val straight = Vector(0.15, 0.61)
    private val away = Vector(-0.3, 0.2)

    private fun PoolState.settled() = rolls().last()

    private val PoolState.pocketed get() = (1..15) - balls.map { it.number }.toSet()

    private fun PoolState.sink(ball: Int, pocket: Pocket = Pocket.UPPER_RIGHT) = shoot(ball, pocket).settled()

    /** The break, as if [balls] were all there is of the rack. */
    private fun breaking(vararg balls: Pair<Int, Vector>, cueBall: Vector = straight, rules: Rules = Rules.DEFAULT) = lying(cueBall, *balls, rules = rules, group = null).copy(isBreak = true)

    private fun PoolState.say(after: After) = Pool.choices(this, seat).single { it.move == after.says }.let { it.effect(it.move) }

    @Test
    fun theRackHasTheEightInItsMiddleAndOneOfEachInTheCorners() {
        for (seed in 1L..20L) {
            val balls = Pool.start(2, Rules.DEFAULT, seed).balls

            assertEquals((1..15).toSet(), balls.map { it.number }.toSet())
            assertEquals(EIGHT, balls[4].number)
            assertEquals(2, listOf(balls[10], balls[14]).map { it.number > EIGHT }.toSet().size)
            for (ball in balls) for (other in balls - ball) assertTrue((ball.at - other.at).length > 2 * PoolTable.BALL)
        }
    }

    @Test
    fun whoeverSinksTheirCallGoesOn() {
        val after = lying(straight, 3 to atPocket, 8 to Vector(0.3, 0.0), 9 to away).sink(3)

        assertEquals(ann, after.seat)
        assertEquals(listOf(8), after.targets(ann))
        assertNull(after.inHand)
        assertTrue(3 in after.pocketed)
    }

    @Test
    fun aMissGoesToTheOther() {
        val after = lying(Vector(0.0, 0.0), 3 to Vector(0.3, 0.5), 9 to away).run { hold(cue.copy(toward = 33_000, fast = 1425)) }.settled()

        assertEquals(bob, after.seat)
        assertNull("${after.foul}", after.inHand)
    }

    @Test
    fun theFirstBallSunkOnAnOpenTableGivesItsGroup() {
        val after = lying(straight, 12 to atPocket, 3 to away, group = null).sink(12)

        assertEquals(Group.STRIPES, after.groupOf(ann))
        assertEquals(Group.SOLIDS, after.groupOf(bob))
        assertEquals(ann, after.seat)
    }

    @Test
    fun aBallThatWasNotCalledEndsTheTurnUnlessNoneIs() {
        val called = lying(straight, 3 to atPocket, 4 to away)
        val elsewhere = called.run { copy(cue = cue.copy(pocket = Pocket.LEFT.ordinal)) }

        assertEquals(bob, elsewhere.sink(3).seat)
        assertEquals(ann, elsewhere.copy(rules = Rules.DEFAULT.with(Pool.callOption, Pool.ONLY_EIGHT)).sink(3).seat)
    }

    @Test
    fun notEvenTheEightIsCalledWhereNothingIs() {
        val state = lying(straight, 8 to atPocket, 9 to away, rules = Rules.DEFAULT.with(Pool.callOption, Pool.NOTHING))

        assertEquals(emptyList<Int>(), (Pool.view(state, ann).piles.single().pieces.last() as PoolTable).calls)
        assertEquals(ann, state.sink(8).winner)
    }

    @Test
    fun theOthersBallFirstIsAFoul() {
        val after = lying(straight, 9 to atPocket, 3 to away).sink(9)

        assertEquals("fouls: hits the 9 first", after.foul)
        assertEquals(bob, after.seat)
        assertEquals(Reach.ANYWHERE, after.inHand)
        assertTrue(after.balls.none { it.number == 0 })
    }

    @Test
    fun anotherBallFirstOrNoneOnlyEndsTheTurnWhereThatIsNoTableScratch() {
        val state = lying(straight, 9 to atPocket, 3 to away, rules = Rules.DEFAULT.with(Pool.missOption, false))
        val missed = mapOf("hits the 9 first" to state.sink(9), "hits no ball" to state.run { hold(cue.copy(toward = 180_000, fast = 700)) }.settled())

        for ((said, after) in missed) {
            assertEquals(said, after.said?.text)
            assertNull(after.foul)
            assertEquals(bob, after.seat)
            assertNull("the cue ball stays where it is", after.inHand)
        }

        // Off the 9, with nothing else left to sink
        val eight = lying(Vector(0.19, 0.67), 9 to Vector(0.32, 0.83), 8 to atPocket, rules = state.rules).sink(9)
        assertEquals(bob, eight.winner)
        assertEquals("sinks the 8 but hits the 9 first", eight.said?.text)
    }

    @Test
    fun aShotThatDrivesNothingToACushionIsAFoulUnlessThatIsNoTableScratch() {
        fun soft(rules: Rules) = lying(Vector(0.0, 0.0), 3 to Vector(0.0, 0.2), 9 to away, rules = rules).run { hold(cue.copy(toward = 0, fast = 200)) }.settled()

        assertEquals("fouls: drives no ball to a cushion", soft(Rules.DEFAULT).foul)
        val fine = soft(Rules.DEFAULT.with(Pool.cushionOption, false))
        assertNull(fine.foul)
        assertEquals(bob, fine.seat)
        assertNull(fine.inHand)
    }

    @Test
    fun aBallFrozenToACushionHasToLeaveItToCount() {
        val frozen = Vector(0.0, PoolTable.LONG / 2 - reach())
        val soft = lying(frozen - Vector(0.0, 0.2), 3 to frozen, 9 to away).run { hold(cue.copy(toward = 0, fast = 240)) }.settled()

        assertEquals("fouls: drives no ball to a cushion", soft.foul)
    }

    @Test
    fun aScratchGivesTheCueBallToTheOther() {
        // Straight, with follow
        val scratched = lying(straight, 3 to atPocket, 9 to away).shoot(3, Pocket.UPPER_RIGHT, above = 450).settled()
        assertEquals("scratches", scratched.foul)
        assertEquals(Reach.ANYWHERE, scratched.inHand)

        val behind = lying(straight, 3 to atPocket, 9 to away, rules = Rules.DEFAULT.with(Pool.scratchOption, true)).shoot(3, Pocket.UPPER_RIGHT, above = 450).settled()
        assertEquals(Reach.BEHIND_LINE, behind.inHand)
    }

    @Test
    fun aShotFromBehindTheLineHasToPassIt() {
        val back = Vector(0.0, -0.9)
        val state = lying(Vector(0.0, 0.0), 3 to back, 9 to away).let { it.copy(inHand = Reach.BEHIND_LINE, balls = it.balls.drop(1)) }
        val shot = state.run { hold(cue.copy(x = 2000, y = -9000, toward = 270_000, fast = 1425)) }

        assertTrue(shot.isRolling)
        assertEquals("fouls: doesn't pass the line", shot.settled().foul)
    }

    @Test
    fun theEightWinsOnceTheRestAreGone() {
        val won = lying(straight, 8 to atPocket, 9 to away).sink(8)

        assertEquals(ann, won.winner)
        assertEquals(setOf(ann), Pool.outcome(won)?.places?.first())
    }

    @Test
    fun aSoftEightThatFallsLastOfAllWinsToo() {
        val way = (Pocket.UPPER_RIGHT.mouth - atPocket).to(1.0)

        for (fast in 600..1200 step 50) for (above in listOf(-300, 0)) {
            val shot = lying(atPocket - way * 0.35, 8 to atPocket, 9 to away).shoot(8, Pocket.UPPER_RIGHT, fast, above).settled()
            if (shot.foul == null && EIGHT in shot.pocketed) assertEquals("$fast mm/s, struck at $above", ann, shot.winner)
        }
    }

    @Test
    fun theEightWinsOnAnOpenTableOnceAGroupIsGone() {
        assertEquals(ann, lying(straight, 8 to atPocket, 9 to away, group = null).sink(8).winner)
    }

    @Test
    fun theOnlyBallThereIsToCallIsCalledOffACushionToo() {
        val state = lying(straight, 8 to atPocket, 9 to away)
        val table = Pool.view(state, ann).piles.single().pieces.last() as PoolTable

        assertEquals(EIGHT, table.called(state.cue.copy(toward = 270_000))?.ball)
    }

    @Test
    fun whatIsCalledIsStillToldAsTheBallsRoll() {
        val struck = lying(straight, 3 to atPocket, 4 to away).shoot(3, Pocket.UPPER_RIGHT)

        assertEquals(3 to Pocket.UPPER_RIGHT.ordinal, struck.cue.run { ball to pocket })
    }

    @Test
    fun theEightLosesTooSoonWithAFoulOrInAnotherPocket() {
        assertEquals("too soon", bob, lying(straight, 8 to atPocket, 3 to away).sink(8).winner)
        assertEquals("with a scratch", bob, lying(straight, 8 to atPocket, 9 to away).shoot(8, Pocket.UPPER_RIGHT, above = 450).settled().winner)
        assertEquals("elsewhere", bob, lying(straight, 8 to atPocket, 9 to away).run { copy(cue = cue.copy(pocket = 0)) }.sink(8).winner)
    }

    @Test
    fun aScratchOnTheEightLosesWithItOrAlwaysOrNever() {
        fun played(end: Int) = Rules.DEFAULT.with(Pool.endOption, end).let { rules ->
            val with = lying(straight, 8 to atPocket, 9 to away, rules = rules).shoot(8, Pocket.UPPER_RIGHT, above = 450).settled()
            // Straight into the pocket itself
            val without = lying(atPocket, 8 to away, 9 to Vector(0.3, -0.2), rules = rules).run { hold(cue.copy(toward = PoolCue.toward(PI / 4), fast = 1000)) }.settled()

            with to without
        }

        val (sunk, kept) = played(Pool.IF_SUNK)
        assertEquals("scratches", kept.foul)
        assertEquals(bob to null, sunk.winner to kept.winner)
        assertEquals(bob to bob, played(Pool.ALWAYS).let { (with, without) -> with.winner to without.winner })

        val (spotted, still) = played(Pool.NEVER)
        assertEquals(null to null, spotted.winner to still.winner)
        assertEquals(Vector(0.0, PoolTable.FOOT_SPOT), spotted.balls.single { it.number == EIGHT }.at)
        assertEquals(bob to Reach.ANYWHERE, spotted.seat to spotted.inHand)

        val early = lying(atPocket, 3 to away, 8 to Vector(0.3, -0.2), rules = Rules.DEFAULT.with(Pool.endOption, Pool.ALWAYS)).run { hold(cue.copy(toward = PoolCue.toward(PI / 4), fast = 1000)) }.settled()
        assertEquals("scratches", early.foul)
        assertNull("not while there is another to sink", early.winner)
    }

    @Test
    fun theBreakGivesTheGroupItSinksMostOfWhereThatIsPlayed() {
        // Only stripes, a scratch, more solids, one of each, more solids and more stripes
        val broken = listOf(28L, 37L, 49L, 59L, 64L, 67L).map { seed -> Pool.start(2, Rules.DEFAULT.with(Pool.groupOption, true), seed).run { seat to hold(cue.copy(fast = PoolCue.FASTEST)).settled() } }

        for ((breaker, after) in broken) {
            val (solids, stripes) = Group.entries.map { group -> after.pocketed.count { it in group.numbers } }
            val most = Group.SOLIDS.takeIf { solids > stripes } ?: Group.STRIPES.takeIf { stripes > solids }

            assertEquals("${after.pocketed}, ${after.foul}", most.takeIf { after.foul == null }, after.groupOf(breaker))
        }
        assertTrue("one of each leaves the table open", broken.any { (_, after) -> after.foul == null && after.pocketed.isNotEmpty() && after.group == null })
        assertEquals("all but the scratch and one of each", 4, broken.count { (_, after) -> after.group != null })
    }

    @Test
    fun aWeakBreakStandsWhereNoneIsPlayedOver() {
        val weak = Pool.start(2, Rules.DEFAULT.with(Pool.weakOption, false), 1).run { hold(cue.copy(fast = 730)) }.settled()

        assertTrue(weak.isAiming)
        assertFalse(weak.isBreak)
        assertNull(weak.inHand)
    }

    @Test
    fun aBreakThatDrivesTooFewBallsIsTheOthersToAnswer() {
        val weak = Pool.start(2, Rules.DEFAULT, 1).run { hold(cue.copy(fast = 730)) }.settled()

        assertEquals(listOf(After.SEND_BACK, After.BREAK, After.PLAY_ON), weak.after)
        assertFalse(weak.say(After.PLAY_ON).isBreak)
        assertEquals(weak.seat, weak.say(After.BREAK).seat)
        val sentBack = weak.say(After.SEND_BACK)
        assertEquals(weak.cue.seat, sentBack.seat)
        assertEquals(15, sentBack.balls.size)
        assertTrue(sentBack.isBreak)
    }

    @Test
    fun theEightOnTheBreakIsSpottedOrRackedAgainOrWins() {
        fun scratched(rules: Rules) = breaking(8 to atPocket, 1 to away, rules = rules).shoot(8, Pocket.UPPER_RIGHT, above = 450).settled()
        val sunk = scratched(Rules.DEFAULT)
        assertEquals("sinks the 8 but scratches", sunk.said?.text)
        assertEquals(bob, sunk.seat)
        assertEquals(listOf(After.BREAK, After.IN_HAND), sunk.after)
        assertEquals(Vector(0.0, PoolTable.FOOT_SPOT), sunk.say(After.IN_HAND).balls.single { it.number == EIGHT }.at)

        fun combination(rules: Rules) = breaking(1 to Vector(0.32, 0.83), 8 to atPocket, rules = rules).sink(1)
        val good = combination(Rules.DEFAULT)
        assertEquals(listOf(After.BREAK, After.PLAY_ON), good.after)
        assertEquals(ann, good.seat)
        val winning = Rules.DEFAULT.with(Pool.eightOption, true)
        assertEquals(ann, combination(winning).winner)
        assertEquals("and loses with a scratch", bob, scratched(winning).winner)
    }

    @Test
    fun aSpottedBallGoesBehindWhateverLiesOnTheSpot() {
        val at = listOf(Ball(1, Vector(0.0, PoolTable.FOOT_SPOT))).withSpotted(EIGHT).last().at

        assertEquals(2 * PoolTable.BALL, at.y - PoolTable.FOOT_SPOT, 0.001)
    }

    @Test
    fun aCueIsOnlyHeldAsItCanBe() {
        val state = lying(straight, 3 to atPocket, 9 to away)
        val wrong = listOf(state.cue.copy(seat = bob), state.cue.copy(toward = 360_000), state.cue.copy(drawn = 1001), state.cue.copy(fast = PoolCue.SLOWEST - 1), state.cue.copy(fast = PoolCue.FASTEST + 1), state.cue.copy(aside = 400, above = 400), state.cue.copy(ball = 9), state.cue.copy(pocket = 6))
        for (cue in wrong) assertEquals("$cue", state, state.hold(cue))

        val inHand = state.copy(inHand = Reach.BEHIND_LINE, balls = state.balls.drop(1))
        assertEquals("on another ball", inHand.copy(inHand = Reach.ANYWHERE), inHand.copy(inHand = Reach.ANYWHERE).run { hold(cue.copy(x = 4500, y = 10_000)) })
        assertEquals("past the line", inHand, inHand.run { hold(cue.copy(x = 0, y = 0)) })
        assertEquals("off the table", inHand, inHand.run { hold(cue.copy(x = 6000, y = -9000)) })
    }

    @Test
    fun aCueBallInHandIsPutDownClearOfTheOthers() {
        val balls = Pool.start(2, Rules.DEFAULT, 1).run { (Pool.view(this, seat).piles.single().pieces.last() as PoolTable).copy(inHand = Reach.ANYWHERE) }
        val at = balls.holding(Vector(0.0, 0.65))

        assertTrue(balls.isFree(at))
        assertTrue("$at", (at - Vector(0.0, 0.65)).length < 0.15)
    }

    @Test
    fun aCallIsWhatIsPlainToSeeUnlessNamed() {
        val table = Pool.view(lying(straight, 3 to atPocket, 4 to away), ann).piles.single().pieces.last() as PoolTable
        val cue = lying(straight, 3 to atPocket).shoot(3, Pocket.UPPER_RIGHT).cue

        assertEquals(PoolTable.Call(3, Pocket.UPPER_RIGHT), table.called(cue))
        assertEquals(PoolTable.Call(4, Pocket.LEFT), table.called(cue.copy(ball = 4, pocket = Pocket.LEFT.ordinal)))
        assertNull("only a cushion ahead", table.called(cue.copy(toward = 180_000, ball = null, pocket = null)))
    }

    /** What a hard break comes to, which no rule asks but how real it looks: most balls well away from where they were racked. */
    @Test
    fun aHardBreakSpreadsTheRack() {
        val spread = (1L..60L).map { seed ->
            val before = Pool.start(2, Rules.DEFAULT, seed)
            val after = before.run { hold(cue.copy(fast = PoolCue.FASTEST)) }.settled()

            before.balls.count { ball -> after.balls.firstOrNull { it.number == ball.number }?.let { (it.at - ball.at).length > 0.2 } != false } to after.pocketed.size
        }

        assertTrue("$spread", spread.map { it.first }.average() > 9)
        assertTrue("$spread", spread.map { it.second }.average() in 0.2..3.0)
    }
}
