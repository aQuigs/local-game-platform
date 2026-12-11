package com.sqftware.gamenight.table

import com.sqftware.gamenight.table.Drawing.Companion.CLEAR
import com.sqftware.gamenight.table.Drawing.Companion.LIFT
import com.sqftware.gamenight.table.Drawing.Companion.SIDE
import com.sqftware.gamenight.table.Drawing.Companion.UNDO
import org.junit.Assert.assertEquals
import org.junit.Test

class DrawingTest {
    private fun lines(vararg done: Int) = (Drawing() + done.toList()).lines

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
    fun whatNoPencilDoesIsLeftOut() = assertEquals(listOf(listOf(0, SIDE * SIDE - 1)), lines(0, -4, SIDE * SIDE, SIDE * SIDE - 1))

    @Test
    fun whatIsSentTwiceIsDrawnOnceAndNothingIsDrawnAfterAGap() {
        val drawing = Drawing(listOf(1, 2, 3))

        assertEquals(Drawing(listOf(1, 2, 3, 4)), drawing.with(from = 1, listOf(2, 3, 4)))
        for (from in listOf(-1, 4)) assertEquals(drawing, drawing.with(from, listOf(5, 6, 7, 8, 9)))
        assertEquals(drawing, drawing.with(from = 0, listOf(1)))
    }

    @Test
    fun aDrawingStopsGrowing() = assertEquals(Drawing(List(20_000) { 1 }), Drawing() + List(30_000) { 1 })

    @Test
    fun aPointIsWhereItWasPut() {
        val corner = Drawing.point(across = 1f, down = 0f)

        assertEquals(listOf(1f, 0f), listOf(Drawing.across(corner), Drawing.down(corner)))
        assertEquals(LIFT, Drawing.point(across = 0.5f, down = 1.1f))
    }
}
