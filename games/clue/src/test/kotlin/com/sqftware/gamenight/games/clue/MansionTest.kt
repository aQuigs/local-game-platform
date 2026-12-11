package com.sqftware.gamenight.games.clue

import com.sqftware.gamenight.table.PileId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MansionTest {
    private fun stepsTo(room: Room, from: PileId) = (1..11).firstOrNull { room.pile in Mansion.reach(from, it, taken = emptySet()) }

    @Test
    fun theHallwayAndTheDoorsAreAsManyAsOnTheBoard() {
        assertEquals(188, Mansion.squares.size)
        assertEquals(17, Mansion.doors.size)
        assertEquals(6, Mansion.starts.values.distinct().size)
    }

    @Test
    fun eachRoomIsAsFarFromTheOthersAsOnTheBoard() {
        val pairs = Room.entries.flatMap { one -> Room.entries.filter { it > one }.map { one to it } }
        val steps = pairs.mapNotNull { (one, other) -> stepsTo(other, one.pile)?.let { "${one.mark}${other.mark}$it" } }

        assertEquals("SH4 SY7 HL8 HY7 HD8 LD4 YB4 BC7 BA6 DA7 DK11 CA4 AK7".split(" ").toSet(), steps.toSet())
    }

    @Test
    fun eachSuspectIsAsFarFromTheNearestRoomAsOnTheBoard() =
        assertEquals(listOf(8, 8, 8, 8, 7, 8), Suspect.entries.map { suspect -> Room.entries.mapNotNull { stepsTo(it, Mansion.starts.getValue(suspect)) }.min() })

    @Test
    fun thingsStandInsideTheirRoomClearOfOtherRooms() {
        val cells = Room.entries.flatMap { room -> room.cell.run { (column until column + columns).flatMap { x -> (row until row + rows).map { y -> x to y } } } }

        assertEquals(cells.distinct(), cells)
        assertTrue(Mansion.squares.values.map(Mansion::cell).none { it.column to it.row in cells })
    }

    @Test
    fun everyStepIsTakenAndNoneTwice() {
        val start = Mansion.starts.getValue(Suspect.SCARLET)

        assertFalse(start in Mansion.reach(start, 2, emptySet()))
        assertEquals(1, Mansion.reach(start, 1, emptySet()).size)
    }

    @Test
    fun aTakenSquareBlocksTheDoorItIsInFrontOf() {
        val door = Mansion.doors.entries.single { it.value == Room.STUDY }.key

        assertEquals(emptySet<PileId>(), Mansion.reach(Room.STUDY.pile, 12, setOf(door)))
        assertFalse(Room.STUDY.pile in Mansion.reach(Room.HALL.pile, 12, setOf(door)))
    }

    @Test
    fun theRoomThatWasLeftCannotBeGoneBackInto() = Room.entries.forEach { assertFalse(it.pile in Mansion.reach(it.pile, 9, emptySet())) }
}
