package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.table.Drawing
import com.sqftware.gamenight.table.Grooming
import com.sqftware.gamenight.table.scribbled
import kotlin.random.Random
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Where magnets leave each filing is worked out by `Grooming.kt` for the app and by `grooming.js` for the page, and nobody is told it, so both have to come to the same to the last bit. */
class GroomingAlikeTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun magnetsLeaveEveryFilingInTheSamePlaceInTheAppAndOnThePage() {
        val drawings = listOf(Drawing(), scribbled(Random(1), hands = 1), scribbled(Random(2), hands = 4))
        val questions = folder.newFile()
        questions.writeText(drawings.withIndex().joinToString("") { (sheet, drawing) -> "{\"sheet\":$sheet,\"done\":${drawing.done}}\n" })

        val answers = folder.answers(questions, listOf("grooming.js", "drawing.js", "live.js").associateWith { "/browser/$it" } + ("groomings.mjs" to "/groomings.mjs"), "groomings.mjs").readLines()

        assertEquals(drawings.size, answers.size)
        for ((sheet, answer) in answers.withIndex()) {
            val grooming = Grooming(sheet).apply { drawings[sheet].done.forEach(::add); while (isWaiting) step() }
            val here = listOf(grooming.x, grooming.y, grooming.c, grooming.s).map { floats -> floats.map { it.toRawBits() } } + listOf(grooming.by.map { it.toInt() })

            assertTrue("magnets of sheet $sheet move hair", drawings[sheet].size == 0 || grooming.by.count { it != Grooming.NOBODY } > 500)
            assertEquals("sheet $sheet", here, Json.parseToJsonElement(answer).jsonArray.map { numbers -> numbers.jsonArray.map { it.jsonPrimitive.int } })
        }
    }
}
