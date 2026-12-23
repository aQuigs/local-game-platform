package com.sqftware.gamenight.table

import com.sqftware.gamenight.table.Drawing.Companion.CLEAR
import com.sqftware.gamenight.table.Drawing.Companion.LIFT
import com.sqftware.gamenight.table.Drawing.Companion.SIDE
import com.sqftware.gamenight.table.Drawing.Companion.UNDO
import com.sqftware.gamenight.table.Drawing.Companion.pen
import org.junit.Assert.assertEquals
import org.junit.Test

class DrawingTest {
    private fun drawn(vararg done: Int) = Drawing() + done.toList()

    private fun lines(vararg done: Int) = drawn(*done).lines.map { it.points }

    @Test
    fun aLineGoesOnUntilThePencilIsLifted() = assertEquals(listOf(listOf(1, 2, 3), listOf(4)), lines(1, 2, 3, LIFT, 4))

    @Test
    fun undoingTakesBackTheLastLineEvenOneStillBeingDrawn() {
        assertEquals(listOf(listOf(1)), lines(1, LIFT, 2, 3, LIFT, UNDO))
        assertEquals(listOf(listOf(1), listOf(4)), lines(1, LIFT, 2, 3, UNDO, 4))
        assertEquals(emptyList<List<Int>>(), lines(UNDO))
    }

    @Test
    fun aBlankSheetCanBeTakenBackToo() {
        assertEquals(listOf(listOf(3)), lines(1, LIFT, 2, CLEAR, 3))
        assertEquals(listOf(listOf(1), listOf(2), listOf(3)), lines(1, LIFT, 2, CLEAR, CLEAR, UNDO, 3))
    }

    @Test
    fun aLineIsInTheColorOfThePenLastTakenUp() {
        val drawing = drawn(1, LIFT, pen(2), 3, LIFT, pen(1), pen(0), 4, LIFT, 5, UNDO, CLEAR, UNDO, pen(3))

        assertEquals(listOf(DrawnLine(listOf(1)), DrawnLine(listOf(3), pen = 2), DrawnLine(listOf(4))), drawing.lines)
        assertEquals(listOf(0, 3), listOf(drawn(1), drawing).map { it.penInHand })
    }

    @Test
    fun whatNoPenDoesIsLeftOut() = assertEquals(listOf(listOf(0, SIDE * SIDE - 1)), lines(0, pen(Dye.entries.size), SIDE * SIDE, SIDE * SIDE - 1))

    @Test
    fun whatIsSentTwiceIsDrawnOnceAndNothingIsDrawnAfterAGap() {
        val drawing = Drawing(listOf(1, 2, 3))

        assertEquals(Drawing(listOf(1, 2, 3, 4)), drawing.with(from = 1, listOf(2, 3, 4)))
        for (from in listOf(-1, 4)) assertEquals(drawing, drawing.with(from, listOf(5, 6, 7, 8, 9)))
        assertEquals(drawing, drawing.with(from = 0, listOf(1)))
    }

    @Test
    fun aDrawingStopsGrowing() = assertEquals(Drawing(List(100_000) { 1 }), Drawing() + List(110_000) { 1 })

    @Test
    fun aPointIsWhereItWasPut() {
        val corner = Drawing.point(across = 1f, down = 0f)

        assertEquals(listOf(1f, 0f), listOf(Drawing.across(corner), Drawing.down(corner)))
        assertEquals(LIFT, Drawing.point(across = 0.5f, down = 1.1f))
    }
}
