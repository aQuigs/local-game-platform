package com.sqftware.gamenight.tools.host

import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.tools.guest.playEachOffer
import kotlin.random.Random
import kotlin.time.Duration
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

// Enough to show a guest a table that is dealt again after a result, and one that closes
private const val GAMES = 2

/**
 * Hosts a night at [room]'s table: deals by the default rules once [players] are seated, and plays the host's own seat
 * as a guest run from the computer plays its own. A result is left on the table for a [rest], so that a guest sees it
 * before the next deal takes it away, and after the second the table is closed. It [say]s each thing that happens.
 */
internal suspend fun playAsHost(room: Room<*, CardMove, TableView>, players: Int, pause: Duration, rest: Duration, say: (String) -> Unit) {
    var seated = emptyList<String>()
    val random = Random(0)

    repeat(GAMES) {
        // To the lobby, as a host goes between games: a guest who left during the last one is waited for again there
        room.gather()

        do {
            room.place.first { place ->
                if (place.players != seated) {
                    seated = place.players
                    say("At the table: ${seated.joinToString()}")
                }

                place.players.size >= players
            }
        } while (!room.deal(Rules.DEFAULT))

        val dealt = room.place.first { it.link != null }
        say("Dealt a game")
        dealt.link!!.playEachOffer(dealt.players, pause, random, say)
        delay(rest)
    }

    room.close()
    say("Closed the table")
}
