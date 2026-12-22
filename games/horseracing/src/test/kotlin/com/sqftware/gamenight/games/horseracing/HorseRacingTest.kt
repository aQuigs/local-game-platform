package com.sqftware.gamenight.games.horseracing

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.HorseRace
import com.sqftware.gamenight.table.HorseRace.Companion.LANES
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.cashOut
import com.sqftware.gamenight.table.goingHome
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.lowStakes
import com.sqftware.gamenight.table.mostlyStaying
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.rack
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HorseRacingTest : GameContract<HorseRacingState>(HorseRacing) {
    private val low = HorseRacing.limits.lowStakes
    // Every seat may bet on any of some 29 places before every race, which makes for long games
    override val seeds = 1L..2L

    override fun choose(snapshot: Snapshot, random: Random): Move {
        snapshot.goingHome(random)?.let { return it }

        val move = snapshot.mostlyStaying(random)

        return HorseRacing.startRace.takeIf { it in snapshot.moves && random.nextInt(4) == 0 } ?: (move as? Move.Arrange)?.plays?.random(random) ?: move
    }

    private val ann = Seat(0)
    private val bob = Seat(1)

    private fun game(players: Int = 1) = HorseRacing.start(players, low, seed = 1)

    private fun HorseRacingState.moves(seat: Seat = ann) = HorseRacing.legalMoves(this, seat)

    /** With these picked, one after the other. */
    private fun HorseRacingState.picking(vararg horses: Int, seat: Seat = ann) = horses.fold(this) { state, horse ->
        HorseRacing.play(state, seat, Move.Play(Board.number(horse, seat), listOf(0), Board.pick(state.picks.getValue(seat).indexOf(null), seat), most = 1))
    }

    private fun HorseRacingState.unpicking(at: Int) = HorseRacing.play(this, ann, Move.Play(Board.pick(at, ann), listOf(0), Board.number(checkNotNull(picks.getValue(ann)[at]), ann)))

    /** With the smallest chip on this bet. */
    private fun HorseRacingState.betting(kind: Kind, horse: Int? = null, seat: Seat = ann) = HorseRacing.play(this, seat, Move.Play(rack, listOf(stakes.worths.indexOf(5)), Board.spot(kind, horse), most = 1))

    /** Once it is settled with the horses in this order, whatever they ran. */
    private fun HorseRacingState.coming(vararg first: Int): HorseRacingState {
        val running = HorseRacing.play(this, ann, HorseRacing.startRace)
        val order = first.toList() + (field.horses.indices - first.toSet())
        val ways = checkNotNull(running.last).ways.mapIndexed { horse, way -> way.dropLast(1) + 50 * order.indexOf(horse) }

        return checkNotNull(HorseRacing.onward(running.copy(last = running.last?.copy(ways = ways))))
    }

    private val HorseRacingState.gained get() = stakes.gained(ann)

    @Test
    fun aBetWinsAsItsHorsesComeIn() {
        val picked = game().picking(3, 5, 1, 7)
        val wins = mapOf(
            Kind.WIN to listOf(true, false, false, false),
            Kind.PLACE to listOf(true, true, false, false),
            Kind.SHOW to listOf(true, true, true, false),
            Kind.QUINELLA to listOf(true, true, false, false),
            Kind.EXACTA to listOf(true, false, false, false),
            Kind.TRIO to listOf(true, true, true, false),
            Kind.TRIFECTA to listOf(true, false, false, false),
            Kind.SUPERFECTA to listOf(true, false, false, false),
        )
        val orders = listOf(intArrayOf(3, 5, 1, 7), intArrayOf(5, 3, 1, 7), intArrayOf(5, 1, 3, 7), intArrayOf(5, 1, 7, 3))

        for ((kind, each) in wins) {
            val bet = picked.betting(kind, horse = 3.takeIf { kind.isStraight })
            val won = 5 * picked.field.odds(Bet(kind, listOf(3, 5, 1, 7).take(kind.picks))).ratio

            for ((order, isWon) in orders.zip(each)) assertEquals("$kind, ${order.toList()}", if (isWon) won.toInt() else -5, bet.coming(*order).gained)
        }
    }

    @Test
    fun theHouseKeepsALittleOfEveryBetAndNoLikelierOnePaysMore() {
        for (seed in 0L until 300) {
            val field = Field.drawn("", List(LANES) { "$it" }, Random(seed))
            val picks = List(LANES) { it }.shuffled(Random(seed)).take(4)
            val bets = (straightBets + Kind.exotic.map { Bet(it, picks.take(it.picks)) }).sortedBy(field::chance)

            for (bet in bets) assertTrue("$bet at ${field.odds(bet)}", field.chance(bet) * (1 + field.odds(bet).ratio) in 0.6..0.9501)
            bets.zipWithNext { less, more -> assertTrue("$less, $more", field.odds(less).ratio >= field.odds(more).ratio) }
        }
    }

    @Test
    fun horsesComeInAsOftenAsTheirOddsHaveIt() {
        val field = game().field
        val orders = List(20_000) { field.run(1, Random(it)).order }

        for (bet in straightBets) assertEquals("$bet", field.chance(bet), orders.count(bet::wins) / 20_000.0, 0.015)
    }

    @Test
    fun oddsAreRoundNumbers() {
        assertEquals(listOf("1-5", "1-1", "5-2", "9-2", "8-1", "89-1", "890-1", "89K-1"), listOf(0.75, 0.45, 0.25, 0.16, 0.1, 0.01, 0.001, 0.00001).map { "${Odds.at(it)}" })
        assertEquals(17, Odds(7, 2).won(5))
        assertEquals(100_000_000, Odds(89_000).won(5_000_000))
    }

    @Test
    fun aRaceIsRunAsItsOrderHasItAndIsNotToldBefore() {
        for (seed in 0L until 200) {
            val race = Field.drawn("", List(LANES) { "Horse $it" }, Random(seed)).run(1, Random(seed))
            val atTheWire = race.lengths(HorseRace.WIRE.toFloat())
            val winner = race.horses[race.order.first()]

            assertEquals(race.order, race.horses.indices.sortedByDescending(atTheWire::get))
            assertEquals(HorseRace.LENGTHS.toFloat(), atTheWire[race.order.first()], 0.02f)
            assertTrue(race.calls.zipWithNext().all { (one, next) -> one.at + 1_000 < next.at } || race.isPhoto)
            assertTrue(race.calls.last().run { winner in words && at in HorseRace.WIRE + 100..HorseRace.MILLIS - 1_500 })
            val (first, second) = race.order.map(atTheWire::get)
            assertTrue("as the screen has it", race.calls.last().words.let { "wins" in it || "by a ${HorseRace.margin(first - second)}!" in it })
            assertTrue("$race", race.calls.dropLast(1).none { "wins" in it.words || " by a " in it.words })
            // Nobody jumps, and nobody runs backward
            race.horses.indices.forEach { horse -> (0..HorseRace.MILLIS step 50).map { race.lengths(it.toFloat())[horse] }.zipWithNext { from, to -> assertTrue("$from to $to", to - from in -0.01f..0.75f) } }
        }
    }

    @Test
    fun aHorseTakesItsTimeToMoveUpOrFallBack() {
        for (seed in 0L until 200) {
            // Once it is up to its pace
            val ways = game().field.run(1, Random(seed)).ways.map { it.drop(2) }
            val gains = ways.map { way -> way.zipWithNext { from, to -> from - to } }

            for (each in gains) {
                assertTrue("$each", each.all { abs(it) < 160 } && each.zipWithNext().all { (one, next) -> abs(next - one) < 110 })
                assertTrue("$each", each.zipWithNext().count { (one, next) -> one * next < 0 } <= 9)
            }
        }
    }

    @Test
    fun theLastOfTheRaceIsSlowedDown() {
        val race = game().run { field.run(1, Random(0)) }

        assertEquals(0f, race.ranFor(HorseRace.GATE.toFloat()))
        assertEquals(HorseRace.SLOWED * 100, race.ranFor(HorseRace.WIRE.toFloat()) - race.ranFor(HorseRace.WIRE - 100f), 0.5f)
        assertTrue(abs(race.ranFor(HorseRace.SLOWS + 1f) - race.ranFor(HorseRace.SLOWS - 1f) - 2) < 0.1f)
    }

    @Test
    fun aPickGoesToTheNextFreePlaceAndTakesItsBetsAlongAsItComesBack() {
        val bets = game().picking(3, 5, 1).betting(Kind.QUINELLA).betting(Kind.EXACTA).betting(Kind.TRIO).betting(Kind.WIN, 1)
        assertEquals(setOf(Kind.WIN, Kind.QUINELLA, Kind.EXACTA, Kind.TRIO), bets.stakes.on(ann).keys.map { it.kind }.toSet())
        assertFalse("four are not picked", bets.moves().filterIsInstance<Move.Arrange>().any { Board.spot(Kind.SUPERFECTA) in it.to })

        val less = bets.unpicking(2)
        assertEquals(listOf(3, 5, null, null), less.picks[ann])
        assertEquals(setOf(Kind.WIN, Kind.QUINELLA, Kind.EXACTA), less.stakes.on(ann).keys.map { it.kind }.toSet())
        assertEquals(bets.stakes.worth(ann), less.stakes.worth(ann))

        val none = bets.unpicking(0)
        assertEquals(setOf(Kind.WIN), none.stakes.on(ann).keys.map { it.kind }.toSet())
        assertEquals(listOf(6, 5, 1, null), none.picking(6).picks[ann])
    }

    @Test
    fun theHorsesRunOnceEveryoneIsDone() {
        val one = HorseRacing.play(game(players = 2).betting(Kind.WIN, 0), ann, HorseRacing.startRace)

        assertEquals(Stage.BETTING, one.stage)
        assertEquals(setOf(bob), HorseRacing.waitingOn(one, setOf(ann, bob)))
        assertEquals("though Bob bets nothing", Stage.RUNNING, HorseRacing.play(one, bob, HorseRacing.startRace).stage)
    }

    @Test
    fun whoeverLosesABetWithAPickIsWaitedOnAgain() {
        val done = HorseRacing.play(game(players = 2).picking(3, 5).betting(Kind.EXACTA), ann, HorseRacing.startRace)
        assertEquals(setOf(bob), done.stakes.awaited)

        assertEquals(setOf(ann, bob), done.unpicking(1).stakes.awaited)
        assertEquals("but not for a pick alone", setOf(bob), done.picking(1).unpicking(2).stakes.awaited)
    }

    @Test
    fun aRaceCutShortIsNotRunAgain() {
        val running = HorseRacing.play(game().betting(Kind.WIN, 0), ann, HorseRacing.startRace)

        assertEquals(HorseRacing.onward(running), HorseRacing.resumed(running))
        assertEquals(game(), HorseRacing.resumed(game()))
    }

    @Test
    fun whatWonIsMarkedUntilOtherHorsesTakeTheirPlaces() {
        fun HorseRacingState.marked() = HorseRacing.view(this, ann).piles.filter { it.glow.isNotEmpty() }.map { it.id }.toSet()

        val bets = game().picking(3, 1).betting(Kind.QUINELLA)
        assertEquals(emptySet<Any>(), HorseRacing.play(bets, ann, HorseRacing.startRace).marked())

        val ran = bets.coming(3, 5, 1)
        assertEquals(setOf(Board.pick(0, ann)) + mapOf(3 to Kind.straight, 5 to listOf(Kind.PLACE, Kind.SHOW), 1 to listOf(Kind.SHOW)).flatMap { (horse, kinds) -> kinds.map { Board.spot(it, horse) } }, ran.marked())

        val next = checkNotNull(HorseRacing.onward(ran))
        assertEquals(emptySet<Any>(), next.marked())
        assertEquals(List(4) { null }, next.picks[ann])
        assertEquals(emptyList<String>(), next.field.horses.filter { it in ran.field.horses })
        assertEquals("told until the next race", -5, next.gained)
        assertEquals(listOf(3, 5, 1), (HorseRacing.view(next, ann).pile(Board.screen)?.pieces?.single() as HorseRace).order.take(3))
    }

    @Test
    fun aRaceStaysTheSameOnItsScreenUntilTheNext() {
        fun HorseRacingState.shown() = HorseRacing.view(this, ann).pile(Board.screen)?.run { pieces.single() to rolls }

        val running = HorseRacing.play(game().picking(3, 1).betting(Kind.QUINELLA).betting(Kind.WIN, 6), ann, HorseRacing.startRace)
        val ran = checkNotNull(HorseRacing.onward(running))

        assertEquals(setOf(1, 3, 6), (running.shown()?.first as HorseRace).backed)
        assertEquals(running.shown(), ran.shown())
        assertEquals(running.shown(), HorseRacing.onward(ran)?.shown())
    }

    @Test
    fun aLongShotIsCheeredFor() {
        fun sound(kind: Kind, vararg first: Int) = game().picking(*first).betting(kind, first[0].takeIf { kind.isStraight }).coming(*first).let { HorseRacing.view(it, ann).notice?.sound }

        assertEquals(Sound.CHEER, sound(Kind.TRIFECTA, 1, 2, 3))
        assertNull(sound(Kind.SHOW, game().field.run { weights.indexOf(weights.max()) }, 7))
    }

    @Test
    fun itLastsUntilEverySeatHasCashedOut() {
        val left = HorseRacing.play(game(players = 2), ann, cashOut)
        assertEquals(setOf(bob), HorseRacing.waitingOn(left, setOf(ann, bob)))
        assertEquals("only to buy back in", 1, left.moves().size)
        assertNull(HorseRacing.outcome(left))
        assertNotNull(HorseRacing.outcome(HorseRacing.play(left, bob, cashOut)))

        val broke = game().run { copy(stakes = stakes.copy(chips = mapOf(ann to 5))) }.betting(Kind.WIN, 0).coming(1)
        assertNotNull(HorseRacing.outcome(broke))
        assertNull(HorseRacing.onward(broke))
    }

    @Test
    fun noHorseRunsAgainUntilAllHaveAndADeviceRemembersThem() {
        val first = game()
        val drew = HorseRacing.drew(first)
        val second = HorseRacing.start(1, low, seed = 2, had = drew)

        assertEquals(first.horses.size, first.horses.distinct().size)
        assertTrue("${first.horses.size} are few", first.horses.size > 700)
        assertEquals(emptyList<String>(), second.horses.take(first.horses.size - 80).filter { it in drew })
        assertEquals(emptyList<String>(), first.horses.filter { it.length > 18 || it != it.trim() || it.isEmpty() })
        assertEquals(emptyList<String>(), first.titles.filter { it.length > 26 || !it.startsWith("The ") })
    }

    @Test
    fun placesToBetDoNotOverlap() {
        val cells = HorseRacing.view(game(), ann).piles.filter { it.isToBetOn || it.playsAtTouch || it.id == rack }.map { it.place as PilePlace.Cell }
        val covered = cells.flatMap { cell -> (cell.column until cell.column + cell.columns).flatMap { across -> (cell.row until cell.row + cell.rows).map { across to it } } }

        assertEquals(covered.size, covered.distinct().size)
        assertTrue(covered.all { (column, row) -> column in 0 until PrintedBoard.HORSE_RACING.columns && row in 0 until PrintedBoard.HORSE_RACING.rows })
    }
}
