package com.sqftware.gamenight.platform

import org.junit.Assert.assertEquals
import org.junit.Test

class KeptSoundsTest {
    private val done = mutableListOf<String>()
    private var canStart = true
    private val sounds = KeptSounds(
        start = { heard, volume, _ -> "$heard".takeIf { canStart }?.also { done += "start $it at $volume" } },
        change = { voice, volume, pace -> done += "$voice at $volume and $pace" },
        stop = { done += "stop $it" },
    )

    private fun kept(act: () -> Unit): List<String> {
        done.clear()
        act()

        return done.toList()
    }

    @Test
    fun aSoundIsStartedOnceThenChangedAndStopped() {
        val roll = allHeard.first { it.isSoundOfPlay }

        assertEquals(listOf("start $roll at 0.5"), kept { sounds.keep(roll, 0.5f, 1f) })
        assertEquals(listOf("$roll at 0.7 and 2.0"), kept { sounds.keep(roll, 0.7f, 2f) })
        assertEquals(listOf("stop $roll"), kept { sounds.keep(roll, 0f, 1f) })
        assertEquals("one that is not kept has nothing to stop", emptyList<String>(), kept { sounds.keep(roll, 0f, 1f) })
    }

    @Test
    fun oneThatCannotStartYetIsTriedAgain() {
        val roll = allHeard.first { it.isSoundOfPlay }
        canStart = false
        sounds.keep(roll, 1f, 1f)
        canStart = true

        assertEquals(listOf("start $roll at 1.0"), kept { sounds.keep(roll, 1f, 1f) })
    }
}
