package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.table.Direction
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.transport.lan.answers
import kotlin.random.Random
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Where each domino of a line lies is worked out by [Chain] for the app and by `chain.js` for the page, which must come to the same. */
class ChainAlikeTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun forLinesOfAnyDominoes() {
        val random = Random(1)
        val chains = List(20_000) {
            val direction = listOf(Direction.LEFT, Direction.RIGHT).random(random)
            val tiles = generateSequence(Domino(6, random.nextInt(6))) { Domino(it.second, random.nextInt(7)) }.take(random.nextInt(1, 20)).toList()

            Chain(PileView(PileId("line"), "", PileLayout.CHAIN, tiles, PilePlace.Around(PileId("start"), direction), kind = PieceKind.DOMINO), direction)
        }
        val questions = folder.newFile().apply { writeText(chains.joinToString("") { Json.encodeToString(it.pile) + "\n" }) }
        val answers = folder.answers(questions, mapOf("chain.js" to "/browser/chain.js", "chain-alike.mjs" to "/chain-alike.mjs"), "chain-alike.mjs").readLines()

        assertEquals(chains.size, answers.size)
        for ((chain, answer) in chains zip answers) {
            val ours = chain.laid.flatMap { listOf(it.middle.x, it.middle.y, it.turn) }

            assertArrayEquals("$chain", Json.decodeFromString<FloatArray>(answer), ours.toFloatArray(), 0.01f)
        }
    }
}
