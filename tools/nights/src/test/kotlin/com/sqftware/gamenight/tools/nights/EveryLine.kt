package com.sqftware.gamenight.tools.nights

import com.sqftware.gamenight.platform.FarLine
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.hostLink
import com.sqftware.gamenight.platform.join
import com.sqftware.gamenight.platform.link
import com.sqftware.gamenight.platform.paced
import com.sqftware.gamenight.platform.place
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Rules
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource

/** A [game] with Ann, who hosts, and Bea, who is so far away, dealt anew for lines of every length. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun onEveryLine(game: Game<*>, rules: Rules = Rules.DEFAULT, play: suspend TestScope.(links: List<SeatLink>, about: String) -> Unit) {
    for (lag in listOf(0, 200, 500, 1_000)) {
        runTest {
            val room = Room(game, host = "Ann", rules, seeds = { 7 }, clock = testTimeSource, pace = paced)
            val bea = backgroundScope.join(room, "Bea", through = { FarLine(it, backgroundScope, lag.milliseconds) }, clock = testTimeSource).also { it.place() }
            room.deal()

            play(listOf(room.hostLink(), bea.link()), "$lag ms away")
        }
    }
}
