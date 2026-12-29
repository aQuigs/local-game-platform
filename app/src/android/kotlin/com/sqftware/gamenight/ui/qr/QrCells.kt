package com.sqftware.gamenight.ui.qr

import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder

/** The QR code that reads as [text]: its rows from the top, with true for each dark cell. The light margin around it is not included. */
fun qrCells(text: String): List<List<Boolean>> {
    val cells = Encoder.encode(text, ErrorCorrectionLevel.M).matrix

    return List(cells.height) { y -> List(cells.width) { x -> cells[x, y].toInt() == 1 } }
}
