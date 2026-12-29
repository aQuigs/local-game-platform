package com.sqftware.gamenight.games.woolywilly

import com.sqftware.gamenight.exact.hypot
import com.sqftware.gamenight.table.Drawing
import com.sqftware.gamenight.table.Grooming
import com.sqftware.gamenight.table.Seat

// In millimeters across the card and down it

/** How far it is around his head, about, and how far down his hair may be to be on him rather than in the heap under his chin. */
internal const val AROUND = 210.0
private const val CHIN = 90f

private val Int.x get() = Drawing.across(this) * Grooming.WIDE
private val Int.y get() = Drawing.down(this) * Grooming.HIGH

/** How far a hand that did all this went with its magnet down. */
internal val Drawing.far: Double get() = lines.sumOf { line -> line.points.zipWithNext { from, to -> hypot(to.x - from.x, to.y - from.y) }.sum() }

/** How many hairs each seat was the last to move that are on him, once all of this is drawn on that [card]. */
internal fun Drawing.placed(card: Int): Map<Seat, Int> {
    val grooming = Grooming(card)

    done.forEach { entry ->
        grooming.add(entry)
        while (grooming.isWaiting) grooming.step()
    }

    return (0 until Grooming.COUNT).filter { grooming.by[it] != Grooming.NOBODY && grooming.y[it] < CHIN }.groupingBy { Seat(grooming.by[it].toInt()) }.eachCount()
}

/** What the magnet of [seat] does that is put down at the first of these places and goes on to each of the others. It [stays] there, or is lifted. */
internal fun stroke(seat: Int, vararg places: Pair<Double, Double>, stays: Boolean = false): List<Int> =
    (Grooming.stroke(*places) + listOfNotNull(Drawing.LIFT.takeUnless { stays })).map { Drawing.byHand(seat, it) }
