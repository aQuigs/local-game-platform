package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.table.Draft
import com.sqftware.gamenight.table.Form
import com.sqftware.gamenight.table.FormLine
import com.sqftware.gamenight.table.Offer
import kotlin.random.Random
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val SHEETS = 300
private const val KEYS = 40
private const val MOST = 6

/** By what a browser calls them. */
private val NAMED = mapOf("A" to 'A', "Z" to 'Z', " " to ' ', "7" to '7', "Backspace" to Offer.BACK, "Enter" to Draft.NEXT)

/** All that a device's own keyboard may have on a line. */
private val LINES = listOf(" rug  7", "Ro-deo", "r\u00e9sum\u00e9 & co", "ridiculous", "")

/** What a player has written on a form, where they write next and what its host is still to hear are worked out by `Draft` for the app and by `draft.js` for the page, which must come to the same. */
class DraftAlikeTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun asAFormIsFilledInWhileItsHostFallsBehind() {
        val questions = folder.newFile()
        val expected = mutableListOf<String>()

        questions.bufferedWriter().use { asking ->
            for (seed in 1..SHEETS) {
                val random = Random(seed)
                var draft = Draft(at = random.nextInt(3))
                var form = Form(List(3) { FormLine("Line $it", listOf("", "AB").random(random)) })

                asking.appendLine("""{"at":${draft.at}}""")
                expected += ""
                repeat(KEYS) { key ->
                    val (name, typed) = NAMED.entries.random(random)
                    // What it shows now and then catches up with a line, or has it as nobody wrote it, and in the end it is marked
                    if (random.nextInt(4) == 0) form = form.copy(lines = form.lines.mapIndexed { at, line -> if (random.nextBoolean()) line.copy(text = draft.written[at] ?: "C") else line })
                    if (key == KEYS - 1) form = form.copy(lines = form.lines.map { it.copy(mark = "1") })

                    val text = LINES.random(random).takeIf { random.nextInt(5) == 0 }
                    val line = random.nextInt(3)
                    draft = if (text == null) draft.typed(typed, form, MOST) else draft.retyped(line, text, MOST)
                    asking.appendLine("""{${if (text == null) "\"key\":\"$name\"" else "\"line\":$line,\"text\":\"$text\""},"most":$MOST,"form":${Json.encodeToString(Form.serializer(), form)}}""")
                    expected += "${draft.at} ${form.lines.indices.map { draft.text(form, it) }} ${draft.unsent(form).toSortedMap()}"
                }
            }
        }
        val answers = folder.answers(questions, mapOf("draft.js" to "/browser/draft.js", "drafts.mjs" to "/drafts.mjs"), "drafts.mjs")

        for ((question, answer) in questions.readLines() zip (expected zip answers.readLines())) assertEquals(question, answer.first, answer.second)
    }
}
