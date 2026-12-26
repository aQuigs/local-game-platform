package com.sqftware.gamenight

import android.content.Intent
import android.graphics.Color
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sqftware.gamenight.cards.CardPictures
import com.sqftware.gamenight.device.DeviceCues
import com.sqftware.gamenight.device.DeviceGravity
import com.sqftware.gamenight.device.DeviceMedia
import com.sqftware.gamenight.device.DeviceMusic
import com.sqftware.gamenight.device.DeviceNetwork
import com.sqftware.gamenight.device.JournalFolder
import com.sqftware.gamenight.device.NsdDirectory
import com.sqftware.gamenight.device.PlayCodeScanner
import com.sqftware.gamenight.device.PlayUpdates
import com.sqftware.gamenight.device.Preferences
import com.sqftware.gamenight.device.ServicePresence
import com.sqftware.gamenight.device.localNetworkAccess
import com.sqftware.gamenight.device.noticeAccess
import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.games.catalog.GamePictures
import com.sqftware.gamenight.platform.HouseRules
import com.sqftware.gamenight.platform.PlayerStats
import com.sqftware.gamenight.platform.SavedCueSettings
import com.sqftware.gamenight.platform.SavedFavorites
import com.sqftware.gamenight.platform.SavedGames
import com.sqftware.gamenight.platform.SavedPlayerName
import com.sqftware.gamenight.platform.SavedPremoves
import com.sqftware.gamenight.platform.ShownOnce
import com.sqftware.gamenight.platform.Stock
import com.sqftware.gamenight.platform.Visits
import com.sqftware.gamenight.table.BoardPictures
import com.sqftware.gamenight.transport.internet.DirectInternet
import com.sqftware.gamenight.transport.internet.Pinggy
import com.sqftware.gamenight.transport.internet.RelayedIfShut
import com.sqftware.gamenight.transport.internet.Stun
import com.sqftware.gamenight.transport.internet.UpnpRouter
import com.sqftware.gamenight.transport.lan.Browsers
import com.sqftware.gamenight.transport.lan.LanNeighborhood
import com.sqftware.gamenight.transport.lan.page
import com.sqftware.gamenight.ui.SavedWording
import com.sqftware.gamenight.ui.table.HandOrders
import com.sqftware.gamenight.ui.theme.GameNightTheme
import com.sqftware.gamenight.ui.theme.SavedLook
import java.io.File

/** The composition root: the one place that knows what the app is made of, and gives the model what it depends on. */
class MainActivity : ComponentActivity() {
    private val model: GameNightModel by viewModels {
        viewModelFactory {
            // The application's context, since the model outlives any one activity
            initializer {
                val browsers = Browsers(CardPictures.all + BoardPictures.all + GamePictures.svg, DeviceMedia(applicationContext), packageName, LINK_SCHEME)

                GameNightModel(
                    LanNeighborhood(NsdDirectory(applicationContext), DeviceNetwork(applicationContext), browsers = browsers),
                    DirectInternet(RelayedIfShut(UpnpRouter(Stun()), Pinggy()), page = { page(browsers) }),
                    SavedPlayerName(Preferences(applicationContext, "player"), Build.MODEL),
                    SavedFavorites(Preferences(applicationContext, "favorites")),
                    HouseRules(Preferences(applicationContext, "rules")),
                    PlayerStats(Preferences(applicationContext, "stats")),
                    SavedLook(Preferences(applicationContext, "look")),
                    SavedWording(Preferences(applicationContext, "wording")),
                    SavedCueSettings(Preferences(applicationContext, "cues")),
                    SavedPremoves(Preferences(applicationContext, "play")),
                    Visits(Preferences(applicationContext, "seat")),
                    ServicePresence(applicationContext, applicationContext::tableNotice),
                    PlayUpdates(applicationContext),
                    HandOrders(Preferences(applicationContext, "hands")),
                    stock = Stock(Preferences(applicationContext, "stock")),
                    saved = SavedGames(applicationContext.filesDir.keptGames(), Catalog, stands = JournalFolder(applicationContext.filesDir.resolve("states"))),
                    shownOnce = ShownOnce(Preferences(applicationContext, "shown")),
                )
            }
        }
    }

    private lateinit var cues: DeviceCues

    override fun onCreate(savedInstanceState: Bundle?) {
        // The table is dark cloth in light and dark mode alike, so the system bars always need light icons
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)

        // Between sounds too, when some phones' volume keys would set the ringer
        volumeControlStream = AudioManager.STREAM_MUSIC

        cues = DeviceCues(window.decorView, applicationContext::turnNotice)

        val music = DeviceMusic(applicationContext, music = cues.playsMusic)
        val scanner = PlayCodeScanner(this)
        val gravity = DeviceGravity(this)

        setContent {
            GameNightTheme(model.look, model.wording) { GameNightApp(model, localNetworkAccess(), noticeAccess(), cues, music, scanner, gravity) }
        }

        // A link already followed is still the activity's when it is rebuilt, or opened again from the recent apps
        if (savedInstanceState == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) {
            follow(intent)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        follow(intent)
    }

    override fun onStart() {
        super.onStart()
        cues.callOff()
    }

    override fun onDestroy() {
        super.onDestroy()
        cues.close()
    }

    private fun follow(intent: Intent) {
        intent.dataString?.let(model::follow)
    }
}

/** With the one game that older versions of the app kept. */
private fun File.keptGames() = JournalFolder(resolve("games")).also { resolve("game").renameTo(resolve("games/game")) }
