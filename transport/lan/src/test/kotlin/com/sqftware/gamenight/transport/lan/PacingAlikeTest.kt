package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.platform.Pacing
import kotlin.math.ceil
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.DurationUnit
import kotlin.time.TestTimeSource
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val LINES = 4
private const val VIEWS = 300

/** How long a guest holds each view that the host says when it made is worked out by `Pacing` for the app and by `pacing.js` for the page, which must come to the same. */
class PacingAlikeTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun overLinesThatJitterAndStall() {
        val questions = folder.newFile()
        val expected = mutableListOf<Double>()

        questions.bufferedWriter().use { asking ->
            for (on in 1..LINES) {
                val random = Random(on)
                val clock = TestTimeSource()
                val origin = clock.markNow()
                val pacing = Pacing(clock)
                var at = 0L
                var came = 0L
                var now = 0L

                repeat(VIEWS) {
                    // A tick of a board, or a step after a pause or a quiet spell, now and then late and never before the one before it,
                    // and now and then one the host does not say when it made
                    at += listOf(66L, 66, 66, 66, 1_500, 12_000).random(random)
                    came = maxOf(came, at + 40 + random.nextLong(150) + if (random.nextInt(10) == 0) 400 else 0)
                    val made = at.takeIf { random.nextInt(8) > 0 }
                    val canAct = random.nextBoolean()
                    clock += (maxOf(came, now) - now).milliseconds
                    now = maxOf(came, now)

                    val wait = pacing.wait(made, origin + came.milliseconds, canAct).toDouble(DurationUnit.MILLISECONDS)
                    asking.appendLine("""{"on":$on,"made":$made,"came":$came,"canAct":$canAct,"now":$now}""")
                    expected += wait

                    val held = ceil(wait).toLong().coerceAtLeast(0)
                    clock += held.milliseconds
                    now += held
                }
            }
        }
        val answers = folder.answers(questions, mapOf("pacing.js" to "/browser/pacing.js", "pacings.mjs" to "/pacings.mjs"), "pacings.mjs")

        for ((question, answer) in questions.readLines() zip (expected zip answers.readLines())) {
            assertEquals(question, answer.first, answer.second.toDouble(), 0.001)
        }
    }
}
