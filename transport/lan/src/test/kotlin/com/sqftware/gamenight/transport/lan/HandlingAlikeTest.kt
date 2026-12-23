package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.table.Handling
import com.sqftware.gamenight.table.Initial
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.numbered
import kotlin.random.Random
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val HANDS = 300
private const val DECK = 52

/** How a hand lies once it is put otherwise, or its cards have changed, is worked out by `Handling` for the app and by `handling.js` for the page, which must come to the same. */
class HandlingAlikeTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun howeverItIsPutAndWhateverComesAndGoes() {
        val random = Random(1)

        fun List<Int>.some() = filterTo(mutableSetOf()) { random.nextInt(3) == 0 }
        fun Handling.shuffled() = Handling(order.shuffled(random), order.some(), random.nextBoolean())
        fun List<Int>.pieces() = map { Initial(Seat(it)) }

        val questions = folder.newFile()
        val expected = mutableListOf<List<Handling>>()

        questions.bufferedWriter().use { asking ->
            repeat(HANDS) {
                val before = List(DECK) { it }.shuffled(random).take(random.nextInt(1, 9))
                val now = before - before.some() + (DECK until DECK + random.nextInt(3))
                val lies = numbered(before.size, from = random.nextInt(90)).shuffled()
                // With one that has gone since, or without one that has come
                val put = lies.shuffled().run { if (random.nextBoolean()) copy(order = order + 200) else copy(order = order.drop(1)) }
                val other = numbered(before.size, from = lies.numbers.first() + random.nextInt(4)).shuffled()

                asking.appendLine("[${Json.encodeToString(listOf(lies, put, other))},${Json.encodeToString(listOf(before, now))}]")
                expected += listOf(Handling(lies.positions), lies.put(put.order, put.up), lies.over(other), lies.after(before.pieces(), now.pieces()), Handling(lies.movedSince(other).toList()))
            }
        }
        val answers = folder.answers(questions, mapOf("handlings.mjs" to "/handlings.mjs"), "handlings.mjs")

        for ((question, answer) in questions.readLines() zip (expected zip answers.readLines())) assertEquals(question, answer.first, Json.decodeFromString<List<Handling>>(answer.second))
    }
}
