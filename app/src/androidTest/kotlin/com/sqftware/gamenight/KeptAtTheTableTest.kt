package com.sqftware.gamenight

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.platform.Sign
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The app asks to be kept at a table for exactly as long as it is at one, whichever way it leaves, and a host whose app
 * is put away still tells its guests the table has ended.
 */
@RunWith(AndroidJUnit4::class)
class KeptAtTheTableTest : PhonesNearby() {
    @get:Rule
    override val compose = createAndroidComposeRule<ComponentActivity>()

    // What the phone under test asks for. Every other phone has a presence of its own.
    private val kept = TestPresence()
    private val apps = ViewModelStore()

    /** A phone whose app is held as Android holds it, so that it can be put away as Android puts it away. */
    private fun phoneWithAnApp(name: String): GameNightModel =
        ViewModelProvider(apps, viewModelFactory { initializer { phone(name, kept) } })[GameNightModel::class.java]

    /** As when its player swipes the app off the list of recent apps. */
    private fun putTheAppAway() = compose.runOnUiThread { apps.clear() }

    private fun awaitKeptAt(vararg stays: Stay) = await("the app to be kept at ${stays.toList()}, not ${kept.stays}") { kept.stays == stays.toList() }

    private fun GameNightModel.awaitParted(why: Parting) {
        await("$name to part from the table") { visit().parted != null }
        assertEquals(why, visit().parted)
    }

    @Test
    fun aHostIsKeptAtItsTableUntilItClosesIt() {
        val ann = phone("Ann", kept)

        ann.hostsWar()
        awaitKeptAt(Stay.Hosting("War"))

        ann.does { home() }
        awaitKeptAt()
    }

    @Test
    fun aHostWhoseTableCouldNotBeOpenedIsKeptAtNothing() {
        val ann = phone("Ann", kept)
        neighborhood.cannotOpen = true

        ann.hostsWar()
        await("the table to fail to open") { (ann.screen as? Screen.Setup)?.unopened == true }

        awaitKeptAt()
    }

    @Test
    fun aHostWhoseAppIsPutAwayTellsItsGuestsTheTableHasEnded() {
        val ann = phoneWithAnApp("Ann")
        val bea = phone("Bea")
        ann.hostsWar()
        bea.joins()
        awaitKeptAt(Stay.Hosting("War"))

        putTheAppAway()

        bea.awaitParted(Parting.ENDED)
        awaitKeptAt()
    }

    @Test
    fun aGuestIsKeptAtTheTableItVisitsUntilItLeaves() {
        val bea = phone("Bea", kept)
        phone("Ann").hostsWar()

        bea.joins()
        awaitKeptAt(Stay.Visiting(Sign("Ann", "War")))

        bea.does { home() }
        awaitKeptAt()
    }

    @Test
    fun aGuestWhoIsTurnedAwayIsKeptAtNothing() {
        val ann = phone("Ann")
        val bea = phone("Bea", kept)
        ann.hostsWar()
        phone("Cy").joins()
        ann.deals()
        val table = theTable()

        bea.does { visit(table) }

        bea.awaitParted(Parting.UNDER_WAY)
        awaitKeptAt()
    }

    @Test
    fun aGuestIsKeptAtTheTableWhileItIsReconnectingAndNoLongerOnceItHasGivenUp() {
        val bea = phone("Bea", kept, patience = 3.seconds)
        phone("Ann").hostsWar()
        bea.joins()

        goOutOfRange()
        await("Bea to be reconnecting") { bea.visit().returning }
        awaitKeptAt(Stay.Visiting(Sign("Ann", "War")))

        bea.awaitParted(Parting.LOST)
        awaitKeptAt()
    }

    @Test
    fun aGuestWhoseAppIsPutAwayIsNoLongerKeptAtTheTable() {
        val bea = phoneWithAnApp("Bea")
        phone("Ann").hostsWar()
        bea.joins()
        awaitKeptAt(Stay.Visiting(Sign("Ann", "War")))

        putTheAppAway()

        awaitKeptAt()
    }
}
