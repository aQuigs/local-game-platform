package com.sqftware.gamenight.tools.nights

import com.sqftware.gamenight.games.boggle.Boggle
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Written
import com.sqftware.gamenight.words.LetterGrid
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Test

/** That a seat loses as much time wherever its player is, in a round of Boggle where a made-up word costs 15 seconds. */
class LostTimeTest {
    private class Hunter(private val link: SeatLink, scope: CoroutineScope) {
        private lateinit var now: Snapshot
        val left: Duration get() = -checkNotNull(now.timer).end.elapsedNow()

        init {
            scope.launch { link.snapshots.collect { now = it } }
        }

        suspend fun starts() = link.snapshots.first { shown -> Boggle.write in shown.moves }

        fun write(word: String) = link.play(Boggle.write.copy(text = word), now.version)

        suspend fun words(shown: (Snapshot) -> Boolean = { true }) = link.snapshots.first(shown).view.pile(Boggle.paper)!!.pieces.map { (it as Written).text }
    }

    @Test
    fun whatIsWrittenUpToTheEndOfOnesOwnTimeCountsAndNothingAfterIt() {
        for (isHost in listOf(true, false)) onEveryLine(Boggle, Rules.DEFAULT.with(Boggle.secondsOption, 15)) { links, lag ->
            val about = "${if (isHost) "the host" else "a guest"} $lag"
            for (move in listOf(Boggle.shake, Boggle.lift)) for (link in links) {
                delay(5.seconds)
                link.snapshots.first().let { if (move in it.moves) link.play(move, it.version) }
            }
            val (slips, other) = (if (isHost) links else links.reversed()).map { Hunter(it, backgroundScope) }.onEach { it.starts() }
            val (inTime, late, others) = LetterGrid(links[0].snapshots.first().view.pile(Boggle.tray)!!.pieces).words(least = 3).take(3).toList()

            delay(1.minutes)
            val before = slips.left
            slips.write("ZZZ")
            delay(3.seconds)
            assertEquals(about, before - 18.seconds, slips.left)

            delay(slips.left - 5.milliseconds)
            slips.write(inTime)
            delay(10.milliseconds)
            slips.write(late)
            assertEquals(about, listOf("ZZZ", inTime), slips.words { it.view.notice?.text == "Your time is up" })

            other.write(others)
            delay(3.seconds)
            assertEquals("$about, whoever still has time", listOf(others), other.words())
        }
    }
}
