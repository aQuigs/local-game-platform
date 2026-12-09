package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.TableView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DrawnTest {
    private val pile = PileId("pile")

    @Test
    fun aCardNotDrawnByItselfIsInTheMiddleOfItsPile() {
        val middle = Lie(Offset(100f, 80f), high = 140f)
        val drawn = Drawn(TableView(emptyList())).apply { piles[pile] = middle }

        assertEquals(middle, drawn[PiecePlace(pile, 3)])
    }

    @Test
    fun aPileWithNoRoomOnScreenIsNowhereOnIt() {
        val drawn = Drawn(TableView(emptyList())).apply { piles[pile] = Lie(Offset(100f, 10f), high = 0f) }

        assertNull(drawn[PiecePlace(pile, 0)])
    }

    @Test
    fun aCardOnItsWayTurnsNoFartherThanItHasTo() {
        val sideways = Lie(Offset.Zero, high = 100f, turn = 90f)
        fun halfway(turn: Float) = sideways.toward(Lie(Offset(10f, 20f), high = 50f, turn), 0.5f)

        assertEquals(Lie(Offset(5f, 10f), high = 75f, turn = 45f), halfway(turn = 0f))
        assertEquals(135f, halfway(turn = -180f).turn, 0.01f)
    }
}
