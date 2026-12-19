package com.sqftware.gamenight.games.rebound

import com.sqftware.gamenight.table.Alley
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.partners
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReboundTest : GameContract<ReboundState>(Rebound) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val middle = Move.Shoot.ALONG / 2

    override fun choose(snapshot: Snapshot, random: Random) = checkNotNull(snapshot.sensibleMove(random))

    /** Red first, with nothing on the board. */
    private fun fresh(players: Int = 2) = Rebound.start(players, Rules.DEFAULT, seed = 1).copy(first = 0)

    private fun push(fast: Int, toward: Int = 0, from: Int = middle, behind: Int = 0) = Move.Shoot(Rebound.board, toward, fast, from, behind)

    /** Once all that a push set rolling has stopped. */
    private fun ReboundState.pushed(move: Move.Shoot, by: Seat = shooter()) = rolling(move, by).last()

    private fun ReboundState.rolling(move: Move.Shoot, by: Seat) = generateSequence(Rebound.play(this, by, move)) { it.takeIf { it.step == Step.ROLL }?.let(Rebound::onward) }

    private fun lying(dye: Dye, x: Double, y: Double, by: Seat = ann) = Puck(dye, by, Vector(x, y), isDown = Alley.isInPit(Vector(x, y)))

    @Test
    fun aPushUpTheRightAlleyBouncesOffBothCushionsAndRollsBackDownTheLeftOne() {
        val path = fresh().rolling(push(3_500), ann).toList()
        val puck = path.last().pucks.single()

        assertEquals(2, path.last().bumps)
        assertTrue("${path.maxOf { it.pucks.single().at.y }}", path.maxOf { it.pucks.single().at.y } > Alley.LONG)
        assertTrue("${puck.at}", puck.at.x < 0)
        assertEquals(Step.AIM, path.last().step)
    }

    @Test
    fun aCushionSpringsBackAPuckPressedIntoItAndHandsBackWhatTheFilmShows() {
        val along = Vector(-1.0, 1.0).to(1.0)
        val inward = Vector(-1.0, -1.0).to(1.0)
        val middle = Vector(Alley.WIDE / 4, Alley.LONG + Alley.WIDE / 4)

        val pressed = listOf(Puck(Dye.RED, ann, middle + inward * (Alley.PUCK - 0.01))).rolled().pucks.single()
        assertTrue("${pressed.speed}", pressed.speed dot inward > 0.3)

        val coming = Vector(0.0, 1.5)
        val back = listOf(Puck(Dye.RED, ann, middle + inward * (Alley.PUCK + 0.002), coming)).rolled().pucks.single().speed
        assertEquals("$back", 0.7, (back dot inward) / -(coming dot inward), 0.1)
        assertEquals("$back", 0.6, (back dot along) / (coming dot along), 0.1)
    }

    @Test
    fun aPushStartsWhereItWasLetGo() {
        val atNearRight = Rebound.play(fresh(), ann, push(3_500, from = Move.Shoot.ALONG - 1, behind = Move.Shoot.ALONG - 1)).pucks.single().at
        assertEquals(Alley.WIDE / 2 - Alley.PUCK, atNearRight.x, 1e-9)
        assertEquals(Alley.PUCK, atNearRight.y, 1e-9)

        assertEquals(Alley.FOUL, Rebound.play(fresh(), ann, push(3_500)).pucks.single().at.y, 1e-9)
    }

    @Test
    fun aSoftPushStaysInTheRightAlleyAndAHardOneDropsIntoThePit() {
        val soft = fresh().pushed(push(300))
        assertTrue("${soft.pucks.single().at}", soft.pucks.single().at.x > 0)
        assertEquals("leaves a puck in the right alley", soft.said?.text)

        val hard = fresh().pushed(push(12_000))
        assertTrue(hard.pucks.single().isDown)
        assertEquals("puts a puck in the pit", hard.said?.text)
        assertEquals(1, hard.drops)
    }

    @Test
    fun aPuckOnALineScoresItsNumberAndOneBetweenTwoTheLastItPassed() {
        val (hundred, fifty, twenty, ten) = LINES.map { it.first }

        assertEquals(100, worth(lying(Dye.RED, -0.06, hundred + Alley.PUCK - 0.001)))
        assertEquals(50, worth(lying(Dye.RED, -0.06, (hundred + fifty) / 2)))
        assertEquals(20, worth(lying(Dye.RED, -0.06, twenty)))
        assertEquals(10, worth(lying(Dye.RED, -0.06, ten + Alley.PUCK - 0.001)))
        assertEquals(0, worth(lying(Dye.RED, -0.06, ten + Alley.PUCK + 0.001)))
        assertEquals(0, worth(lying(Dye.RED, 0.06, fifty)))
        assertEquals(0, worth(lying(Dye.RED, -0.06, Alley.PIT / 2)))
    }

    @Test
    fun sidesTakeTurnsAndPartnersTakeTurnsWithinTheirSide() {
        assertEquals(listOf(0, 1, 0, 1, 0, 1, 0, 1), (0 until 8).map { fresh(2).shooter(it).index })
        assertEquals(listOf(0, 1, 2, 3, 0, 1, 2, 3), (0 until 8).map { fresh(4).shooter(it).index })
        assertEquals(listOf(0, 1, 2, 1, 0, 1, 2, 1), (0 until 8).map { fresh(3).shooter(it).index })
        assertEquals(listOf(Seat(2)), fresh(4).sides[0].minus(Seat(0)).toList())
        assertEquals(listOf(Rebound.push), Rebound.legalMoves(fresh(), ann))
        assertEquals(emptyList<Move>(), Rebound.legalMoves(fresh(), bob))
    }

    @Test
    fun aRoundIsScoredOnceAllEightHaveStoppedAndItsHighScorerGoesFirstInTheNext() {
        val (hundred, fifty) = LINES.map { it.first }
        val six = List(6) { lying(if (it % 2 == 0) Dye.RED else Dye.BLUE, 0.06, 0.02 + it * 0.03, Seat(it % 2)) }
        val laid = fresh().copy(
            pucks = six + lying(Dye.RED, -0.06, (hundred + fifty) / 2) + lying(Dye.BLUE, -0.06, 0.4, bob),
            step = Step.ROLL,
            first = 1,
        )

        val scored = checkNotNull(Rebound.onward(laid))
        assertEquals(Step.SCORED, scored.step)
        assertEquals(listOf(50, 0), scored.sides.map(scored.scores::getValue))
        assertEquals("This round: Red 50, Blue 0", scored.said?.text)
        assertNull(Rebound.outcome(scored))

        val next = checkNotNull(Rebound.onward(scored))
        assertEquals(Step.AIM, next.step)
        assertEquals(emptyList<Puck>(), next.pucks)
        assertEquals(ann, next.shooter())
    }

    @Test
    fun theFirstSideToFiveHundredWinsAndATieThereTakesAnotherRound() {
        val (hundred) = LINES.map { it.first }
        val onHundred = { dye: Dye, by: Seat -> lying(dye, -0.06, hundred + 0.005, by) }
        val six = List(6) { lying(if (it % 2 == 0) Dye.RED else Dye.BLUE, 0.06, 0.02 + it * 0.04, Seat(it % 2)) }
        val last = fresh().copy(step = Step.ROLL, scores = mapOf(setOf(ann) to 450, setOf(bob) to 400))

        val won = checkNotNull(Rebound.onward(last.copy(pucks = six + onHundred(Dye.RED, ann) + lying(Dye.BLUE, 0.06, 0.3, bob))))
        assertEquals(wonBy(listOf(ann)), Rebound.outcome(won))

        val bothOnHundred = six + onHundred(Dye.RED, ann) + onHundred(Dye.BLUE, bob).copy(at = Vector(-0.095, hundred + 0.005))
        val tied = checkNotNull(Rebound.onward(last.copy(pucks = bothOnHundred, scores = mapOf(setOf(ann) to 450, setOf(bob) to 450))))
        assertNull(Rebound.outcome(tied))
        assertEquals("It's a tie at 550, so play another round", tied.said?.text)
    }

    @Test
    fun theBoardShowsWhatIsInHandAndEachSidesSlide() {
        val alley = Rebound.view(fresh(4).pushed(push(3_500)), Seat(1)).piles.single().pieces.single() as Alley

        assertEquals(listOf(Dye.BLUE, Dye.RED, Dye.BLUE, Dye.RED, Dye.BLUE, Dye.RED, Dye.BLUE), alley.inHand)
        assertEquals(listOf(0, 0), alley.slides)
        assertEquals(setOf(Seat(3)), Rebound.view(fresh(4), Seat(1)).partners)
        assertEquals(partners, fresh(4).sides)
    }
}
