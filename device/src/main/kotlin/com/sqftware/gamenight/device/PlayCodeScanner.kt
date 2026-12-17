package com.sqftware.gamenight.device

import android.app.Activity
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.sqftware.gamenight.platform.CodeScanner

/** Google's scanner, which Play services shows over the [activity], so the app needs no camera permission. */
class PlayCodeScanner(private val activity: Activity) : CodeScanner {
    private val scanner by lazy { GmsBarcodeScanning.getClient(activity, GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()) }

    override suspend fun scan() = scanner.startScan().resultOrNull("PlayCodeScanner", "Play services could not scan a code")?.rawValue
}
