package com.sqftware.gamenight.table

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TeamsTest {
    private val pairs = teamsAcross(2, each = 2)
    private val crews = Teams(listOf("Red", "Blue"), most = 4)

    @Test
    fun aTeamIsOverfullOnceMorePickItThanMayBeOnIt() {
        assertNull(pairs.overfull(listOf(0, 1, 0, null)))
        assertEquals("Team 2", pairs.overfull(listOf(1, 1, null, 1)))
    }

    @Test
    fun whoeverNoTeamHasAPlaceForIsLeftOver() = assertEquals(listOf(0, 0, 1, 3), listOf(3, 4, 5, 7).map(pairs::leftOver))

    @Test
    fun whoeverPicksNoTeamGoesWhereTheFewestAre() {
        for (seed in 1..20) {
            assertEquals(listOf(0, 1, 0, 1), pairs.drawn(listOf(0, null, 0, null), Random(seed)))
            assertEquals(listOf(1, 1, 1, 1, 0, 0), crews.drawn(listOf(1, 1, 1, 1, null, null), Random(seed)))
            assertEquals(listOf(3, 3), crews.drawn(List(6) { null }, Random(seed)).run { listOf(count { it == 0 }, count { it == 1 }) })
        }
    }

    @Test
    fun aDrawPutsAnyTwoTogether() {
        val partners = (1..50).map { seed -> pairs.drawn(List(4) { null }, Random(seed)).run { (1..3).single { this[it] == first() } } }

        assertEquals(setOf(1, 2, 3), partners.toSet())
    }

    @Test
    fun teammatesSitAcrossFromEachOtherAndTheFirstStaysPut() {
        assertEquals(listOf(0, 2, 1, 3), pairs.seated(listOf(0, 0, 1, 1)))
        assertEquals(listOf(0, 1, 3, 2), pairs.seated(listOf(1, 0, 0, 1)))
        assertEquals("three teams", listOf(0, 1, 4, 3, 2, 5), teamsAcross(3, each = 2).seated(listOf(2, 0, 0, 2, 1, 1)))
    }

    @Test
    fun teamsOfWhichOneIsLargerAlternateForAsLongAsTheyCan() {
        val drawn = listOf(0, 0, 1, 1, 1)

        assertEquals(listOf(0, 1, 0, 1, 1), Teams(listOf("Blue", "Green"), most = 3, across = true).seated(drawn).map(drawn::get))
    }

    @Test
    fun whereTeammatesNeedNotSitAcrossEveryoneStaysPut() = assertEquals((0..3).toList(), crews.seated(listOf(0, 0, 1, 1)))
}
