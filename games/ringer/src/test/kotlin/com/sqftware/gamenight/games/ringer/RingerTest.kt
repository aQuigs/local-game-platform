package com.sqftware.gamenight.games.ringer

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Ring
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.wonBy
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RingerTest : GameContract<RingerState>(Ringer) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val south = Move.Shoot.ALONG / 2

    override fun choose(snapshot: Snapshot, random: Random) = checkNotNull(snapshot.sensibleMove(random))

    /** Ann's turn, first after a lag, with the rack as it is dealt. */
    private fun aiming(players: Int = 2, rules: Rules = Rules.DEFAULT) = Ringer.start(players, rules, seed = 1).run {
        copy(step = Step.AIM, marbles = marbles.take(TARGETS).map { it?.copy(isHeld = false) } + List(players) { null }, lagged = lagged.map { null }, order = seats(players), turn = ann)
    }

    /** Once all it set rolling has stopped, and before that has been seen. */
    private fun RingerState.shot(move: Move.Shoot, by: Seat = turn!!) = rolling(move, by).last()

    private fun RingerState.rolling(move: Move.Shoot, by: Seat) = generateSequence(Ringer.play(this, by, move)) { it.takeIf { it.step == Step.ROLL }?.let(Ringer::onward) }

    private fun RingerState.seen() = checkNotNull(Ringer.onward(this))

    private fun line(from: Int, toward: Int, fast: Int) = Move.Shoot(Ringer.ring, toward, fast, from)

    private fun there(toward: Int, fast: Int) = Move.Shoot(Ringer.ring, toward, fast)

    /** The way from [from] to [to], as a shot is aimed. */
    private fun toward(from: Vector, to: Vector) = (to - from).let { Move.Shoot.toward(atan2(it.x, it.y)) }

    private fun RingerState.at(seat: Seat) = checkNotNull(shooter(seat)).at

    private fun RingerState.lying(seat: Seat, at: Vector) = copy(marbles = withShooter(seat, Marble(Ring.SHOOTER, at)))

    @Test
    fun aMediumFlickFromTheLineKnocksOutTheMiddleMarbleAndTheShooterSticksNearIt() {
        val hit = aiming().shot(line(south, toward = 0, fast = 3_000))

        assertEquals(1, hit.lyingOut)
        assertTrue("${hit.at(ann)}", hit.at(ann).length < 0.3)
        assertEquals("knocks out a marble and shoots again", hit.said?.text)
        assertEquals(1, hit.score(ann))

        val again = hit.seen()
        assertEquals(listOf<Move>(Ringer.fromThere), Ringer.legalMoves(again, ann))
        assertEquals("Drag the court to aim · flick to shoot", Ringer.view(again, ann).ask)
        // So that the next shot cannot knock it back in
        assertTrue(again.marbles.take(TARGETS).filterNotNull().filter { it.at.length >= Ring.RING }.all { it.isHeld })
    }

    @Test
    fun aSoftOneStopsShortOfTheMarblesAndAHardMissIsHeardOnTheBorder() {
        val soft = aiming().shot(line(south, toward = 0, fast = 1_200))
        assertTrue("${soft.at(ann)}", soft.at(ann).y < -0.25)
        assertEquals("misses", soft.said?.text)
        assertEquals(0, soft.knocks)

        val hard = aiming().rolling(line(south, toward = 100, fast = 6_000), ann).toList()
        assertTrue("${hard.maxOf { it.at(ann).y }}", hard.maxOf { it.at(ann).y } > Ring.COURT - 0.05)
        assertEquals(1, hard.last().knocks)
    }

    @Test
    fun aFlickedMarbleSoonRollsTurningOnceAroundForEachOfItsCircumferencesItGoes() {
        val shot = aiming().rolling(line(south, toward = 0, fast = 1_200), ann).mapNotNull { it.shooter(ann) }.takeWhile { it.isRolling }.toList()
        // Slowly enough for the short way from each view to the next to be the way it turned
        val slow = shot.filter { it.speed.length < 0.4 }

        assertTrue("${shot.size} views, ${slow.size} of them slow", slow.size in 5 until shot.size)
        for (marble in slow) assertEquals("$marble", 0.0, marble.surface(Down).length, 1e-9)

        val gone = slow.zipWithNext { one, other -> (other.at - one.at).length }.sum() / Ring.SHOOTER
        val turned = slow.zipWithNext { one, other -> (other.turned * one.turned.inverse).angle }.sum()
        assertEquals(gone, turned, 0.02 * gone)
    }

    @Test
    fun aMarbleThatIsStruckComesToRollAndAllThatMovedLieTurnedAnotherWayAndSpinNoMore() {
        val start = aiming()
        val views = start.rolling(line(south, toward = 0, fast = 3_000), ann).toList()
        val struck = views.map { checkNotNull(it.marbles[0]) }.takeWhile { !it.isRolling || it.at.length < 1.0 }.last()

        assertEquals("$struck", 0.0, struck.surface(Down).length, 1e-9)
        for ((before, after) in start.marbles.take(TARGETS).zip(views.last().marbles)) {
            assertEquals("$after", before?.at != after?.at, before?.turned != after?.turned)
            assertEquals(false, after?.isRolling)
        }
    }

    @Test
    fun aMissEndsTheTurnAndTheShooterIsPickedUp() {
        val missed = aiming().shot(line(south, toward = 1800, fast = 3_000)).seen()

        assertEquals(bob, missed.turn)
        assertNull(missed.shooter(ann))
        assertEquals(listOf<Move>(Ringer.fromLine), Ringer.legalMoves(missed, bob))
    }

    @Test
    fun theShooterPicksUpWhatItKnockedOutAsItsTurnEnds() {
        val hit = aiming().shot(line(south, toward = 0, fast = 3_000)).seen()
        val missed = hit.shot(there(toward = 1800, fast = 1_500))

        assertEquals("misses", missed.said?.text)
        assertEquals(1, missed.lyingOut)

        val picked = missed.seen()
        assertEquals(listOf(1, 0), picked.scores)
        assertEquals(0, picked.lyingOut)
        assertEquals(12, picked.left)
        assertEquals("picks up 1 marble" to ann, picked.said?.run { text to seat })
    }

    @Test
    fun aShooterThatRollsOutOnAScoringShotEndsTheTurnAndTheMarblesCount() {
        val glancing = (0..300 step 5).asSequence().flatMap { toward -> listOf(4_000, 8_000, 16_000).map { line(south, toward, fast = it) } }
        val through = glancing.map { aiming().shot(it) }.first { it.lyingOut > 0 && it.at(ann).length > Ring.RING }

        assertTrue(through.said!!.text.endsWith("but the shooter rolled out"))
        assertEquals(bob, through.seen().turn)
        assertEquals(through.lyingOut, through.seen().scores[0])
    }

    @Test
    fun aMarbleIsOutOnceItsMiddleIsOnTheLineButAShooterIsNot() {
        val onLine = aiming().run { copy(marbles = listOf(Marble(Ring.TARGET, Vector(0.0, Ring.RING))) + marbles.drop(1)) }
        assertEquals(1, onLine.lyingOut)

        val sitting = onLine.lying(ann, Vector(Ring.RING, 0.0)).copy(scored = true)
        assertTrue(sitting.goesOn)
    }

    @Test
    fun whoeverLagsNearestTheLineShootsFirstAndOneThatTouchesTheRackLast() {
        val start = Ringer.start(3, Rules.DEFAULT, seed = 1)
        val (west, middle, east) = seats(3).map { start.at(it) }
        assertTrue(west.x < middle.x && middle.x < east.x)

        val near = Ringer.play(start, Seat(0), there(toward = 0, fast = 3_000))
        assertEquals(listOf<Move>(), Ringer.legalMoves(near, Seat(0)))
        assertEquals(Step.LAG, near.step)
        val short = Ringer.play(near, Seat(1), there(toward = 0, fast = 2_000))
        val lagged = short.shot(there(toward = toward(east, Vector.NONE), fast = 3_000), by = Seat(2))

        assertEquals(setOf(Seat(2)), lagged.touched)
        assertEquals(listOf(Seat(0), Seat(1), Seat(2)), lagged.order)
        assertEquals("is nearest the line and shoots first" to Seat(0), lagged.said?.run { text to seat })

        val first = lagged.seen()
        assertEquals(Seat(0), first.turn)
        assertEquals(List(3) { null }, seats(3).map(first::shooter))
        assertEquals(listOf<Move>(Ringer.fromLine), Ringer.legalMoves(first, Seat(0)))
    }

    @Test
    fun whereEveryoneTouchesTheRackOrTheBorderAllLagAgain() {
        val start = Ringer.start(2, Rules.DEFAULT, seed = 1)
        val lagged = Ringer.play(start, ann, there(toward = 0, fast = 20_000)).shot(there(toward = 0, fast = 20_000), by = bob)

        assertEquals(setOf(ann, bob), lagged.touched)
        assertEquals(start.copy(said = lagged.said, strikes = lagged.strikes, knocks = lagged.knocks), lagged.seen())
    }

    @Test
    fun eachMarbleKeepsItsNumberAndSoItsLookOnceAnEarlierOneIsPickedUp() {
        val before = aiming()
        val after = before.copy(marbles = before.marbles.mapIndexed { index, marble -> marble.takeUnless { index == 0 } })
        fun numbers(state: RingerState) = (Ringer.view(state, ann).piles.single().pieces.single() as Ring).marbles.associate { (it.x to it.y) to it.number }

        assertEquals(numbers(before) - (0 to 0), numbers(after))
    }

    @Test
    fun theGameEndsOnceNobodyCanCatchTheLeaderAndSaysSo() {
        val six = aiming().run { copy(marbles = marbles.mapIndexed { index, marble -> marble.takeUnless { index in 7 until TARGETS } }, scores = listOf(6, 0)) }
        val seventh = six.shot(line(south, toward = 0, fast = 3_000))

        assertEquals(7, seventh.score(ann))
        assertTrue(seventh.isDecided)
        assertEquals(wonBy(listOf(ann)), Ringer.outcome(seventh.seen()))
        assertEquals(Notice("Nobody can catch {0}") to 6, seventh.seen().run { said to left })
    }

    @Test
    fun withTheKillRuleAShooterLeftAfterAMissStaysForItsNextTurn() {
        val killing = Rules.DEFAULT.with(Ringer.killing, true)
        val missed = aiming(rules = killing).shot(line(south, toward = 0, fast = 1_200)).seen()

        assertEquals(bob, missed.turn)
        assertTrue(missed.shooter(ann)!!.at.length < Ring.RING)

        val bobMissed = missed.shot(line(0, toward = 0, fast = 3_000)).seen()
        assertEquals(ann, bobMissed.turn)
        assertEquals(listOf<Move>(Ringer.fromThere), Ringer.legalMoves(bobMissed, ann))
        assertEquals("Drag the court to aim · flick to shoot", Ringer.view(bobMissed, ann).ask)
    }

    @Test
    fun withTheKillRuleHittingASittingShooterScoresAndKnockingItOutTakesAllItsOwnerWon() {
        val killing = Rules.DEFAULT.with(Ringer.killing, true)
        val sitting = Vector(-1.0, -0.5)
        val bobs = aiming(rules = killing).copy(turn = bob, scores = listOf(4, 0)).lying(ann, sitting)
        val west = (Move.Shoot.ALONG * 0.75).roundToInt()
        val from = Vector(-Ring.RING - Ring.SHOOTER, 0.0)

        val nudged = bobs.shot(line(west, toward = toward(from, sitting), fast = 1_400))
        assertEquals(setOf(ann), nudged.touched)
        assertEquals(listOf(4, 1), nudged.scores)
        assertTrue(nudged.goesOn)

        val killed = bobs.shot(line(west, toward = toward(from, sitting), fast = 4_000))
        assertEquals(listOf(0, 4), killed.scores)
        assertEquals(setOf(ann), killed.out)
        assertNull(killed.shooter(ann))
        assertTrue(killed.isDecided)
        assertEquals(wonBy(listOf(bob)), Ringer.outcome(killed.seen()))

        val emptyHanded = bobs.copy(scores = listOf(0, 0)).shot(line(west, toward = toward(from, sitting), fast = 4_000))
        assertEquals("knocks out {0}'s shooter", emptyHanded.said?.text)
        assertEquals(wonBy(listOf(bob)), Ringer.outcome(emptyHanded.seen()))
    }
}
