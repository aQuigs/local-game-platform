package com.sqftware.gamenight.games.magicalathlete

import com.sqftware.gamenight.games.magicalathlete.Racer.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** How a race goes, whoever is in it. */
class RaceTest {
    @Test
    fun everySpecialSpaceDoesWhatIsPrintedOnIt() {
        fun landing(space: Int) = race(LEGS to space - 1, HARE to 0, track = Track.WILD_WILDS).roll(1)

        assertEquals(mapOf(7 to 10, 11 to 12, 16 to 12, 23 to 25, 24 to 22), listOf(7, 11, 16, 23, 24).associateWith { landing(it)[LEGS] })
        for (space in 2..29) landing(space).run {
            assertEquals("$space", space == 13, bronzeOf(LEGS) == 1)
            assertEquals("$space", space in listOf(5, 17, 26), runner(LEGS).isTripped)
        }
        assertEquals(1, landing(1).bronzeOf(LEGS))
        assertTrue((2..29).none { space -> race(LEGS to space - 1, HARE to 0).roll(1).run { this[LEGS] != space || runner(LEGS).isTripped } })
    }

    @Test
    fun aRacerThatTrippedStandsUpInsteadOfMoving() {
        val down = race(LEGS to 5, COACH to 0, tripped = setOf(LEGS))

        assertEquals(listOf("Stand up"), down.words())
        down.say("Stand up").run {
            assertEquals(5, this[LEGS])
            assertFalse(runner(LEGS).isTripped)
            assertEquals(COACH, mover.racer)
        }
    }

    @Test
    fun oneTrippedBetweenItsRollAndItsMoveLosesTheMove() {
        // The six has the lackey move, for which the scoocher that rolled it moves on to a rock
        race(SCOOCHER to 4, LACKEY to 9, track = Track.WILD_WILDS).roll(6).run {
            assertEquals(5, this[SCOOCHER])
            assertFalse(runner(SCOOCHER).isTripped)
            assertEquals(LACKEY, mover.racer)
        }
    }

    @Test
    fun aRaceIsOverOnceTwoAreIn() {
        race(LEGS to 28, COACH to 28, HARE to 2).roll(4).run {
            assertEquals(1, runner(LEGS).place)
            assertFalse(isOver)
            roll(3).run {
                assertTrue(isOver)
                assertEquals(listOf(LEGS, COACH), places.map { runners[it].racer })
                assertNull(onward())
                assertTrue(options().isEmpty())
            }
        }
    }

    @Test
    fun whoeverIsLeftAloneIsInAtOnce() = race(LEGS to 28, COACH to 3).roll(4).run {
        assertTrue(isOver)
        assertEquals(listOf(LEGS, COACH), places.map { runners[it].racer })
    }

    @Test
    fun turnsGoAroundPastWhoeverIsIn() {
        val second = race(LEGS to 28, COACH to 3, GENIUS to 1).roll(4)

        assertEquals(COACH, second.mover.racer)
        assertEquals(GENIUS, second.roll(1).mover.racer)
        assertEquals(COACH, second.roll(1).roll(1).mover.racer)
    }

    @Test
    fun aPlayerWithTwoRacersHasATurnWithEachInEitherOrder() {
        val both = race(LEGS to 2, COACH to 3, GENIUS to 0, GUNK to 0, players = 2)

        assertEquals(listOf(0, 1), both.options().map { (it.pick as Pick.At).runner })
        both.touch(COACH).roll(3).run {
            assertEquals(LEGS, mover.racer)
            assertEquals(1, roll(3).mover.seat.index)
        }
    }

    @Test
    fun aLoopIsGoneThroughOnce() {
        // On to the arrow, and by that back to its partner, forever
        val steps = race(LEGS to 21, ROMANTIC to 22, COACH to 3, track = Track.WILD_WILDS).loaded(1).picking(Pick.Roll(0)).steps()

        assertEquals(listOf(22, 24, 22), steps.map { it[ROMANTIC] }.fold(emptyList<Int>()) { seen, at -> if (seen.lastOrNull() == at) seen else seen + at })
        assertEquals(ROMANTIC, steps.last().mover.racer)
    }

    @Test
    fun whatIsQueuedByARacerThatHasLeftIsForgotten() {
        // Eaten before it can trip who ate it
        race(MOUTH to 0, BABA_YAGA to 3, COACH to 9, HARE to 8).roll(3).run {
            assertEquals(0, runner(BABA_YAGA).out)
            assertFalse(runner(MOUTH).isTripped)
        }
    }

    @Test
    fun nobodyGoesBackPastTheStart() = assertEquals(0, race(CENTAUR to 0, LEGS to 1).roll(3)[LEGS])

    @Test
    fun whatIsAddedToARollOrTakesItsPlaceIsSaidBesideIt() {
        fun Race.tallies(pick: Pick) = picking(pick).steps().map { it.turn.tally }.filter { it.isNotEmpty() }.distinct()
        val alchemist = race(ALCHEMIST to 3, SKIPPER to 9).roll(1)

        assertEquals(listOf("+3"), race(BLIMP to 0, HARE to 9).loaded(4).tallies(Pick.Roll(0)))
        assertEquals(listOf("−1"), race(BLIMP to 15, HARE to 9).loaded(4).tallies(Pick.Roll(0)))
        assertEquals(listOf("= 4"), alchemist.tallies(Pick.Says("Move 4")))
        assertEquals(emptyList<String>(), alchemist.tallies(Pick.Says("Keep the 1")))
        assertEquals(emptyList<String>(), race(LEGS to 0, HARE to 9).tallies(Pick.Says("Move 5")))
    }
}
