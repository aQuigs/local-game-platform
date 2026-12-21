package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.SlotScreen
import com.sqftware.gamenight.table.SlotScreen.Bonus
import com.sqftware.gamenight.table.SlotScreen.Bubbles
import com.sqftware.gamenight.table.SlotScreen.FreeGames
import com.sqftware.gamenight.table.SlotScreen.LineWin
import com.sqftware.gamenight.table.SlotScreen.Reel
import kotlin.random.Random
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** When each thing in the spin on a machine's screen happens is worked out by `SlotScreen` for the app and by `reels.js` for the page, which must come to the same. */
class SlotsAlikeTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val random = Random(1)

    private fun some(most: Int) = List(random.nextInt(most + 1)) { random.nextInt(20) }.distinct()

    private fun screen(): SlotScreen {
        val pays = if (random.nextBoolean()) 0 else random.nextInt(1, 20_000)

        return SlotScreen(
            List(5) { Reel("TJGSYHFRHSYC", random.nextInt(12), "RRRS") },
            held = (1..4).filter { random.nextInt(5) == 0 },
            wilds = some(4),
            lines = List(if (pays > 0) random.nextInt(1, 4) else 0) { LineWin(it, "11111", 3, pays) },
            pays = pays,
            bet = listOf(50, 100, 1_000).random(random),
            free = FreeGames(1, 10, isOver = random.nextInt(8) == 0).takeIf { random.nextInt(4) == 0 },
            bonus = Bonus(5, isOver = random.nextBoolean()).takeIf { random.nextInt(8) == 0 },
            bubbles = Bubbles(blown = some(3), bursts = some(2)),
            isStill = random.nextInt(8) == 0,
            isHurried = random.nextInt(5) == 0,
        )
    }

    @Test
    fun thePageTimesEverySpinAsTheAppDoes() {
        val asked = List(500) { screen() }
        val questions = folder.newFile()

        questions.writeText(asked.joinToString("") { "${Json.encodeToString(Piece.serializer(), it)}\n" })
        val answers = folder.answers(questions, mapOf("slotted.mjs" to "/slotted.mjs"), "slotted.mjs").readLines().filter { it.isNotEmpty() }

        assertEquals(asked.size, answers.size)
        for ((screen, answer) in asked zip answers) {
            val app = screen.times?.run { stops + listOf(stood, wild, pays, done, isBig) }.orEmpty() + screen.millis

            assertEquals("$screen", app.joinToString(",", "[", "]"), answer)
        }
    }
}
