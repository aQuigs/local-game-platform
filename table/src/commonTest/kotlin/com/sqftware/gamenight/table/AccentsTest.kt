package com.sqftware.gamenight.table

import kotlin.test.Test
import kotlin.test.assertTrue

/** Run on Java, iOS and Linux, which each take an accent off a letter in a way of its own. */
class AccentsTest {
    // Too short a name for a letter of it to be let pass as a slip
    @Test
    fun anAnswerIsRightWithoutItsAccents() = assertTrue(isAnswer("jose", listOf("José")) && isAnswer("JOSÉ", listOf("Jose")))
}
