package com.sqftware.gamenight.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Run on Java and on iOS, which each deflate in a way of its own, and read what the other did. */
class PackedAlikeTest {
    private val text = "a ball rolls, ".repeat(5_000)

    @Test
    fun whatIsPackedIsReadBackWhole() = assertEquals(text, unpacked(packed(text)))

    @Test
    fun whatJavaPackedIsRead() = assertEquals("rolling rolling rolling", unpacked("eJwrys/JycxLVyhCpQFuRQkm"))

    @Test
    fun whatWasNeverPackedOrComesToTooMuchIsNot() {
        assertNull(unpacked("never packed"))
        assertNull(unpacked(packed(" ".repeat(3 * 1024 * 1024))))
    }
}
