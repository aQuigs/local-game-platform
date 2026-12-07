package com.sqftware.gamenight

import android.content.Context
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Against the device's real preferences, since keeping a name between runs is all there is to this. */
@RunWith(AndroidJUnit4::class)
class SavedPlayerNameTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before
    @After
    fun forget() {
        SavedPlayerName(context).name = ""
    }

    @Test
    fun aPlayerWhoHasChosenNoNameGoesByThePhonesModel() {
        assertEquals(Build.MODEL, SavedPlayerName(context).name)
        assertFalse(SavedPlayerName(context).isChosen)
    }

    @Test
    fun aChosenNameIsStillThereTheNextTimeTheAppRuns() {
        SavedPlayerName(context).name = "  Ann  "

        assertEquals("Ann", SavedPlayerName(context).name)
        assertTrue(SavedPlayerName(context).isChosen)
    }

    @Test
    fun clearingTheNameGoesBackToThePhonesModel() {
        SavedPlayerName(context).name = "Ann"

        SavedPlayerName(context).name = "   "

        assertEquals(Build.MODEL, SavedPlayerName(context).name)
        assertFalse(SavedPlayerName(context).isChosen)
    }
}
