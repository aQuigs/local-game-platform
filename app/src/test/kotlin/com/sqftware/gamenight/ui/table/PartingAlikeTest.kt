package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.dominoPile
import com.sqftware.gamenight.transport.lan.answers
import kotlin.random.Random
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** How a chain that parts lies in its lane is worked out by [Lane] for the app and by `parting.js` for the page, which must come to the same. */
class PartingAlikeTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val random = Random(1)

    private fun chain(name: String, isBegun: Boolean, place: PilePlace) = dominoPile(PileId(name), "", PileLayout.CHAIN, if (isBegun) listOf(Domino(1, 1)) else emptyList(), place)

    /** One that parts so many [times], each time where a branch ends that has begun beside others that all have. */
    private fun chains(times: Int): List<PileView> = (1..times).fold(listOf(chain("0", isBegun = true, PilePlace.AtSeat))) { chains, time ->
        val from = Lane(chains, seat = null, hand = null).ends.randomOrNull(random) ?: return chains
        val isFilled = random.nextInt(4) > 0

        chains + List(random.nextInt(2, 5)) { chain("$time.$it", isFilled || it > 0 && random.nextBoolean(), PilePlace.Branch(from.id)) }
    }

    private val all = List(2_000) { chains(random.nextInt(9)) }

    @Test
    fun forAnyChainThatParts() {
        val expected = all.map { chains ->
            val lane = Lane(chains, seat = null, hand = null)

            listOf(lane.partings.map { (from, others) -> (listOf(from) + others).map { it.id.name } }, listOf(lane.ends.map { it.id.name }), ENDS_ABREAST.map { listOf("${lane.rows(it)}") })
        }
        val questions = folder.newFile().apply { writeText(all.joinToString("") { "${Json.encodeToString(it)}\n" }) }
        val answers = folder.answers(questions, mapOf("parting.js" to "/browser/parting.js", "parting-alike.mjs" to "/parting-alike.mjs"), "parting-alike.mjs").readLines()

        assertEquals(expected, answers.map { Json.decodeFromString<List<List<List<String>>>>(it) })
    }

    @Test
    fun everyEndHasRoomOfItsOwnClearOfThePartings() {
        for (chains in all) for (abreast in ENDS_ABREAST) {
            val lane = Lane(chains, seat = null, hand = null)
            val places = lane.places(abreast)
            val parting = lane.partings.sumOf { it.others.size }

            assertEquals("$chains", lane.ends.size, places.toSet().size)
            assertTrue("$chains", places.all { (column, row) -> column < abreast && row < lane.rows(abreast) && (column >= 2 || row >= parting) })
        }
    }
}
