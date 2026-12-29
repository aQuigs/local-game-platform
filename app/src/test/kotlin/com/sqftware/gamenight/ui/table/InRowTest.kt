package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.ofEveryGame
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.anyRules
import com.sqftware.gamenight.table.isFor
import com.sqftware.gamenight.table.next
import com.sqftware.gamenight.transport.lan.answers
import kotlin.random.Random
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val GAMES = 2L
private const val STEPS = 80

/** From how many players on the others are in one row that scrolls, as their owner asked: four or more of them side by side are too crowded. */
private const val MANY = 5

/** The others at a table of [MANY] or more are in one row that scrolls, all game long, in every game there is and any that is yet to come, by [TablePlan.scrolls] in the app and by `inrow.js` on the page, and what they play is in as many rows in view under it. */
class InRowTest {
    @get:Rule
    val folder = TemporaryFolder()

    /** Why everyone is in view at once instead. A new game is only for here if what each player has is there to compare with the rest. */
    private val excused = mapOf(
        "Indian Poker" to "everyone bets on the cards of all the others",
        "Kemps" to "everyone watches how the others handle their hands",
        "Old Maid" to "everyone watches how a hand is held out",
        "Labyrinth" to "everyone tilts a maze of their own at once, with no hand free to scroll",
        "Twister" to "everyone has their fingers on a mat of their own at once",
    )

    /** What the first seat sees of [game] in each of a few games played at random, with so many [players]. */
    private fun <S> played(game: Game<S>, players: Int): List<Sequence<TableView>> = (1..GAMES).map { seed ->
        val random = Random(seed)
        // First by those that most tables have
        val rules = (if (seed == 1L) Rules.DEFAULT else game.anyRules(random)).fitted(game.options, players)

        generateSequence(Match.start(game, players, rules, seed)) { it.next(random) }.take(STEPS).map { it.snapshot(Seat(0)).view }
    }

    @Test
    fun soManyOthersAreInOneRowInEveryGame() {
        val inView = mutableSetOf<String>()
        val questions = folder.newFile()
        val expected = mutableListOf<String>()

        questions.bufferedWriter().use { asking ->
            ofEveryGame { game ->
                for (players in setOf(MANY, game.usualMost, game.players.last).filter { it >= MANY && game.isFor(it) }) for (views in played(game, players)) {
                    val asked = views.mapNotNull { view ->
                        val plan = TablePlan(view, List(players) { SeatUi(Seat(it), "", toAct = false, here = it == 0) })

                        // Nobody is across the table where a score sheet, or a mat of each player's own, says who is at it
                        if (plan.farRows.all { it.groups.isEmpty() }) return@mapNotNull null

                        "${JsonArray(listOf(Json.encodeToJsonElement(TableView.serializer(), view), JsonPrimitive(players)))}" to
                            "${plan.scrolls} ${if (plan.scrolls) plan.farMiddle.joinToString("+") { "${it.groups.size}" } else ""}"
                    }.toList()

                    assertTrue("${game.name} with $players stays in one row or in view all game long", asked.distinctBy { it.second }.size <= 1)
                    synchronized(expected) {
                        if (asked.any { (_, rows) -> rows.startsWith("false") }) inView += game.name
                        asked.forEach { (question) -> asking.appendLine(question) }
                        expected += asked.map { it.second }
                    }
                }
            }
        }
        val page = folder.answers(questions, mapOf("inrow-alike.mjs" to "/inrow-alike.mjs"), "inrow-alike.mjs").readLines()

        assertEquals("Have ${MANY - 1} or more others in one row in the game's every view, or say why they are all in view", excused.keys, inView)
        assertEquals("the page has as many in one row as the app", expected, page)
    }
}
