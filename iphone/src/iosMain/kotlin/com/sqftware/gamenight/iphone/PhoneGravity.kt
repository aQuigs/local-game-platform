package com.sqftware.gamenight.iphone

import com.sqftware.gamenight.platform.Gravity
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import platform.CoreMotion.CMMotionManager
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIInterfaceOrientationLandscapeLeft
import platform.UIKit.UIInterfaceOrientationLandscapeRight
import platform.UIKit.UIInterfaceOrientationPortraitUpsideDown

/** As the phone feels it with all its sensors. */
class PhoneGravity : Gravity {
    private val motion = CMMotionManager()

    @OptIn(ExperimentalForeignApi::class)
    override val up: Flow<Gravity.Up>? = if (!motion.deviceMotionAvailable) null else callbackFlow {
        StayingTurned.begin()
        motion.deviceMotionUpdateInterval = 1.0 / 60
        motion.startDeviceMotionUpdatesToQueue(NSOperationQueue.mainQueue) { felt, _ ->
            // iOS tells which way things fall, in the axes of the phone as it is held upright
            val (x, y, z) = felt?.gravity?.useContents { Triple(-x.toFloat(), -y.toFloat(), -z.toFloat()) } ?: return@startDeviceMotionUpdatesToQueue

            trySend(
                when (window()?.windowScene?.interfaceOrientation) {
                    // The home button to the right, and to the left
                    UIInterfaceOrientationLandscapeRight -> Gravity.Up(-y, x, z)
                    UIInterfaceOrientationLandscapeLeft -> Gravity.Up(y, -x, z)
                    UIInterfaceOrientationPortraitUpsideDown -> Gravity.Up(-x, -y, z)
                    else -> Gravity.Up(x, y, z)
                },
            )
        }

        awaitClose {
            motion.stopDeviceMotionUpdates()
            StayingTurned.end()
        }
    }.conflate()
}
