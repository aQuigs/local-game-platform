package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.platform.LastMove
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val GAMES = 60
private const val STOPPED_AFTER = 1_503

/** How the last move is played again is worked out by `LastMove` for the app and by `lastmove.js` for the page, which must come to the same. */
@OptIn(ExperimentalCoroutinesApi::class)
class LastMoveAlikeTest {
    @get:Rule
    val folder = TemporaryFolder()

    private class Shown(val at: Long, val version: Int, val cards: Int, val from: Int, val offeredSince: Int, val replaysAt: Long, val said: String = "")

    /** Moves of which each leaves some to follow by themselves, and some that nobody sees anything of. No two things happen at one time, since either could then come first. */
    private fun game(random: Random): List<Shown> {
        var last = Shown(at = 0, version = 0, cards = 1, from = 0, offeredSince = 0, replaysAt = 0)
        val all = mutableListOf(last)

        repeat(8) {
            val began = last.version
            val isSeen = random.nextInt(4) > 0

            repeat(1 + random.nextInt(4)) { step ->
                val after = if (step == 0) 500 + random.nextLong(6_000) else 60 + random.nextLong(1_500)

                last = Shown(last.at + after, last.version + 1, last.cards + if (isSeen) 1 else 0, if (isSeen) began else last.from, if (random.nextInt(12) == 0) last.version + 1 else last.offeredSince, last.replaysAt + minOf(after, 1_000), if (random.nextInt(4) == 0) "Move ${last.version}" else last.said)
                all += last
            }
        }
        return all
    }

    private fun Shown.snapshot() = Snapshot(
        version, TableView(listOf(PileView(PileId("row"), "", PileLayout.SPREAD, List(cards) { null })), Notice(said)), listOf(Move.Say("Go")), offeredSince, setOf(Seat(1)), outcome = null, replaysFrom = from, replaysAt = replaysAt.milliseconds,
    )

    /** What the app shows of it, where its player has the last move played again at each of these times, and stops the second a little later. */
    private fun shownByTheApp(game: List<Shown>, plays: List<Long>): List<String> {
        val seen = mutableListOf<Pair<Long, String>>()

        runTest {
            val lastMove = LastMove(testTimeSource)
            val host = MutableStateFlow(game.first().snapshot())

            backgroundScope.launch {
                lastMove.over(Seat(0), host).collect { now ->
                    val shown = now.run { "${view.piles.single().pieces.size},$isReplay,$replays" }
                    if (shown != seen.lastOrNull()?.second) seen += currentTime to shown
                }
            }
            runCurrent()
            for (shown in game.drop(1)) backgroundScope.launch { delay(shown.at); host.value = shown.snapshot() }
            for (at in plays) backgroundScope.launch { delay(at); lastMove.play(Seat(0)) }
            backgroundScope.launch { delay(plays[1] + STOPPED_AFTER); lastMove.stop() }
            advanceTimeBy(plays.last() + 60_000)
        }
        return seen.map { (at, shown) -> "[$at,$shown]" }
    }

    @Test
    fun overGamesAtRandom() {
        val random = Random(1)
        val games = List(GAMES) {
            val game = game(random)
            // Far enough apart for one to be over before the next
            game to List(3) { game.last().at * (it + 1) / 3 + 7 + it * 30_000L }.filter { at -> game.none { it.at == at } }
        }
        val questions = folder.newFile()
        questions.writeText(games.joinToString("\n") { (game, plays) ->
            """{"shown":[${game.joinToString { """{"at":${it.at},"version":${it.version},"cards":${it.cards},"from":${it.from},"offeredSince":${it.offeredSince},"replaysAt":${it.replaysAt},"said":"${it.said}"}""" }}],"plays":$plays,"stop":${plays[1] + STOPPED_AFTER}}"""
        })

        val answers = folder.answers(questions, mapOf("lastmove.js" to "/browser/lastmove.js", "lastmoves.mjs" to "/lastmoves.mjs"), "lastmoves.mjs").readLines()

        for ((index, asked) in games.withIndex()) {
            assertEquals("game $index", shownByTheApp(asked.first, asked.second).joinToString(",", "[", "]"), answers[index])
        }
    }
}
