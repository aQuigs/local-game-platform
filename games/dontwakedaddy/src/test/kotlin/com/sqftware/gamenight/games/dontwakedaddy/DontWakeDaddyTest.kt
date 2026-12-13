package com.sqftware.gamenight.games.dontwakedaddy

import com.sqftware.gamenight.games.dontwakedaddy.DontWakeDaddy.press
import com.sqftware.gamenight.games.dontwakedaddy.DontWakeDaddy.spin
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sleeper.Rest
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DontWakeDaddyTest : GameContract<DontWakeDaddyState>(DontWakeDaddy) {
    private val ann = Seat(0)
    private val bea = Seat(1)

    /** With Ann to spin, the players on these spaces, and Bea with every card. */
    private fun at(vararg spots: Int, fuse: Int = 20) =
        DontWakeDaddy.start(spots.size, Rules.DEFAULT, seed = 7).run { copy(turn = ann, spots = spots.toList(), owners = owners.mapValues { bea }, fuse = fuse) }

    /** Once the arrow has stopped on that color, or with none on the star. */
    private fun DontWakeDaddyState.spins(hue: Hue?) = DontWakeDaddy.play(this, turn, spin).copy(arrow = SPINS.entries.first { it.value == hue }.key).next

    private val DontWakeDaddyState.next get() = checkNotNull(DontWakeDaddy.onward(this))

    private fun DontWakeDaddyState.pressed(times: Int = 1) = (1..times).fold(this) { state, _ -> DontWakeDaddy.play(state, state.turn, press) }

    private val DontWakeDaddyState.moves get() = seats.flatMap { DontWakeDaddy.legalMoves(this, it) }
    private val DontWakeDaddyState.told get() = said?.text
    private fun DontWakeDaddyState.view(seat: Seat = ann) = DontWakeDaddy.view(this, seat)

    @Test
    fun allHaveAsManyCardsAndOneIsLeftOverForThree() {
        fun hands(players: Int) = DontWakeDaddy.start(players, Rules.DEFAULT, seed = 3).owners.values.groupingBy { it }.eachCount()

        assertEquals(seats(2).associateWith { 8 }, hands(2))
        assertEquals(seats(3).associateWith { 5 } + (null to 1), hands(3))
        assertEquals(seats(4).associateWith { 4 }, hands(4))
    }

    @Test
    fun theArrowStopsOnEachColorTwiceAsOftenAsOnTheStar() {
        val stops = SPINS.values.groupingBy { it }.eachCount()

        assertEquals(Hue.entries.toSet() + null, stops.keys)
        assertTrue(Hue.entries.all { stops.getValue(it) / stops.getValue(null).toDouble() in 1.9..2.4 })
    }

    @Test
    fun aColorTakesItsPlayerToTheNextSpaceOfItThatNobodyIsOn() {
        assertEquals(listOf(3, 0), at(0, 0).spins(Hue.YELLOW).spots)
        assertEquals(listOf(7, 3), at(0, 3).spins(Hue.YELLOW).spots)
        assertEquals(listOf(11, 3), at(7, 3).spins(Hue.YELLOW).spots)
    }

    @Test
    fun withNoneOfThatColorLeftAheadItsPlayerWins() {
        val won = at(17, 20, 0).spins(Hue.GREEN)

        assertEquals(listOf(setOf(ann), setOf(bea), setOf(Seat(2))), DontWakeDaddy.outcome(won)?.places)
        assertNull(DontWakeDaddy.onward(won))
    }

    @Test
    fun theStarTakesItsPlayerJustAheadOfTheLeaderWhoSpinsAgain() {
        assertEquals(listOf(1, 0), at(0, 0).spins(null).spots)
        assertEquals(listOf(6, 5), at(2, 5).spins(null).spots)
        assertTrue(at(2, 20).spins(null).hasWinner)

        val again = at(6, 5).spins(null)
        assertEquals(listOf(6, 5), again.spots)
        assertEquals(ann to listOf(spin), again.turn to again.moves)
    }

    @Test
    fun aNoiseIsPressedForOnceForEachOfItsNumber() {
        val noisy = at(0, 0).spins(Hue.YELLOW)
        assertEquals(listOf(press), noisy.moves)
        assertEquals("lands on the crying baby: press 4 times", noisy.told)
        // For every seat, as one phone for all shows only the first one's view
        assertEquals(listOf("4 to press", "4 to press"), seats(2).map { noisy.view(it).ask })

        val last = noisy.pressed(3)
        assertEquals(ann to "has 1 more to press", last.turn to last.told)
        assertEquals(bea to "Phew! Daddy sleeps on", last.pressed().run { turn to told })
        assertEquals(16, last.pressed().fuse)
    }

    @Test
    fun aPlainSpaceAndTheNoiseOfACardOfOnesOwnOrOnTheTableAreSafe() {
        val start = at(0, 0)

        assertEquals(bea, at(4, 0).spins(Hue.RED).turn)
        assertEquals("is safe on a plain red space", at(4, 0).spins(Hue.RED).told)
        for ((owner, why) in mapOf(ann to "they have", null to "is on the table")) {
            val safe = start.copy(owners = start.owners + (Print.BABY to owner)).spins(Hue.YELLOW)

            assertEquals(Triple(bea, listOf(spin), 20), Triple(safe.turn, safe.moves, safe.fuse))
            assertEquals("is safe on the crying baby, whose card $why", safe.told)
        }
    }

    @Test
    fun whoeverWakesHimGoesBackToBedWithTheCardAndPressesNoMore() {
        val awake = at(0, 5, fuse = 2).spins(Hue.YELLOW).pressed(2)
        assertEquals(Rest.AWAKE to Sound.TWANG, awake.rest to awake.said?.sound)
        assertEquals(listOf(3, 5), awake.spots)

        val asleep = awake.next
        assertEquals(listOf(0, 5), asleep.spots)
        assertEquals(ann, asleep.owners[Print.BABY])
        assertEquals(Triple(bea, Rest.ASLEEP, listOf(spin)), Triple(asleep.turn, asleep.rest, asleep.moves))
        assertEquals("is back in bed, with the crying baby card from {1}", asleep.told)
        assertTrue(asleep.fuse in 1..20)
    }

    @Test
    fun nobodyIsToldHowManyPressesItTakes() {
        val noisy = at(0, 0).spins(Hue.YELLOW)

        assertEquals(noisy.view(), noisy.copy(fuse = 9).view())
        assertEquals(noisy.pressed().view(bea), noisy.copy(fuse = 9).pressed().view(bea))
        assertNotEquals(noisy.pressed().view(), noisy.copy(fuse = 1).pressed().view())
    }

    /** The first may come from a tap that was meant for the arrow. */
    @Test
    fun onlyTheFirstPressIsHeldForAMoment() {
        val noisy = at(0, 0).spins(Hue.YELLOW)

        assertTrue(noisy.view().holdsTaps)
        assertFalse(noisy.pressed().view().holdsTaps)
        assertTrue(noisy.pressed(4).view().holdsTaps)
    }

    @Test
    fun theCardLeftOverLiesOnTheTable() {
        val state = DontWakeDaddy.start(3, Rules.DEFAULT, seed = 3)
        val left = state.owners.entries.single { it.value == null }.key

        assertEquals(listOf(PrintedCard(left)), state.view().piles.single { it.id == DontWakeDaddy.table }.pieces)
        assertTrue(at(0, 0).view().piles.none { it.id == DontWakeDaddy.table })
    }
}
