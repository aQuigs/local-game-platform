package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.table.PoolCue
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.PoolView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Vector
import kotlin.random.Random
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** What a cue points at, what that calls, what is marked, where a cue ball may be put down and how a finger moves it all is worked out by `PoolTable.kt` and `PoolView.kt` for the app and by `pooling.js` for the page. */
class PoolAlikeTest {
    @get:Rule
    val folder = TemporaryFolder()

    private data class Asked(val table: PoolTable, val was: PoolCue, val now: PoolCue, val by: Double, val finger: Vector, val then: Vector) {
        val told = "[${Json.encodeToString(table)},${Json.encodeToString(was)},${Json.encodeToString(now)},$by,[${finger.x},${finger.y}],[${then.x},${then.y}]]\n"
    }

    private fun Random.place() = Vector((nextDouble() - 0.5) * PoolTable.WIDE, (nextDouble() - 0.5) * PoolTable.LONG)

    private fun Random.cue() =
        PoolCue(Seat(0), nextInt(2 * PoolCue.HALF_TURN), nextInt(PoolCue.ALL), ball = nextInt(1, 40).takeIf { it < PoolTable.BALLS }, pocket = nextInt(12).takeIf { it < PoolTable.Pocket.entries.size })
            .with(place()).tipped(PoolView.slid(Vector.NONE, place() * 5.0))

    @Test
    fun aCueIsAimedAndPutToTheBallAlikeInTheAppAndOnThePage() {
        val random = Random(1)
        val asked = List(500) {
            val table = PoolTable(
                List(random.nextInt(1, 16)) { number -> random.place().let { PoolTable.Ball(number, PoolTable.fine(it.x), PoolTable.fine(it.y)) } },
                inHand = listOf(null, *PoolTable.Reach.entries.toTypedArray()).random(random), calls = listOf(emptyList(), listOf(1, 2, 3, 4, 5, 6, 7), listOf(8)).random(random),
                first = random.nextInt(1, 30).takeIf { it < PoolTable.BALLS },
                strays = random.nextInt(100),
            )

            random.cue().let { now -> Asked(table, now.copy(toward = (now.toward + random.nextInt(3000)) % (2 * PoolCue.HALF_TURN)), now, random.nextDouble(), random.place(), random.place()) }
        }
        val questions = folder.newFile()

        questions.writeText(asked.joinToString("") { it.told })
        val answers = folder.answers(questions, mapOf("pooling.mjs" to "/pooling.mjs"), "pooling.mjs").readLines()

        assertEquals(asked.size, answers.size)
        for ((each, answer) in asked zip answers) {
            for ((app, page) in each.answered() zip Json.decodeFromString<List<List<Double>>>(answer)) assertArrayEquals("${each.told}$app is $page", app.toDoubleArray(), page.toDoubleArray(), 1e-9)
        }
    }

    private fun Asked.answered(): List<List<Double>> {
        val (to, met) = table.sighted(now)
        val call = table.called(now)
        val (tip, butt) = PoolView.stick(table.balls, now, by)
        val held = if (table.inHand == null) finger else table.holding(finger)
        val slid = now.tipped(PoolView.slid(now.tip, finger))
        val kept = table.turned(was, now)

        return listOf(
            listOfNotNull(to.x, to.y, met?.toDouble()), numbers(call?.ball, call?.pocket?.ordinal, table.marked(call)?.number), listOf(tip.x, tip.y, tip.z, butt.x, butt.y, butt.z), listOf(held.x, held.y),
            listOf(PoolView.swept(now.at, finger, then), PoolCue.toward(by * 40 - 20).toDouble()), numbers(slid.aside, slid.above), numbers(kept.ball, kept.pocket), now.with(finger).let { numbers(it.x, it.y) },
            table.struck(now, fast = 1000, astray = by - 0.5).run { numbers(ball, pocket, fast, toward) },
            listOf(PoolView.off(now.at, finger, then, table.strays)) + numbers(PoolView.stroke(finger.y * 20, by * 40, then.y * 20, finger.x * 9000)),
        )
    }

    private fun numbers(vararg told: Int?) = told.map { (it ?: -1).toDouble() }
}
