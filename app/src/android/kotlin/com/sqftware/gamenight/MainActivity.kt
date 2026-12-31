package com.sqftware.gamenight

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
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
import com.sqftware.gamenight.device.DeviceCues
import com.sqftware.gamenight.device.DeviceGravity
import com.sqftware.gamenight.device.DeviceMedia
import com.sqftware.gamenight.device.DeviceMusic
import com.sqftware.gamenight.device.DeviceNetwork
import com.sqftware.gamenight.device.NsdDirectory
import com.sqftware.gamenight.device.PlayCodeScanner
import com.sqftware.gamenight.device.PlayUpdates
import com.sqftware.gamenight.device.Preferences
import com.sqftware.gamenight.device.ServicePresence
import com.sqftware.gamenight.device.localNetworkAccess
import com.sqftware.gamenight.device.noticeAccess
import com.sqftware.gamenight.games.catalog.GamePictures
import com.sqftware.gamenight.platform.JournalFolder
import com.sqftware.gamenight.transport.internet.DirectInternet
import com.sqftware.gamenight.transport.internet.Pinggy
import com.sqftware.gamenight.transport.internet.RelayedIfShut
import com.sqftware.gamenight.transport.internet.Stun
import com.sqftware.gamenight.transport.internet.UpnpRouter
import com.sqftware.gamenight.transport.lan.Browsers
import com.sqftware.gamenight.transport.lan.LanNeighborhood
import com.sqftware.gamenight.transport.lan.page
import com.sqftware.gamenight.ui.theme.GameNightTheme
import java.io.File
import kotlinx.io.files.Path

/** The composition root: the one place that knows what the app is made of, and gives the model what it depends on. */
class MainActivity : ComponentActivity() {
    private val model: GameNightModel by viewModels {
        viewModelFactory {
            // The application's context, since the model outlives any one activity
            initializer {
                val browsers = Browsers(GamePictures.withPieces, DeviceMedia(applicationContext), packageName, LINK_SCHEME)
                filesDir.moveOldGame()

                gameNight(
                    LanNeighborhood(NsdDirectory(applicationContext), DeviceNetwork(applicationContext), browsers = browsers),
                    DirectInternet(RelayedIfShut(UpnpRouter(Stun()), Pinggy()), page = { page(browsers) }),
                    phoneName = Build.MODEL,
                    ServicePresence(applicationContext, applicationContext::tableNotice),
                    PlayUpdates(applicationContext),
                    store = { Preferences(applicationContext, it) },
                    journals = { JournalFolder(Path("$filesDir", it)) },
                )
            }
        }
    }

    private lateinit var cues: DeviceCues

    private var fartherAway: Configuration? = null

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        fartherAway = base.asSeenFromFartherAway()?.also(::applyOverrideConfiguration)
    }

    /** What was changed for the last screen would stay so on the next, and Android 16 on its own may not rebuild a game that moves to another. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (baseContext.asSeenFromFartherAway() != fartherAway) recreate()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // The table is dark cloth in light and dark mode alike, so the system bars always need light icons
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)

        // Or Android 15 draws a game at 60 frames a second, however many more the screen can show
        window.attributes = window.attributes.apply { preferredRefreshRate = screen.supportedModes.maxOf { it.refreshRate } }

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

/** The one game that older versions of the app kept goes with the rest. */
private fun File.moveOldGame() {
    val games = resolve("games").apply { mkdirs() }

    resolve("game").renameTo(games.resolve("game"))
}
