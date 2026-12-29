package com.sqftware.gamenight.ui

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.lobby
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.stillTable
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.ui.lobby.GuestLobby
import com.sqftware.gamenight.ui.lobby.HostLobby
import com.sqftware.gamenight.ui.lobby.WaysIn
import com.sqftware.gamenight.ui.table.Player
import com.sqftware.gamenight.ui.table.Role
import com.sqftware.gamenight.ui.table.TableScreen
import com.sqftware.gamenight.ui.theme.GameNightTheme
import com.sqftware.gamenight.ui.visit.JoiningScreen
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A phone that sleeps lets go of its table, so every screen a player waits on holds the screen on, and only those. */
@RunWith(AndroidJUnit4::class)
class KeepScreenOnTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var view: View
    private var shown by mutableStateOf(true)
    private val table = stillTable(Seat(0), listOf(Seat(0)))

    private fun staysOnOnlyWhileShown(screen: @Composable () -> Unit) {
        compose.setContent {
            view = LocalView.current

            GameNightTheme {
                if (shown) screen()
            }
        }
        compose.runOnIdle { assertTrue(view.keepScreenOn) }

        shown = false
        compose.runOnIdle { assertFalse(view.keepScreenOn) }
    }

    @Test
    fun aHostsLobbyKeepsTheScreenOn() = staysOnOnlyWhileShown {
        HostLobby(lobby("Ann"), War, Rules.DEFAULT, WaysIn(reachable = true, addresses = emptyList(), code = null, invitation = null, onInvite = {}), showsWaysIn = true, onShowWaysIn = {}, paused = emptyMap(), onResume = {}, onRules = {}, onSeatMore = {}, onChangeGame = {}, onVote = {}, onNight = {}, onDeal = {}, onPick = { _, _ -> }, onTopUp = {}, onClear = {}, onClose = {}, onTell = {})
    }

    @Test
    fun aGuestsLobbyKeepsTheScreenOn() = staysOnOnlyWhileShown {
        GuestLobby(lobby("Ann", "Bea", seat = 1), returning = false, favorites = emptySet(), onVote = { _, _ -> }, onPick = {}, onLeave = {})
    }

    @Test
    fun askingForASeatKeepsTheScreenOn() = staysOnOnlyWhileShown {
        JoiningScreen(OpenTable("a", Sign("Ann", "War")), onLeave = {})
    }

    @Test
    fun aTableKeepsTheScreenOn() = staysOnOnlyWhileShown {
        TableScreen(listOf(Player(Seat(0), "Ann")), listOf(table), Role.OnePhone(onPlayAgain = {}, onPause = {}, onEnd = {}))
    }
}
