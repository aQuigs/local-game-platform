package com.sqftware.gamenight.games.magicalathlete

import com.sqftware.gamenight.games.magicalathlete.Racer.*
import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What each racer's card says, and what the rulebook and its makers have said of it since. */
class RacersTest {
    @Test
    fun alchemistMovesFourForAOneOrATwoWhichIsStillWhatItRolled() {
        val rolled = race(ALCHEMIST to 3, SKIPPER to 9, BLIMP to 0).roll(1)

        assertEquals(listOf("Move 4", "Keep the 1"), rolled.words())
        rolled.say("Move 4").run {
            assertEquals(7, this[ALCHEMIST])
            assertEquals(SKIPPER, mover.racer)
        }
        assertEquals(4, rolled.say("Keep the 1")[ALCHEMIST])
        assertEquals(6, race(ALCHEMIST to 3, BLIMP to 0).roll(3)[ALCHEMIST])
    }

    @Test
    fun babaYagaTripsWhoeverStopsWithHerWhoeverCame() {
        race(COACH to 0, BABA_YAGA to 4).roll(3).run {
            assertEquals(4, this[COACH])
            assertTrue(runner(COACH).isTripped)
            assertFalse(runner(BABA_YAGA).isTripped)
        }
        race(BABA_YAGA to 0, LEGS to 3, HARE to 3, GUNK to 9).roll(4).run {
            assertTrue(runner(LEGS).isTripped)
            assertTrue(runner(HARE).isTripped)
        }
    }

    @Test
    fun bananaTripsOnlyWhoeverPassesItInOneMove() {
        assertTrue(race(LEGS to 0, BANANA to 3).roll(4).runner(LEGS).isTripped)
        assertFalse(race(LEGS to 0, BANANA to 4).roll(4).runner(LEGS).isTripped)
        assertFalse(race(LEGS to 3, BANANA to 3).roll(4).runner(LEGS).isTripped)
    }

    @Test
    fun blimpIsQuickUpToTheSecondCornerAndSlowFromThere() {
        assertEquals(19, race(BLIMP to 14, LEGS to 0).roll(2)[BLIMP])
        assertEquals(16, race(BLIMP to 15, LEGS to 0).roll(2)[BLIMP])
        // A one comes to nothing
        assertEquals(15, race(BLIMP to 15, LEGS to 0).roll(1)[BLIMP])
    }

    @Test
    fun centaurKicksEachRacerItPassesBackTwoButNotPastTheStart() = race(CENTAUR to 0, LEGS to 1, COACH to 4, SCOOCHER to 9).roll(6).run {
        assertEquals(0, this[LEGS])
        assertEquals(2, this[COACH])
        // Once for each
        assertEquals(11, this[SCOOCHER])
    }

    @Test
    fun cheerleaderMovesTheLastAndThenItself() {
        race(CHEERLEADER to 5, LEGS to 1, COACH to 1, HARE to 7).say("Cheer").run {
            assertEquals(listOf(3, 3, 6), listOf(this[LEGS], this[COACH], this[CHEERLEADER]))
            assertEquals(Stage.ROLLING, turn.stage)
        }
        // Alone in last place, it is two moves
        assertEquals(6, race(CHEERLEADER to 3, LEGS to 9).say("Cheer")[CHEERLEADER])
        assertEquals(5, race(CHEERLEADER to 5, LEGS to 1).say("Not now")[CHEERLEADER])
    }

    @Test
    fun coachHelpsEveryoneWhoStartsWithItAndItself() {
        assertEquals(8, race(LEGS to 4, COACH to 4).roll(3)[LEGS])
        assertEquals(7, race(COACH to 4, LEGS to 0).roll(2)[COACH])
        assertEquals(7, race(LEGS to 3, COACH to 4).roll(4)[LEGS])
    }

    @Test
    fun copyCatHasThePowerOfTheLeader() {
        assertEquals(6, race(COPYCAT to 1, LEGS to 9).say("Move 5")[COPYCAT])
        // A blimp's by where Copy Cat itself is
        assertEquals(6, race(COPYCAT to 1, BLIMP to 20).roll(2)[COPYCAT])
        // None while it leads by itself
        assertEquals(12, race(COPYCAT to 10, BLIMP to 1).roll(2)[COPYCAT])
        // The words of a hare and not its place, so it does not nap
        assertEquals(5, race(COPYCAT to 1, HARE to 9).roll(2)[COPYCAT])
    }

    @Test
    fun copyCatPicksOfThoseTiedForTheLead() {
        val tied = race(COPYCAT to 1, LEGS to 9, MAGICIAN to 9)

        assertEquals(listOf(1, 2), tied.options().map { (it.pick as Pick.At).runner })
        assertTrue("Move 5" in tied.touch(LEGS).words())
        assertEquals(listOf("Reroll", "Keep the 3"), tied.touch(MAGICIAN).roll(3).words())
    }

    @Test
    fun dicemongerLetsAnyoneRollAgainAndMovesBeforeThem() {
        val rolled = race(LEGS to 0, DICEMONGER to 3).roll(4)

        assertEquals(listOf("Reroll by Dicemonger", "Keep the 4"), rolled.words())
        rolled.loaded(2).picking(Pick.Says("Reroll by Dicemonger")).goingOn().run {
            assertEquals(listOf(2, 4), listOf(this[LEGS], this[DICEMONGER]))
        }
    }

    @Test
    fun dicemongerRollsAgainForItselfWithoutAnyMore() {
        assertEquals(2, race(DICEMONGER to 0, LEGS to 9).roll(4).loaded(2).say("Reroll")[DICEMONGER])
    }

    @Test
    fun duelistWinsTiesAndMayDuelAsLongAsItSharesASpace() {
        val asked = race(DUELIST to 4, LEGS to 4)
        val duel = asked.touch(LEGS)

        assertEquals(2, duel.options().size)
        duel.roll(3).roll(3).run {
            assertEquals(6, this[DUELIST])
            assertEquals(4, this[LEGS])
            assertEquals(Stage.ROLLING, turn.stage)
        }
        duel.roll(3).roll(4).run { assertEquals(6, this[LEGS]) }
        assertEquals(Stage.ROLLING, asked.say("Not now").turn.stage)
    }

    @Test
    fun duelistIsAskedOnceOnStartAndSoIsACopyCatOfIt() {
        race(DUELIST to 0, LEGS to 0).starting(DUELIST).say("Not now").run { assertEquals(DUELIST to Stage.ROLLING, mover.racer to turn.stage) }
        race(COPYCAT to 0, DUELIST to 0, LEGS to 0).starting(LEGS).touch(DUELIST).run { assertEquals(COPYCAT, runners[checkNotNull(asked).by].racer) }
    }

    @Test
    fun duelistIsAskedWhenSomeoneComesButNeverBetweenARollAndItsMove() {
        race(LEGS to 0, DUELIST to 4).roll(4).run { assertEquals(DUELIST, asked?.power) }

        // The lackey comes to it before the racer who rolled the 6 moves, and the duel has to wait until it has
        race(LEGS to 0, LACKEY to 2, DUELIST to 4).roll(6).run {
            assertEquals(6, this[LEGS])
            assertEquals(4, this[LACKEY])
            assertEquals(DUELIST, asked?.power)
        }
    }

    @Test
    fun onePlayersTwoRacersDuelWithOneRollOfBothDice() {
        val duel = race(DUELIST to 4, LEGS to 4, GUNK to 9, COACH to 0, players = 2).touch(DUELIST).touch(LEGS)

        assertEquals(1, duel.options().size)
        assertNull(duel.roll(5).duel)
    }

    @Test
    fun eggHasThePowersOfOneOfThreeRacers() {
        val asked = Race(Track.MILD_MILE, listOf(Runner(0, Seat(0), EGG), Runner(1, Seat(1), GUNK)), listOf(0, 0), deck = listOf(LEGS, SISYPHUS, COACH, HARE), seed = 0, turn = Turn(1, Stage.READY)).readied()

        assertEquals(listOf(LEGS, SISYPHUS, COACH).map(Pick::Card), asked.options().map { it.pick })
        asked.picking(Pick.Card(SISYPHUS)).goingOn().run {
            assertEquals(SISYPHUS, heldBy(runner(EGG)))
            // What that does before a race, too
            assertEquals(4, bronzeOf(EGG))
            assertEquals(listOf(HARE), deck)
            assertEquals(GUNK, mover.racer)
        }
    }

    @Test
    fun flipFlopSwapsInsteadOfRolling() {
        race(FLIP_FLOP to 2, LEGS to 20, COACH to 1).picking(Pick.At(1, "Swap")).goingOn().run {
            assertEquals(20, this[FLIP_FLOP])
            assertEquals(2, this[LEGS])
            assertEquals(LEGS, mover.racer)
        }
        // It comes to stop on a rock
        assertTrue(race(FLIP_FLOP to 5, LEGS to 20, track = Track.WILD_WILDS).picking(Pick.At(1, "Swap")).goingOn().runner(LEGS).isTripped)
    }

    @Test
    fun geniusGoesAgainOnlyIfItIsRight() {
        val told = race(GENIUS to 0, LEGS to 9).picking(Pick.Face(4)).goingOn()

        told.roll(4).run {
            assertEquals(4, this[GENIUS])
            assertEquals(GENIUS, mover.racer)
            assertNull(turn.guess)
        }
        assertEquals(LEGS, told.roll(3).mover.racer)
        // Nor does it if it says nothing
        assertEquals(LEGS, race(GENIUS to 0, LEGS to 9).roll(3).mover.racer)
    }

    @Test
    fun geniusLosesItsTurnToASkipperByAOne() = assertEquals(SKIPPER, race(GENIUS to 0, LEGS to 9, SKIPPER to 8).picking(Pick.Face(1)).goingOn().roll(1).mover.racer)

    @Test
    fun gunkSlowsOthersEvenBackward() {
        assertEquals(6, race(LEGS to 2, GUNK to 9).say("Move 5")[LEGS])
        assertEquals(5, race(GUNK to 2, LEGS to 9).roll(3)[GUNK])
        // With a Copy Cat of it, a one is a step back
        assertEquals(4, race(LEGS to 5, GUNK to 9, COPYCAT to 1).roll(1)[LEGS])
    }

    @Test
    fun hareNapsWhenItStartsAloneInTheLead() {
        assertEquals(8, race(HARE to 3, LEGS to 4).roll(3)[HARE])
        assertEquals(8, race(HARE to 3, LEGS to 3).roll(3)[HARE])
        race(HARE to 3, LEGS to 2, SCOOCHER to 0).run {
            assertEquals(3, this[HARE])
            assertEquals(LEGS, mover.racer)
            assertEquals(1, this[SCOOCHER])
        }
    }

    @Test
    fun hecklerMovesWhenATurnComesToAlmostNothing() {
        assertEquals(11, race(LEGS to 0, HECKLER to 9).roll(1)[HECKLER])
        assertEquals(9, race(LEGS to 0, HECKLER to 9).roll(2)[HECKLER])
        assertEquals(11, race(LEGS to 0, HECKLER to 9, tripped = setOf(LEGS)).say("Stand up")[HECKLER])
        // Itself too
        assertEquals(12, race(HECKLER to 9, LEGS to 0).roll(1)[HECKLER])
    }

    @Test
    fun nobodyIsEverOnHugeBabysSpaceButAtTheStart() {
        race(LEGS to 1, HUGE_BABY to 5).roll(4).run { assertEquals(4, this[LEGS]) }
        race(HUGE_BABY to 1, LEGS to 5, COACH to 5).roll(4).run { assertEquals(listOf(5, 4, 4), listOf(this[HUGE_BABY], this[LEGS], this[COACH])) }
        race(HYPNOTIST to 6, HUGE_BABY to 9).touch(HUGE_BABY).run { assertEquals(listOf(6, 5), listOf(this[HUGE_BABY], this[HYPNOTIST])) }
        assertEquals(0, race(HUGE_BABY to 0, LEGS to 0)[LEGS])
    }

    @Test
    fun whoeverIsPutBehindHugeBabySetsOffTheSpaceThereUnlessItNeverLeftIt() {
        // From 1, a roll of 5 comes to 6 and back to the rock on 5
        assertTrue(race(LEGS to 1, HUGE_BABY to 6, track = Track.WILD_WILDS).roll(5).runner(LEGS).isTripped)
        // No second star for a step that comes to nothing
        assertEquals(0, race(LEGS to 1, HUGE_BABY to 2, track = Track.WILD_WILDS).roll(1).bronzeOf(LEGS))
    }

    @Test
    fun hugeBabyPassesWhoeverItPutsBehindIt() = listOf(1, 4).forEach { from ->
        assertTrue("$from", race(HUGE_BABY to from, BANANA to 5).roll(5 - from).runner(HUGE_BABY).isTripped)
    }

    @Test
    fun hypnotistWarpsAnyoneToItsSpaceEvenWhileTripped() {
        assertEquals(3, race(HYPNOTIST to 3, LEGS to 20, COACH to 1).touch(LEGS)[LEGS])
        // A warp passes nobody, but it does come to stop
        race(HYPNOTIST to 13, LEGS to 20, BANANA to 16, track = Track.WILD_WILDS, tripped = setOf(HYPNOTIST)).touch(LEGS).run {
            assertFalse(runner(LEGS).isTripped)
            assertEquals(1, bronzeOf(LEGS))
            assertEquals(listOf("Stand up"), words())
        }
    }

    @Test
    fun inchwormTakesTheMoveOfWhoeverRollsAOne() = race(LEGS to 0, INCHWORM to 4).roll(1).run {
        assertEquals(listOf(0, 5), listOf(this[LEGS], this[INCHWORM]))
        assertEquals(6, race(INCHWORM to 5, LEGS to 0).roll(1)[INCHWORM])
    }

    @Test
    fun lackeyMovesBeforeWhoeverRolledTheSix() {
        val steps = race(LEGS to 0, LACKEY to 4).loaded(6).picking(Pick.Roll(0)).steps()

        assertTrue(steps.any { it[LACKEY] == 6 && it[LEGS] == 0 })
        assertEquals(6, steps.last()[LEGS])
        assertEquals(10, race(LACKEY to 4, LEGS to 0).roll(6)[LACKEY])
    }

    @Test
    fun leaptoadCountsOnlyEmptySpaces() {
        race(LEAPTOAD to 0, LEGS to 1, COACH to 3, SCOOCHER to 20).roll(2).run {
            assertEquals(4, this[LEAPTOAD])
            assertEquals(22, this[SCOOCHER])
        }
        // It passes those it leaps
        assertTrue(race(LEAPTOAD to 0, BANANA to 2).roll(2).runner(LEAPTOAD).isTripped)
    }

    @Test
    fun legsMovesFiveOrRolls() {
        assertEquals(5, race(LEGS to 0, COACH to 9).say("Move 5")[LEGS])
        assertEquals(6, race(LEGS to 0, COACH to 9).roll(6)[LEGS])
    }

    @Test
    fun lovableLoserIsPaidOnlyForBeingLastAlone() {
        assertEquals(1, race(LOVABLE_LOSER to 0, LEGS to 1).bronzeOf(LOVABLE_LOSER))
        assertEquals(0, race(LOVABLE_LOSER to 0, LEGS to 0).bronzeOf(LOVABLE_LOSER))
    }

    @Test
    fun magicianRollsAgainTwiceAndOnlyTheLastCounts() {
        val twice = race(MAGICIAN to 0, SKIPPER to 9, LEGS to 9, SCOOCHER to 12).roll(1).loaded(6).say("Reroll").loaded(3)

        assertEquals(14, twice.say("Reroll").run {
            assertEquals(3, this[MAGICIAN])
            assertEquals(SKIPPER, mover.racer)
            this[SCOOCHER]
        })
    }

    @Test
    fun mastermindIsSecondAtOnceIfItIsRight() {
        val first = race(MASTERMIND to 0, LEGS to 27, COACH to 28)
        val asked = first.copy(runners = first.runners.map { it.copy(hasRun = false) }, turn = Turn(2, Stage.ENDED), gone = setOf(2)).after(Option(Pick.Says("")) { this }).goingOn()

        assertEquals(MASTERMIND, asked.asked?.power)
        asked.touch(LEGS).roll(1).roll(6).run {
            assertTrue(isOver)
            assertEquals(listOf(LEGS, MASTERMIND), places.map { runners[it].racer })
        }
        // Of itself, it has both, even from a Copy Cat that said the same
        race(COPYCAT to 3, MASTERMIND to 28, LEGS to 2).predicting(COPYCAT to MASTERMIND, MASTERMIND to MASTERMIND).roll(1).roll(5).run { assertEquals(listOf(1, 1), places) }
    }

    @Test
    fun copyCatIsSecondByAMastermindInTheLead() =
        race(LEGS to 25, MASTERMIND to 26, COPYCAT to 10, COACH to 5).predicting(MASTERMIND to COACH, COPYCAT to LEGS).say("Move 5").run { assertEquals(listOf(0, 2), places) }

    @Test
    fun mouthEatsOneRacerAloneOnItsSpace() {
        race(MOUTH to 0, LEGS to 3, COACH to 9).roll(3).run {
            assertEquals(0, runner(LEGS).out)
            assertFalse(isOver)
        }
        assertNull(race(MOUTH to 0, LEGS to 3, COACH to 3).roll(3).runner(LEGS).out)
        // Not one that comes to it
        assertNull(race(LEGS to 0, MOUTH to 3, COACH to 9).roll(3).runner(LEGS).out)
        // One left alone is in at once
        race(MOUTH to 0, LEGS to 3).roll(3).run {
            assertTrue(isOver)
            assertEquals(listOf(0), places)
        }
        // On its own turn it is ahead of the one it eats
        assertFalse(race(MOUTH to 0, BABA_YAGA to 3, COACH to 9).roll(3).runner(MOUTH).isTripped)
    }

    @Test
    fun partyAnimalPullsEveryoneAndIsAsGoodAsItsCompany() {
        race(PARTY_ANIMAL to 5, LEGS to 4, COACH to 6, GENIUS to 9, SCOOCHER to 20).run {
            assertEquals(listOf(5, 5, 8), listOf(this[LEGS], this[COACH], this[GENIUS]))
            // One closer and one on, as the pull and what it adds are one power
            assertEquals(20, this[SCOOCHER])
            // The roll, both of them, and the coach
            assertEquals(5 + 1 + 2 + 1, roll(1)[PARTY_ANIMAL])
        }
        // Those who come together set off nothing by stopping
        race(PARTY_ANIMAL to 5, LEGS to 6, BABA_YAGA to 6).run { assertFalse(runner(LEGS).isTripped) }
    }

    @Test
    fun rocketScientistTripsAfterMovingDouble() {
        val rolled = race(ROCKET_SCIENTIST to 0, GUNK to 20).roll(3)

        rolled.say("Move 6 and trip").run {
            assertEquals(5, this[ROCKET_SCIENTIST])
            assertTrue(runner(ROCKET_SCIENTIST).isTripped)
        }
        assertFalse(rolled.say("Keep the 3").runner(ROCKET_SCIENTIST).isTripped)
        assertEquals(9, race(ROCKET_SCIENTIST to 0, COACH to 0, GENIUS to 20).roll(4).say("Move 8 and trip")[ROCKET_SCIENTIST])
    }

    @Test
    fun romanticMovesForEveryPairAndHopsFromOneToTheNext() {
        assertEquals(12, race(LEGS to 0, ROMANTIC to 10, COACH to 3).roll(3)[ROMANTIC])
        assertEquals(10, race(LEGS to 0, ROMANTIC to 10, COACH to 3, GENIUS to 3).roll(3)[ROMANTIC])
        // To 12 where one is, and so to 14
        assertEquals(14, race(LEGS to 0, ROMANTIC to 10, COACH to 3, GENIUS to 12).roll(3)[ROMANTIC])
        // Two that come together, one after the other, are no pair to it
        assertEquals(20, race(LEGS to 0, SUCKERFISH to 0, ROMANTIC to 20).roll(3).say("Follow Legs")[ROMANTIC])
    }

    @Test
    fun scoocherMovesForEachPowerOfAnother() {
        // Every other racer's turn under a gunk
        assertEquals(1, race(LEGS to 5, GUNK to 9, SCOOCHER to 0).roll(3)[SCOOCHER])
        assertEquals(0, race(LEGS to 5, COACH to 9, SCOOCHER to 0).roll(3)[SCOOCHER])
        // A wrong guess, too
        assertEquals(1, race(GENIUS to 5, COACH to 9, SCOOCHER to 0).picking(Pick.Face(2)).goingOn().roll(3)[SCOOCHER])
        assertEquals(1, race(ALCHEMIST to 5, COACH to 9, SCOOCHER to 0).roll(1).say("Move 4")[SCOOCHER])
    }

    @Test
    fun sisyphusRollsBackToTheStartByASix() {
        val taken = race(SISYPHUS to 9, LEGS to 0).run { copy(bronze = listOf(4, 0)) }.roll(6)

        assertEquals(0, taken[SISYPHUS])
        assertEquals(3, taken.bronzeOf(SISYPHUS))
        assertEquals(0, race(SISYPHUS to 9, LEGS to 0).roll(6).bronzeOf(SISYPHUS))
        assertEquals(14, race(SISYPHUS to 9, LEGS to 0).roll(5)[SISYPHUS])
    }

    @Test
    fun skipperGoesNextAndTheOthersBetweenAreSkipped() {
        val gone = race(LEGS to 0, COACH to 0, SKIPPER to 9, GENIUS to 0).roll(1)

        assertEquals(SKIPPER, gone.mover.racer)
        assertEquals(GENIUS, gone.roll(2).mover.racer)
    }

    @Test
    fun ofTwoWithAPlayerTheSkipperTakesTheTurnAlone() {
        val asked = race(LEGS to 0, SKIPPER to 9, COACH to 0, GENIUS to 0, players = 2)

        assertEquals(SKIPPER, asked.touch(LEGS).roll(1).mover.racer)
        assertEquals(SKIPPER, asked.touch(SKIPPER).roll(1).mover.racer)
        // Its player was next anyway, so both of theirs have a turn
        assertEquals(2, race(COACH to 0, LEGS to 0, GENIUS to 0, SKIPPER to 9, players = 2).touch(COACH).roll(2).roll(1).options().size)
        // By another's roll before that, its companion has no turn
        val theirs = race(COACH to 0, GENIUS to 0, LEGS to 0, SKIPPER to 9, players = 2).touch(COACH).roll(1)
        assertEquals(SKIPPER, theirs.mover.racer)
        assertEquals(0, theirs.roll(2).mover.seat.index)
    }

    @Test
    fun sticklerHoldsWhoeverWouldGoTooFar() {
        assertEquals(27, race(LEGS to 27, STICKLER to 5, COACH to 0).roll(4)[LEGS])
        assertTrue(race(LEGS to 27, STICKLER to 5, COACH to 0).roll(3).runner(LEGS).place == 1)
        assertTrue(race(STICKLER to 27, LEGS to 5, COACH to 0).roll(4).runner(STICKLER).place == 1)
    }

    @Test
    fun suckerfishGoesAlongWithWhoeverMovesOffItsSpace() {
        val asked = race(LEGS to 2, SUCKERFISH to 2, COACH to 9).roll(3)

        assertEquals(listOf("Follow Legs", "Stay"), asked.words())
        assertEquals(5, asked.say("Follow Legs")[SUCKERFISH])
        assertEquals(2, asked.say("Stay")[SUCKERFISH])
        // After it over the line
        assertEquals(listOf(LEGS, SUCKERFISH), race(LEGS to 28, SUCKERFISH to 28, COACH to 9).roll(3).say("Follow Legs").run { places.map { runners[it].racer } })
        // An arrow then moves whoever's turn it is first, so that this one does not come to where the other lies in wait
        race(MOUTH to 4, SUCKERFISH to 4, LEGS to 20, track = Track.WILD_WILDS).roll(3).say("Follow M.O.U.T.H.").run {
            assertEquals(listOf(10, 10), listOf(this[MOUTH], this[SUCKERFISH]))
            assertTrue(runner(SUCKERFISH).isRacing)
        }
        // Not with one that is warped
        assertNull(race(HYPNOTIST to 6, LEGS to 2, SUCKERFISH to 2).touch(LEGS).asked)
    }

    @Test
    fun thirdWheelWarpsToAnyTwo() {
        val asked = race(THIRD_WHEEL to 2, LEGS to 9, COACH to 9, GENIUS to 12)

        assertEquals(listOf(Pick.To(9), Pick.Says("Not now")), asked.options().map { it.pick })
        assertEquals(9, asked.picking(Pick.To(9)).goingOn()[THIRD_WHEEL])
    }

    @Test
    fun twinHasThePowersOfAWinner() {
        fun twin(champions: List<Racer>) = race(TWIN to 0, GUNK to 0, champions = champions).run { copy(turn = Turn(1, Stage.READY)).readied() }

        assertEquals(listOf(Pick.Card(LEGS), Pick.Card(COACH), Pick.Says("Not now")), twin(listOf(LEGS, COACH)).options().map { it.pick })
        assertEquals(LEGS, twin(listOf(LEGS, COACH)).picking(Pick.Card(LEGS)).run { heldBy(runner(TWIN)) })
        assertNull(twin(emptyList()).asked)
    }
}
