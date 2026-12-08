package com.sqftware.gamenight.ui.qr

import com.google.zxing.qrcode.decoder.Decoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QrCellsTest {
    private fun read(cells: List<List<Boolean>>) = Decoder().decode(cells.map { it.toBooleanArray() }.toTypedArray()).text

    @Test
    fun aCodeReadsAsTheTextItWasMadeFrom() {
        listOf("http://192.168.1.20:29452", "Game Night").forEach { assertEquals(it, read(qrCells(it))) }
    }

    @Test
    fun theLongestAddressThereIsMakesACodeOfFewEnoughCellsToScanAcrossATable() {
        val cells = qrCells("http://192.168.100.200:65535")

        assertTrue("${cells.size}", cells.size <= 29)
    }
}
