package com.sqftware.gamenight.table

import kotlin.test.Test
import kotlin.test.assertTrue

/** Run on Java and on iOS, which each take an accent off a letter in a way of its own. */
class AccentsTest {
    @Test
    fun anAnswerIsRightWithoutItsAccents() = assertTrue(isAnswer("beyonce", listOf("Beyoncé")) && isAnswer("BEYONCÉ", listOf("Beyonce")))
}
