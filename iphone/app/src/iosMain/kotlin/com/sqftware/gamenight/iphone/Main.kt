package com.sqftware.gamenight.iphone

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.autoreleasepool
import platform.Foundation.NSStringFromClass
import platform.UIKit.UIApplicationMain

/** Starts the app, which iOS then hands all that happens to its [AppDelegate]. */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
fun main() = autoreleasepool {
    UIApplicationMain(0, null, null, NSStringFromClass(AppDelegate))
    Unit
}
