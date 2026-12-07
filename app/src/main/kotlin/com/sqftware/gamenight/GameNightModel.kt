package com.sqftware.gamenight

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.HostedMatch
import com.sqftware.gamenight.platform.Match
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.SeatLink
import kotlin.random.Random

/** Every game the app offers. A new game is added here and nowhere else in the app. */
val Catalog: List<CardGame<*>> = listOf(War)

sealed interface Screen {
    data object Home : Screen

    data class Setup(val game: CardGame<*>, val players: Int, val rules: Rules) : Screen

    /** A game under way on this phone, with a link for each seat played here. */
    class Playing(val setup: Setup, val links: List<SeatLink<CardMove, TableView>>) : Screen
}

/** Where the app is, kept across a rotation. [seeds] gives each new game its shuffle. */
class GameNightModel(private val seeds: () -> Long = Random::nextLong) : ViewModel() {
    var screen: Screen by mutableStateOf(Screen.Home)
        private set

    fun home() {
        screen = Screen.Home
    }

    fun setUp(game: CardGame<*>, players: Int = game.players.first, rules: Rules = Rules.DEFAULT) {
        screen = Screen.Setup(game, players, rules)
    }

    /** Deals a game with every seat played on this phone. */
    fun deal(setup: Screen.Setup) {
        screen = Screen.Playing(setup, setup.game.hostedHere(setup.players, setup.rules, seeds()))
    }

    // Its own function so the game's state type has a name while the match is made; nothing after this needs to know it
    private fun <S> CardGame<S>.hostedHere(players: Int, rules: Rules, seed: Long): List<SeatLink<CardMove, TableView>> {
        val hosted = HostedMatch(Match.start(this, players, rules, seed))

        return hosted.seats.map(hosted::link)
    }
}
