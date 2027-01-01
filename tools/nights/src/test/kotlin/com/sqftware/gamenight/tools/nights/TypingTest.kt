package com.sqftware.gamenight.tools.nights

import com.sqftware.gamenight.games.scattergories.Scattergories
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.Telling
import com.sqftware.gamenight.table.Draft
import com.sqftware.gamenight.table.Form
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.Snapshot
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Test

private val KEY = 125.milliseconds
private const val WORD = "BLUEBERRY CHEESECAKE"

/** That all a player types in time counts, wherever they play from: a round of Scattergories with Ann, who hosts, and Bea, who is so far away, each on a screen that sends as the app's does. */
class TypingTest {
    private class Typist(private val link: SeatLink, scope: CoroutineScope) {
        private var now: Snapshot? = null
        private var draft = Draft()
        private val telling = Telling(scope, ::send)
        val left: Duration get() = checkNotNull(now?.timer).run { -end.elapsedNow() }

        init {
            scope.launch {
                link.snapshots.collect {
                    now = it
                    telling.tell()
                }
            }
        }

        private fun Snapshot.form() = view.piles.firstNotNullOfOrNull { it.pieces.singleOrNull() as? Form }

        private fun send(): Boolean {
            val fill = now?.moves?.firstNotNullOfOrNull { it as? Move.Fill } ?: return false
            val unsent = draft.unsent(checkNotNull(now?.form()))
            for ((line, text) in unsent) link.play(fill.copy(line = line, text = text), now!!.version)

            return unsent.isNotEmpty()
        }

        suspend fun starts() = link.snapshots.first { shown -> shown.moves.any { it is Move.Fill } }

        fun type(letter: Char) {
            draft = draft.typed(letter, now?.form() ?: return, most = 26)
            telling.tell(left)
        }

        suspend fun type(word: String) = word.forEach {
            type(it)
            delay(KEY)
        }

        fun isDone() {
            send()
            link.play(Scattergories.stop, now!!.version)
        }

        /** What counts of what it wrote on the first line, once that is read out. */
        suspend fun counted(): String {
            val answers = link.snapshots.first { shown -> shown.view.piles.any { it.id == Scattergories.answers(0) } }.view.piles.single()

            return (answers.pieces[1 + link.seat!!.index] as Phrase).words
        }
    }

    /** A round played by both on lines of every length. */
    private fun rounds(play: suspend CoroutineScope.(ann: Typist, bea: Typist, about: String) -> Unit) = onEveryLine(Scattergories) { links, about ->
        // Nobody rolls, so the die does by itself
        val (ann, bea) = links.map { Typist(it, backgroundScope) }.onEach { it.starts() }

        play(ann, bea, about)
    }

    @Test
    fun allThatIsTypedUpToTheLastMomentCountsAndNothingAfterIt() {
        for (isHost in listOf(true, false)) {
            rounds { ann, bea, about ->
                val typist = if (isHost) ann else bea
                delay(typist.left - KEY * (WORD.length - 1) - 5.milliseconds)

                typist.type(WORD.dropLast(1))
                typist.type(WORD.last())
                delay(10.milliseconds)
                typist.type('S')

                assertEquals("${if (isHost) "the host" else "a guest"} $about", WORD, typist.counted())
            }
        }
    }

    @Test
    fun whoeverTypesAgainAfterTheyWereDoneIsWaitedFor() = rounds { ann, bea, about ->
        bea.isDone()
        delay(5.seconds)

        launch {
            delay(3.seconds)
            ann.isDone()
        }
        bea.type(WORD)
        delay(5.seconds)
        bea.isDone()

        assertEquals(about, WORD, bea.counted())
    }

    @Test
    fun aRoundThatEveryoneIsDoneWithClosesWithAllThatWasTypedByThen() = rounds { ann, bea, about ->
        bea.isDone()
        delay(5.seconds)

        bea.type('B')
        delay(1.milliseconds)
        ann.isDone()
        bea.isDone()

        assertEquals(about, "B", bea.counted())
    }
}
