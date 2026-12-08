package com.sqftware.gamenight

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sqftware.gamenight.cards.CardWire
import com.sqftware.gamenight.device.DeviceCues
import com.sqftware.gamenight.device.DeviceNetwork
import com.sqftware.gamenight.device.NsdDirectory
import com.sqftware.gamenight.device.Preferences
import com.sqftware.gamenight.device.ServicePresence
import com.sqftware.gamenight.device.localNetworkAccess
import com.sqftware.gamenight.device.noticeAccess
import com.sqftware.gamenight.platform.HouseRules
import com.sqftware.gamenight.platform.PlayerStats
import com.sqftware.gamenight.platform.SavedCueSettings
import com.sqftware.gamenight.platform.SavedPlayerName
import com.sqftware.gamenight.transport.internet.DirectInternet
import com.sqftware.gamenight.transport.internet.UpnpRouter
import com.sqftware.gamenight.transport.lan.LanNeighborhood
import com.sqftware.gamenight.ui.SavedWording
import com.sqftware.gamenight.ui.table.HandOrders
import com.sqftware.gamenight.ui.theme.GameNightTheme
import com.sqftware.gamenight.ui.theme.SavedLook

/** The composition root: the one place that knows what the app is made of, and gives the model what it depends on. */
class MainActivity : ComponentActivity() {
    private val model: GameNightModel by viewModels {
        viewModelFactory {
            // The application's context, since the model outlives any one activity
            initializer {
                val wordings = SavedWording(Preferences(applicationContext, "wording"))

                GameNightModel(
                    LanNeighborhood(NsdDirectory(applicationContext), DeviceNetwork(applicationContext), browsers = CardWire),
                    DirectInternet(UpnpRouter()),
                    SavedPlayerName(Preferences(applicationContext, "player"), Build.MODEL),
                    HouseRules(Preferences(applicationContext, "rules")),
                    PlayerStats(Preferences(applicationContext, "stats")),
                    SavedLook(Preferences(applicationContext, "look")),
                    wordings,
                    SavedCueSettings(Preferences(applicationContext, "cues")),
                    ServicePresence(applicationContext) { applicationContext.tableNotice(it, wordings.current) },
                    HandOrders(Preferences(applicationContext, "hands")),
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // The table is dark cloth in light and dark mode alike, so the system bars always need light icons
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)

        val cues = DeviceCues(window.decorView)

        setContent {
            GameNightTheme(model.look, model.wording) { GameNightApp(model, localNetworkAccess(), noticeAccess(), cues) }
        }
    }
}
