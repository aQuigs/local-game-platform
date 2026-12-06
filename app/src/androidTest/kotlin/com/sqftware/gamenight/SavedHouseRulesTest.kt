package com.sqftware.gamenight

import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.shithead.Shithead
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.Rules
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Against the device's real preferences, since keeping rules between runs is all there is to this. */
@RunWith(AndroidJUnit4::class)
class SavedHouseRulesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private val preferences = context.getSharedPreferences("rules", Context.MODE_PRIVATE)

    @Before
    @After
    fun forget() = preferences.edit { clear() }

    @Test
    fun aGameNeverStartedHasItsDefaults() {
        val rules = SavedHouseRules(context)[War]

        assertEquals(War.stakeOption.default, rules[War.stakeOption])
    }

    @Test
    fun eachGamesRulesAreStillThereTheNextTimeTheAppRuns() {
        SavedHouseRules(context)[War] = Rules.DEFAULT.with(War.stakeOption, 1)
        SavedHouseRules(context)[Shithead] = Rules.DEFAULT.with(Shithead.eightSkips, true).with(Shithead.tenBurns, false)

        val shithead = SavedHouseRules(context)[Shithead]
        assertEquals(1, SavedHouseRules(context)[War][War.stakeOption])
        assertTrue(shithead[Shithead.eightSkips])
        assertFalse(shithead[Shithead.tenBurns])
        assertTrue(shithead[Shithead.twoResets])
    }

    @Test
    fun aChoiceItsGameNoLongerOffersIsTheDefaultAgain() {
        SavedHouseRules(context)[War] = Rules.DEFAULT.with(War.stakeOption, 1)
        preferences.edit { putString(War.stakeOption.key, "9") }

        assertEquals(War.stakeOption.default, SavedHouseRules(context)[War][War.stakeOption])
    }
}
