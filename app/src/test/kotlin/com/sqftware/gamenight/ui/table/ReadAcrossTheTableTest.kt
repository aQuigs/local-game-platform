package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher.Companion.keyIsDefined
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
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

/** What is said of each seat, as its points, can be read in every game there is and any that is yet to come, with as many players as it is meant for, on the smallest phone. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h600dp-xhdpi")
class ReadAcrossTheTableTest {
    @get:Rule
    val compose = createComposeRule()

    private var shown by mutableStateOf<Pair<Int, Snapshot>?>(null)

    /** What the first seat sees of a game played at random, when the most is said of any one seat. */
    private fun <S> Game<S>.atItsWordiest(): Snapshot {
        val random = Random(1)
        val played = generateSequence(Match.start(this, usualMost, Rules.DEFAULT.playedBy(this, usualMost), 1)) { it.next(random) }

        return played.take(STEPS).map { it.snapshot(Seat(0)) }.maxBy { snapshot -> (1 until usualMost).maxOfOrNull { seat -> snapshot.view.factsOf(Seat(seat)).sumOf { it.length } } ?: 0 }
    }

    /** How large the smallest print over the other seats is, of which a line is as high as [SmallPrint] has it. */
    private fun smallest(players: Int): Float? {
        val others = (1 until players).map { hasTestTag(seatTag(Seat(it))) }.reduceOrNull { one, other -> one or other } ?: return null

        return compose.onAllNodes(hasAnyAncestor(others) and keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().map { it.layout }
            .filter { it.layoutInput.run { style.lineHeight.isEm && text.isNotEmpty() } }
            .minOfOrNull { with(it.layoutInput.density) { it.multiParagraph.getLineHeight(0).toSp().value } / it.layoutInput.style.lineHeight.value }
    }

    @Test
    fun whatIsSaidOfEachSeatCanBeReadInEveryGame() {
        compose.show {
            shown?.let { (players, snapshot) ->
                val seats = List(players) { SeatUi(Seat(it), "Player $it", toAct = Seat(it) in snapshot.toAct, here = it == 0) }

                key(snapshot) { GameTable(TableUi(snapshot.view, seats, mapOf(Seat(0) to snapshot.moves)), onMove = { _, _ -> }, animated = false) }
            }
        }

        val sizes = ofEveryGame { it to it.atItsWordiest() }.associate { (game, snapshot) ->
            compose.change { shown = game.usualMost to snapshot }

            game.name to smallest(game.usualMost)
        }

        assertEquals("Say less of each seat, or give it another line", emptyMap<String, Float>(), sizes.filterValues { it != null && it < READABLE })
        assertTrue("the sizes are measured", sizes.values.count { it != null } > sizes.size / 2)
    }
}
