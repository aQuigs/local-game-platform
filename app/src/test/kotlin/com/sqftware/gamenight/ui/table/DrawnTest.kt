package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Rect
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.TableView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DrawnTest {
    private val pile = PileId("pile")

    @Test
    fun aCardNotDrawnByItselfIsInTheMiddleOfItsPile() {
        val drawn = Drawn(TableView(emptyList())).apply { piles[pile] = Rect(0f, 10f, 200f, 150f) }

        assertEquals(Rect(50f, 10f, 150f, 150f), drawn[CardPlace(pile, 3)])
    }

    @Test
    fun aPileWithNoRoomOnScreenIsNowhereOnIt() {
        val drawn = Drawn(TableView(emptyList())).apply { piles[pile] = Rect(0f, 10f, 200f, 10f) }

        assertNull(drawn[CardPlace(pile, 0)])
    }
}
