package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Chart
import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Course
import com.sqftware.gamenight.table.ResultLine
import com.sqftware.gamenight.table.Results
import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShownResultsTest {
    private val chart = Chart("The pot, and what the Mole has", rounds = 1, listOf(Course(setOf(Seat(0)), listOf(0, 3)), Course(setOf(Seat(1)), listOf(0, 5))))
    private val results = Results(listOf(Count(1, "hand", "hands")), seconds = 90, listOf(ResultLine("Hands won", listOf(1, null))), chart)

    @Test
    fun whatAHostTellsIsShownAsItIs() = assertEquals(results, results.shown())

    @Test
    fun noHostCanTellMoreThanAScreenCanShow() {
        val shown = results.copy(seconds = Long.MAX_VALUE, lines = List(1_000) { ResultLine("x\n".repeat(1_000), listOf(it)) }).shown()

        assertEquals(30, shown.lines.size)
        assertEquals(listOf("x".repeat(1_000).shown(Results.LONGEST_LABEL)), shown.lines.map { it.label }.distinct())
        assertEquals(7 * 24 * 3600L, shown.seconds)
    }

    @Test
    fun aChartThatCannotBeDrawnIsLeftOut() {
        val short = Course(setOf(Seat(0)), listOf(0))

        for (bad in listOf(chart.copy(courses = emptyList()), chart.copy(courses = chart.courses + short), chart.copy(courses = listOf(short)), chart.copy(courses = List(1_000) { chart.courses[0] }))) {
            assertNull(results.copy(chart = bad).shown().chart)
        }
    }
}
