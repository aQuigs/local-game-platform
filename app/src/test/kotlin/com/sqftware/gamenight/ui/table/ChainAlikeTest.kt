package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.transport.lan.answers
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Where each domino of a line lies is worked out by [chains] for the app and by `chain.js` for the page, which must come to the same. */
class ChainAlikeTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun asLinesGrow() {
        val lines = listOf(false, true).flatMap { grownLines(count = 200, spins = it).flatten() }
        val questions = folder.newFile().apply { writeText(lines.joinToString("") { line -> "[${Json.encodeToString(line.views().drop(1))},${Json.encodeToString(line.first)}]\n" }) }
        val answers = folder.answers(questions, mapOf("chain.js" to "/browser/chain.js", "chain-alike.mjs" to "/chain-alike.mjs"), "chain-alike.mjs").readLines()

        assertEquals(lines.size, answers.size)
        for ((line, answer) in lines zip answers) {
            val ours = line.chains.flatMap { chain -> chain.laid.ifEmpty { listOf(chain.first) } }.flatMap { listOf(it.middle.x, it.middle.y, it.turn) }

            assertArrayEquals("$line", Json.decodeFromString<FloatArray>(answer), ours.toFloatArray(), 0.01f)
        }
    }
}
