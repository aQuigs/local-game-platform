package com.sqftware.gamenight.device

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.platform.Stay
import com.sqftware.gamenight.tableNotice
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** On a real device: Android runs the service that keeps the app at a table, and shows its user what the app said. */
@RunWith(AndroidJUnit4::class)
class ServicePresenceTest {
    // Android starts the service only for an app that is on screen
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context get() = compose.activity.applicationContext
    private val presence get() = ServicePresence(context, context::tableNotice)

    /** The service runs either way, but only a player who allowed notifications is shown a notice a test can read. */
    @Before
    fun asAPlayerWhoAllowedNotifications() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()

        instrumentation.uiAutomation.grantRuntimePermission(instrumentation.targetContext.packageName, Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun said(): List<String> = context.getSystemService(NotificationManager::class.java).activeNotifications
        .map { it.notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString() }

    private fun awaitSaid(vararg lines: String) = compose.waitUntil("the device to say ${lines.toList()}, not ${said()}", 5_000) { said() == lines.toList() }

    @Test
    fun theDeviceSaysWhatTheAppIsKeptAtForAsLongAsItIs() = runBlocking {
        presence.during(Stay.Hosting("War")) { awaitSaid("Hosting War") }

        awaitSaid()
    }

    @Test
    fun aTableReachedByTypingWhereItIsIsSaidToBeThere() = runBlocking {
        presence.during(Stay.Visiting(OpenTable("10.0.2.2", sign = null))) { awaitSaid("At the table at 10.0.2.2") }

        awaitSaid()
    }

    @Test
    fun aTableStillClosingDoesNotTakeTheNextTablesNotice() = runBlocking {
        val closed = CompletableDeferred<Unit>()
        // Undispatched, so that this table is the first to be kept
        val closing = launch(start = CoroutineStart.UNDISPATCHED) { presence.during(Stay.Hosting("War")) { closed.await() } }

        presence.during(Stay.Visiting(OpenTable("a", Sign("Ann", "War")))) {
            awaitSaid("At Ann's table")

            closed.complete(Unit)
            closing.join()

            // Had the service been stopped, the device would take a moment to take its notice down
            Thread.sleep(500)
            assertEquals(listOf("At Ann's table"), said())
        }

        awaitSaid()
    }
}
