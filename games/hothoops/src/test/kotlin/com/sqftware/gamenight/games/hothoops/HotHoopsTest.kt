package com.sqftware.gamenight.games.hothoops

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Hoops
import com.sqftware.gamenight.table.Hoops.Companion.BALL
import com.sqftware.gamenight.table.Hoops.Companion.CAGE_HIGH
import com.sqftware.gamenight.table.Hoops.Companion.HALF_LONG
import com.sqftware.gamenight.table.Hoops.Companion.HALF_WIDE
import com.sqftware.gamenight.table.Hoops.Companion.RIM_Y
import com.sqftware.gamenight.table.Hoops.Companion.RIM_Z
import com.sqftware.gamenight.table.Hoops.Companion.WALL
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Vector3
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.sensibleMove
import kotlin.math.atan2
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HotHoopsTest : GameContract<HoopsState>(HotHoops) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    override fun choose(snapshot: Snapshot, random: Random) = checkNotNull(snapshot.sensibleMove(random))

    /** With the ball at [at] loose there instead, shot by [shooter] and still in the air if [isAloft]. */
    private fun HoopsState.with(at: Int, where: Vector3, speed: Vector3 = Vector3.NONE, shooter: Int = 0, isAloft: Boolean = true) =
        copy(balls = balls.mapIndexed { index, ball -> if (index == at) Ball(where, Lying.Loose, speed, shooter, isAloft) else ball })

    @Test
    fun theCountGoesThreeTwoOneGoAndNobodyShootsThroughIt() {
        val counting = generateSequence(HotHoops.start(2, Rules.DEFAULT, seed = 1), HotHoops::onward).toList()

        assertEquals(listOf("3", "2", "1", "Go!"), counting.map { HotHoops.view(it, ann).notice?.text })
        assertTrue(counting.dropLast(1).all { HotHoops.legalMoves(it, ann).isEmpty() })
        assertEquals(listOf(HotHoops.pull), HotHoops.legalMoves(counting.last(), bob))
        assertNull(HotHoops.timer(counting.last()))
    }

    @Test
    fun eachEndStartsWithABallOnItsLeverAndOneInItsTrayAndAloneAllFourAreTheFirstSeats() {
        val two = go(2)
        val one = go(1)

        assertEquals(listOf(2, 2), listOf(0, 1).map(two::left))
        assertEquals(listOf(Lying.Cup(0), Lying.Tray(0, 1), Lying.Cup(1), Lying.Tray(1, 1)), two.balls.map { it.lying })
        assertEquals(4, one.left(0))
        assertEquals(1, one.balls.count { it.lying is Lying.Cup })
        assertEquals(listOf(Hoops.BallState.CUP, Hoops.BallState.FREE), (HotHoops.view(two, ann).piles.single().pieces.single() as Hoops).balls.take(2).map { it.state })
    }

    @Test
    fun aBallInTheAirIsItsShootersAndDownTheChuteItIsTheSideItRollsOutOn() {
        val flying = go().with(0, Vector3(0.0, 80.0, 300.0), shooter = 0)
        val landed = flying.with(0, Vector3(0.0, 80.0, 70.0), shooter = 0, isAloft = false)
        val chuted = go().copy(balls = go().balls.mapIndexed { at, ball -> if (at == 0) ball.copy(lying = Lying.Chute(toward = 1)) else ball })

        assertEquals(0, flying.balls[0].side)
        assertEquals(1, landed.balls[0].side)
        assertEquals(1, chuted.balls[0].side)
    }

    @Test
    fun aBasketDropsDownTheChuteAndRollsOutOnTheOtherSideIntoItsTray() {
        val dropping = go().with(0, Vector3(0.0, -RIM_Y.toDouble(), RIM_Z + 30.0), Vector3(0.0, 0.0, -600.0))

        val through = dropping.ticked(3)
        assertEquals(Lying.Chute(toward = 1), through.balls[0].lying.let { (it as Lying.Chute).copy(left = CHUTE_TICKS) })
        assertEquals(1, through.rimHits)
        assertEquals(1, through.left(1) - dropping.left(1))

        val rolling = generateSequence(through, HotHoops::timeUp).takeWhile { it.balls[0].lying !is Lying.Tray }.toList()
        val home = HotHoops.timeUp(rolling.last())
        assertEquals(1, (home.balls[0].lying as Lying.Tray).end)
        assertTrue(rolling.all { hoopsOf(it).isRolling })
        assertEquals(false, hoopsOf(home).isRolling)
        assertEquals(1, home.trayHits)
    }

    @Test
    fun aMissIsHeardAsItLandsAndNotAfter() {
        val miss = generateSequence(HotHoops.play(go(), ann, Move.Pull(HotHoops.board, 0, 700)), HotHoops::timeUp).take(40).toList()

        assertEquals(1, miss.last().bounces)
        assertEquals(0, miss.last().trayHits)
        assertTrue(miss.none { hoopsOf(it).isRolling })
    }

    private fun hoopsOf(state: HoopsState) = HotHoops.view(state, ann).piles.single().pieces.single() as Hoops

    @Test
    fun aBallOffTheToyLiesOnTheTableAndIsFetchedToItsShootersTray() {
        val falling = go().with(0, Vector3(200.0, -100.0, 80.0), Vector3(300.0, 0.0, 0.0), shooter = 0)

        val out = generateSequence(falling, HotHoops::timeUp).first { it.balls[0].lying is Lying.Out }
        assertEquals(BALL.toDouble(), out.balls[0].at.z, 0.0)
        assertEquals("sends a ball off the toy", HotHoops.view(out, bob).notice?.text)
        assertEquals(ann, HotHoops.view(out, bob).notice?.seat)

        val back = generateSequence(out, HotHoops::timeUp).first { it.balls[0].lying !is Lying.Out }
        assertEquals(0, (back.balls[0].lying as Lying.Tray).end)
    }

    @Test
    fun aBallOffTheToyBesideAPedestalLiesAgainstTheSideOfTheBaseWhereBothBoardsShowIt() {
        val falling = go().with(0, Vector3(150.0, -330.0, 40.0), Vector3(0.0, 0.0, -300.0), shooter = 0)

        val out = generateSequence(falling, HotHoops::timeUp).first { it.balls[0].lying is Lying.Out }
        assertEquals(Vector3((HALF_WIDE + BALL).toDouble(), -(HALF_LONG - WALL).toDouble(), BALL.toDouble()), out.balls[0].at)
    }

    @Test
    fun aBallLyingStillOnTopOfTheToyIsFetchedToItsShootersTrayAndThenOntoTheirEmptyLever() {
        val emptied = go().copy(balls = go().balls.mapIndexed { at, ball -> if (at == 1) Ball(slot(1, 2), Lying.Tray(1, 2)) else ball })
        // On the navy middle, beside the handle
        val onTop = emptied.with(0, Vector3(60.0, 0.0, CAGE_HIGH + 4.0 + BALL), shooter = 0)

        val fetched = generateSequence(onTop, HotHoops::timeUp).take(30).first { it.balls[0].lying !is Lying.Loose }
        assertEquals(0, (fetched.balls[0].lying as Lying.Tray).end)

        val loaded = fetched.ticked(20)
        assertEquals(1, loaded.balls.count { it.lying == Lying.Cup(0) })
        assertEquals(listOf(HotHoops.pull), HotHoops.legalMoves(loaded, ann))
    }

    @Test
    fun theFirstWithNoBallsLeftWinsAndAloneTheTimeIsTold() {
        val annDone = HotHoops.timeUp(go().copy(balls = go().balls.mapIndexed { at, ball -> if (ball.side == 0) Ball(slot(1, at % 2 + 2), Lying.Tray(1, at % 2 + 2)) else ball }))

        assertEquals(listOf(setOf(ann), setOf(bob)), HotHoops.outcome(annDone)?.places)
        assertEquals("has no balls left!", HotHoops.view(annDone, bob).notice?.text)
        assertEquals(emptyList<Move>(), HotHoops.legalMoves(annDone, bob))

        val alone = HotHoops.timeUp(go(1).copy(balls = (0 until 4).map { Ball(slot(1, it), Lying.Tray(1, it)) }, ticks = 454))
        assertEquals(listOf(setOf(ann)), HotHoops.outcome(alone)?.places)
        assertEquals("gets all 4 through in 0:30!", HotHoops.view(alone, ann).notice?.text)
    }

    @Test
    fun onceASeatHasWonTheBallsRollOnUntilTheyLieStillAndABasketAfterChangesNothing() {
        val annsLast = Ball(Vector3(0.0, -RIM_Y.toDouble(), RIM_Z + 30.0), Lying.Loose, Vector3(0.0, 0.0, -600.0), shooter = 0, isAloft = true)
        // Dropping from under the roof, it is through a tick after Ann's
        val bobsLate = Ball(Vector3(0.0, RIM_Y.toDouble(), RIM_Z + 70.0), Lying.Loose, shooter = 1, isAloft = true)
        val lastShots = go().copy(balls = listOf(annsLast, Ball(slot(1, 2), Lying.Tray(1, 2)), bobsLate, Ball(slot(1, 1), Lying.Tray(1, 1))))

        val rolled = generateSequence(lastShots) { state -> state.takeIf { HotHoops.timer(it) != null }?.let(HotHoops::timeUp) }.toList()
        val won = rolled.first { it.decided != null }
        val over = rolled.last()

        assertNull(HotHoops.outcome(won))
        assertEquals(emptyList<Move>(), HotHoops.legalMoves(won, bob))
        assertEquals("has no balls left!", HotHoops.view(won, bob).notice?.text)
        assertEquals(1, over.left(0))
        assertTrue(over.balls.none { it.lying == Lying.Loose || it.lying is Lying.Chute })
        assertTrue("${over.ticks - won.ticks}", over.ticks - won.ticks <= RUN_ON)
        assertEquals(listOf(setOf(ann), setOf(bob)), HotHoops.outcome(over)?.places)
        assertEquals(listOf("0", "4"), HotHoops.view(over, ann).facts.map { it.value })
    }

    @Test
    fun aLeverCanBePulledWhileItIsEmptyAndOnlySnapsUpSoNobodyWaitsOnAnother() {
        val shot = HotHoops.play(go(), ann, Move.Pull(HotHoops.board, 0, BEST))
        val empty = HotHoops.play(shot, ann, Move.Pull(HotHoops.board, 0, BEST))

        assertEquals(listOf(HotHoops.pull), HotHoops.legalMoves(shot, ann))
        assertEquals(shot.balls, empty.balls)
        assertEquals(listOf(2, 0), empty.snaps)
    }

    @Test
    fun theBestPullScoresMoreThanHalfTheTimeAndOnlyANearlyFullOneFliesOffTheToy() {
        val short = shares(600)
        val best = shares(BEST)
        val aside = shares(BEST, turns = 100)
        val long = shares(850)
        val full = shares(1000)

        assertEquals("$short", 1.0, short.getValue(Landing.BACK), 0.05)
        assertTrue("$best", best.getValue(Landing.BASKET) in 0.5..0.7)
        assertTrue("$aside", aside.getValue(Landing.BASKET) < best.getValue(Landing.BASKET) - 0.15)
        assertTrue("$long", long.getValue(Landing.BASKET) < 0.1 && long.getValue(Landing.OFF) < 0.1)
        assertTrue("$full", full.getValue(Landing.OFF) > 0.3)
    }

    // As timed on film from the rim, a basket is in the far tray a median 0.53 s after, and a miss at rest back in its own 0.55 s after
    @Test
    fun aBasketIsInTheFarTrayAndAMissBackInItsOwnAboutHalfASecondAfterTheRim() {
        val shots = (1L..40L).map { landing(BEST, seed = it) }
        fun secondsOf(way: Landing) = shots.filter { it.first == way }.mapNotNull { it.second }.map { it * TICK.inWholeMilliseconds / 1000.0 }.sorted()
        val baskets = secondsOf(Landing.BASKET)
        val misses = secondsOf(Landing.BACK)

        assertTrue("$baskets", baskets[baskets.size / 2] in 0.45..0.65)
        assertTrue("$misses", misses[misses.size / 2] in 0.4..0.75)
    }

    // Steady shooters score so often that, with a ball to rid yourself of each time the other misses, a game is soon over
    @Test
    fun aGameBetweenSteadyShootersLastsSecondsToAMinuteAndTheSteadierWinsMost() {
        val steady = Shooter(best = BEST, unsteady = 15, aside = 10, slow = 20)
        val shaky = Shooter(best = BEST, unsteady = 40, aside = 30, slow = 20)

        val even = (1L..12L).map { played(listOf(steady, steady), it).ticks * TICK.inWholeMilliseconds / 1000 }.sorted()
        val won = (1L..12L).count { HotHoops.outcome(played(listOf(steady, shaky), it))?.places?.first() == setOf(ann) }

        assertTrue("$even", even[6] in 5..60)
        assertTrue("$won", won >= 9)
    }

    @Test
    fun aShotIsAsHardAsItsPullAndOnlyAsFarAsideAsTheLeverSwivels() {
        val straight = shot(0, turn = 0, far = 600, unsteady = 0.0, astray = 0.0)
        val wide = shot(0, turn = 900, far = 600, unsteady = 0.0, astray = 0.0)

        assertEquals(flung(600), straight.speed.length, 1e-6)
        assertEquals(0.0, straight.speed.x, 1e-6)
        assertEquals(Math.toRadians(Hoops.SWIVEL.toDouble()), atan2(wide.speed.x, wide.speed.y), 1e-6)
    }
}
