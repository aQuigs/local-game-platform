package com.sqftware.gamenight.games.hothoops

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Hoops
import com.sqftware.gamenight.table.Hoops.Companion.BALL
import com.sqftware.gamenight.table.Hoops.Companion.CAGE_FROM
import com.sqftware.gamenight.table.Hoops.Companion.CAGE_HIGH
import com.sqftware.gamenight.table.Hoops.Companion.END_HIGH
import com.sqftware.gamenight.table.Hoops.Companion.HALF_LONG
import com.sqftware.gamenight.table.Hoops.Companion.HALF_WIDE
import com.sqftware.gamenight.table.Hoops.Companion.RIM_Y
import com.sqftware.gamenight.table.Hoops.Companion.RIM_Z
import com.sqftware.gamenight.table.Hoops.Companion.TRAY_END
import com.sqftware.gamenight.table.Hoops.Companion.WALL
import com.sqftware.gamenight.table.Hoops.Companion.floor
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Quaternion
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Vector3
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.sensibleMove
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HotHoopsTest : GameContract<HoopsState>(HotHoops) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    /** One who pulls all the way, aimed well aside, and so mostly sends the ball off the toy. */
    private val wild = Shooter(best = Move.Pull.ALL, unsteady = 0, aside = 150, slow = 5)

    override fun choose(snapshot: Snapshot, random: Random) = checkNotNull(snapshot.sensibleMove(random))

    /** With the ball at [at] loose there instead, shot by [shooter] and still in the air if [isAloft]. */
    private fun HoopsState.with(at: Int, where: Vector3, speed: Vector3 = Vector3.NONE, shooter: Int = 0, isAloft: Boolean = true) =
        copy(balls = balls.mapIndexed { index, ball -> if (index == at) Ball(where, Lying.Loose, speed, shooter = shooter, isAloft = isAloft) else ball })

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
        assertEquals(listOf(Lying.Cup(0), Lying.Tray(0), Lying.Cup(1), Lying.Tray(1)), two.balls.map { it.lying })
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
        assertEquals(1, through.hits.rim)
        assertEquals(1, through.left(1) - dropping.left(1))

        val rolling = generateSequence(through, HotHoops::timeUp).takeWhile { it.balls[0].lying !is Lying.Tray }.toList()
        val home = HotHoops.timeUp(rolling.last())
        assertEquals(1, (home.balls[0].lying as Lying.Tray).end)
        assertTrue(rolling.all { hoopsOf(it).isRolling })
        assertEquals(false, hoopsOf(home).isRolling)
        assertEquals(1, home.hits.tray)
    }

    @Test
    fun aMissIsHeardAsItLandsAndNotAfter() {
        val miss = generateSequence(HotHoops.play(go(), ann, Move.Pull(HotHoops.board, 0, 700)), HotHoops::timeUp).take(40).toList()

        assertEquals(1, miss.last().hits.court)
        assertEquals(0, miss.last().hits.tray)
        assertTrue(miss.none { hoopsOf(it).isRolling })
    }

    private fun hoopsOf(state: HoopsState) = HotHoops.view(state, ann).piles.single().pieces.single() as Hoops

    /** Each tick from this until its first ball lies in a tray again, at most [most]. */
    private fun HoopsState.untilBack(most: Int = 300) = generateSequence(this, HotHoops::timeUp).take(most).toList().let { ticks -> ticks.take(ticks.indexOfFirst { it.balls[0].lying is Lying.Tray } + 1) }

    /** Whether the first ball never moves so far in a tick that the screens would put it there rather than glide it, as only a hand moves it fast. */
    private fun List<HoopsState>.glides() = zipWithNext().all { (one, other) -> (other.balls[0].at - one.balls[0].at).length < 130 }

    @Test
    fun aBallOffTheToyRollsToRestOnTheTableAndIsCarriedBackOverTheSideToItsShootersTray() {
        val ticks = go().with(0, Vector3(200.0, -100.0, 80.0), Vector3(300.0, 0.0, 0.0), shooter = 0).untilBack()
        val out = ticks.first { it.balls[0].lying is Lying.Out }
        val still = ticks.last { it.balls[0].lying is Lying.Out }.balls[0]

        assertEquals("sends a ball off the toy", HotHoops.view(out, bob).notice?.text)
        assertEquals(ann, HotHoops.view(out, bob).notice?.seat)
        assertEquals("$still", BALL.toDouble(), still.at.z, 0.5)
        assertTrue("$still", still.at.x > HALF_WIDE + BALL && still.at.x < 400)
        assertTrue(ticks.any { it.balls[0].lying is Lying.Carried })
        assertEquals(Lying.Tray(0), ticks.last().balls[0].lying)
        assertTrue(ticks.glides())
    }

    @Test
    fun aBallOffTheFarEndIsCarriedBackOverTheCagesAndTheHandle() {
        val ticks = go().with(0, Vector3(0.0, 360.0, 150.0), Vector3(0.0, 600.0, 0.0), shooter = 0).untilBack()
        val overCages = ticks.map { it.balls[0] }.filter { it.lying is Lying.Carried && abs(it.at.y) < CAGE_FROM }

        assertEquals(Lying.Tray(0), ticks.last().balls[0].lying)
        assertTrue(overCages.isNotEmpty())
        assertTrue("$overCages", overCages.all { it.at.z > CAGE_HIGH + BALL + if (abs(it.at.y) < 62) 45 else 0 })
        assertTrue(ticks.glides())
    }

    @Test
    fun aBallKnockedOffTheToyOnceItHasLandedGoesBackToTheTrayOfItsSideWithNobodyBlamed() {
        val inTray = Ball(Vector3(150.0, 200.0, 40.0), Lying.Tray(1), Vector3(200.0, 0.0, 0.0), shooter = 0)
        val onCourt = Ball(Vector3(70.0, 150.0, 100.0), Lying.Loose, Vector3(400.0, 0.0, 200.0), shooter = 0)

        for (knocked in listOf(inTray, onCourt)) {
            val ticks = generateSequence(go().copy(balls = go().balls.mapIndexed { at, ball -> if (at == 3) knocked else ball }), HotHoops::timeUp).take(200).toList()
            val out = ticks.first { it.balls[3].lying is Lying.Out }

            assertEquals("$knocked", Lying.Out(1, isShot = false), out.balls[3].lying)
            assertTrue("$knocked", ticks.none { HotHoops.view(it, ann).notice?.text == "sends a ball off the toy" })
            assertEquals("$knocked", Lying.Tray(1), ticks.last().balls[3].lying)
        }
    }

    // Nothing turns a ball at rest, in a cup or a tray, however long it lies there while another flies about; nor does a hand carrying one
    @Test
    fun aBallAtRestKeepsExactlyWhereItIsAndHowItIsTurned() {
        val ticks = generateSequence(HotHoops.play(go(), ann, Move.Pull(HotHoops.board, 0, 600)), HotHoops::timeUp).take(80).toList()

        for (bobs in listOf(2, 3)) assertEquals(1, ticks.map { it.balls[bobs].at to it.balls[bobs].turned }.distinct().size)
        assertEquals(Lying.Cup(0), ticks.last().balls[1].lying)
        assertEquals(1, ticks.map { it.balls[1].turned }.distinct().size)
    }

    @Test
    fun aBallLyingStillOnTopOfTheToyIsFetchedToItsShootersTrayAndThenOntoTheirEmptyLever() {
        val emptied = go().copy(balls = go().balls.mapIndexed { at, ball -> if (at == 1) lyingIn(1, 2) else ball })
        // On the navy middle, beside the handle
        val onTop = emptied.with(0, Vector3(60.0, 0.0, CAGE_HIGH + 4.0 + BALL), shooter = 0)

        val fetched = generateSequence(onTop, HotHoops::timeUp).take(60).first { it.balls[0].lying is Lying.Tray }
        assertEquals(0, (fetched.balls[0].lying as Lying.Tray).end)

        val loaded = fetched.ticked(20)
        assertEquals(1, loaded.balls.count { it.lying == Lying.Cup(0) })
        assertEquals(listOf(HotHoops.pull), HotHoops.legalMoves(loaded, ann))
    }

    @Test
    fun theFirstWithNoBallsLeftWinsAndAloneTheTimeIsTold() {
        val annDone = HotHoops.timeUp(go().copy(balls = go().balls.mapIndexed { at, ball -> if (ball.side == 0) lyingIn(1, at * 3) else ball })).ticked(10)

        assertEquals(listOf(setOf(ann), setOf(bob)), HotHoops.outcome(annDone)?.places)
        assertEquals("has no balls left!", HotHoops.view(annDone, bob).notice?.text)
        assertEquals(emptyList<Move>(), HotHoops.legalMoves(annDone, bob))

        val alone = HotHoops.timeUp(go(1).copy(balls = (0 until 4).map { lyingIn(1, it) }, ticks = 454)).ticked(10)
        assertEquals(listOf(setOf(ann)), HotHoops.outcome(alone)?.places)
        assertEquals("gets all 4 through in 0:30!", HotHoops.view(alone, ann).notice?.text)
        assertEquals("0:30", HotHoops.view(alone.copy(ticks = alone.ticks + RUN_ON), ann).facts.last().value)
    }

    /** Ann's last ball as it drops through her hoop, and [bobsLate] still loose. */
    private fun lastShots(bobsLate: Ball): HoopsState {
        val annsLast = Ball(Vector3(0.0, -RIM_Y.toDouble(), RIM_Z + 30.0), Lying.Loose, Vector3(0.0, 0.0, -600.0), shooter = 0, isAloft = true)

        return go().copy(balls = listOf(annsLast, lyingIn(1, 2), bobsLate, lyingIn(1, 1)))
    }

    private fun HoopsState.rolled() = generateSequence(this) { state -> state.takeIf { HotHoops.timer(it) != null }?.let(HotHoops::timeUp) }.take(500).toList()

    @Test
    fun onceASideIsEmptyTheLeversLockUntilEveryBallRestsAndThenItWinsWithEveryBallCountedWhereItLies() {
        // Coming down on his own court, it rolls back into his tray
        val rolled = lastShots(Ball(Vector3(40.0, 130.0, 90.0), Lying.Loose, shooter = 1, isAloft = true)).rolled()
        val settling = rolled.first { it.settling != null }
        val over = rolled.last()

        assertEquals(Lying.Loose, settling.balls[2].lying)
        assertEquals(listOf(emptyList<Move>(), emptyList()), listOf(ann, bob).map { HotHoops.legalMoves(settling, it) })
        assertTrue(rolled.dropLast(1).none { HotHoops.outcome(it) != null || HotHoops.view(it, bob).notice?.text == "has no balls left!" })
        assertTrue(over.balls.none { it.isMoving })
        assertTrue("${over.ticks - settling.ticks}", over.ticks - settling.ticks <= RUN_ON)
        assertEquals(1, (over.balls[2].lying as Lying.Tray).end)
        assertEquals(listOf(setOf(ann), setOf(bob)), HotHoops.outcome(over)?.places)
        assertEquals("has no balls left!", HotHoops.view(over, bob).notice?.text)
        assertEquals(listOf("0", "4"), HotHoops.view(over, ann).facts.map { it.value })
    }

    @Test
    fun aLateBasketThatRollsIntoTheEmptiedSidesTrayPutsItBackInPlay() {
        // Dropping from under the roof, it is through a tick after Ann's
        val rolled = lastShots(Ball(Vector3(0.0, RIM_Y.toDouble(), RIM_Z + 70.0), Lying.Loose, shooter = 1, isAloft = true)).rolled()
        val settling = rolled.first { it.settling != null }
        val resumed = rolled.first { it.ticks > settling.ticks && it.settling == null }

        assertEquals(listOf(emptyList<Move>(), emptyList()), listOf(ann, bob).map { HotHoops.legalMoves(settling, it) })
        assertTrue(rolled.none { HotHoops.outcome(it) != null || HotHoops.view(it, bob).notice?.text == "has no balls left!" })
        assertEquals(1, resumed.left(0))
        assertEquals(listOf(HotHoops.pull), HotHoops.legalMoves(resumed, ann))
        assertTrue(rolled.last().hasLoaded(0))
    }

    @Test
    fun aPullMadeAtAnEmptyLeverGoesStaleOnceABallIsPutOnIt() {
        val pull = Move.Pull(HotHoops.board, 0, BEST)
        val dealt = Match.start(HotHoops, 2, Rules.DEFAULT, seed = 1).settled()
        val shot = checkNotNull(dealt.play(ann, pull, dealt.version))
        val loaded = generateSequence(shot) { it.timeUp() }.first { it.state.hasLoaded(0) }

        assertNotNull(shot.timeUp().play(ann, pull, seen = shot.version))
        assertNull(loaded.play(ann, pull, seen = shot.version))
        assertNotNull(loaded.play(ann, pull, seen = loaded.version))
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

    // One that comes down beside the far end, past it or on its pedestal is off the toy, and not in the tray there
    @Test
    fun aFullPullAimedAsideMostlyFliesOffTheToyAndSeldomCountsAsGone() {
        val landings = (1..100).map { seed -> landing(1000, turn = (if (seed % 2 == 0) 1 else -1) * (100 + seed % 51), seed = seed.toLong()).first }
        val off = landings.count { it == Landing.OFF }
        val over = landings.count { it == Landing.OVER }

        assertTrue("$off off and $over gone of 100", off > 80 && over < 5)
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

    // Against one who sends balls off the toy, a hand is often carrying one back as the other's side empties
    @Test
    fun aGameIsDecidedOnlyOnceEveryBallHasLainAtRestUntilAScreenHasGlidedItThere() {
        val steady = Shooter(best = BEST, unsteady = 15, aside = 10, slow = 20)
        var isCarriedWhileSettling = false

        for (seed in 1L..6L) for (shooters in listOf(listOf(steady), listOf(steady, steady), listOf(steady, wild))) {
            val seen = mutableListOf<HoopsState>()
            val over = played(shooters, seed) { seen += it }
            val game = "${shooters.size} seats, seed $seed"

            assertTrue("$game: ${over.balls}", HotHoops.outcome(over) != null && over.balls.none { it.isMoving })
            assertEquals(game, 1, seen.takeLast(3).map { it.balls }.distinct().size)
            assertTrue(game, seen.none { it.settling != null && !it.isOver && HotHoops.timer(it) == null })
            isCarriedWhileSettling = isCarriedWhileSettling || seen.any { it.settling != null && it.balls.any { ball -> ball.lying is Lying.Carried || ball.lying is Lying.Out } }
        }
        assertTrue(isCarriedWhileSettling)
    }

    // Only a hand moves a ball other than by rolling it, and it takes it around the toy and the other balls, as they lie or come, and as a screen
    // glides it from tick to tick
    @Test
    fun noBallEverOverlapsAnotherOrIsCarriedThroughTheToy() {
        val shaky = Shooter(best = BEST, unsteady = 40, aside = 30, slow = 10)

        for (seed in 1L..4L) for (shooters in listOf(listOf(shaky), listOf(shaky, wild))) {
            var before: HoopsState? = null
            played(shooters, seed) { state ->
                val was = before ?: state
                before = state
                for ((at, ball) in state.balls.withIndex()) {
                    val from = was.balls[at]
                    val isHanded = (ball.lying as? Lying.Carried)?.gone?.let { it > 0 } ?: (from.lying is Lying.Carried)
                    assertTrue("seed $seed: $from to $ball", !isHanded || (1..4).all { isClear(from.at + (ball.at - from.at) * (it / 4.0), -1.0, emptyList()) })
                }

                val balls = state.balls.filter { it.lying !is Lying.Chute }
                for ((at, ball) in balls.withIndex()) for (other in balls.drop(at + 1)) assertTrue("seed $seed: $ball, $other", (ball.at - other.at).length > 2 * BALL - 1)
            }
        }
    }

    @Test
    fun aHandLowersABallOnlyWhereNoneLiesAndTakesItOnToAFreePlaceIfOneRolledThere() {
        val out = Ball(Vector3(200.0, -100.0, BALL.toDouble()), Lying.Out(0, isShot = true), shooter = 0)
        val carried = checkNotNull(listOf(out, lyingIn(0, 1)).takenUp(0, 0, isToLever = false, slot(0, 0)))
        val ticks = generateSequence(listOf(carried, lyingIn(0, 0))) { it.ticked().balls }.take(60).toList()

        assertTrue(ticks.all { (one, other) -> (one.at - other.at).length > 2 * BALL - TOUCH })
        assertTrue(ticks.any { (it[0].lying as? Lying.Carried)?.let { hand -> (hand.to - slot(0, 0)).length > BALL } == true })
        assertTrue("${ticks.last()}", ticks.last()[0].lying == Lying.Tray(0) && ticks.last()[0].isAtRest)
    }

    // Under a cage, behind an elbow or on the table under a lever's blade, it is slid out from under first, as a lift there would go through the toy
    @Test
    fun aHandSlidesABallOutFromUnderTheToyAndCarriesItClearOfTheToyAndTheBallInTheCup() {
        val loaded = Ball(cup(0), Lying.Cup(0))
        val under = listOf(
            Vector3(13.0, -110.0, floor(110.0) + BALL) to true,
            Vector3(30.0, 27.0, floor(27.0) + BALL) to false,
            Vector3(40.0, -32.0, floor(32.0) + BALL) to false,
            Vector3(0.0, -372.0, BALL.toDouble()) to false,
            Vector3(25.0, -385.0, BALL.toDouble()) to false,
        )

        for ((from, isToLever) in under) {
            val balls = if (isToLever) listOf(Ball(from, Lying.Loose)) else listOf(Ball(from, Lying.Loose), loaded)
            val hand = checkNotNull(balls.takenUp(0, 0, isToLever, if (isToLever) cup(0) else slot(0, 0))).lying as Lying.Carried

            assertTrue("$from", hand.way.zipWithNext().all { (one, other) -> (0..100).all { isClear(one + (other - one) * (it / 100.0), -1.0, balls.drop(1).map(Ball::at)) } })
            assertTrue("$from", hand.way.all { turn -> (0..hand.ticks).any { (hand.at(it) - turn).length < 1e-9 } })
        }
    }

    @Test
    fun aHandCatchesABallRollingSlowlyOnlyInItsTrayAndNotUpTheCourt() {
        val up = Ball(Vector3(10.0, -150.0, floor(150.0) + BALL), Lying.Tray(0), Vector3(0.0, 160.0, 0.0), Vector3(-160.0 / BALL, 0.0, 0.0), shooter = 1)
        val empty = go().copy(balls = go().balls.mapIndexed { at, ball -> if (at == 0) lyingIn(1, 2) else if (at == 1) up else ball })
        val ticks = generateSequence(empty, HotHoops::timeUp).take(60).map { it.balls[1] }.toList()
        val taken = ticks.first { it.lying is Lying.Carried }

        assertTrue("$taken", taken.isInTray)
        assertEquals(Lying.Cup(0), ticks.last().lying)
    }

    @Test
    fun aBasketWaitsInTheChuteWhileABallLiesWhereItComesOut() {
        val sinking = Ball(Vector3(0.0, RIM_Y.toDouble(), RIM_Z - BALL.toDouble()), Lying.Chute(toward = 0, left = 1, across = 0.0))
        val lying = Ball(Vector3(0.0, -CHUTE_OUT, floor(CHUTE_OUT) + BALL), Lying.Loose)
        val ticks = generateSequence(listOf(sinking, lying)) { it.ticked().balls }.take(40).toList()

        assertTrue(ticks[1][0].lying is Lying.Chute)
        assertTrue(ticks.last()[0].lying !is Lying.Chute)
        assertTrue(ticks.all { (one, other) -> one.lying is Lying.Chute || (one.at - other.at).length > 2 * BALL - 1 })
    }

    @Test
    fun ballsRightOnEachOtherComeApart() {
        val air = Vector3(0.0, -200.0, 120.0)
        val inAir = listOf(Ball(air, Lying.Loose), Ball(air, Lying.Loose)).ticked().balls
        val onOne = listOf(Ball(slot(0, 0), Lying.Loose), lyingIn(0, 0)).ticked().balls

        for ((one, other) in listOf(inAir, onOne)) assertTrue("$one, $other", (one.at - other.at).length > BALL)
    }

    @Test
    fun aBasketRollsOutAsFarAsideAsItDroppedThroughTheRim() {
        fun out(across: Double) = listOf(Ball(Vector3(0.0, RIM_Y.toDouble(), RIM_Z - BALL.toDouble()), Lying.Chute(toward = 0, left = 1, across = across))).ticked().balls.single()

        assertEquals(0.0, out(0.0).speed.x, 0.0)
        assertTrue("${out(20.0)}", out(20.0).at.x > 0 && out(20.0).speed.x > 100)
        assertTrue("${out(-20.0)}", out(-20.0).at.x < 0 && out(-20.0).speed.x < -100)
    }

    @Test
    fun aBallLeaningOnOneInItsTrayFromTheCourtIsNotHome() {
        val tray = lyingIn(0, 2)
        val leaning = Ball(tray.at + Vector3(0.0, 2.0 * BALL, floor(tray.at.y + 2 * BALL) - floor(tray.at.y)), Lying.Loose)
        val ticks = generateSequence(listOf(leaning, tray, lyingIn(0, 0))) { it.ticked().balls }.take(6).toList()

        assertTrue("${ticks.last()}", abs(ticks.last()[0].at.y) < TRAY_END && ticks.none { it[0].lying is Lying.Tray })
    }

    @Test
    fun aBallAtRestHoldsStillAsAnotherSettlesAgainstIt() {
        val ticks = generateSequence(listOf(lyingIn(0, 0), Ball(slot(0, 2), Lying.Tray(0)))) { it.ticked().balls }.take(40).toList()

        assertEquals(1, ticks.map { it[0].at to it[0].turned }.distinct().size)
        assertTrue("${ticks.last()}", ticks.last()[1].isAtRest)
    }

    @Test
    fun takingABallUpLetsTheOneThatLeanedOnItRollDownToTheWall() {
        // Alone, the first two lie against the end wall and the third behind the first, which the hand takes, as nearest the cup
        val empty = go(1).copy(balls = go(1).balls.mapIndexed { at, ball -> if (at == 0) lyingIn(1, 0) else ball })
        val ticks = generateSequence(empty, HotHoops::timeUp).take(40).toList()

        assertTrue(ticks.last().hasLoaded(0))
        assertTrue("${ticks.last().balls[3]}", ticks.last().balls[3].isAtRest && abs(ticks.last().balls[3].at.y) > HALF_LONG - WALL - BALL - 1)
    }

    @Test
    fun aBallSpinningInPlaceSoonStopsAndAHandCatchesOneRollingSlowly() {
        val spinning = listOf(Ball(slot(0, 0), Lying.Tray(0), spins = Vector3(0.0, 0.0, 20.0)))
        val rolling = Ball(slot(0, 0) - Vector3(30.0, 0.0, 0.0), Lying.Tray(0), Vector3(60.0, 0.0, 0.0), Vector3(0.0, 60.0 / BALL, 0.0))
        val empty = go().copy(balls = go().balls.mapIndexed { at, ball -> if (at == 0) lyingIn(1, 0) else if (at == 1) rolling else ball })

        assertTrue(generateSequence(spinning) { it.ticked().balls }.drop(16).first().single().spins.length < 1)
        assertTrue(generateSequence(empty, HotHoops::timeUp).take(6).any { (it.balls[1].lying as? Lying.Carried)?.isToLever == true })
    }

    @Test
    fun aShotIsAsHardAsItsPullAndOnlyAsFarAsideAsTheLeverSwivels() {
        val straight = Ball(cup(0), Lying.Cup(0)).shot(0, turn = 0, far = 600, unsteady = 0.0, astray = 0.0)
        val wide = Ball(cup(0), Lying.Cup(0)).shot(0, turn = 900, far = 600, unsteady = 0.0, astray = 0.0)

        assertEquals(flung(600), straight.speed.length, 1e-6)
        assertEquals(0.0, straight.speed.x, 1e-6)
        assertEquals(Math.toRadians(Hoops.SWIVEL.toDouble()), atan2(wide.speed.x, wide.speed.y), 1e-6)
    }

    // A catapult's ball turns with its arm, so it leaves spinning as fast as the arm swung, about the arm's pivot
    @Test
    fun aBallFliesOffSpinningAsFastAsItsLeverSwungItWithItsTopForward() {
        for ((end, turn) in listOf(0 to 0, 0 to 120, 1 to -80)) {
            val shot = Ball(cup(end), Lying.Cup(end)).shot(end, turn, far = BEST, unsteady = 0.6, astray = -0.4)
            val lever = Math.toRadians(turn / 10.0)
            val ahead = Hoops.ahead(end)
            val top = Vector3(shot.spins.y, -shot.spins.x, 0.0)

            assertEquals(shot.speed.length / ARM, shot.spins.length, 1e-9)
            assertEquals(0.0, shot.spins.z, 1e-9)
            assertEquals(0.0, shot.spins dot Vector3(ahead * sin(lever), ahead * cos(lever), 0.0), 1e-9)
            assertTrue("$shot", top dot shot.speed > 0)
        }
    }

    /** The angle between two ways a ball is turned. */
    private fun Quaternion.angleTo(other: Quaternion) = 2 * acos(abs(w * other.w + x * other.x + y * other.y + z * other.z).coerceAtMost(1.0))

    // Up its court beside the elbow under the hoop, slowing as it goes
    @Test
    fun aBallSlidingOntoACourtSoonRollsTurningOnceAroundForEachOfItsCircumferencesItGoes() {
        val start = Ball(Vector3(55.0, -200.0, floor(200.0) + BALL), Lying.Loose, Vector3(0.0, 400.0, 0.0))
        val rolled = generateSequence(listOf(start)) { it.ticked().balls }.map { it.single() }.take(9).toList().drop(2)

        val gone = rolled.zipWithNext { one, other -> (other.at - one.at).length }.sum()
        val turned = rolled.zipWithNext { one, other -> one.turned.angleTo(other.turned) }.sum()

        assertTrue("$rolled", rolled.all { it.lying == Lying.Loose })
        assertEquals(gone / BALL, turned, gone / BALL * 0.02)
    }

    // The board grips the ball's front, which backspin sends up, so the board pushes it down
    @Test
    fun backspinSendsABallDownOffTheBackboard() {
        fun rebound(spins: Vector3) = listOf(Ball(Vector3(0.0, -45.5, RIM_Z + 50.0), Lying.Loose, Vector3(0.0, 1_000.0, 0.0), spins, shooter = 0, isAloft = true)).ticked().balls.single()
        val plain = rebound(Vector3.NONE)
        val backspun = rebound(Vector3(60.0, 0.0, 0.0))

        assertTrue("$plain", plain.speed.y < 0 && backspun.speed.y < 0)
        assertTrue("$backspun against $plain", backspun.speed.z < plain.speed.z - 100)
        assertTrue("$backspun", backspun.spins.x in 0.0..50.0)
    }

    @Test
    fun aHandPutsABallFromTheTrayOntoTheEmptyLeverOverTheEndWallAndNeverTurnsIt() {
        val empty = go().copy(balls = go().balls.mapIndexed { at, ball -> if (at == 0) lyingIn(1, 2) else ball })
        val path = generateSequence(empty, HotHoops::timeUp).take(30).map { it.balls[1] }.toList()
        val loaded = path.indexOfFirst { it.lying == Lying.Cup(0) }
        val carried = path.subList(path.indexOfFirst { it.lying is Lying.Carried }, loaded + 1)

        assertTrue("$path", loaded > 0)
        assertTrue(carried.zipWithNext().all { (one, other) -> (other.at - one.at).length < 120 })
        assertTrue(carried.drop(1).all { abs(it.at.y) < HALF_LONG - WALL - BALL || abs(it.at.y) > HALF_LONG + BALL || it.at.z > END_HIGH + BALL })
        assertEquals(0.0, (carried.last().at - cup(0)).length, 1e-9)
        assertTrue(carried.all { it.turned == path[0].turned })
    }

    @Test
    fun aBallRollingIntoATrayKnocksTheOneThereAndBothRollToRestWithoutAJump() {
        val rolling = Ball(Vector3(10.0, -120.0, floor(120.0) + BALL), Lying.Loose, Vector3(0.0, -300.0, 0.0))
        val ticks = generateSequence(listOf(rolling, lyingIn(0, 0))) { it.ticked().balls }.take(80).toList()
        val rest = ticks.last()

        assertTrue(ticks.zipWithNext().all { (one, other) -> one.zip(other).all { (was, now) -> (now.at - was.at).length < 40 } })
        assertTrue(ticks.any { it[1].at != lyingIn(0, 0).at })
        assertTrue("$rest", rest.all { it.isAtRest && it.lying == Lying.Tray(0) && abs(it.at.y) > TRAY_END })
        assertTrue("$rest", (rest[0].at - rest[1].at).length > 2 * BALL - 0.5)
        assertEquals(rest, generateSequence(rest) { it.ticked().balls }.take(40).last())
    }
}
