package com.sqftware.gamenight.iphone

import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.transport.lan.LanNeighborhood
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** An iPhone and another beside it, which here is the same one: over its real network, by what iOS itself announces and finds. */
class NearbyTest {
    private fun neighborhood() = LanNeighborhood(BonjourDirectory(), PhoneNetwork(), port = 0)

    @Test
    fun aTableOpenedOnOneIsFoundAndJoinedOnAnotherAndGoneOnceItCloses() = runBlocking(Dispatchers.Default) {
        withTimeout(60.seconds) {
            val sign = Sign("Zoë", "Hearts")
            val guest = neighborhood()
            fun found() = guest.tables.map { tables -> tables.find { it.sign == sign } }

            neighborhood().open(MutableStateFlow(sign), serve = { line -> line.send("heard ${line.incoming.first()}") }) { typed ->
                assertTrue(typed.value.isNotEmpty(), "it can be typed too")

                val answer = guest.visit(checkNotNull(found().first { it != null })) { line ->
                    line.send("a move")
                    line.incoming.first()
                }
                assertEquals("heard a move", answer)
            }

            found().first { it == null }
        }
        Unit
    }
}
