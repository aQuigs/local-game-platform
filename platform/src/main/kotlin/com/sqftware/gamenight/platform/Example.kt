package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stocked
import com.sqftware.gamenight.table.TableView
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

// Several times what any game deals
internal const val MOST_EXAMPLE_PILES = 1_000
internal const val MOST_EXAMPLE_PIECES = 2_000

/** Who sits at the table of an [Example], from the seat it is seen from. */
private val EXAMPLE_PLAYERS = listOf("You", "Bea", "Cy", "Dee", "Eve", "Finn", "Gus", "Hal", "Ivy", "Jo", "Kai", "Lou", "Max", "Nia", "Oz", "Pam")

// As many as sit at most tables
private const val EXAMPLE_SEATS = 4

// No tool or test deals a real game from it, which would show a guest the host's own hand
private const val EXAMPLE_SEED = 0x5EED_0F_E8A3L

// Far more than any deal takes to settle
private const val MOST_ONWARD = 100

/** A table just after the deal, still, as the first of its [players] sees it there without a peek. */
@Serializable
data class Example(val view: TableView, val players: List<String>)

/**
 * Seat 0's table once a deal to so many [players], or the nearest the game takes, has settled, with nothing ticking. Null where nothing
 * lies on it yet, as in a game of words, and for a [Stocked] game, whose deal would give away what comes with it.
 */
fun Game<*>.example(rules: Rules, players: Int = EXAMPLE_SEATS): Example? {
    if (this is Stocked<*>) return null

    val seats = players.coerceIn(this.players)
    val view = Match.start(this, seats, rules, EXAMPLE_SEED).settled(MOST_ONWARD).snapshot(Seat(0)).view.unpeeked.copy(ticks = null, draws = null)

    return if (view.piles.all { it.pieces.isEmpty() }) null else Example(view, EXAMPLE_PLAYERS.take(seats))
}

/** An example sent by another device, made fit for a screen, or null if it is too large for one. */
internal fun Example.shown(): Example? =
    if (view.piles.size > MOST_EXAMPLE_PILES || view.piles.sumOf { it.pieces.size } > MOST_EXAMPLE_PIECES) null else copy(players = players.take(MOST_ENTRIES).map { it.shown() })

/** Examples of tables, each dealt once and off the main thread, however many ask for it. */
internal class Examples {
    private val dealt = ConcurrentHashMap<Triple<Game<*>, Rules, Int>, Lazy<Example?>>()

    suspend fun of(game: Game<*>, rules: Rules, players: Int): Example? =
        withContext(Dispatchers.Default) { dealt.computeIfAbsent(Triple(game, rules, players)) { lazy { game.example(rules, players) } }.value }
}
