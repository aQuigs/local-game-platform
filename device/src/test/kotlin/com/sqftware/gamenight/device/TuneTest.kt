package com.sqftware.gamenight.device

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TuneTest {
    private val first = tune(Note(hertz = 441.0, seconds = 0.1))
    private val both = tune(Note(hertz = 441.0, seconds = 0.1), Note(hertz = 882.0, seconds = 0.2))

    @Test
    fun notesFollowOneAnother() {
        assertEquals(4_410 + 8_820, both.size)
        assertEquals(first.toList(), both.take(first.size))
    }

    @Test
    fun aNoteIsHeardWithoutStartlingAndStartsAndEndsInSilence() {
        val loudest = first.maxOf { abs(it.toInt()) }

        assertTrue("$loudest", loudest in Short.MAX_VALUE / 3..Short.MAX_VALUE * 2 / 3)
        assertEquals(listOf<Short>(0, 0), listOf(first.first(), first.last()))
    }

    @Test
    fun aNoteIsAtItsPitch() {
        val rises = first.toList().zipWithNext().count { (one, next) -> one <= 0 && next > 0 }

        assertEquals(441 / 10.0, rises.toDouble(), 1.0)
    }
}
