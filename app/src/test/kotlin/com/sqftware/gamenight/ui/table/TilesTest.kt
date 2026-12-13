package com.sqftware.gamenight.ui.table

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.table.NumberTile
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TileColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TilesTest {
    private fun tiles(vararg numbers: Int) = numbers.map { NumberTile(TileColor.RED, it) }

    /** A rack that these were dealt to. */
    private fun rack(vararg numbers: Int) = emptyList<RackPlace>().holding(tiles(*numbers))

    private val List<RackPlace>.shown get() = filter { it.position != null }.map { it.piece }

    @Test
    fun aNewHandIsAsItCame() {
        assertEquals(tiles(9, 2, 5), rack(9, 2, 5).shown)
        assertEquals(tiles(9, 2, 5), rack(1, 13).holding(tiles(9, 2, 5), isLaying = true).shown)
    }

    @Test
    fun aTileThatIsDrawnComesLast() = assertEquals(tiles(9, 2, 5, 1), rack(9, 2, 5).holding(tiles(2, 5, 9, 1)).shown)

    @Test
    fun aHandThatIsDealtAnewIsAsItCameThoughSomeOfItWasInTheLast() {
        val dealt = tiles(1, 2, 3, 4, 9, 11, 13)

        assertEquals(dealt, rack(9, 2, 5).holding(dealt).shown)
        assertEquals("but not one that is filled up", tiles(9, 2, 1, 3, 4, 11, 13), rack(9, 2, 5).holding(dealt, refills = true).shown)
    }

    @Test
    fun aTileThatIsLaidAndTakenBackHasItsPlace() {
        fun laid(vararg left: Int, isLaying: Boolean = true) = rack(9, 2, 5).holding(tiles(*left), isLaying)

        assertEquals(tiles(9, 2, 5), laid(9, 5).holding(tiles(9, 5, 2)).shown)
        assertEquals("not once its turn is over", tiles(9, 5, 2), laid(9, 5, isLaying = false).holding(tiles(9, 5, 2)).shown)
        assertEquals("even the last of them", tiles(9, 2, 5), laid().holding(tiles(5, 2, 9)).shown)
    }

    @Test
    fun ofThreeAlikeEachPlayedLeavesItsPlaceAndComesBackToIt() {
        fun List<RackPlace>.positions() = map { it.position }
        val rack = rack(7, 1, 7, 2, 7)

        val one = rack.holding(tiles(1, 7, 2, 7), isLaying = true) { it == 0 }
        assertEquals(listOf(null, 0, 1, 2, 3), one.positions())
        val two = one.holding(tiles(1, 2, 7), isLaying = true) { it == 1 }
        assertEquals(listOf(null, 0, null, 1, 2), two.positions())
        assertEquals("the one that is back is the last in the hand", listOf(3, 0, null, 1, 2), two.holding(tiles(1, 2, 7, 7), isLaying = true).positions())
    }

    @Test
    fun aHandThatIsHiddenKeepsItsOrder() {
        val hidden = emptyList<RackPlace>().holding(List(3) { null })
        assertEquals(listOf(0, 1, 2), hidden.map { it.position })

        val racks = Racks()
        racks[Seat(0)] = rack(9, 2, 5)
        racks[Seat(0)] = hidden
        assertEquals(rack(9, 2, 5), racks[Seat(0)])
    }

    private fun sets(count: Int, length: Int) = List(count) { PileView(PileId("set$it"), "Set", PileLayout.JOINED, List(length) { NumberTile(TileColor.RED, it + 1) }, kind = PieceKind.NUMBER_TILE) }

    private val room = DpSize(336.dp, 240.dp)

    private fun SetsPlan.names() = lines.map { line -> line.map { it.id.name } }

    @Test
    fun setsFitOnASmallPhoneHoweverManyOrLong() {
        for (count in 1..24) {
            val plan = SetsPlan.of(sets(count, length = 4), room)

            assertTrue("$count sets", (plan.piece * 1.36f + Gap) * plan.lines.size - Gap <= room.height)
        }
        for (length in 3..13) {
            val (long) = sets(1, length)
            val plan = SetsPlan.of(listOf(long), room)

            assertTrue("$length long", plan.width(long) <= room.width + 0.01.dp && plan.piece >= 29.dp)
        }
    }

    @Test
    fun setsStayInTheirLinesAsOthersGrow() {
        val before = SetsPlan.of(sets(4, length = 3), room)
        assertEquals(listOf(listOf("set0", "set1"), listOf("set2", "set3")), before.names())

        val grown = SetsPlan.of(sets(1, length = 5) + sets(4, length = 3).drop(1), room, before)
        assertEquals("only the one it left no room", listOf(listOf("set0"), listOf("set2", "set3"), listOf("set1")), grown.names())
        assertEquals(before.piece, grown.piece)
    }

    @Test
    fun setsAreLaidOutAnewBeforeTheirPiecesAreDrawnNarrower() {
        val before = SetsPlan.of(sets(9, length = 3), room)
        val grown = SetsPlan.of(sets(9, length = 3).take(4) + sets(9, length = 4).drop(4), room, before)

        assertEquals(SetsPlan.of(grown.lines.flatten(), room).piece, grown.piece)
    }

    @Test
    fun piecesAreDrawnWiderAgainOnlyWhereTheyWouldBeMuchWider() {
        val full = SetsPlan.of(sets(12, length = 5), room)
        val wider = generateSequence(12) { it - 1 }.map { SetsPlan.of(sets(it, length = 5), room) }.first { it.piece > full.piece }

        assertEquals(full.piece, SetsPlan.of(wider.lines.flatten(), room, full).piece)
        assertTrue(SetsPlan.of(sets(2, length = 3), room, full).piece > full.piece)
    }
}
