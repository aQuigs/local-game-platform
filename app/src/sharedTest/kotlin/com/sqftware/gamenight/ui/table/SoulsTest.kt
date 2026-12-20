package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.change
import com.sqftware.gamenight.games.foursouls.FourSouls
import com.sqftware.gamenight.makeByTouch
import com.sqftware.gamenight.playedOut
import com.sqftware.gamenight.sensiblePlayers
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Cards that are pointed at wherever they lie, some for a word, and questions about them laid over the middle of the table. */
@RunWith(AndroidJUnit4::class)
class SoulsTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)

    @Test
    fun aWholeGameIsPlayedByTouch() {
        val (seed, moves) = (1L..1_000L).firstNotNullOf { seed -> FourSouls.playedOut(seed, sensiblePlayers(2), atMost = 600)?.let { seed to it.moves } }
        val made = mutableListOf<Move>()
        var match by mutableStateOf(Match.start(FourSouls, players = 2, Rules.DEFAULT, seed))
        compose.show {
            val seen = match.snapshot(ann)
            val seats = match.seats.map { SeatUi(it, "$it", toAct = it in match.toAct, here = it == ann) }

            GameTable(TableUi(seen.view, seats, mapOf(ann to seen.moves), isRace = match.isRace), { _, move -> made += move }, animated = false)
        }

        for ((index, played) in moves.withIndex()) {
            val (seat, move) = played
            if (seat == ann) {
                compose.makeByTouch(move)
                assertEquals("move $index", listOf(move), made)
                made.clear()
            }
            compose.change { match = checkNotNull(match.play(seat, move, match.version)).onwards.last() }
        }
        assertNotNull(match.outcome)
    }
}
