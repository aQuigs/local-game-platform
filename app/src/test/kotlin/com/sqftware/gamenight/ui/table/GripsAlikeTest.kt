package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.sqftware.gamenight.games.twister.Mats
import com.sqftware.gamenight.games.twister.Twister
import com.sqftware.gamenight.table.Mat
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.transport.lan.answers
import kotlin.random.Random
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val GAMES = 600
private const val STEPS = 60
private const val SLOP = 8f

/** Which finger each pointer on a mat is, and what that makes, is worked out by [Grips] for the app and by `grips.js` for the page, which must come to the same. */
class GripsAlikeTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val ann = Seat(0)
    private val size = Size(400f, 600f)

    @Test
    fun forFingersThatDoAnything() {
        val questions = folder.newFile()
        val expected = mutableListOf<JsonElement>()

        questions.bufferedWriter().use { asking ->
            for (game in 0 until GAMES) {
                val random = Random(game)
                val way = if (game % 2 == 0) Mats.SHARED else Mats.EACH
                val board = Twister.board(ann.takeIf { way == Mats.EACH })
                val dots = DotsOf { size }
                val grips = Grips(board, setOf(ann), dots, SLOP)
                val down = mutableMapOf<Long, Offset>()
                var match = Match.start(Twister, 3, Rules.DEFAULT.with(Twister.mats, way.ordinal), seed = game.toLong())
                var now = 0L

                asking.appendLine("""{ "seat": 0, "slop": $SLOP }""")
                expected += Json.parseToJsonElement("null")

                fun near(spot: Int, by: Float) = dots.center(spot) + Offset(random.nextFloat() - 0.5f, random.nextFloat() - 0.5f) * by

                for (step in 0 until STEPS) {
                    now += random.nextLong(if (random.nextInt(8) == 0) 2_000 else 150)
                    val shown = match.snapshot(ann)
                    val pile = shown.view.piles.firstOrNull { it.id == board } ?: break
                    val mat = pile.pieces.single() as Mat
                    val live = if (random.nextInt(6) == 0) emptyList() else shown.moves.filterIsInstance<Move.Touch>()
                    val isHolding = random.nextInt(40) == 0
                    val called = (0 until Mat.DOTS).filter { Mat.colorOf(it) == mat.call.dye }

                    val event = when (random.nextInt(10)) {
                        in 0..3 -> (down.keys.maxOrNull() ?: 0L).plus(1).let { id ->
                            val at = near(if (random.nextInt(3) == 0) random.nextInt(Mat.DOTS) else called.random(random), by = 60f)
                            down[id] = at
                            grips.down(id, at, now)
                            listOf("down" to id to at)
                        }
                        in 4..5 -> down.keys.randomOrNull(random)?.let { id ->
                            val at = if (random.nextBoolean()) down.getValue(id) + Offset(random.nextFloat() * 6, 0f) else near(called.random(random), by = 40f)
                            down[id] = at
                            grips.moved(id, at, now)
                            listOf("moved" to id to at)
                        }.orEmpty()
                        6 -> down.keys.randomOrNull(random)?.takeIf { random.nextInt(3) == 0 }?.let { id ->
                            grips.up(listOf(id), now)
                            listOf("up" to id to down.remove(id)!!)
                        }.orEmpty()
                        7 -> if (down.size > 1 && random.nextInt(4) == 0) {
                            grips.up(down.keys.toList(), now)
                            down.map { (id, at) -> "taken" to id to at }.also { down.clear() }
                        } else {
                            emptyList()
                        }
                        else -> emptyList()
                    }

                    val made = grips.moves(mat, pile.rolls.single(), mapOf(ann to live), now, isHolding).map { it.second as Move.Touch }

                    asking.appendLine(
                        "" + buildJsonObject {
                            putJsonArray("events") {
                                for ((what, at) in event) addJsonArray {
                                    add(what.first)
                                    add(what.second)
                                    add(at.x)
                                    add(at.y)
                                }
                            }
                            put("mat", Json.encodeToJsonElement(Piece.serializer(), mat))
                            put("spins", pile.rolls.single())
                            putJsonArray("live") { live.forEach { add(Json.encodeToJsonElement(Move.serializer(), it)) } }
                            put("now", now)
                            put("isHolding", isHolding)
                        },
                    )
                    expected += buildJsonObject {
                        putJsonArray("made") { made.forEach { add(Json.encodeToJsonElement(Move.serializer(), it)) } }
                        put("taken", grips.taken)
                        put("due", grips.due)
                    }

                    for (move in made) match = match.play(ann, move, match.version) ?: match
                    val other = if (match.state.isSpinning || random.nextInt(6) > 0) null else match.seats.drop(1).flatMap { seat -> match.snapshot(seat).moves.filterIsInstance<Move.Touch>().filter { it.isDown }.map { seat to it } }.randomOrNull(random)
                    match = when {
                        match.state.isSpinning -> if (random.nextInt(4) == 0) match.timeUp() else match
                        other != null -> match.play(other.first, other.second, match.version) ?: match
                        else -> match
                    }
                }
            }
        }
        val said = expected.map { "$it" }
        for (what in listOf("\"taken\":\\d", "\"due\":\\d", "\"spot\":\\d+\\}", "\"isDown\":false")) {
            assertTrue("$what comes up", said.count { it.contains(what.toRegex()) } > 50)
        }

        val answers = folder.answers(questions, mapOf("grips.js" to "/browser/grips.js", "grips-alike.mjs" to "/grips-alike.mjs"), "grips-alike.mjs")
        for ((question, answer) in questions.readLines() zip (expected zip answers.readLines())) assertEquals(question, answer.first, Json.parseToJsonElement(answer.second))
    }
}
