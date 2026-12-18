package com.sqftware.gamenight

import com.sqftware.gamenight.platform.TestUpdates
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateOfferTest {
    @Test
    fun tablesWaitEachTimeTheStoreIsAskedButNotForLong() = runTest {
        val updates = TestUpdates()
        val model = testModel(updates = updates)
        model.lookForUpdate()
        assertEquals(false, model.offersUpdate)

        updates.answers = false
        launch { model.lookForUpdate() }
        runCurrent()
        assertNull(model.offersUpdate)

        advanceUntilIdle()
        assertEquals(false, model.offersUpdate)
    }
}
