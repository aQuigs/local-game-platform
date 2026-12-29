package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Test

class NumeralTest {
    @Test
    fun countsAreToldInWords() =
        assertEquals(listOf("no", "one", "nineteen", "twenty", "forty-two", "one hundred", "two hundred forty"), listOf(0, 1, 19, 20, 42, 100, 240).map(::numeral))

    @Test
    fun soArePlaces() =
        assertEquals(listOf("first", "fifth", "twelfth", "thirteenth", "twentieth", "twenty-second", "fortieth"), listOf(1, 5, 12, 13, 20, 22, 40).map(::ordinal))
}
