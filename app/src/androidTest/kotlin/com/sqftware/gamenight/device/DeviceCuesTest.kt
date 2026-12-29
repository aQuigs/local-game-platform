package com.sqftware.gamenight.device

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.allowNotifications
import com.sqftware.gamenight.notices
import com.sqftware.gamenight.platform.Cues
import com.sqftware.gamenight.turnNotice
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** On a real device: Android shows a player the call to their turn only while the app is out of sight. */
@RunWith(AndroidJUnit4::class)
class DeviceCuesTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context by lazy { compose.activity.applicationContext }
    private lateinit var cues: DeviceCues

    @Before
    fun asAPlayerWhoSaidYes() {
        allowNotifications()
        compose.runOnUiThread { cues = DeviceCues(compose.activity.window.decorView, context::turnNotice) }
    }

    @After
    fun close() = compose.runOnUiThread { cues.close() }

    private fun said() = context.notices()

    private fun does(act: Cues.() -> Unit) = compose.runOnUiThread { cues.act() }

    @Test
    fun aPlayerIsCalledBackOnlyWhileTheAppIsOutOfSight() {
        compose.waitForIdle()
        does { call(isLoud = true) }
        // Had it been posted, the device would take a moment to show it
        Thread.sleep(500)
        assertEquals("in sight", emptyList<String>(), said())

        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        does { call(isLoud = true) }
        compose.waitUntil("the call", 5_000) { said() == listOf("Your turn") }

        does { callOff() }
        compose.waitUntil("the call taken down", 5_000) { said().isEmpty() }
    }
}
