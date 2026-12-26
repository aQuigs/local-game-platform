package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.table.PocketBoard
import com.sqftware.gamenight.table.PoolCue
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Vector
import kotlin.random.Random
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** What a cue points at on a board with pockets, how it lies and may be turned, and where the cue ring may be put down is worked out by `PocketBoard.kt` and `PocketView.kt` for the app and by `pocketing.js` for the page. */
class PocketAlikeTest {
    @get:Rule
    val folder = TemporaryFolder()

    private data class Asked(val board: PocketBoard, val was: PoolCue, val now: PoolCue, val by: Double, val finger: Vector) {
        val told = "[${Json.encodeToString(board)},${Json.encodeToString(was)},${Json.encodeToString(now)},$by,[${finger.x},${finger.y}]]\n"

        fun answered(): List<List<Double>> {
            val (to, met) = board.sighted(now)
            val (tip, butt) = board.stick(now, by)
            val held = board.holding(finger)
            val struck = board.struck(now, fast = 1000, astray = by - 0.5)

            return listOf(
                listOf(to.x, to.y, (met ?: -1).toDouble()), listOf(tip.x, tip.y, tip.z, butt.x, butt.y, butt.z), listOf(held.x, held.y), listOf(board.turned(was, now).toward.toDouble()),
                listOf(board.side(finger).toDouble()), listOf(struck.fast!!.toDouble(), struck.toward.toDouble()), listOf(board.left(0).toDouble(), board.left(1).toDouble()),
            )
        }
    }

    private fun Random.place() = Vector(nextDouble() - 0.5, nextDouble() - 0.5) * (2 * (PocketBoard.INNER - PocketBoard.CUE_RING))

    private fun Random.cue() = PoolCue(Seat(0), nextInt(2 * PoolCue.HALF_TURN), nextInt(PoolCue.ALL)).with(place())

    @Test
    fun aCueIsAimedAndHeldAlikeInTheAppAndOnThePage() {
        val random = Random(1)
        val asked = List(500) {
            val board = PocketBoard(
                List(random.nextInt(1, 31)) { number -> random.place().let { PocketBoard.Ring(number + 1, number % 2, PocketBoard.fine(it.x), PocketBoard.fine(it.y), z = listOf(-300, -PocketBoard.fine(PocketBoard.LIP), -20, 0, 0, 0).random(random)) } },
                sides = List(4) { Seat(it) }, teams = emptyList(), from = listOf(emptyList(), listOf(0), listOf(2, 1)).random(random), widest = listOf(45_000, PocketBoard.WIDEST).random(random),
            )

            Asked(board, random.cue(), random.cue(), random.nextDouble(), random.place())
        }
        val questions = folder.newFile()

        questions.writeText(asked.joinToString("") { it.told })
        val answers = folder.answers(questions, mapOf("pocketing.mjs" to "/pocketing.mjs"), "pocketing.mjs").readLines()

        assertEquals(asked.size, answers.size)
        for ((each, answer) in asked zip answers) {
            for ((app, page) in each.answered() zip Json.decodeFromString<List<List<Double>>>(answer)) assertArrayEquals("${each.told}$app is $page", app.toDoubleArray(), page.toDoubleArray(), 1e-9)
        }
    }
}
