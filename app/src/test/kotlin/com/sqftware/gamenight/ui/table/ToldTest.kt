package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.stillTable
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat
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

    private fun assertTold(expected: List<String>, views: List<TableView>) {
        val inTheApp = views.foldIndexed(emptyList<Notice>()) { at, told, now -> told.hearing(views.getOrNull(at - 1)?.notice, now) }
        val script = """
            import { hearing } from './told.mjs';
            const views = ${Json.encodeToString(views)};
            console.log(views.reduce((told, now, at) => hearing(told, views[at - 1]?.notice, now), []).map(({ text }) => text).join('\n'));
        """
        val onThePage = folder.node(mapOf("told.mjs" to "/browser/told.js"), "--input-type=module", "--eval", script).inputStream.reader().readLines()

        assertEquals(expected, inTheApp.map { it.text })
        assertEquals(expected, onThePage)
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
