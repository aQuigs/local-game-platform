package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.table.FingerSpot
import com.sqftware.gamenight.table.FingerSpots
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.transport.lan.answers
import kotlin.random.Random
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Where a spot is, and whether a seat's finger is on it, is worked out by [FingerSpots] and [FingerKept] for the app and by `spots.js` for the page, which must come to the same. */
class SpotsAlikeTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val files = mapOf("spots.js" to "/browser/spots.js", "grips.js" to "/browser/grips.js", "spots-alike.mjs" to "/spots-alike.mjs")

    @Test
    fun whereASpotIsHoweverLongItIsHeld() {
        val spots = (0..8).map { phase -> FingerSpots(listOf(FingerSpot(Seat(0), y = 740), FingerSpot(Seat(1), y = 260)), seconds = 0, phase) } + FingerSpots(listOf(FingerSpot(Seat(0))))
        val asked = spots.flatMap { each -> each.spots.indices.flatMap { index -> (0L..70_000L step 700).map { Triple(each, index, it) } } }
        val questions = folder.newFile().apply {
            writeText(
                asked.joinToString("\n") { (each, index, millis) ->
                    "" + buildJsonObject {
                        put("spots", Json.encodeToJsonElement(Piece.serializer(), each))
                        put("index", index)
                        put("millis", millis)
                    }
                },
            )
        }

        val answers = folder.answers(questions, files, "spots-alike.mjs").readLines()
        for ((question, answer) in asked zip answers) {
            val (each, index, millis) = question
            val (x, y, radius) = each.at(index, millis)

            for ((ours, theirs) in listOf(x, y, radius) zip Json.parseToJsonElement(answer).jsonArray.map { it.jsonPrimitive.double }) assertEquals("$question", ours, theirs, 1e-6)
        }
        assertEquals(asked.size, answers.size)
    }

    @Test
    fun whetherAFingerIsOnIt() {
        val pile = PileId("fingers")
        val (put, letGo) = listOf(true, false).map { Move.Touch(pile, 0, isDown = it) }
        val asking = mutableListOf<JsonElement>()
        val expected = mutableListOf<JsonElement>()

        for (seed in 0 until 400) {
            val random = Random(seed)
            val kept = FingerKept(pile, 0)
            var isDown = random.nextInt(4) == 0
            var now = 0L
            var id = 0L

            for (step in 0 until 40) {
                now += random.nextLong(if (random.nextInt(8) == 0) 4_000 else 300)
                val down = if (random.nextInt(3) == 0) ++id else null
                val up = if (random.nextInt(4) == 0) random.nextLong(id + 1) else null
                val isTaken = random.nextBoolean()
                val isOff = random.nextInt(8) == 0
                val live = if (random.nextInt(6) == 0) emptyList() else listOf(if (isDown) letGo else put)
                val isHolding = random.nextInt(20) == 0

                down?.let { kept.down(it, isOn = true) }
                up?.let { kept.letGo(it, isTaken) }
                if (isOff) kept.letGo()
                val was = isDown
                val move = kept.move(isDown, live, now, isHolding)

                asking += buildJsonObject {
                    put("starts", step == 0)
                    down?.let { put("down", it) }
                    up?.let { put("up", it) }
                    put("isTaken", isTaken)
                    put("off", isOff)
                    put("isDown", was)
                    putJsonArray("live") { live.forEach { add(Json.encodeToJsonElement(Move.serializer(), it)) } }
                    put("now", now)
                    put("isHolding", isHolding)
                }
                expected += buildJsonObject {
                    put("move", move?.let { Json.encodeToJsonElement(Move.serializer(), it) } ?: JsonNull)
                    put("due", kept.due)
                }
                // Most are heard of, and some are lost
                if (move != null && random.nextInt(5) > 0) isDown = !isDown
            }
        }
        for (what in listOf("\"due\":\\d", "\"isDown\":false", "\"spot\":0\\}")) assertTrue("$what comes up", expected.count { "$it".contains(what.toRegex()) } > 50)

        val answers = folder.answers(folder.newFile().apply { writeText(asking.joinToString("\n")) }, files, "spots-alike.mjs").readLines()
        for ((question, answer) in asking zip (expected zip answers)) assertEquals("$question", answer.first, Json.parseToJsonElement(answer.second))
    }
}
