package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.table.HorseRace
import com.sqftware.gamenight.table.HorseRace.Companion.LANES
import com.sqftware.gamenight.table.HorseRace.Companion.MARKS
import com.sqftware.gamenight.table.HorseRace.Companion.MILLIS
import com.sqftware.gamenight.table.HorseRace.Companion.margin
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** How far each horse of a race has come is worked out by `HorseRace` for the app and by `track.js` for the page, which must come to the same. */
class RacedAlikeTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val random = Random(1)

    private fun race(isPhoto: Boolean) = HorseRace(1, "The Derby", List(LANES) { "Horse $it" }, List(LANES) { horse -> List(MARKS - 1) { random.nextInt(-50, 500) } + (if (isPhoto) 10 else 100) * horse })

    @Test
    fun thePageHasEveryHorseWhereTheAppDoes() {
        val asked = listOf(true, false).map(::race).flatMap { race -> List(400) { race to it * MILLIS / 399 } }
        val questions = folder.newFile()

        questions.writeText(asked.joinToString("") { (race, millis) -> "[${Json.encodeToString(race)},$millis]\n" })
        val answers = folder.answers(questions, mapOf("raced.mjs" to "/raced.mjs"), "raced.mjs").readLines().filter { it.isNotEmpty() }

        assertEquals(asked.size, answers.size)
        for ((question, answer) in asked zip answers) {
            val (race, millis) = question
            val (lengths, others) = Json.decodeFromString<List<List<String>>>(answer)

            assertTrue("$race after $millis ms: $lengths", race.lengths(millis.toFloat()).zip(lengths).all { (app, page) -> abs(app - page.toFloat()) < 0.01f })
            assertEquals(listOf("${race.isPhoto}", race.order.joinToString(), "$MILLIS", margin(millis / 1_000f)), others)
        }
    }
}
