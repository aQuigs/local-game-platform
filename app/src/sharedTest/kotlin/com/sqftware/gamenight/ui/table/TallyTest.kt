package com.sqftware.gamenight.ui.table

import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** What most of six dice come to, over the rest of them, at a full table. */
@RunWith(AndroidJUnit4::class)
class TallyTest {
    @get:Rule
    val compose = createComposeRule()

    private val kept = PileId("kept")
    private val loose = PileId("loose")
    private val seats = (0..7).map { SeatUi(Seat(it), "Player $it", toAct = false, here = it == 0) }

    private val SemanticsNodeInteraction.bounds get() = getUnclippedBoundsInRoot()

    private fun DpRect.overlaps(other: DpRect) = left < other.right && other.left < right && top < other.bottom && other.top < bottom

    private fun assertClear(size: DpSize, count: Int) {
        fun dice(id: PileId, count: Int) = PileView(id, "", PileLayout.SPREAD, List(count) { Die(5) }, kind = PieceKind.DIE)
        val facts = listOf(Fact("First to", "10,000")) + seats.map { Fact("Score", "9,950", setOf(it.seat)) }
        val view = TableView(listOf(dice(kept, count).copy(tally = "+2,950"), dice(loose, 6 - count).copy(place = PilePlace.InMiddle)), Notice("rolls two 5s, worth 100", Seat(0)), facts)

        compose.show {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) {
                GameTable(TableUi(view, seats, emptyMap()), onMove = { _, _ -> }, animated = false)
            }
        }

        val tally = compose.onNodeWithText("+2,950", useUnmergedTree = true).bounds
        val row = compose.onNodeWithTag(pileTag(kept)).bounds

        assertTrue("on the screen: $tally", tally.left >= 0.dp && tally.right <= size.width)
        assertFalse("over the dice: $tally and $row", tally.overlaps(row))
        for (seat in seats) {
            assertFalse("over ${seat.name}", tally.overlaps(compose.onNodeWithText(seat.name, useUnmergedTree = true).bounds))
        }
        assertTrue("room to lift a die", compose.onNodeWithTag(pileTag(loose)).bounds.top - row.bottom >= Lift)
    }

    // Less what the bars of the system take
    private val small = DpSize(360.dp, 568.dp)

    @Test
    fun onASmallPhoneItIsClearOfAllElse() = assertClear(small, count = 3)

    @Test
    fun onASmallPhoneItIsClearOfAllElseOverAsManyDiceAsCanBeKept() = assertClear(small, count = 5)

    @Test
    fun onAPhoneOnItsSideItIsClearOfAllElse() = assertClear(DpSize(640.dp, 336.dp), count = 3)
}
