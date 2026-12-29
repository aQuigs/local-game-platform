package com.sqftware.gamenight.iphone

import com.sqftware.gamenight.platform.CodeScanner
import kotlin.coroutines.resume
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureMetadataOutput
import platform.AVFoundation.AVCaptureMetadataOutputObjectsDelegateProtocol
import platform.AVFoundation.AVCaptureOutput
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVMetadataMachineReadableCodeObject
import platform.AVFoundation.AVMetadataObjectTypeQRCode
import platform.AVFoundation.requestAccessForMediaType
import platform.CoreGraphics.CGPointMake
import platform.UIKit.UIAction
import platform.UIKit.UIButton
import platform.UIKit.UIColor
import platform.UIKit.UIViewController
import platform.darwin.dispatch_get_main_queue

/** By the camera, on a sheet over the app. Where there is no camera that the app may use, the sheet says so. */
object CameraScanner : CodeScanner {
    override suspend fun scan(): String? {
        val screen = top() ?: return null
        val isAllowed = suspendCancellableCoroutine { asked -> AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { asked.resume(it) } }
        val sheet = ScanSheet(if (isAllowed) AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo) else null)

        screen.presentViewController(sheet, animated = true, completion = null)

        try {
            return sheet.code.await()
        } finally {
            // Whoever wanted the code may be gone, as when a link opens a table meanwhile
            if (sheet.presentingViewController != null) sheet.dismissViewControllerAnimated(true, completion = null)
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private class ScanSheet(private val camera: AVCaptureDevice?) : UIViewController(null, null), AVCaptureMetadataOutputObjectsDelegateProtocol {
    /** Null once its player has given up. */
    val code = CompletableDeferred<String?>()

    private val session = AVCaptureSession()
    private val seen = AVCaptureVideoPreviewLayer(session = session).apply { videoGravity = AVLayerVideoGravityResizeAspectFill }
    private val label = label("To scan a code, let Game Night use the camera in Settings.")

    /** For a phone on its side, where the sheet fills the screen and cannot be swiped away. */
    private val giveUp = UIButton.systemButtonWithPrimaryAction(UIAction.actionWithTitle("Cancel", image = null, identifier = null) { code.complete(null) })

    /** In turn: each takes a while, and iOS wants them off the main thread. */
    private val filming = CoroutineScope(Dispatchers.IO.limitedParallelism(1))

    override fun viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = UIColor.blackColor

        val input = camera?.let { AVCaptureDeviceInput.deviceInputWithDevice(it, error = null) }
        if (input == null) view.addSubview(label) else film(input)
        view.addSubview(giveUp)
    }

    private fun film(input: AVCaptureDeviceInput) {
        val codes = AVCaptureMetadataOutput()

        session.addInput(input)
        session.addOutput(codes)
        codes.setMetadataObjectsDelegate(this, dispatch_get_main_queue())
        // Which it can tell only as a part of the session
        codes.metadataObjectTypes = listOf(AVMetadataObjectTypeQRCode)
        view.layer.addSublayer(seen)
        filming.launch { session.startRunning() }
    }

    override fun viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        label.setFrame(view.bounds)
        seen.setFrame(view.bounds)
        giveUp.sizeToFit()
        giveUp.setCenter(view.safeAreaLayoutGuide.layoutFrame.useContents { CGPointMake(origin.x + 48, origin.y + 32) })
        // Both count the four ways alike
        view.window?.windowScene?.let { seen.connection?.videoOrientation = it.interfaceOrientation }
    }

    override fun captureOutput(output: AVCaptureOutput, didOutputMetadataObjects: List<*>, fromConnection: AVCaptureConnection) {
        val read = didOutputMetadataObjects.filterIsInstance<AVMetadataMachineReadableCodeObject>().firstNotNullOfOrNull { it.stringValue } ?: return

        code.complete(read)
    }

    override fun viewDidDisappear(animated: Boolean) {
        super.viewDidDisappear(animated)
        code.complete(null)
        filming.launch { session.stopRunning() }
    }
}
