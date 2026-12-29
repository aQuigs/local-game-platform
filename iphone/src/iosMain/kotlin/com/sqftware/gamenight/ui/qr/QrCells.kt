package com.sqftware.gamenight.ui.qr

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import platform.CoreImage.CIContext
import platform.CoreImage.CIFilter
import platform.CoreImage.createCGImage
import platform.CoreImage.filterWithName
import platform.CoreImage.kCIFormatR8
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.dataUsingEncoding
import platform.Foundation.setValue

/** The QR code that reads as [text]: its rows from the top, with true for each dark cell. The light margin around it is not included. */
@OptIn(ExperimentalForeignApi::class)
fun qrCells(text: String): List<List<Boolean>> {
    val made = checkNotNull(CIFilter.filterWithName("CIQRCodeGenerator")).run {
        @Suppress("CAST_NEVER_SUCCEEDS")
        setValue((text as NSString).dataUsingEncoding(NSUTF8StringEncoding), forKey = "inputMessage")
        setValue("M", forKey = "inputCorrectionLevel")
        checkNotNull(outputImage)
    }
    // A pixel for each cell, and one for the margin on each side
    val wide = made.extent.useContents { size.width.toInt() }
    val light = ByteArray(wide * wide)

    light.usePinned { CIContext().render(made, it.addressOf(0), wide.toLong(), made.extent, kCIFormatR8, colorSpace = null) }

    return light.map { it.toInt() == 0 }.chunked(wide).drop(1).dropLast(1).map { it.drop(1).dropLast(1) }
}
