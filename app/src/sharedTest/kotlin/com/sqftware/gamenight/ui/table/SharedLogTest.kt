package com.sqftware.gamenight.ui.table

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.openAtTable
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.hosted
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.ui.appVersion
import com.sqftware.gamenight.ui.phone.AndroidPhone
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The log of a game, from the menu of the table to the file that another app is handed. */
@RunWith(AndroidJUnit4::class)
class SharedLogTest {
    @get:Rule
    val compose = createComposeRule()

    private val opened = mutableListOf<Intent>()

    private fun sit(link: SeatLink, role: Role) = compose.show {
        val context = LocalContext.current
        val opening = object : ContextWrapper(context) {
            override fun startActivity(intent: Intent) {
                opened += intent
            }
        }

        CompositionLocalProvider(LocalContext provides opening) { TableScreen(HandTable(2).players, listOf(link), role) }
    }

    @Test
    fun theWholeGameIsSharedAsAFileByThePhoneThatRunsIt() {
        val link = Match.start(War, players = 2, Rules.DEFAULT, seed = 1).hosted().first()
        val dealt = runBlocking { link.snapshots.first() }
        link.play(dealt.moves.first(), dealt.version)

        sit(link, Role.OnePhone(onPlayAgain = {}, onPause = {}, onEnd = {}))
        compose.openAtTable("Share game log")
        compose.waitUntil(5_000) { opened.isNotEmpty() }

        val sent = checkNotNull(opened.single().getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java))
        val file = checkNotNull(sent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java))
        val app = ApplicationProvider.getApplicationContext<Context>()
        val shared = app.contentResolver.openInputStream(file)?.bufferedReader()?.use { it.readLines() }
        assertEquals(listOf("Game Night ${app.appVersion}", "0 Dealt", "1 ${Seat(0)} ${dealt.moves.first()}"), shared?.map { it.substringBefore(": WarState") })
    }

    @Test
    fun aPhoneWithNoRoomForTheFileSharesNothingAndPlaysOn() {
        val full = object : ContextWrapper(ApplicationProvider.getApplicationContext()) {
            override fun getCacheDir() = File("/nowhere")

            override fun startActivity(intent: Intent) {
                opened += intent
            }
        }

        compose.runOnIdle { runBlocking { AndroidPhone(full).shareLog(sequenceOf("0 Dealt"), failed = "No room") } }
        assertEquals(emptyList<Intent>(), opened)
    }

    @Test
    fun aGuestsPhoneHasNoLogToShare() {
        sit(WrittenLink(Seat(0), TableView(emptyList())), Role.Guest("Bea", onLeave = {}))
        compose.onNodeWithContentDescription("Menu").performClick()

        compose.onNodeWithText("Leave").assertExists()
        compose.onNodeWithText("Share game log").assertDoesNotExist()
    }
}
