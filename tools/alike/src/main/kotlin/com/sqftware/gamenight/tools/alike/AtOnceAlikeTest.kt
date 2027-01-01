package com.sqftware.gamenight.tools.alike

import com.sqftware.gamenight.table.AtOnce
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.atOnce
import com.sqftware.gamenight.table.fewestAndMost
import com.sqftware.gamenight.table.gamesHere
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.transport.lan.answers
import kotlin.random.Random
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val STEPS = 60

/** Of the moves a seat is offered at each step, how many are asked about besides the one it makes. */
private const val TRIED = 4

/** What a guest's own move shows at once is worked out by `TableView.atOnce` and `Snapshot.ahead` for the app and by `atonce.js` for the page, which must come to the same. */
class AtOnceAlikeTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun inAGame() {
        val questions = folder.newFile()
        val expected = mutableListOf<Pair<String, JsonElement>>()

        questions.bufferedWriter().use { asking ->
            var told = ""

            fun ask(question: Map<String, Any?>, answer: JsonElement) {
                asking.appendLine("${json(question)}")
                expected += told to answer
            }

            for (game in gamesHere) {
                for (players in game.fewestAndMost) {
                    val random = Random(players.toLong())

                    generateSequence(Match.start(game, players, Rules.DEFAULT, seed = 1)) { match ->
                        match.onward ?: match.able.randomOrNull(random)?.let { seat ->
                            val shown = match.snapshot(seat)
                            val made = checkNotNull(shown.sensibleMove(random))

                            told = "${game.name}, $players players, version ${match.version}"
                            ask(mapOf("showing" to mapOf("view" to Json.encodeToJsonElement(TableView.serializer(), shown.view), "moves" to shown.moves, "offeredSince" to shown.offeredSince, "atOnce" to shown.atOnce)), JsonNull)
                            for (move in shown.moves.shuffled(random).take(TRIED)) ask(mapOf("move" to move), shown.view.told(shown.view.atOnce(move)))
                            ask(mapOf("made" to made, "seen" to shown.version), shown.ahead(made, shown.version).let { ahead -> shown.view.told(ahead?.let { AtOnce(it.view, it.unsure.orEmpty()) }, ahead) })
                            match.play(seat, made, match.version)
                        } ?: match.takeIf { it.timer != null }?.timeUp()
                    }.take(STEPS).last()
                }
            }
        }
        val answers = folder.answers(questions, mapOf("atonce.js" to "/browser/atonce.js", "offer.js" to "/browser/offer.js", "chips.js" to "/browser/chips.js", "slides.js" to "/browser/slides.js", "atonces.mjs" to "/atonces.mjs"), "atonces.mjs")

        for ((question, answer) in questions.readLines() zip (expected zip answers.readLines())) {
            val (told, app) = answer.first
            assertEquals("$told: $question".take(2_000), app, Json.parseToJsonElement(answer.second))
        }
    }

    /** What changed of this view, as the page's answer has it, and for a snapshot shown [ahead] what it offers. */
    private fun TableView.told(made: AtOnce?, ahead: Snapshot? = null): JsonElement {
        if (made == null) return JsonNull

        val piles = made.view.piles.map { it.told() }.filterIndexed { at, pile -> pile != piles[at].told() }
        val told = mapOf("piles" to piles, "unsure" to made.unsure.map { "${it.pile.key}@${it.position}" }.sorted())

        return json(if (ahead == null) told else told + ("moves" to ahead.moves))
    }

    private fun PileView.told() = json(mapOf("pile" to id, "pieces" to pieces, "chips" to chips, "gaps" to gaps.sorted(), "faded" to faded.sorted(), "rolls" to rolls, "counts" to counts, "places" to places, "liked" to liked?.sorted()))
}
