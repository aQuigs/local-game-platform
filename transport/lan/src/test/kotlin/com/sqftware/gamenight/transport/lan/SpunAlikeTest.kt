package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.table.Quaternion
import com.sqftware.gamenight.table.Ring
import com.sqftware.gamenight.table.Spun
import com.sqftware.gamenight.table.Vector3
import com.sqftware.gamenight.table.spins
import com.sqftware.gamenight.table.spunBetween
import com.sqftware.gamenight.table.toldAsSpin
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** How what spins is turned between two views is worked out by `Spin.kt` for the app and by `spin.js` for the page, which must come to the same, but for the last digit. */
class SpunAlikeTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun seen(turned: List<Int>, spin: List<Int>) = Ring.Marble(0, 0, turned = turned, spin = spin)

    private fun Random.way(most: Double) = List(3) { (nextDouble() * 2 - 1) * most }.let { (x, y, z) -> Vector3(x, y, z) }

    @Test
    fun thePageTurnsWhatSpinsAsTheAppDoesHoweverFast() {
        val random = Random(1)
        // One in three lies still, one spins as slowly as a marble that comes to rest, and one as fast as one that is flicked
        val glides = List(300) { index ->
            val from = seen(Quaternion.NONE.turned(random.way(3.0)).told, random.way(listOf(0.0, 1.0, 200.0)[index % 3]).toldAsSpin)
            val spun = checkNotNull(Quaternion.of(from.turned)).turned(from.spins * (Spun.TICK / 1000.0)).turned(random.way(0.2))

            Triple(from, seen(spun.told, Spun.STILL), random.nextFloat())
        }
        val questions = folder.newFile()

        questions.writeText(glides.joinToString("") { (from, to, by) -> "[${Json.encodeToString(from)},${Json.encodeToString(to)},$by]\n" })
        val answers = folder.answers(questions, mapOf("spin.js" to "/browser/spin.js", "live.js" to "/browser/live.js", "spins.mjs" to "/spins.mjs"), "spins.mjs")

        for ((glide, answer) in glides zip answers.readLines()) {
            val (from, to, by) = glide
            val page = Json.decodeFromString<List<Int>>(answer)

            assertEquals("$from to $to by $by: $page", emptyList<Pair<Int, Int>>(), spunBetween(from, to, by).zip(page).filter { (one, other) -> abs(one - other) > 1 })
        }
    }
}
