package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Takings
import com.sqftware.gamenight.table.outcomeOf
import org.junit.Assert.assertEquals
import org.junit.Test

class ScoresTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    @Test
    fun firstPlaceIsAWinAndLastPlaceALossAndAnyBetweenIsNeither() {
        val outcome = outcomeOf(listOf(setOf(b), setOf(a), setOf(c)))

        assertEquals(Tally(played = 1, won = 1), Tally().with(outcome, b))
        assertEquals(Tally(played = 1), Tally().with(outcome, a))
        assertEquals(Tally(played = 4, won = 1, lost = 2), Tally(played = 3, won = 1, lost = 1).with(outcome, c))
    }

    @Test
    fun aSharedPlaceCountsForEachAndNobodyWinsOrLosesAGameAllTied() {
        val shared = outcomeOf(listOf(setOf(a, b), setOf(c)))

        assertEquals(listOf(1, 1, 0), listOf(a, b, c).map { Tally().with(shared, it).won })
        assertEquals(Tally(played = 1), Tally().with(outcomeOf(listOf(setOf(a, b))), a))
    }

    @Test
    fun anOutcomeThatPlacesNobodyIsOnlyAGamePlayed() = assertEquals(Tally(played = 1), Tally().with(outcomeOf(emptyList()), a))

    private val night = Night(
        listOf(
            Played(listOf("Ann", "Bea", "Cy"), outcomeOf(listOf(setOf(b), setOf(c), setOf(a)))),
            // Ann has left, so the others have moved up
            Played(listOf("Bea", "Cy"), outcomeOf(listOf(setOf(a), setOf(b)))),
            Played(listOf("Bea", "Cy", "Dee"), outcomeOf(listOf(setOf(c), setOf(a), setOf(b)))),
        ),
    )

    @Test
    fun theNightIsCountedByNameWithTheMostWinsFirstAndThenTheFewestLosses() {
        assertEquals(
            listOf(
                Standing("Bea", Tally(played = 3, won = 2)),
                Standing("Dee", Tally(played = 1, won = 1)),
                Standing("Ann", Tally(played = 1, lost = 1)),
                Standing("Cy", Tally(played = 3, lost = 2)),
            ),
            night.standings,
        )
    }

    /** What each seat is given where so many share each place. */
    private fun Prize.given(vararg places: Int, partners: Boolean = false): List<Int> {
        val seats = List(places.sum(), ::Seat).iterator()
        val placed = places.map { count -> List(count) { seats.next() }.toSet() }
        val outcome = if (partners) outcomeOf(placed, tied = emptySet()) else outcomeOf(placed)

        return given(Played(List(places.sum()) { "$it" }, outcome), has = List(places.sum()) { 100_000 })
    }

    @Test
    fun placesGivePointsToTheFirstThreeButNeverToTheLast() {
        assertEquals(listOf(5, 3, 1, 0, 0), Prize.PLACES.given(1, 1, 1, 1, 1))
        assertEquals(listOf(5, 3, 0), Prize.PLACES.given(1, 1, 1))
        assertEquals("one side against the other", listOf(5, 5, 0, 0), Prize.PLACES.given(2, 2))
        assertEquals("behind a tie for first", listOf(5, 5, 1, 0), Prize.PLACES.given(2, 1, 1))
        assertEquals("partners fill one place", listOf(5, 5, 3, 3, 0, 0), Prize.PLACES.given(2, 2, 2, partners = true))
        assertEquals("where nobody won", listOf(0, 0, 0), Prize.PLACES.given(3))
    }

    @Test
    fun winsGiveAPointToWhoeverWinsAndNothingElse() {
        assertEquals(listOf(1, 0, 0, 0), Prize.WINS.given(1, 1, 1, 1))
        assertEquals(listOf(1, 1, 0), Prize.WINS.given(2, 1))
        assertEquals(listOf(0, 0), Prize.WINS.given(2))
    }

    /** What Ann, Bea and Cy are given by a game they came in that order in, by what each [has]. */
    private fun money(has: List<Int> = listOf(100_000, 100_000, 100_000), takings: Takings? = null, buyIn: Int? = null) =
        Prize.MONEY.given(Played(listOf("Ann", "Bea", "Cy"), outcomeOf(listOf(setOf(a), setOf(b), setOf(c))), takings, buyIn), has)

    @Test
    fun theWinnersOfAGameForMoneySplitThePot() {
        assertEquals(listOf(60_000, -20_000, -20_000, -20_000), Prize.MONEY.given(1, 1, 1, 1))
        assertEquals("one side against the other", listOf(20_000, 20_000, -20_000, -20_000), Prize.MONEY.given(2, 2))
        assertEquals("where nobody won", listOf(0, 0, 0), Prize.MONEY.given(3))
        assertEquals("alone", listOf(0), Prize.MONEY.given(1))
    }

    @Test
    fun aGameCostsNobodyMoreThanTheyHave() {
        assertEquals(listOf(15_000, -5_000, -10_000), money(has = listOf(0, 5_000, 10_000)))
        assertEquals("by another buy-in", listOf(2_000, -1_000, -1_000), money(buyIn = 1_000))
    }

    @Test
    fun aGameShowPaysItsPrizesAndChipsAreCashedIn() {
        assertEquals(listOf(1_000_000, 32_000, 0), money(takings = Takings(listOf(1_000_000, 32_000, 0))))
        assertEquals("a dollar each", listOf(300, 0, -200), money(takings = Takings(listOf(500, 200, 0), boughtIn = listOf(200, 200, 200))))
        assertEquals("worth more", listOf(10_000, -2_500, -7_500), money(takings = Takings(listOf(40, 10, 0), boughtIn = listOf(20, 15, 15), worth = 500)))
        assertEquals("played before the night was for money", listOf(300, 0, -50), money(has = listOf(50, 50, 50), Takings(listOf(500, 200, 0), boughtIn = listOf(200, 200, 200))))
    }

    @Test
    fun aNightForMoneyStartsEveryoneWithTheSame() {
        val standings = night.copy(goal = Goal(Prize.MONEY)).standings

        assertEquals(listOf("Dee" to 140_000, "Bea" to 140_000, "Cy" to 40_000, "Ann" to 80_000).toMap(), standings.associate { it.player to it.score })
        assertEquals(listOf("Bea", "Dee", "Ann", "Cy"), standings.map { it.player })
    }

    @Test
    fun eachGameCostsTheBuyInItWasPlayedFor() {
        val dear = Night(goal = Goal(Prize.MONEY, buyIn = 50_000)).with(night.games[1])
        val cheap = dear.playedFor(Goal(Prize.MONEY, buyIn = 1_000)).with(night.games[1])

        assertEquals(mapOf("Bea" to 151_000, "Cy" to 49_000), cheap.standings.associate { it.player to it.score })
    }

    @Test
    fun aGameFromBeforeANightWasForMoneyCostsTheFirstBuyInForGood() {
        val first = Night().with(night.games[1]).playedFor(Goal(Prize.MONEY, buyIn = 5_000))
        val later = first.playedFor(Goal(Prize.PLACES)).playedFor(Goal(Prize.MONEY, buyIn = 50_000))

        for (night in listOf(first, later)) assertEquals(mapOf("Bea" to 105_000, "Cy" to 95_000), night.standings.associate { it.player to it.score })
    }

    @Test
    fun aGameForPlacesInBetweenKeepsWhatEveryoneWasToppedUpBy() {
        val money = Goal(Prize.MONEY, buyIn = 100_000)
        val broke = Night(goal = money).with(night.games[1]).toppedUp(50_000).with(night.games[1])
        val between = broke.goal?.copy(prize = Prize.PLACES, target = 20)?.let(broke::playedFor)?.with(night.games[1])

        assertEquals("a target in points stays", 20, between?.toppedUp(10_000)?.goal?.target)
        assertEquals(mapOf("Bea" to 300_000, "Cy" to 0), broke.goal?.let { between?.playedFor(it) }?.standings?.associate { it.player to it.score })
    }

    @Test
    fun aTopUpGoesToEveryoneAndTowardNoTarget() {
        val before = Night(goal = Goal(Prize.MONEY, target = 120_000, buyIn = 100_000)).with(night.games[1].copy(takings = Takings(listOf(19_000, 0))))
        val broke = before.with(night.games[1].copy(players = listOf("Dee", "Cy")))
        val after = broke.toppedUp(20_000)

        assertEquals(listOf(200_000, 119_000, 0), broke.standings.map { it.score })
        assertEquals(listOf(220_000, 139_000, 20_000), after.standings.map { it.score })
        assertEquals("someone who comes later too", listOf(20_000, 120_000), after.purses(listOf("Cy", "Eve")))
        assertEquals("not by the top up alone", null, before.toppedUp(20_000).run { goal?.winner(standings) })
        assertEquals("the next night starts over", Night(goal = before.goal), after.unlessWon())
    }

    @Test
    fun whoeverWasBrokeLosesOnlyWhatTheyWereGivenSince() {
        val lost = night.games[1].copy(players = listOf("Ann", "Cy"))
        val night = (1..6).fold(Night(goal = Goal(Prize.MONEY))) { night, _ -> night.with(lost) }

        assertEquals(mapOf("Ann" to 200_000, "Cy" to 0), night.standings.associate { it.player to it.score })
        assertEquals(mapOf("Ann" to 220_000, "Cy" to 0), night.toppedUp(10_000).with(lost).standings.associate { it.player to it.score })
    }

    @Test
    fun whatANightIsPlayedForCountsTheGamesBeforeItToo() {
        fun scores(prize: Prize) = night.copy(goal = Goal(prize)).standings.map { Triple(it.player, it.score, it.gained) }

        assertEquals(listOf(Triple("Bea", 13, 3), Triple("Dee", 5, 5), Triple("Cy", 3, 0), Triple("Ann", 0, 0)), scores(Prize.PLACES))
        assertEquals(listOf(Triple("Bea", 2, 0), Triple("Dee", 1, 1), Triple("Ann", 0, 0), Triple("Cy", 0, 0)), scores(Prize.WINS))
    }

    @Test
    fun aNightIsWonByWhoeverIsAheadOnceTheTargetIsReached() {
        fun winner(target: Int?, vararg scores: Int) = Goal(target = target).winner(scores.mapIndexed { index, score -> Standing("$index", Tally(), score) })

        assertEquals("0", winner(20, 21, 20, 3))
        assertEquals("short of it", null, winner(20, 19, 3))
        assertEquals("who tie play on", null, winner(20, 20, 20, 3))
        assertEquals("all night", null, winner(null, 100, 3))
    }

    @Test
    fun aNightThatIsWonIsFollowedByAnotherForTheSame() {
        val goal = Goal(Prize.WINS, target = 2)

        assertEquals(Night(goal = goal), night.copy(goal = goal).unlessWon())
        assertEquals(night.copy(goal = Goal(Prize.WINS, target = 3)), night.copy(goal = Goal(Prize.WINS, target = 3)).unlessWon())
    }
}
