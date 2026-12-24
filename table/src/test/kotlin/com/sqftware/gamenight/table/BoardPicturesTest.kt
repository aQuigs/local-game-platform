package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Test

class BoardPicturesTest {
    @Test
    fun everyPersonHasAPortrait() = assertEquals(Person.entries.map { "FACE_$it" }, Regex("""id="(\w+)"""").findAll(BoardPictures.portraits).map { it.groupValues[1] }.toList())
}
