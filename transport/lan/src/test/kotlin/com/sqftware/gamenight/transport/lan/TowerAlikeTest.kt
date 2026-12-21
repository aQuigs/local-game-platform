package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.table.BlockTower
import com.sqftware.gamenight.table.BlockTower.Stage
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.Stacking
import com.sqftware.gamenight.table.played
import kotlin.random.Random
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** How many ticks of a fall are looked at, which are all of it. */
private const val FALLS = 150

/**
 * How a tower of blocks moves in its holder's hand and what its host is told is worked out by `Timber.kt` and `Stacking.kt` for the app, and by
 * `timber.js` and `stacking.js` for the page. Each screen works out a fall for itself, so both have to come to the same, to the last bit, and have the same
 * hits heard in the same ticks, as they have wood heard to slide as loud, every time their host is told.
 */
class TowerAlikeTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun aWholeGameAndItsFallComeToTheSameToTheLastBitInTheAppAndOnThePage() {
        val built = Stacking.built(Random(SEED))
        val hands = built.played(Random(SEED))
        val starts = listOf(built) + hands.dropLast(1).map { it.shows.next() }
        val toppled = built.toppled(built.spare.first())
        val questions = folder.newFile()
        questions.writeText(((starts zip hands.map { it.steps }) + (toppled to emptyList<String>())).joinToString("") { (start, steps) -> "{\"tower\":${Json.encodeToString(BlockTower.serializer(), start)},\"steps\":$steps}\n" })

        val files = listOf("feel.js", "timber.js", "stacking.js").associateWith { "/browser/$it" } + ("towers.mjs" to "/towers.mjs")
        val answers = folder.answers(questions, files, "towers.mjs").readLines().map { Json.parseToJsonElement(it).jsonObject }

        assertEquals("a game with a fall in the end", listOf(Stage.STOOD, Stage.FELL), hands.map { it.shows.stage }.distinct())
        for ((turn, hand) in hands.withIndex()) assertEquals("turn $turn", hand.told, Json.decodeFromJsonElement(ListSerializer(Piece.serializer()), answers[turn].getValue("told")))
        assertTrue("wood is heard to slide", hands.any { hand -> hand.told.any { it.rubs > 20 } })

        for ((fell, answer) in listOf(hands.last().shows, toppled) zip answers.takeLast(2)) assertFallsAlike(Stacking(fell), answer.getValue("fall").jsonArray)
    }

    private fun assertFallsAlike(fallen: Stacking, fall: JsonArray) {
        assertEquals(FALLS, fall.size)
        for ((tick, page) in fall.map { it.jsonObject }.withIndex()) {
            fallen.tick()
            assertEquals("tick $tick of the fall", fallen.blocks.map { listOf(it.x, it.y, it.z) + it.axes.asList() }, page.getValue("lies").jsonArray.map { block -> block.jsonArray.map { it.jsonPrimitive.double } })
            assertEquals("what is heard of tick $tick", fallen.hits, page.getValue("hits").jsonArray.map { it.jsonPrimitive.int })
        }
        assertTrue("its hits are heard", fall.any { it.jsonObject.getValue("hits").jsonArray.isNotEmpty() })
    }

    private companion object {
        const val SEED = 5
    }
}
