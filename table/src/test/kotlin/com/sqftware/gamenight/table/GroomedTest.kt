package com.sqftware.gamenight.table

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val SHEET = 3

class GroomedTest {
    private fun groomed(entries: List<Int>) = Grooming(SHEET).apply { entries.forEach(::add); while (isWaiting) step() }

    private fun Grooming.near(x: Double, y: Double, far: Double = 9.0) = (0 until Grooming.COUNT).count { hypot(this.x[it] - x, this.y[it] - y) < far }

    private fun assertSame(expected: Grooming, actual: Grooming) = assertSame("", expected, actual)

    private fun assertSame(told: String, expected: Grooming, actual: Grooming) {
        assertArrayEquals(told, expected.x, actual.x, 0f)
        assertArrayEquals(expected.y, actual.y, 0f)
        assertArrayEquals(expected.c, actual.c, 0f)
        assertArrayEquals(expected.by, actual.by)
    }

    private fun Groomed.settle() {
        repeat(5_000) { if (isMoving) tick() }
        assertFalse(isMoving)
        tick()
    }

    @Test
    fun aMagnetCarriesMostOfItsHairAndLeavesItWhereItIsLifted() {
        val way = Grooming.stroke(70.0 to 97.0, 73.0 to 60.0, 71.0 to 30.0, 60.0 to 14.0, 42.0 to 9.0).map { Drawing.byHand(0, it) }
        val carried = groomed(way)
        val left = (0 until Grooming.COUNT).count { carried.y[it] < 66 } - carried.near(42.0, 9.0)

        assertTrue("a tuft comes along", carried.near(42.0, 9.0) > 500)
        // As in a film of the toy, where a fifth of it was left on the way
        assertTrue("some of it breaks off", left in carried.near(42.0, 9.0) / 12..carried.near(42.0, 9.0) / 2)
        assertSame(carried, groomed(way + Drawing.byHand(0, Drawing.LIFT)))
    }

    @Test
    fun hairStaysOnTheCardAndClearOfItsNose() {
        val over = groomed(scribbled(Random(4), hands = 2).done + Grooming.stroke(70.0 to 97.0, 34.0 to 48.0, 0.0 to 0.0, 77.0 to 0.0).map { Drawing.byHand(0, it) })

        assertTrue((0 until Grooming.COUNT).all { over.x[it] in 0f..Grooming.WIDE.toFloat() && over.y[it] in 0f..Grooming.HIGH.toFloat() })
        assertTrue((0 until Grooming.COUNT).all { hypot(over.x[it] - 34.6, over.y[it] - 48.6) > 1.69 })
    }

    @Test
    fun strokesFarApartComeToTheSameInAnyOrder() {
        for (apart in listOf(0.5, 1.6)) {
            val left = Grooming.stroke(10.0 to 97.0, 8.0 to 60.0, apart = apart).map { Drawing.byHand(0, it) }
            val right = Grooming.stroke(66.0 to 97.0, 68.0 to 60.0, apart = apart).map { Drawing.byHand(1, it) }

            assertSame(groomed(left + right), groomed(right.zip(left).flatMap { (one, other) -> listOf(one, other) } + left.drop(right.size)))
        }
    }

    @Test
    fun aHandsOwnStrokesShowBeforeTheHostTellsOfThemAndStayAsTheyAre() {
        val strokes = Grooming.stroke(40.0 to 97.0, 38.0 to 62.0) + Drawing.LIFT
        val groomed = Groomed(SHEET, hand = 1)

        strokes.forEach(groomed::draw)
        groomed.settle()
        val atOnce = groomed(strokes.map { Drawing.byHand(1, it) })
        assertSame(atOnce, groomed.shown)

        groomed.tell(Drawing(strokes.map { Drawing.byHand(1, it) }))
        groomed.settle()
        assertSame(atOnce, groomed.shown)
    }

    @Test
    fun everyScreenComesToTheSameAsTheHostHasItWhoeverDrewWhat() {
        val drawing = scribbled(Random(7), hands = 3)
        val own = drawing.by(1).done.toMutableList()
        val drawer = Groomed(SHEET, hand = 1)
        val watcher = Groomed(SHEET)

        // Each batch is heard of a few frames after it was drawn
        for (upTo in 0..drawing.size + 60 step 6) {
            repeat(3) { if (own.isNotEmpty()) drawer.draw(own.removeFirst()) }
            val heard = Drawing(drawing.done.take((upTo - 60).coerceAtLeast(0)))
            // The host has not heard of what is yet to be drawn
            if (heard.by(1).size <= drawing.by(1).size - own.size) drawer.tell(heard)
            watcher.tell(heard)
            repeat(4) { listOf(drawer, watcher).forEach { it.tick() } }
        }
        listOf(drawer, watcher).forEach { it.tell(drawing) }
        listOf(drawer, watcher).forEach { it.settle() }

        assertSame(groomed(drawing.done), watcher.shown)
        assertSame(watcher.shown, drawer.shown)
    }

    @Test
    fun aScreenThatComesBackCatchesUpAndDrawsOn() {
        val before = scribbled(Random(9), hands = 2)
        val more = Grooming.stroke(20.0 to 97.0, 24.0 to 50.0) + Drawing.LIFT
        val groomed = Groomed(SHEET, hand = 1)

        groomed.tell(before)
        assertTrue(groomed.isFarBehind)
        groomed.settle()
        assertFalse(groomed.isFarBehind)

        more.forEach(groomed::draw)
        groomed.settle()
        val after = Drawing(before.done + more.map { Drawing.byHand(1, it) })
        assertSame(groomed(after.done), groomed.shown)

        groomed.tell(after)
        repeat(5) { groomed.tick() }
        assertSame("as it was drawn, all the while the host catches up", groomed(after.done), groomed.shown)
    }

    /** Its last hair is then as far from the magnet as it can hang. */
    @Test
    fun aTuftIsCarriedStraightUpFromTheBottomOfTheHeap() {
        val groomed = Groomed(18, hand = 0)

        (listOf(Drawing.LIFT) + (101 downTo 41 step 3).map { Grooming.point(55.0, it.toDouble()) }).forEach(groomed::draw)
        groomed.settle()
        assertTrue(groomed.shown.by.any { it.toInt() == 0 })
    }

    @Test
    fun aGameResumedFromALittleEarlierIsShownAsItIsNow() {
        val before = scribbled(Random(9), hands = 2)
        val resumed = Drawing(before.done.dropLast(20)) + (Grooming.stroke(20.0 to 97.0, 24.0 to 50.0) + Drawing.LIFT).map { Drawing.byHand(1, it) }

        for (next in listOf(Drawing(before.done.dropLast(20)), resumed)) {
            val groomed = Groomed(SHEET, hand = 1)
            groomed.tell(before)
            groomed.settle()
            groomed.tell(next)
            groomed.settle()
            assertSame(groomed(next.done), groomed.shown)
        }
    }

    @Test
    fun hairThatAnotherMagnetHadFirstGlidesToWhereTheHostHasIt() {
        val here = Grooming.stroke(40.0 to 97.0, 30.0 to 60.0) + Drawing.LIFT
        val there = Grooming.stroke(44.0 to 97.0, 60.0 to 60.0) + Drawing.LIFT
        val groomed = Groomed(SHEET, hand = 0)
        here.forEach(groomed::draw)
        groomed.settle()

        val all = there.map { Drawing.byHand(1, it) } + here.map { Drawing.byHand(0, it) }
        var told = 0
        var was = List(Grooming.COUNT) { groomed.x(it) to groomed.y(it) }
        var farthest = 0f
        while (told < all.size || groomed.isMoving) {
            // As fast as a hand goes
            told = minOf(told + 1, all.size)
            groomed.tell(Drawing(all.take(told)))
            groomed.tick()
            val now = List(Grooming.COUNT) { groomed.x(it) to groomed.y(it) }
            farthest = maxOf(farthest, was.zip(now).maxOf { (from, to) -> hypot(to.first - from.first, to.second - from.second) })
            was = now
        }

        // The two tufts end some 50 mm apart, of which it goes a fifth at first
        assertTrue("$farthest mm in a frame", farthest in 2f..12f)
        assertTrue((0 until Grooming.COUNT).all { groomed.x(it) == groomed.shown.x[it] })
    }

    @Test
    fun whatTheHostNeverTookIsLeftOutOnceItTakesNoMore() {
        val groomed = Groomed(SHEET, hand = 0)

        Grooming.stroke(40.0 to 97.0, 38.0 to 62.0).forEach(groomed::draw)
        groomed.settle()
        assertTrue(groomed.shown.by.any { it.toInt() == 0 })

        groomed.forget()
        groomed.settle()
        assertSame(Grooming(SHEET), groomed.shown)
    }

    @Test
    fun oneDrawingIsOfManyHands() {
        val point = Drawing.point(0.5f, 0.25f)
        val drawing = Drawing().with(0, listOf(point, Drawing.LIFT), hand = 0).with(0, listOf(point + 1), hand = 4).with(1, listOf(Drawing.LIFT, point), hand = 0)

        assertEquals(listOf(point, Drawing.LIFT, point), drawing.by(0).done)
        assertEquals(listOf(point + 1), drawing.by(4).done)
        assertEquals("one that lacks any before it is not taken", drawing, drawing.with(5, listOf(point), hand = 4))
        assertEquals("nor what no hand does", drawing, drawing.with(1, listOf(-50, Int.MIN_VALUE, Int.MAX_VALUE), hand = 4))
        assertEquals("nor is what another device says of nobody", drawing, drawing + listOf(Int.MIN_VALUE, Int.MAX_VALUE, 1_000_000))
        assertTrue(abs(Drawing.across(Drawing.doneBy(drawing.done[2])) - 0.5f) < 0.002f)
    }
}
