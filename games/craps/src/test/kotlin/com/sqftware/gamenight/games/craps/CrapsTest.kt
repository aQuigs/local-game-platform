package com.sqftware.gamenight.games.craps

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.buyIn
import com.sqftware.gamenight.table.buyInOption
import com.sqftware.gamenight.table.cashOut
import com.sqftware.gamenight.table.clearBets
import com.sqftware.gamenight.table.goingHome
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.lowStakes
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.mostlyStaying
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.rack
import com.sqftware.gamenight.table.seats
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrapsTest : GameContract<CrapsState>(Craps) {
    private val low = Craps.limits.lowStakes
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val everyBet = listOf(Craps.hornOption, Craps.allOption, Craps.bigOption, Craps.fieldOption).fold(low) { rules, option -> rules.with(option, true) }

    // Every seat may bet before every throw, which makes for long games
    override val seeds = 1L..1L

    override fun choose(snapshot: Snapshot, random: Random): Move {
        snapshot.goingHome(random)?.let { return it }

        val move = snapshot.mostlyStaying(random)
        val bets = snapshot.moves.firstNotNullOfOrNull { (it as? Move.Arrange)?.plays }

        return when {
            Craps.roll in snapshot.moves && random.nextInt(4) > 0 -> Craps.roll
            // On the Pass Line, for a come-out not to wait long for one
            bets != null && random.nextInt(3) == 0 -> bets.first()
            else -> (move as? Move.Arrange)?.plays?.random(random) ?: move
        }
    }

    /** Ann shoots, and each bet of hers is up already. */
    private fun shooting(vararg bets: Pair<Bet, Int>, point: Int? = null, rules: Rules = low, players: Int = 1): CrapsState {
        val up = bets.fold(Craps.limits.stakes<Bet>(players, rules).run { copy(chips = chips.mapValues { 1000 }) }) { stakes, (bet, amount) -> stakes.put(ann, bet, amount) }

        return Craps.start(players, rules, seed = 1).copy(shooter = ann, stakes = up, point = point)
    }

    /** Once the dice have come to [first] and [second], in place of what the seed would have them be. */
    private fun CrapsState.throwing(first: Int, second: Int) = checkNotNull(Craps.onward(copy(dice = Throw(first, second), isRolling = true)))

    private fun CrapsState.won(first: Int, second: Int) = throwing(first, second).stakes.gained(ann)

    private fun CrapsState.up() = stakes.on(ann)

    private fun spot(label: String) = Felt.spots(everyBet).first { it.label == label }.pile

    /** With the chip at [position] of the rack, which are 1, 5, 25 and 100. */
    private fun CrapsState.betting(label: String, position: Int) = Craps.making(this, ann, Move.Play(rack, listOf(position), spot(label), most = 1))

    private fun CrapsState.open() = Craps.legalMoves(this, ann).filterIsInstance<Move.Arrange>().flatMap { it.to }

    private fun CrapsState.back() = Craps.legalMoves(this, ann).filterIsInstance<Move.Take>().map { it.from }

    @Test
    fun aLineBetIsDecidedOnTheComeOutOrByItsPoint() {
        val line = shooting(Bet.pass to 10)
        val dont = shooting(Bet.dontPass to 10)

        assertEquals(listOf(10, 10, -10, -10, -10, 0), listOf(3 to 4, 5 to 6, 1 to 1, 1 to 2, 6 to 6, 2 to 2).map { (first, second) -> line.won(first, second) })
        assertEquals(listOf(-10, -10, 10, 10, 0, 0), listOf(3 to 4, 5 to 6, 1 to 1, 1 to 2, 6 to 6, 2 to 2).map { (first, second) -> dont.won(first, second) })

        val onSix = line.throwing(2, 4)
        assertEquals(6, onSix.point)
        assertEquals(listOf(10, -10, 0), listOf(onSix.won(3, 3), onSix.won(3, 4), onSix.won(5, 6)))
        assertNull(onSix.throwing(3, 3).point)
    }

    @Test
    fun oddsPayWhatTheyAreTrulyWorthAndComeDownWithThePoint() {
        for ((point, first, second) in listOf(Triple(4, 1, 3), Triple(5, 1, 4), Triple(6, 1, 5))) {
            val won = shooting(Bet.pass to 10, Bet.Odds(isDont = false) to 30, point = point).throwing(first, second)
            val laid = shooting(Bet.dontPass to 10, Bet.Odds(isDont = true) to 60, point = point).won(3, 4)

            assertEquals(mapOf(4 to 70, 5 to 55, 6 to 46)[point], won.stakes.gained(ann))
            assertEquals(mapOf(4 to 40, 5 to 50, 6 to 60)[point], laid)
            assertEquals(mapOf<Bet, Int>(Bet.pass to 10), won.up())
        }
    }

    @Test
    fun oddsGoOnlyWithABetAndUpToTheirLimit() {
        val bare = shooting(Bet.Place(6) to 6, point = 6)
        assertFalse(spot("Pass line odds") in bare.open())

        for ((times, most) in listOf(345 to 50, 2 to 20, 10 to 100)) {
            val rules = low.with(Craps.oddsOption, times)
            val full = shooting(Bet.pass to 10, point = 6, rules = rules).betting("Pass line odds", 3)

            assertEquals(most, full.stakes.on(ann, Bet.Odds(isDont = false)))
            assertFalse(spot("Pass line odds") in full.open())
        }
        // Enough to win five times the bet
        assertEquals(60, shooting(Bet.dontPass to 10, point = 6).betting("Don't pass odds", 3).stakes.on(ann, Bet.Odds(isDont = true)))
    }

    @Test
    fun aComeBetTravelsToItsOwnPointWhereOddsCanBePutOnIt() {
        val come = shooting(Bet.pass to 10, point = 6).betting("Come", 1).throwing(4, 5)
        assertEquals(mapOf(Bet.pass to 10, Bet.ComeOn(9, isDont = false) to 5), come.up())

        val withOdds = come.betting("Come, 9", 1)
        assertEquals(5 + 7, withOdds.won(4, 5))
        assertEquals(listOf(spot("Come, 9")), withOdds.back())
        assertEquals(come.up(), Craps.making(withOdds, ann, Move.Take(spot("Come, 9"), rack)).up())
    }

    @Test
    fun aNumberIsAPlaceToBetOnItWhileNoComeBetLiesThere() {
        val placed = shooting(Bet.pass to 10, point = 6).betting("Come, 9", 1)

        assertEquals(mapOf(Bet.pass to 10, Bet.Place(9) to 5), placed.up())
        assertEquals("where it lies", listOf(spot("Place 9")), placed.back())
    }

    @Test
    fun onASevenOutAComeBetStillInItsBoxWinsAndComesDown() {
        val out = shooting(Bet.pass to 10, Bet.Come(isDont = false) to 5, Bet.ComeOn(4, isDont = false) to 5, point = 6).throwing(3, 4)

        assertEquals(-10, out.stakes.gained(ann))
        assertEquals(emptyMap<Bet, Int>(), out.up())
    }

    @Test
    fun onAComeOutPlaceBetsHardwaysAndTheOddsOfAComeBetAreOff() {
        val come = Bet.ComeOn(6, isDont = false)
        val state = shooting(Bet.Place(8) to 6, Bet.Hard(8) to 5, come to 5, Bet.Odds(isDont = false, 6) to 10)

        assertEquals(listOf(0, -5, 5), listOf(state.won(4, 4), state.won(3, 4), state.won(2, 4)))
        assertEquals(mapOf<Bet, Int>(Bet.Place(8) to 6, Bet.Hard(8) to 5), state.throwing(3, 4).up())
        assertEquals(-12, shooting(Bet.ComeOn(6, isDont = true) to 2, Bet.Odds(isDont = true, 6) to 10).won(2, 4))
    }

    @Test
    fun theOtherBetsPayWhatTheFeltSays() {
        val bets = mapOf(
            Bet.Place(4) to listOf(Triple(1, 3, 9), Triple(3, 4, -5)),
            Bet.Place(9) to listOf(Triple(4, 5, 7), Triple(4, 4, 0)),
            Bet.Place(8) to listOf(Triple(4, 4, 5)),
            Bet.Hard(8) to listOf(Triple(4, 4, 45), Triple(3, 5, -5), Triple(3, 4, -5), Triple(1, 1, 0)),
            Bet.Hard(10) to listOf(Triple(5, 5, 35)),
            Bet.anySeven to listOf(Triple(3, 4, 20), Triple(3, 5, -5)),
            Bet.anyCraps to listOf(Triple(6, 6, 35), Triple(5, 6, -5)),
            Bet.only(11) to listOf(Triple(5, 6, 75), Triple(1, 2, -5)),
            Bet.only(2) to listOf(Triple(1, 1, 150)),
            Bet.field(isTriple = false) to listOf(Triple(1, 1, 10), Triple(6, 6, 10), Triple(4, 5, 5), Triple(3, 5, -5)),
            Bet.field(isTriple = true) to listOf(Triple(1, 1, 10), Triple(6, 6, 15)),
            Bet.horn to listOf(Triple(5, 6, 15), Triple(3, 4, -5)),
            Bet.world to listOf(Triple(1, 1, 26), Triple(1, 2, 11), Triple(3, 4, 0), Triple(3, 5, -5)),
            Bet.crapsEleven to listOf(Triple(1, 2, 15), Triple(5, 6, 35), Triple(3, 4, -5)),
        )

        for ((bet, throws) in bets) {
            for ((first, second, won) in throws) assertEquals("$bet, $first-$second", won, shooting(bet to 5, point = 5).won(first, second))
        }
    }

    /** The horn, say, is worth as much as a chip on each of four numbers. */
    @Test
    fun aSplitBetWinsAsMuchAsItsPartsDo() {
        val parts = mapOf(
            Bet.horn to listOf(2, 3, 11, 12).map { Bet.only(it) },
            Bet.world to listOf(2, 3, 11, 12).map { Bet.only(it) } + Bet.anySeven,
            Bet.crapsEleven to listOf(Bet.anyCraps, Bet.only(11)),
        )

        for ((split, bets) in parts) {
            for ((first, second) in listOf(1 to 1, 1 to 2, 3 to 4, 2 to 2, 5 to 6, 6 to 6)) {
                val apart = shooting(*bets.map { it to 1 }.toTypedArray(), point = 5).won(first, second)

                assertEquals("$split, $first-$second", apart, shooting(split to bets.size, point = 5).won(first, second))
            }
        }
    }

    @Test
    fun bigSixWinsOnAComeOutTooAndForLess() {
        assertEquals(listOf(6, -6, 0), listOf(2 to 4, 3 to 4, 4 to 4).map { (first, second) -> shooting(Bet.Big(6) to 6).won(first, second) })
    }

    @Test
    fun allSmallWinsOnceEachOfItsNumbersCameUpBeforeASeven() {
        val start = shooting(rules = everyBet).betting("All small", 1).betting("Make 'em all", 1)
        val most = listOf(1 to 1, 1 to 2, 6 to 5, 2 to 2, 4 to 1).fold(start) { state, (first, second) -> state.throwing(first, second) }

        assertEquals(mapOf<Bet, Int>(Bet.small to 5, Bet.all to 5), most.up())
        assertEquals(150, most.won(3, 3))
        assertEquals(mapOf<Bet, Int>(Bet.all to 5), most.throwing(3, 3).up())
        assertEquals(-10, most.won(3, 4))
    }

    @Test
    fun theyAreBetOnAndTakenBackOnlyBeforeTheFirstThrowSinceASeven() {
        val start = shooting(Bet.pass to 10, rules = everyBet)
        val thrown = start.throwing(2, 2)

        assertEquals(listOf(true, false, true), listOf(start, thrown, thrown.throwing(3, 4).copy(shooter = ann)).map { spot("All tall") in it.open() })
        assertEquals(listOf(true, false), start.betting("All tall", 1).let { listOf(it, it.throwing(2, 2)) }.map { spot("All tall") in it.back() })
    }

    @Test
    fun eachOfTheirNumbersIsMarkedOnceItCameUpUntilASeven() {
        fun CrapsState.marked() = Bet.all.numbers.filter { number -> Craps.view(this, ann).piles.single { it.label == "$number" }.pieces.isNotEmpty() }
        val thrown = shooting(rules = everyBet).throwing(2, 2).throwing(4, 5).throwing(1, 3)

        assertEquals(listOf(4, 9), thrown.marked())
        assertEquals(emptyList<Int>(), thrown.throwing(3, 4).marked())
    }

    @Test
    fun aHouseTakesOnlyTheBetsItHas() {
        val labels = { rules: Rules -> Craps.view(shooting(rules = rules), ann).piles.map { it.label }.toSet() }

        assertEquals(setOf("All small", "All tall", "Make 'em all", "Big 6", "Big 8") + Bet.all.numbers.map { "$it" }, labels(everyBet) - labels(low))
        assertEquals(setOf("Horn", "World", "C and E"), labels(low) - labels(low.with(Craps.hornOption, false)))
    }

    @Test
    fun aWinningBetStaysUpAndWhatItWonIsPaid() {
        val won = shooting(Bet.Place(6) to 6, point = 5).throwing(3, 3)

        assertEquals(mapOf<Bet, Int>(Bet.Place(6) to 6), won.up())
        assertEquals(1000 - 6 + 7, won.stakes.chips[ann])
    }

    @Test
    fun aBetWithTheShooterStaysOnceItHasAPointAndOneAgainstComesBackWithItsOdds() {
        assertEquals(listOf(spot("Pass line")), shooting(Bet.pass to 10).back())
        assertEquals(emptyList<Any>(), shooting(Bet.pass to 10, Bet.ComeOn(6, isDont = false) to 5, point = 5).back())

        val against = shooting(Bet.dontPass to 10, Bet.Odds(isDont = true) to 20, point = 5)
        assertEquals(1000, Craps.making(against, ann, Move.Take(spot("Don't pass"), rack)).stakes.chips[ann])
    }

    @Test
    fun clearBetsTakesBackAllButTheBetsThatHaveToStay() {
        val cleared = Craps.making(shooting(Bet.pass to 10, Bet.Odds(isDont = false) to 20, Bet.Place(6) to 6, point = 6), ann, clearBets)

        assertEquals(mapOf<Bet, Int>(Bet.pass to 10), cleared.up())
        assertEquals(990, cleared.stakes.chips[ann])
        assertFalse(clearBets in Craps.legalMoves(cleared, ann))
    }

    @Test
    fun theComeOutWaitsForEveryoneToBetOrToSayNo() {
        val start = shooting(players = 2)
        assertEquals(setOf(ann, bob), Craps.waitingOn(start, setOf(ann, bob)))

        val bet = start.betting("Pass line", 1)
        assertFalse(Craps.roll in Craps.legalMoves(bet, ann))

        val ready = Craps.making(bet, bob, Craps.noBet)
        assertTrue(Craps.roll in Craps.legalMoves(ready, ann))
        assertFalse("only the shooter", Craps.roll in Craps.legalMoves(ready, bob))
        assertFalse("not without a line bet", Craps.roll in Craps.legalMoves(Craps.making(start, bob, Craps.noBet).betting("Field", 1), ann))
        assertTrue("at will, with a point on", Craps.roll in Craps.legalMoves(bet.copy(point = 6), ann))
    }

    @Test
    fun theDicePassOnASevenOutAlone() {
        val line = shooting(Bet.pass to 10, players = 2)

        assertEquals(listOf(ann, ann, bob), listOf(line.throwing(3, 4), line.throwing(2, 2).throwing(2, 2), line.throwing(2, 2).throwing(3, 4)).map { it.shooter })
    }

    @Test
    fun aSeatWithNothingToBetIsPassedOver() {
        val broke = shooting(Bet.pass to 10, point = 6, players = 3).run { copy(stakes = stakes.copy(chips = stakes.chips + (bob to 0))) }

        assertEquals(Seat(2), broke.throwing(3, 4).shooter)
        assertFalse(bob in broke.copy(point = null).let { Craps.waitingOn(it, seats(3).toSet()) })
    }

    @Test
    fun aSeatWhoseChipsAreAllInBetsItCanTakeBackStillShoots() {
        val made = shooting(Bet.dontPass to 500, Bet.Place(6) to 500, point = 4).throwing(1, 3)
        assertEquals(0, made.stakes.chips[ann])
        assertNull(Craps.outcome(made))
        assertEquals(setOf(ann), Craps.waitingOn(made, setOf(ann)))

        val back = Craps.making(made, ann, Move.Take(spot("Place 6"), rack))
        assertTrue(Craps.roll in Craps.legalMoves(back.betting("Pass line", 1), ann))
    }

    @Test
    fun aBetMadeBeforeAThrowIsStaleAfterItButNotAfterAnotherSeatsBet() {
        val start = Match.start(Craps, players = 2, low, seed = 1)
        val (shooter, other) = start.state.shooter.let { it to start.seats.single { seat -> seat != it } }
        fun bet(label: String) = Move.Play(rack, listOf(0), spot(label), most = 1)

        val ready = checkNotNull(start.play(other, Craps.noBet, seen = 0)?.play(shooter, bet("Pass line"), seen = 1))
        assertTrue(ready.accepts(other, bet("Pass line"), seen = 1))

        val thrown = checkNotNull(ready.play(shooter, Craps.roll, seen = ready.version)?.onward)
        assertFalse(thrown.accepts(other, bet("Field"), seen = ready.version))
        assertTrue(thrown.accepts(other, bet("Field"), seen = thrown.version))
    }

    @Test
    fun itLastsUntilEveryoneHasCashedOutAndTheMostChipsWin() {
        val start = shooting(players = 2)
        assertFalse("with a bet up", cashOut in Craps.legalMoves(start.betting("Field", 1), ann))

        val left = Craps.making(start, ann, cashOut)
        assertEquals("the dice pass", bob, left.shooter)
        assertEquals(setOf(bob), Craps.waitingOn(left, setOf(ann, bob)))
        assertEquals(listOf<Move>(buyIn), Craps.legalMoves(left, ann))
        assertNull(Craps.outcome(left))
        assertTrue(cashOut in Craps.legalMoves(Craps.making(left, ann, buyIn), ann))

        val richer = left.copy(stakes = left.stakes.copy(chips = mapOf(ann to 1000, bob to 1100)))
        assertEquals(outcomeOf(listOf(setOf(bob), setOf(ann))), Craps.outcome(Craps.making(richer, bob, cashOut)))
    }

    @Test
    fun onceNobodyCanShootEveryBetGoesBackToShootWith() {
        val rules = low.with(buyInOption, 1_000).with(Craps.limits.smallestBetOption, 25)

        fun left(come: Int): CrapsState {
            val last = shooting(Bet.pass to 25, Bet.ComeOn(6, isDont = false) to come, rules = rules)

            return last.copy(stakes = last.stakes.copy(chips = mapOf(ann to 10))).throwing(1, 1)
        }

        val going = left(come = 25)
        assertEquals(35, going.stakes.chips[ann])
        assertNull(Craps.outcome(going))
        assertTrue(Craps.choices(going, ann).any { it.move is Move.Arrange })

        val out = left(come = 10)
        assertEquals(20, out.stakes.chips[ann])
        assertEquals(outcomeOf(listOf(setOf(ann))), Craps.outcome(out))
    }

    @Test
    fun aSeatWithAsMuchUpAsItMayHaveIsNotHandedTheDice() {
        val stakes = shooting(players = 2).stakes.copy(chips = mapOf(ann to 1_000, bob to 6_000_000)).put(bob, Bet.ComeOn(6, isDont = false), 5_000_000)
        val handed = Craps.making(shooting(players = 2).copy(stakes = stakes), ann, cashOut)

        assertEquals(bob, handed.shooter)
        assertEquals("with the bets back", 6_000_000, handed.stakes.chips[bob])
    }

    @Test
    fun noTwoThingsOverlapAndNoneIsOffTheFelt() {
        fun PilePlace.Cell.squares() = (column until column + columns).flatMap { across -> (row until row + rows).map { across to it } }

        for (point in POINTS + null) {
            val covered = (listOf(Felt.diceCell, Felt.rackCell, Felt.puckCell(point)) + Felt.spots(everyBet).map { Felt.cellOf(it, point) }).flatMap { it.squares() }

            assertEquals("$point", covered.distinct().size, covered.size)
            assertTrue(covered.all { (column, row) -> column in 0 until 120 && row in 0 until 155 })
        }
    }
}
