package com.sqftware.gamenight.table

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** Run on Java and on iOS: what each screen works out for itself, with nobody told what came of it, is the same on both, to the last bit. */
class ShownAlikeTest {
    @Test
    fun aTowerFallsTheSame() {
        val built = Stacking.built(Random(5))
        val fall = Stacking(built.toppled(built.spare.first()))
        var all = 0L

        repeat(150) {
            fall.tick()
            for (block in fall.blocks) for (each in listOf(block.x, block.y, block.z) + block.axes.asList()) all = all * 31 + each.toRawBits()
            for (hit in fall.hits) all = all * 31 + hit
        }

        assertEquals(7709644365844921880, all)
    }

    @Test
    fun magnetsLeaveEveryFilingInTheSamePlace() {
        val grooming = Grooming(1)
        for (entry in Grooming.stroke(40.0 to 90.0, 60.0 to 20.0, 20.0 to 40.0)) grooming.add(entry)
        while (grooming.isWaiting) grooming.step()

        assertEquals(-6983956185270786739, listOf(grooming.x, grooming.y, grooming.c, grooming.s).flatMap { it.asList() }.fold(0L) { all, each -> all * 31 + each.toRawBits() })
    }
}
