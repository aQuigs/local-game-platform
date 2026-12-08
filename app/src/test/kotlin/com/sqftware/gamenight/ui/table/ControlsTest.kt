package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.PilePlace
import com.sqftware.gamenight.cards.PileView
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.platform.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ControlsTest {
    private val ann = Seat(0)
    private val bea = Seat(1)

    private fun destination(seat: Seat? = null, layout: PileLayout = PileLayout.STACK, label: String = "Pile", place: PilePlace = PilePlace.AtSeat): String? {
        val to = PileView(PileId("to", seat), label, layout, emptyList(), place)
        val seats = listOf(SeatUi(ann, "Ann", toAct = true, here = true), SeatUi(bea, "Bea", toAct = false, here = false))

        return TableUi(TableView(listOf(to)), seats, emptyMap()).destination(CardMove.Play(PileId("from"), listOf(0), to.id), by = ann)
    }

    @Test
    fun aPlayNamesWhereItGoesOnlyByWhatTheTableShows() {
        assertEquals("pile", destination())
        assertNull("a row's name is not shown", destination(layout = PileLayout.ROW))
        assertNull(destination(label = ""))
        assertNull("a seat plays to its own place in the middle", destination(ann, place = PilePlace.InMiddle))
    }

    @Test
    fun anotherSeatsPileIsToldByWhoseItIs() {
        assertEquals("Bea", destination(bea, PileLayout.SPREAD))
        assertNull("not by the player's own name", destination(ann, PileLayout.SPREAD))
    }
}
