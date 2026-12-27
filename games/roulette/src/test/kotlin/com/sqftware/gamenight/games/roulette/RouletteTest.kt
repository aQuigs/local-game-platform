package com.sqftware.gamenight.games.roulette

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.RouletteWheel
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.buyIn
import com.sqftware.gamenight.table.cashOut
import com.sqftware.gamenight.table.clearBets
import com.sqftware.gamenight.table.goingHome
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.lowStakes
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.mostlyStaying
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.rack
import com.sqftware.gamenight.table.sameBets
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouletteTest : GameContract<RouletteState>(Roulette) {
    private val low = Roulette.limits.lowStakes
    // Every seat may bet on any of some 150 places before every spin, which makes for long games
    override val seeds = 1L..2L

    /** Its house rules are many, the least bets among them. */
    override fun sizes(rules: Rules) = super.sizes(rules).filter { it in listOf(1, 4, 8, 12, 16) }

    override fun choose(snapshot: Snapshot, random: Random): Move {
        snapshot.goingHome(random)?.let { return it }

        val move = snapshot.mostlyStaying(random)

        return Roulette.spin.takeIf { it in snapshot.moves && random.nextInt(4) > 0 } ?: (move as? Move.Arrange)?.plays?.random(random) ?: move
    }

    private val ann = Seat(0)
    private val bob = Seat(1)
    private val oneZero = low.with(Roulette.zerosOption, 1)

    private fun game(players: Int = 1, rules: Rules = low) = Roulette.start(players, rules, seed = 1)

    private fun spots(rules: Rules) = Layout(hasDoubleZero = rules[Roulette.zerosOption] == 2).spots

    private fun RouletteState.betting(label: String, seat: Seat = ann) = Roulette.making(this, seat, Move.Play(rack, listOf(1), spots(rules).single { it.label == label }.pile, most = 1))

    /** Once the ball has come to rest at [pocket], in place of where the seed would have it. */
    private fun RouletteState.landing(pocket: Int) = checkNotNull(Roulette.onward(Roulette.play(this, ann, Roulette.spin).copy(pocket = pocket)))

    private fun won(label: String, pocket: Int, rules: Rules = low) = game(rules = rules).betting(label).landing(pocket).stakes.gained(ann)

    @Test
    fun aBetPaysByHowManyNumbersItIsOn() {
        val bets = mapOf("17" to 35, "14-17" to 17, "16-17" to 17, "16-17-18" to 11, "0-1-2" to 11, "13-14-16-17" to 8, "0-00-1-2-3" to 6, "13-14-15-16-17-18" to 5, "Column 2" to 2, "2nd 12" to 2, "Black" to 1, "Odd" to 1, "1 to 18" to 1)

        for ((label, pays) in bets) {
            val lands = if ("0" in label.split("-")) 2 else 17

            assertEquals(label, 5 * pays, won(label, lands))
            assertEquals(label, -5, won(label, 36))
        }
    }

    @Test
    fun theZerosLoseEveryBetInABoxUnlessTheyTakeOnlyHalf() {
        val half = low.with(Roulette.halfOption, true)

        assertEquals(listOf(-5, -5, -5), listOf("Red", "Even", "1st 12").map { won(it, 0) })
        assertEquals(listOf(-3, -5, -5), listOf(won("Red", DOUBLE_ZERO, half), won("1st 12", DOUBLE_ZERO, half), won("Red", 2, half)))
        assertEquals(175, won("00", DOUBLE_ZERO))
    }

    @Test
    fun aWheelWithOneZeroHasNoOther() {
        val labels = spots(oneZero).map { it.label }

        assertTrue("0-1-2-3" in labels)
        assertFalse(labels.any { "00" in it.split("-") })
        assertEquals(40, won("0-1-2-3", 0, oneZero))
    }

    @Test
    fun everyBetThatChipsCanLieOnHasOnePlaceAndNoTwoOverlap() {
        for (rules in listOf(low, oneZero)) {
            val spots = spots(rules)
            assertEquals(spots.size, spots.map { it.bet }.distinct().size)
            assertEquals(mapOf(1 to 36, 2 to 57, 3 to 12, 4 to 22, 6 to 11), spots.filter { bet -> bet.bet.numbers.none(::isZero) }.map { it.bet.numbers.size }.filter { it < 12 }.groupingBy { it }.eachCount().toSortedMap())

            fun PilePlace.Cell.squares() = (column until column + columns).flatMap { across -> (row until row + rows).map { across to it } }

            val covered = (spots.map { it.cell } + Layout.wheelCell + Layout.rackCell).flatMap { it.squares() }
            assertEquals(covered.size, covered.distinct().size)
            assertTrue(covered.all { (column, row) -> column in 0 until 240 && row in 0 until 310 })
        }
    }

    @Test
    fun theNumberTheBallIsAtIsMarkedOnceItIsStill() {
        fun RouletteState.marked() = Roulette.view(this, ann).piles.filter { it.glow.isNotEmpty() }.map { it.place as PilePlace.Cell }

        for (rules in listOf(low, low.with(Roulette.zerosOption, 1))) {
            val spinning = Roulette.play(game(rules = rules), ann, Roulette.spin)
            assertEquals(emptyList<PilePlace.Cell>(), spinning.marked())

            for (spot in spots(rules).filter { it.bet.numbers.size == 1 }) {
                val box = checkNotNull(Roulette.onward(spinning.copy(pocket = spot.bet.numbers.single()))).marked().single()

                assertTrue(spot.label, spot.cell.column >= box.column && spot.cell.column + spot.cell.columns <= box.column + box.columns && spot.cell.row >= box.row && spot.cell.row + spot.cell.rows <= box.row + box.rows)
            }
        }
    }

    @Test
    fun theBallBouncesItsOwnWayEachSpin() {
        fun RouletteState.wheel() = checkNotNull(Roulette.view(this, ann).pile(Layout.wheel)).pieces.single() as RouletteWheel
        val spins = generateSequence(game().betting("Red")) { Roulette.making(it, ann, Roulette.spin) }.drop(1).take(10).toList()

        assertEquals(10, spins.map { it.wheel().strikes }.toSet().size)
    }

    @Test
    fun theWheelSpinsOnceEverySeatWithSomethingToBetIsDone() {
        val one = Roulette.making(game(players = 2).betting("Red"), ann, Roulette.spin)
        assertFalse(one.isSpinning)
        assertEquals(setOf(bob), Roulette.waitingOn(one, setOf(ann, bob)))
        assertTrue("may still bet", Roulette.legalMoves(one, ann).any { it is Move.Arrange })
        assertTrue(Roulette.play(one, bob, Roulette.spin).isSpinning)

        val broke = one.run { copy(stakes = stakes.copy(chips = stakes.chips + (bob to 0))) }
        assertEquals(emptySet<Seat>(), Roulette.waitingOn(broke, setOf(ann, bob)))
    }

    @Test
    fun aWinningBetStaysAndTheLastBetsCanBePutBack() {
        val bets = game().betting("Red").betting("17").betting("17")
        assertFalse("nothing to repeat", sameBets in Roulette.legalMoves(bets, ann))

        val after = bets.landing(1)
        assertEquals(mapOf(Bet.red to 5), after.stakes.on(ann))
        assertEquals(200 - 10, after.stakes.chips[ann])

        val again = Roulette.making(after, ann, sameBets)
        assertEquals(bets.stakes.on(ann), again.stakes.on(ann))
        assertEquals(after.stakes.worth(ann), again.stakes.worth(ann))
        assertEquals("in place of any other", again.stakes, Roulette.making(after.betting("Black"), ann, sameBets).stakes)
        assertFalse(sameBets in Roulette.legalMoves(again, ann))
    }

    @Test
    fun clearBetsTakesEveryBetBackAndWaitsOnItsSeatAgain() {
        val spun = Roulette.making(game(players = 2).betting("Red").betting("17"), ann, Roulette.spin)
        val cleared = Roulette.making(spun, ann, clearBets)

        assertEquals(emptyMap<Bet, Int>(), cleared.stakes.on(ann))
        assertEquals(200, cleared.stakes.chips[ann])
        assertEquals(setOf(ann, bob), Roulette.waitingOn(cleared, setOf(ann, bob)))
        assertFalse(clearBets in Roulette.legalMoves(cleared, ann))
    }

    @Test
    fun itLastsUntilEverySeatHasCashedOutOrLostItAll() {
        val start = game(players = 2)
        assertFalse("with a bet up", cashOut in Roulette.legalMoves(start.betting("Red"), ann))

        val left = Roulette.making(start, ann, cashOut)
        assertEquals(setOf(bob), Roulette.waitingOn(left, setOf(ann, bob)))
        assertEquals(listOf<Move>(buyIn), Roulette.legalMoves(left, ann))
        assertEquals(start, Roulette.making(left, ann, buyIn))
        assertNull(Roulette.outcome(left))
        assertNotNull(Roulette.outcome(Roulette.making(left, bob, cashOut)))
        assertNotNull(Roulette.outcome(left.run { copy(stakes = stakes.copy(chips = stakes.chips + (bob to 0))) }))
    }

    @Test
    fun theWheelSpinsIfTheLastOneToWaitForLeaves() {
        val ready = Roulette.making(game(players = 2).betting("Red"), ann, Roulette.spin)

        assertTrue(Roulette.play(ready, bob, cashOut).isSpinning)
    }

    @Test
    fun theWheelWaitsAgainForOneWhoLeavesAndComesBack() {
        val ready = Roulette.making(game(players = 2), ann, Roulette.spin)

        assertEquals(setOf(ann, bob), Roulette.waitingOn(Roulette.making(Roulette.making(ready, ann, cashOut), ann, buyIn), setOf(ann, bob)))
    }

    /** Or it would be their turn anew after every spin, with the sound of that. */
    @Test
    fun theTableNeverStopsWaitingOnOneWhoPlaysAlone() {
        assertEquals(setOf(ann), Roulette.waitingOn(Roulette.play(game(), ann, Roulette.spin), emptySet()))
        assertEquals(emptySet<Seat>(), Roulette.waitingOn(Roulette.play(Roulette.making(game(players = 2), bob, Roulette.spin), ann, Roulette.spin), emptySet()))
    }

    @Test
    fun aBetOnFewNumbersThatComesInIsCheeredIfItWonMoreThanWasLost() {
        fun heard(state: RouletteState, seat: Seat = ann) = Roulette.view(state, seat).notice?.sound

        val hit = game(players = 2).betting("17")
        val costly = (1..8).fold(game(players = 2).betting("13-14-15-16-17-18")) { state, _ -> state.betting("Red") }

        fun RouletteState.over() = checkNotNull(Roulette.onward(Roulette.play(Roulette.play(this, ann, Roulette.spin), bob, Roulette.spin).copy(pocket = 17)))

        assertEquals(Sound.CHEER, heard(hit.over()))
        assertNull("who did not bet on it", heard(hit.over(), bob))
        assertNull(heard(costly.over()))
        assertNull(heard(game(players = 2).betting("Black").over()))
    }
}
