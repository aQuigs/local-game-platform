package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Countdown
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchTest {
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aSearchThatFailsHasFoundNothingAndLooksAgainAfterAPause() = runTest {
        val table = OpenTable("a", Sign("Ann", "Countdown"))
        var looks = 0
        val failsOnce = object : Neighborhood by TestNeighborhood() {
            override val tables = flow {
                if (looks++ == 0) throw IOException("nothing to look on yet")

                emit(listOf(table))
            }
        }

        assertEquals(listOf(emptyList(), listOf(table)), failsOnce.search().toList())
        assertEquals(3_000, currentTime)
    }
}
