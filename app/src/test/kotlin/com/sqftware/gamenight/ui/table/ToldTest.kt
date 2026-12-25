package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.stillTable
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.transport.lan.node
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ToldTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val ann = Seat(0)
    private val bea = Seat(1)

    private fun shown(said: String?, about: Seat? = null, hidesMoves: Boolean = true) =
        TableView(emptyList(), said?.let { Notice(it, about) }, hidesMoves = hidesMoves)

    /** The lines that [script] prints, which imports from `told.mjs`. */
    private fun onThePage(script: String) = folder.node(mapOf("told.mjs" to "/browser/told.js"), "--input-type=module", "--eval", script).inputStream.reader().readLines()

    private fun assertTold(expected: List<String>, views: List<TableView>) {
        val inTheApp = views.foldIndexed(emptyList<Notice>()) { at, told, now -> told.hearing(views.getOrNull(at - 1)?.notice, now) }
        val onThePage = onThePage(
            """
            import { hearing } from './told.mjs';
            const views = ${Json.encodeToString(views)};
            console.log(views.reduce((told, now, at) => hearing(told, views[at - 1]?.notice, now), []).map(({ text }) => text).join('\n'));
            """,
        )

        assertEquals(expected, inTheApp.map { it.text })
        assertEquals(expected, onThePage)
    }

    @Test
    fun aTryCameBackWhereItsAnswerLeavesTheTableAsItWasButForWhatIsSaid() {
        fun table(held: String, said: Notice? = null, hidesMoves: Boolean = true) = TableView(listOf(PileView(PileId("pile"), "Pile", PileLayout.HEAP, cards(held))), said, hidesMoves = hidesMoves)
        val tried = table("9C 5H")
        val answers = listOf(
            table("9C 5H", Notice("That can't go there")),
            // Played after all, or where nothing is only a try
            table("9C 5H 6C", Notice("The discards are shuffled into a new deck")),
            table("9C 5H", Notice("That can't go there"), hidesMoves = false),
        )
        val expected = listOf(true, false, false)

        assertEquals(expected, answers.map { it.isRefused(tried) })
        assertEquals(
            expected.map { "$it" },
            onThePage(
                """
                import { isRefused } from './told.mjs';
                const tried = ${Json.encodeToString(tried)};
                console.log(${Json.encodeToString(answers)}.map((now) => isRefused(now, tried)).join('\n'));
                """,
            ),
        )
    }

    @Test
    fun aSnapshotAnswersAMoveOnlyWhereItsSeatIsOfferedMovesAnewSinceThen() {
        val tried = Snapshot(version = 4, TableView(emptyList()), emptyList(), offeredSince = 2, emptySet(), outcome = null)
        val nows = listOf(tried.copy(version = 5, offeredSince = 5), tried.copy(version = 5), tried.copy(offeredSince = 4))
        val expected = listOf(true, false, false)
        fun written(snapshot: Snapshot) = """{"version":${snapshot.version},"offeredSince":${snapshot.offeredSince}}"""

        assertEquals(expected, nows.map { it.answers(tried) })
        assertEquals(
            expected.map { "$it" },
            onThePage("import { answers } from './told.mjs'; console.log([${nows.joinToString { written(it) }}].map((now) => answers(now, ${written(tried)})).join('\\n'));"),
        )
    }

    @Test
    fun aTryIsMadeWhereItGoesOrElseAtWhatItMovesOrTheButtonThatSaysIt() {
        val (hand, pile, dice) = listOf("hand", "pile", "dice").map(::PileId)
        val moves = listOf(Move.Play(hand, listOf(0), pile), Move.Take(pile, hand), Move.Flip(pile, hand), Move.Swap(hand, 0, pile, 1), Move.Roll(dice), Move.Say("pass"), Move.Point(ann))
        val expected = listOf("pile", "hand", "hand", "pile", "dice", "say pass", "")

        assertEquals(expected, moves.map { it.triedAt?.name.orEmpty() })
        assertEquals(expected, onThePage("import { triedAt } from './told.mjs'; console.log(${Json.encodeToString(moves)}.map((move) => triedAt(move)?.name ?? '').join('\\n'));"))
    }

    @Test
    fun whatTheGameSaysIsKeptOnceAndWhatItRefusesIsNot() = assertTold(
        listOf("Nobody can play", "passes", "passes", "passes", "goes first"),
        listOf(
            shown("That can't go there"),
            shown("goes first", ann),
            shown("Not a legal move"),
            shown("goes first", ann),
            shown("passes", ann),
            shown("passes", ann),
            shown("passes", bea),
            shown(null),
            shown("passes", bea),
            shown("Not a legal move"),
            // Nobody has a move to hide
            shown("Not a legal move", hidesMoves = false),
            shown("Nobody can play", hidesMoves = false),
        ),
    )

    @Test
    fun aCountOnItsWayUpIsKeptOnlyAsItEnds() {
        fun counted(text: String, isPassing: Boolean) = shown(null).copy(notice = Notice(text, ann, isPassing = isPassing))

        assertTold(listOf("drops 2 marbles", "goes first"), listOf(counted("goes first", false), counted("drops a marble", true), counted("drops 2 marbles", true), counted("drops 2 marbles", false)))
    }

    @Test
    fun theOldestIsLetGoOfOnceThereIsMuch() = assertTold((39 downTo 10).map { "draws card $it" }, List(40) { shown("draws card $it", ann) })

    @Test
    fun severalSeatsAtOnePhoneKeepWhatAllOfThemAreToldAndOnlyOfTheLatestGame() = runTest {
        val links = listOf(ann, bea).map { WrittenLink(it, shown("is thinking of a word", ann)) }
        val games = MutableStateFlow<List<SeatLink>>(links)
        val told = Told()

        fun say(text: String, to: List<WrittenLink> = links) {
            to.forEach { it.snapshots.value = it.snapshots.value.copy(view = shown(text, ann)) }
            runCurrent()
        }

        fun assertTold(vararg expected: String) = assertEquals(expected.toList(), told.notices.map { it.text })

        backgroundScope.launch { told.follow(games) }
        runCurrent()
        say("XYLEM isn't in the word list", to = links.take(1))
        say("has thought of one")
        assertTold("has thought of one", "is thinking of a word")

        games.value = emptyList()
        runCurrent()
        assertTold("has thought of one", "is thinking of a word")

        // A line that is back goes on where it was
        games.value = links
        runCurrent()
        assertTold("has thought of one", "is thinking of a word")

        games.value = listOf(stillTable(bea, listOf(ann, bea), notice = Notice("goes first", bea)))
        runCurrent()
        assertTold("goes first")
    }
}
