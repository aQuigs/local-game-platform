package com.sqftware.gamenight.platform

import org.junit.Assert.assertEquals
import org.junit.Test

class ShownOnceTest {
    @Test
    fun eachIsFirstOnlyOnceEvenTheNextTimeTheAppRuns() {
        val store = TestStore()
        val shown = ShownOnce(store)

        assertEquals(listOf(true, false, true), listOf(shown.first("tip"), shown.first("tip"), shown.first("goal.War")))
        assertEquals(false, ShownOnce(store).first("goal.War"))
    }

    @Test
    fun nothingIsFirstWhereNothingIsKept() = assertEquals(false, ShownOnce().first("tip"))
}
