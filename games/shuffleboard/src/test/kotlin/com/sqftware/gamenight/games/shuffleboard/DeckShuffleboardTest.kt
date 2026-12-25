package com.sqftware.gamenight.games.shuffleboard

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.wonBy
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeckShuffleboardTest : ShuffleboardContract(DeckShuffleboard, behind = 0) {
    /** What a disc so far from the far baseline and the middle is worth, by what one [on] a line scores. */
    private fun worth(back: Double, across: Double, on: OnALine = OnALine.NOTHING) = DeckShuffleboard.worth(at(0, back, across), on)

    /** These, and then discs that score nothing and lie out of the way, for a whole frame of so many [sides]. */
    private fun frame(vararg laid: Slider, sides: Int = 2) = (laid.toList() + (laid.size until EACH * sides).map { at(it % sides, DEAD_LINE - 0.2 - it * 0.2, 0.6) }).toTypedArray()

    @Test
    fun aCueSpinsADiscAlikeHoweverTheFingerTwists() {
        val swung = push(3_000, toward = 100)

        assertEquals(fresh().setOff(swung).spins, fresh().setOff(swung.copy(twist = Move.Shoot.MOST_TWIST)).spins, 0.0)
    }

    @Test
    fun aDiscSlowsAsOnAConcreteCourtAndAnOrdinaryPushFromFiveFeetStopsNearTheTenAt() {
        val stopped = fresh().pushed(push(2_500))
        val disc = stopped.last

        assertEquals(Step.STOPPED, stopped.step)
        assertTrue("${disc.at}", end - disc.at.y in 2 * FOOT..13 * FOOT)
        assertEquals(0.0, disc.down, 0.0)
    }

    @Test
    fun aSoftPushIsShortOfTheDeadLineAndAHardOneLeavesTheCourtAndBothComeOffIntoTheAlley() {
        val short = fresh().pushed(push(400))
        assertEquals("is short of the dead line, so the disc comes off", short.said?.text)
        assertEquals(bed.deep, short.disks[0].down, 0.0)

        val long = fresh().pushed(push(9_000))
        assertEquals("sends a disc off the end", long.said?.text)
        assertEquals(bed.deep, long.disks[0].down, 0.0)
    }

    @Test
    fun aDiscPushedAsideFallsIntoTheAlley() {
        val aside = fresh().pushed(push(2_500, toward = Move.Shoot.toward(0.5), from = Move.Shoot.ALONG - 1))

        assertEquals("puts a disc in the alley", aside.said?.text)
        assertTrue(aside.falls > 0)
    }

    @Test
    fun aDiscScoresTheZoneItIsWhollyInAndNothingOnALine() {
        val clear = DeckShuffleboard.clear + 0.001
        val lying = listOf(0.25 to 0.2, 0.9 to 0.2, 1.8 to 0.2, 2.6 to 0.0, 1.5 * FOOT + clear to 0.2, 1.5 * FOOT + clear - 0.002 to 0.2, 4.5 * FOOT to 0.2, 3.4 to 0.0, 0.05 to 0.2)

        assertEquals(listOf(-10, 7, 8, 10, 7, 0, 0, 0, 0), lying.map { (back, across) -> worth(back, across) })
        assertEquals("on the center line", 0, worth(0.9, 0.05))
        assertEquals("over the side of the triangle", 0, worth(2.6, 0.12))
        assertEquals("the kitchen's triangle is no line", -10, worth(0.25, 0.0))
    }

    @Test
    fun aHouseRuleCountsADiscOnALineForTheLowestZoneItTouchesOrTheOneItsMiddleIsIn() {
        val clear = DeckShuffleboard.clear
        // Between the 8 and the 7 with its middle in the 8, between the 7 and the kitchen with its middle in the 7, over the side of the 10 and the center line of a 7
        val lying = listOf(4.5 * FOOT + clear / 2 to 0.2, 1.5 * FOOT + clear / 2 to 0.2, 2.6 to 0.12, 0.9 to 0.05)

        assertEquals(listOf(0, 0, 0, 0), lying.map { (back, across) -> worth(back, across, OnALine.NOTHING) })
        assertEquals(listOf(7, -10, 10, 7), lying.map { (back, across) -> worth(back, across, OnALine.ALWAYS) })
        assertEquals(listOf(8, 7, 10, 7), lying.map { (back, across) -> worth(back, across, OnALine.MIDDLE) })
        assertEquals("wholly beside the triangle", listOf(0, 0), listOf(OnALine.ALWAYS, OnALine.MIDDLE).map { worth(1.8, 0.62, it) })

        val always = Rules.DEFAULT.with(DeckShuffleboard.lineOption, OnALine.ALWAYS.ordinal)
        val scored = fresh().copy(rules = always).scoredWith(*frame(at(0, 4.5 * FOOT + clear / 2, 0.2), at(1, 1.5 * FOOT + clear / 2, -0.2)))
        assertEquals(listOf(7, -10), scored.sides.map(scored.scores::getValue))
    }

    @Test
    fun aDiscTouchingTheDeadLineStaysAndOneWhollyPastTheFarBaselineIsDead() {
        val clear = DeckShuffleboard.clear

        assertEquals(listOf(false, true, false, true), listOf(DEAD_LINE + clear - 0.001, DEAD_LINE + clear + 0.001, -clear + 0.001, -clear - 0.001).map { DeckShuffleboard.isDead(at(0, it)) })
    }

    @Test
    fun deadDiscsAreTakenOffIntoTheAlleyClearOfEachOther() {
        val off = checkNotNull(game.onward(fresh().lying(at(0, end - 1.0, 0.3), at(1, end - 1.0, 0.6)))).disks.take(2)

        assertTrue("${off.map { it.at }}", off.all { it.down > 0 && it.at.x > bed.half } && (off[0].at - off[1].at).length >= 2 * bed.radius)
    }

    @Test
    fun theCourtIsPaintedWithTheLinesItIsScoredBy() {
        val painted = Regex("""const float (\w+) = ([\d.]+) \* FT;""").findAll(bed.shader).associate { it.groupValues[1] to it.groupValues[2].toDouble() * FOOT }
        val (kitchen, tip, side) = listOf("KITCHEN", "TIP", "SIDE").map(painted::getValue)
        val off = DeckShuffleboard.clear + 0.002
        fun scores(back: Double, across: Double) = worth(back, across) != 0

        for (line in listOf("KITCHEN", "BACK8", "TOP8").map(painted::getValue)) assertEquals(listOf(true, false, true), listOf(line - off, line, line + off).map { scores(it, 0.12) })

        val edge = side * (tip - 1.8) / (tip - kitchen)
        val inside = off * hypot(1.0, side / (tip - kitchen))
        assertEquals("the side of the triangle", listOf(true, false, false), listOf(edge - inside, edge, edge + inside).map { scores(1.8, it) })

        val dead = painted.getValue("DEAD") + DeckShuffleboard.clear
        assertEquals(listOf(false, true), listOf(dead - 0.001, dead + 0.001).map { DeckShuffleboard.isDead(at(0, it)) })
    }

    @Test
    fun bothSidesScoreEveryFrameAndTheLeadChangesEveryFrameInSingles() {
        val scored = fresh().scoredWith(*frame(at(0, 2.6), at(1, 1.8, -0.2), at(0, 0.9, 0.3), at(1, 0.25, -0.5), at(0, 0.9, -0.3)))

        assertEquals(Step.SCORED, scored.step)
        assertEquals(listOf(24, -2), scored.sides.map(scored.scores::getValue))
        assertEquals("Yellow scores 10 + 7 + 7 = 24 and black scores 8 − 10 = −2", scored.said?.text)

        val next = checkNotNull(game.onward(scored))
        assertEquals(1, next.round)
        assertEquals(bob, next.shooter())
        assertEquals("yellow waits on the left at the foot", listOf(true, false), listOf(0, 1).map { side -> next.disks.filter { it.side == side }.all { it.at.x < 0 } })
    }

    @Test
    fun partnersKeepTheLeadForTwoFramesAndShootFromTheirOwnEnd() {
        val leads = generateSequence(fresh(4)) { state -> game.onward(state.scoredWith(*frame(at(0, 3.5))))?.takeIf { it.round < 4 } }.toList()

        assertEquals(listOf(0, 0, 1, 1), leads.map { it.first })
        assertEquals(listOf(0, 2, 1, 3), leads.map { it.shooter(it.first).index })
    }

    @Test
    fun inAFreeForAllEveryColorScoresAndTheLeadPassesOnEveryFrame() {
        val scored = free().scoredWith(*frame(at(0, 2.6), at(1, 0.9, 0.3), at(2, 1.8, -0.2), at(3, 0.25, -0.5), sides = 4))

        assertEquals(listOf(10, 7, 8, -10), scored.sides.map(scored.scores::getValue))
        assertEquals("Yellow scores 10, black scores 7, red scores 8 and blue scores −10", scored.said?.text)

        val leads = generateSequence(free()) { state -> game.onward(state.scoredWith(*frame(sides = 4)))?.takeIf { it.round < 5 } }.toList()
        assertEquals(listOf(ann, bob, cat, dan, ann), leads.map { it.shooter() })
    }

    @Test
    fun aTieInAFreeForAllIsPlayedOnUntilEveryoneHasLedOnceMore() {
        val tied = free().copy(scores = mapOf(setOf(ann) to 65, setOf(bob) to 75, setOf(cat) to 20, setOf(dan) to 0)).scoredWith(*frame(at(0, 2.6), sides = 4))
        assertEquals("It's a tie at 75, so play another four frames", tied.said?.text)

        val frames = generateSequence(tied) { state -> game.onward(state)?.scoredWith(*frame(at(0, 2.6), sides = 4)) }.toList()
        assertEquals(listOf(false, false, false, false, true), frames.map { game.outcome(it) != null })
    }

    @Test
    fun theFirstSideToTheTargetWithMoreWins() {
        val scored = fresh().copy(scores = mapOf(setOf(ann) to 70, setOf(bob) to 60)).scoredWith(*frame(at(0, 2.6)))

        assertEquals(wonBy(listOf(ann)), game.outcome(scored))
        assertNull(game.onward(scored))
    }

    @Test
    fun aTieAtTheTargetIsPlayedOnForTwoMoreFramesAndThenTheHigherWins() {
        val tied = fresh().copy(scores = mapOf(setOf(ann) to 65, setOf(bob) to 75)).scoredWith(*frame(at(0, 2.6)))
        assertEquals("It's a tie at 75, so play another two frames", tied.said?.text)
        assertNull(game.outcome(tied))

        val ahead = checkNotNull(game.onward(tied)).scoredWith(*frame(at(1, 2.6)))
        assertEquals(listOf(75, 85), ahead.sides.map(ahead.scores::getValue))
        assertNull("not until two frames are over", game.outcome(ahead))

        val over = checkNotNull(game.onward(ahead)).scoredWith(*frame(at(0, 2.6), at(1, 0.25, -0.5)))
        assertEquals(wonBy(listOf(ann)), game.outcome(over))
    }
}
