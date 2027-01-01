package com.sqftware.gamenight.tools.nights

import com.sqftware.gamenight.games.boggle.Boggle
import com.sqftware.gamenight.platform.FarLine
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.hostLink
import com.sqftware.gamenight.platform.join
import com.sqftware.gamenight.platform.link
import com.sqftware.gamenight.platform.paced
import com.sqftware.gamenight.platform.place
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Written
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import org.junit.Assert.assertEquals
import org.junit.Test

/** That time a seat lost is as much wherever its player is: a round of Boggle with Ann, who hosts, and Bea, who is so far away, where a made-up word costs 15 seconds. */
@OptIn(ExperimentalCoroutinesApi::class)
class LostTimeTest {
    private class Hunter(val link: SeatLink, scope: CoroutineScope) {
        private lateinit var now: Snapshot
        val left: Duration get() = -checkNotNull(now.timer).end.elapsedNow()

        init {
            scope.launch { link.snapshots.collect { now = it } }
        }

        suspend fun starts() = link.snapshots.first { shown -> Boggle.write in shown.moves }

        fun write(word: String) = link.play(Boggle.write.copy(text = word), now.version)

        suspend fun isOut() = link.snapshots.first { it.view.notice?.text == "Your time is up" }.view.pile(Boggle.paper)!!.pieces.map { (it as Written).text }
    }

    @Test
    fun whatIsWrittenUpToTheEndOfOnesOwnTimeCountsAndNothingAfterIt() {
        for (lag in listOf(0, 200, 500, 1_000)) for (isHost in listOf(true, false)) runTest {
            val about = "${if (isHost) "the host" else "a guest"} $lag ms away"
            val room = Room(Boggle, host = "Ann", rules = Rules.DEFAULT.with(Boggle.secondsOption, 15), clock = testTimeSource, pace = paced)
            val bea = backgroundScope.join(room, "Bea", through = { FarLine(it, backgroundScope, lag.milliseconds) }, clock = testTimeSource).also { it.place() }
            room.deal()

            val links = listOf(room.hostLink(), bea.link())
            for (move in listOf(Boggle.shake, Boggle.lift)) for (link in links) {
                delay(5.seconds)
                link.snapshots.first().let { if (move in it.moves) link.play(move, it.version) }
            }
            val (slips, other) = (if (isHost) links else links.reversed()).map { Hunter(it, backgroundScope) }.onEach { it.starts() }

            delay(1.minutes)
            val before = slips.left
            slips.write("ZZZ")
            delay(3.seconds)
            assertEquals(about, before - 18.seconds, slips.left)

            delay(slips.left - 5.milliseconds)
            slips.write("AAA")
            delay(10.milliseconds)
            slips.write("BBB")
            assertEquals(about, listOf("ZZZ", "AAA"), slips.isOut())

            other.write("CCC")
            delay(3.seconds)
            assertEquals("$about, whoever still has time", Move.Write::class, other.link.snapshots.first().moves.first { it is Move.Write }::class)
        }
    }
}
