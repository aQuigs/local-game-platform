package com.sqftware.gamenight.games.paperfootball

import com.sqftware.gamenight.table.Desk
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaperFootballTest : GameContract<PaperFootballState>(PaperFootball) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    override fun choose(snapshot: Snapshot, random: Random) = checkNotNull(snapshot.sensibleMove(random))

    /** Ann's turn, with the ball so far from her edge. */
    private fun lying(y: Double = 0.07, tries: Int = 0) =
        PaperFootball.start(2, Rules.DEFAULT, seed = 1).run { copy(turn = ann, at = at.copy(y = y, turned = 0.0), tries = tries) }

    private val standing = lying().copy(shot = Shot.EXTRA, at = Pose(0.0, Desk.LONG / 2).stood())

    /** Until the ball is at rest again, or gone, after a finger that went so fast. */
    private fun PaperFootballState.flying(ahead: Int, aside: Int = 0) =
        generateSequence(PaperFootball.play(this, turn, Move.Flick(PaperFootball.desk, aside, ahead))) { it.takeIf { it.speed != null }?.let(PaperFootball::onward) }

    private fun PaperFootballState.flicked(ahead: Int, aside: Int = 0) = flying(ahead, aside).last()

    private fun PaperFootballState.onward() = checkNotNull(PaperFootball.onward(this))

    private fun PaperFootballState.can(seat: Seat) = PaperFootball.legalMoves(this, seat)

    @Test
    fun theFasterTheFingerTheFartherItGoes() {
        val reached = listOf(500, 1500, 2500).map { lying().flicked(it) }

        assertTrue("$reached", reached.zipWithNext().all { (slower, faster) -> slower.at.y < faster.at.y })
        assertEquals(listOf(1, 1, 1), reached.map { it.tries })
        assertEquals("has 3 tries left" to ann, reached[0].said?.run { text to seat })
        assertTrue(lying().flicked(1500, aside = 800).at.x > 0.05)
    }

    @Test
    fun aPointOverTheFarEdgeIsATouchdownAndThenAKickForOneMore() {
        val over = (1000..4000 step 10).asSequence().map { lying(y = 0.2).flicked(it) }.first { it.points[0] > 0 }

        assertEquals("Touchdown! 6 points", over.said?.text)
        assertEquals(listOf(6, 0), over.points)
        assertEquals(emptyList<Move>(), over.can(ann))

        val kicking = over.onward()
        assertEquals(listOf<Move>(PaperFootball.flick), kicking.can(ann))

        val good = kicking.flicked(1900)
        assertEquals("It’s good! 1 point", good.said?.text)
        assertEquals(listOf(7, 0), good.points)
        assertEquals(listOf<Move>(PaperFootball.flick), good.onward().can(bob))
    }

    @Test
    fun oneThatFallsOffGoesBackAndTheTryIsGone() {
        val off = lying(y = 0.3).flicked(4000)

        assertEquals("Off the desk", off.said?.text)
        assertTrue(off.at.z < 0)
        assertEquals(emptyList<Move>(), off.can(ann))
        assertEquals(0.3 to 1, off.onward().run { at.y to tries })
    }

    @Test
    fun onlyOnTheLastTryCanAFieldGoalBeKicked() {
        assertEquals(listOf<Move>(PaperFootball.flick), lying(tries = 2).can(ann))
        assertEquals(listOf(PaperFootball.flick, PaperFootball.fieldGoal), lying(tries = 3).can(ann))

        val kicking = PaperFootball.play(lying(y = 0.4, tries = 3), ann, PaperFootball.fieldGoal)
        assertEquals(listOf<Move>(PaperFootball.flick), kicking.can(ann))
        assertEquals(listOf(3, 0), kicking.flicked(1900).points)
    }

    @Test
    fun aKickFromNearTheSideIsWhereItCanStillBeSeen() {
        val beside = lying(y = 0.1, tries = 3).run { copy(at = at.copy(x = -0.24)) }

        assertEquals(-0.1 to 0.12, PaperFootball.play(beside, ann, PaperFootball.fieldGoal).at.run { x to y })
    }

    @Test
    fun theOtherPlayerIsNextAfterTheLastTry() {
        val last = lying(tries = 3).flicked(800)

        assertEquals("is out of tries" to ann, last.said?.run { text to seat })
        assertEquals(bob, last.onward().turn)
        assertEquals(bob, lying(y = 0.4, tries = 3).flicked(4000).onward().turn)
    }

    @Test
    fun aKickGoesBetweenTheFingersAndOverTheThumbs() {
        fun said(ahead: Int, aside: Int = 0) = standing.flicked(ahead, aside).run { said?.text to points[0] }

        assertEquals("It’s good! 1 point" to 1, said(1900))
        assertEquals("Short" to 0, said(130))
        assertEquals("Too low" to 0, said(1200))
        assertEquals("Off the finger" to 0, said(1500, aside = 340))
        assertEquals("Wide" to 0, said(1900, aside = 1500))
    }

    @Test
    fun whoeverHasTheMostPointsAfterTheLastTurnWins() {
        fun ended(vararg points: Int) = PaperFootball.outcome(lying().copy(taken = 10, points = points.toList()))

        assertEquals(null, PaperFootball.outcome(lying().copy(taken = 9)))
        assertEquals(Outcome(listOf(setOf(bob), setOf(ann))), ended(6, 7))
        assertEquals(Outcome(listOf(setOf(ann, bob))), ended(3, 3))
    }

    @Test
    fun everyFlickIsSoonOver() {
        for (state in listOf(lying(), standing, lying(y = 0.79))) for (ahead in listOf(120, 1000, 2000, 5000, 20_000)) for (aside in listOf(-20_000, -500, 0)) {
            val ticks = state.flying(ahead, aside).count()

            // Of 66 milliseconds each
            assertTrue("$ticks for $aside, $ahead from ${state.at}", ticks < 45)
        }
    }
}
