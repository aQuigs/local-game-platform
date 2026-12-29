package com.sqftware.gamenight.ui.qr

import kotlin.test.Test
import kotlin.test.assertEquals

class QrCellsTest {
    private val eye = listOf("#######", "#.....#", "#.###.#", "#.###.#", "#.###.#", "#.....#", "#######")

    @Test
    fun aCodeHasAnEyeInAllOfItsCornersButTheLast() {
        val cells = qrCells("http://192.168.100.200:65535")
        val far = cells.size - eye.size

        fun corner(top: Int, left: Int) = cells.subList(top, top + eye.size).map { row -> row.subList(left, left + eye.size).joinToString("") { if (it) "#" else "." } }

        assertEquals(listOf(true, true, true, false), listOf(corner(0, 0), corner(0, far), corner(far, 0), corner(far, far)).map { it == eye })
        assertEquals(listOf(cells.size), cells.map { it.size }.distinct())
    }
}
