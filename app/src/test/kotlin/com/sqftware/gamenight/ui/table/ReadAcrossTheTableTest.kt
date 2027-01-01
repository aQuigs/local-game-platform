package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsMatcher.Companion.keyIsDefined
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.change
import com.sqftware.gamenight.layout
import com.sqftware.gamenight.ofEveryGame
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.next
import com.sqftware.gamenight.table.playedBy
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val STEPS = 60

/** In sp, the smallest print that can be read across a table. */
private const val READABLE = 10.5f

private val TALL = 600.dp

/** How high a table is before and after a message of a few lines, or whatever else comes and goes, and meanwhile. */
private val HEIGHTS = listOf(TALL, 480.dp, 360.dp, TALL)

/** What is on a table can be read in every game there is and any that is yet to come, with as many players as it is meant for, on the smallest phone. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h600dp-xhdpi")
class ReadAcrossTheTableTest {
    @get:Rule
    val compose = createComposeRule()

    private var shown by mutableStateOf<Pair<Int, Snapshot>?>(null)
    private var height by mutableStateOf(TALL)

    /** How often the table was drawn anew, rather than gone on with. */
    private var drawn by mutableIntStateOf(0)

    private fun showTable() = compose.show {
        shown?.let { (players, snapshot) ->
            val seats = List(players) { SeatUi(Seat(it), "Player $it", toAct = Seat(it) in snapshot.toAct, here = it == 0) }

            key(drawn) { Box(Modifier.height(height)) { GameTable(TableUi(snapshot.view, seats, mapOf(Seat(0) to snapshot.moves)), onMove = { _, _ -> }, animated = false) } }
        }
    }

    /** What the first seat sees of a game played at random, a step at a time. */
    private fun <S> Game<S>.played(): List<Snapshot> {
        val random = Random(1)
        val steps = generateSequence(Match.start(this, usualMost, Rules.DEFAULT.playedBy(this, usualMost), 1)) { it.next(random) }

        return steps.take(STEPS).map { it.snapshot(Seat(0)) }.toList()
    }

    /** How long the most is that is said of any one seat across the table. */
    private fun Snapshot.wordiness(of: Game<*>) = (1 until of.usualMost).maxOfOrNull { seat -> view.factsOf(Seat(seat)).sumOf { it.length } } ?: 0

    private fun texts(among: SemanticsMatcher = hasAnyAncestor(isRoot())) =
        compose.onAllNodes(among and keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().map { it.layout }.filter { it.layoutInput.text.isNotEmpty() }

    /** How large the smallest print over the other seats is, of which a line is as high as [SmallPrint] has it. */
    private fun smallest(players: Int): Float? {
        val others = (1 until players).map { hasTestTag(seatTag(Seat(it))) }.reduceOrNull { one, other -> one or other } ?: return null

        return texts(hasAnyAncestor(others)).filter { it.layoutInput.style.lineHeight.isEm }
            .minOfOrNull { with(it.layoutInput.density) { it.multiParagraph.getLineHeight(0).toSp().value } / it.layoutInput.style.lineHeight.value }
    }

    /** How wide the words of each text would be on one line, which tells how large they are drawn, whatever size was asked for. */
    private fun sizes() = texts().map { it.layoutInput.text.text to it.multiParagraph.maxIntrinsicWidth }

    @Test
    fun whatIsSaidOfEachSeatCanBeReadInEveryGame() {
        showTable()

        val sizes = ofEveryGame { game -> game to game.played().maxBy { it.wordiness(game) } }.associate { (game, snapshot) ->
            compose.change {
                drawn++
                shown = game.usualMost to snapshot
            }

            game.name to smallest(game.usualMost)
        }

        assertEquals("Say less of each seat, or give it another line", emptyMap<String, Float>(), sizes.filterValues { it != null && it < READABLE })
        assertTrue("the sizes are measured", sizes.values.count { it != null } > sizes.size / 2)
    }

    @Test
    fun whatIsOnATableIsAsLargeAsWhenDrawnAnewInEveryGame() {
        showTable()

        // The step at which the seats, of which most say the same as before, have the least to match any more
        val small = ofEveryGame { game -> game to game.played().zipWithNext().maxBy { (before, after) -> before.wordiness(game) - after.wordiness(game) } }.associate { (game, steps) ->
            fun sizesAt(height: Dp): List<Pair<String, Float>> {
                compose.change { this.height = height }

                return sizes()
            }

            steps.toList().forEach { compose.change { shown = game.usualMost to it } }
            val live = HEIGHTS.map(::sizesAt)
            val fresh = HEIGHTS.map { height ->
                compose.change { drawn++ }

                sizesAt(height)
            }

            game.name to fresh.flatten().zip(live.flatten()).filter { (anew, before) -> anew != before }.map { (anew) -> anew.first }
        }

        assertEquals("Words that size themselves are a SizedText", emptyMap<String, List<String>>(), small.filterValues { it.isNotEmpty() })
    }
}
