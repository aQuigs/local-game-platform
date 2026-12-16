package com.sqftware.gamenight.table

import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StatsTest {
    private val ann = Seat(0)
    private val bea = Seat(1)

    /** A game of [stats] in which each in turn takes as many as listed, of as many as there are in all. */
    private fun played(vararg takes: Int, stats: Stats<Countdown.State> = Countdown.stats): Match<Countdown.State> {
        val game = object : Game<Countdown.State> by Countdown {
            override val stats = stats

            override fun start(players: Int, rules: Rules, seed: Long) = Countdown.State(takes.sum(), ann, players)
        }

        return takes.fold(Match.start(game, players = 2, Rules.DEFAULT, seed = 0)) { match, count -> checkNotNull(match.play(match.able.single(), taking(count), match.version)) }
    }

    @Test
    fun aNumberIsJoinedFromWhatEachChangeComesTo() {
        val taken: Change<Countdown.State>.(Seat) -> Int? = { if (seat == it) before.left - after.left else null }
        val stats = Stats(
            sum("Taken") { taken(it) ?: 0 },
            count("Twos") { taken(it) == 2 },
            most("Most at once", of = taken),
            fewest("Fewest at once", of = taken),
            mostInARow("Twos in a row") { taken(it)?.let { count -> count == 2 } },
            atTheEnd("Won") { if (winner == it) 1 else 0 },
            most("Never") { null },
            most("Nothing") { 0 },
        )
        val results = checkNotNull(played(2, 1, 2, 1, 1, stats = stats).results())

        assertEquals(listOf(5, 2), results.line("Taken"))
        assertEquals(listOf(2, 0), results.line("Twos"))
        assertEquals(listOf(2, 1), results.line("Most at once"))
        assertEquals(listOf(1, 1), results.line("Fewest at once"))
        assertEquals(listOf(2, 0), results.line("Twos in a row"))
        assertEquals(listOf(1, 0), results.line("Won"))
        assertEquals("nothing to tell", emptyList<ResultLine>(), results.lines.filter { it.label in setOf("Never", "Nothing") })
    }

    @Test
    fun turnsAreCountedAndTimed() {
        val results = checkNotNull(played(1, 1, 1).results(lasted = listOf(2.seconds, 5.seconds, 4.seconds)))

        assertEquals(listOf(2, 1), results.line("Turns"))
        assertEquals(ResultLine("Time taken", listOf(6, 5), Measure.SECONDS), results.lines.last())
        assertEquals(11, results.seconds)
        assertEquals(listOf("3 turns"), results.totals.map { "$it" })
    }

    @Test
    fun withoutTimesNoneAreTold() = assertEquals(listOf("Turns", "Taken"), played(1, 1, 1).results()?.lines?.map { it.label })

    @Test
    fun turnsAreOnlyCountedTogetherWhereEveryoneHadAsMany() {
        val results = checkNotNull(played(1, 1).results())

        assertNull(results.line("Turns"))
        assertEquals(listOf("2 turns"), results.totals.map { "$it" })
    }

    @Test
    fun pointsAreShownAsEachRoundEnded() {
        val rounds = Rounds<Countdown.State>("pair", label = "Left", points = { mapOf(setOf(ann, bea) to it.left) }) { after.left % 2 == 0 }
        val results = checkNotNull(played(1, 1, 2, stats = Stats(rounds = rounds)).results())

        assertEquals(Chart("Left", rounds = 2, listOf(Course(setOf(ann, bea), listOf(4, 2, 0)))), results.chart)
        assertEquals(listOf("2 pairs"), results.totals.map { "$it" })
        assertEquals("counted in rounds, not turns", emptyList<ResultLine>(), results.lines)
    }

    @Test
    fun theChartGoesOnToTheEndOfAGameThatIsOverWithinARound() {
        val rounds = Rounds<Countdown.State>("pair", points = { mapOf(setOf(ann) to it.left) }) { after.left % 2 == 0 && after.left > 0 }
        val results = checkNotNull(played(2, 2, 2, stats = Stats(rounds = rounds)).results())

        assertEquals(listOf(6, 4, 2, 0), results.chart?.courses?.single()?.points)
        assertEquals(listOf("2 pairs"), results.totals.map { "$it" })
    }

    @Test
    fun aLongGameShowsOnlySoManyRoundsFromTheFirstToTheLast() {
        val rounds = Rounds<Countdown.State>("turn", points = { mapOf(setOf(ann) to it.left) }) { true }
        val chart = checkNotNull(played(*IntArray(200) { 1 }, stats = Stats(rounds = rounds)).results()?.chart)

        assertEquals(Chart.MOST + 1, chart.courses.single().points.size)
        assertEquals(listOf(0, 100, 200), listOf(0, 30, Chart.MOST).map(chart::roundAt))
        assertEquals(listOf(200, 100, 0), listOf(0, 30, Chart.MOST).map(chart.courses.single().points::get))
    }

    @Test
    fun aRaceIsShownByTheSecondFromWhenItWasOn() {
        val match = played(1, 1, 1, 1, stats = Stats(race = Race("Left", points = { mapOf(setOf(ann, bea) to it.left) }) { it.left < 4 }))

        assertEquals(Chart("Left", rounds = 5, listOf(Course(setOf(ann, bea), listOf(3, 3, 2, 2, 2, 0))), isTimed = true), match.results(lasted = listOf(30.seconds, 2.seconds, 2.5.seconds, 1.seconds))?.chart)
        assertNull("nothing was timed", match.results()?.chart)
    }

    @Test
    fun nothingIsToldBeforeTheEndNorOfAGameWithoutAny() {
        assertNull(Match.start(Countdown, players = 2, Rules.DEFAULT, seed = 0).results())
        assertNull(played(1, 1, stats = Stats.none()).results())
    }
}
