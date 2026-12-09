package com.sqftware.gamenight

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.cards.CardWire
import com.sqftware.gamenight.device.DeviceNetwork
import com.sqftware.gamenight.device.NsdDirectory
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.transport.lan.LanNeighborhood
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The app as a link opens it, with the table it leads to open on this same device, over its real network. */
@RunWith(AndroidJUnit4::class)
class LinkedActivityTest {
    @get:Rule(order = 0)
    val named = Named("Bea")

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val phone = ApplicationProvider.getApplicationContext<Context>()

    private fun link(to: String) = Intent(Intent.ACTION_VIEW, "gamenight://$to".toUri()).addCategory(Intent.CATEGORY_BROWSABLE).setPackage(phone.packageName)

    @Before
    fun asAPlayerWhoSaidYes() {
        allowTheLocalNetwork()
        allowNotifications()
    }

    @Test
    fun aLinkOpensTheAppInTheTablesLobbyWhereTheNextLinkLeavesIt() = runBlocking {
        val room = Room(War, CardWire, host = "Ann")

        LanNeighborhood(NsdDirectory(phone), DeviceNetwork(phone)).open(MutableStateFlow(Sign("Ann", War.name)), room::serve) { typed ->
            ActivityScenario.launch<MainActivity>(link(typed.first())).use { opened ->
                compose.waitUntil("a seat at Ann's table", 10_000) { compose.shows("Waiting for Ann to deal") }

                phone.startActivity(link("203.0.113.7").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                Thread.sleep(2_000)

                assertEquals("still the one copy of the app", Lifecycle.State.RESUMED, opened.state)
                assertEquals("still at the table", true, compose.shows("Waiting for Ann to deal"))
            }
        }
    }
}
