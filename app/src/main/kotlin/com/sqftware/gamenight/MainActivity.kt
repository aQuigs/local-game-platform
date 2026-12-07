package com.sqftware.gamenight

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.sqftware.gamenight.ui.home.HomeScreen
import com.sqftware.gamenight.ui.setup.SetupScreen
import com.sqftware.gamenight.ui.table.Player
import com.sqftware.gamenight.ui.table.TableScreen
import com.sqftware.gamenight.ui.theme.GameNightTheme

/** The composition root: the one place that knows both the games and the screens. */
class MainActivity : ComponentActivity() {
    private val model: GameNightModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // The table is dark cloth in light and dark mode alike, so the system bars always need light icons
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)

        setContent {
            GameNightTheme {
                Surface(Modifier.fillMaxSize()) {
                    GameNightApp(model)
                }
            }
        }
    }
}

@Composable
fun GameNightApp(model: GameNightModel) {
    when (val screen = model.screen) {
        Screen.Home -> HomeScreen(Catalog, onPick = model::setUp)

        is Screen.Setup -> {
            BackHandler(onBack = model::home)
            SetupScreen(
                screen.game,
                screen.players,
                screen.rules,
                onPlayers = { model.setUp(screen.game, it, screen.rules) },
                onRules = { model.setUp(screen.game, screen.players, it) },
                onDeal = { model.deal(screen) },
                onBack = model::home,
            )
        }

        is Screen.Playing -> {
            val players = screen.links.map { Player(it.seat, stringResource(R.string.player_name, it.seat.index + 1)) }

            TableScreen(players, screen.links, onPlayAgain = { model.deal(screen.setup) }, onLeave = model::home)
        }
    }
}
