package com.sqftware.gamenight.ui.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.iphone.StayingTurned
import com.sqftware.gamenight.iphone.whenever
import com.sqftware.gamenight.iphone.window
import kotlinx.cinterop.ExperimentalForeignApi
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationWillResignActiveNotification
import platform.UIKit.UIColor
import platform.UIKit.UIView

@Composable
fun screenHeight(): Dp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }

/** An iPhone asks its player by itself, as soon as the app does what it wants to ask about, so there is never any [permission][com.sqftware.gamenight.platform.Access] to ask for. */
@Composable
fun askingThePlayer(onAnswer: (Boolean) -> Unit): (permission: String) -> Unit = { onAnswer(true) }

/** Keeps the screen on for as long as this is shown, as on Android. */
@Composable
fun KeepScreenOn() = DisposableEffect(Unit) {
    awake++
    onDispose { awake-- }
}

/** By how many, since the next screen that wants it may be shown before the last has gone. */
private var awake = 0
    set(value) {
        field = value
        UIApplication.sharedApplication.idleTimerDisabled = value > 0
    }

/** Covers the app while another is in front of it, which is when iOS takes the picture that it shows among the recent ones, for as long as this is shown. */
@OptIn(ExperimentalForeignApi::class)
@Composable
fun HideAmongRecentApps() = DisposableEffect(Unit) {
    val cover = UIView().apply { backgroundColor = UIColor.blackColor }
    val watches = listOf(
        whenever(UIApplicationWillResignActiveNotification) {
            window()?.let {
                cover.setFrame(it.bounds)
                it.addSubview(cover)
            }
        },
        whenever(UIApplicationDidBecomeActiveNotification) { cover.removeFromSuperview() },
    )

    onDispose {
        watches.forEach { stop -> stop() }
        cover.removeFromSuperview()
    }
}

/** Keeps the screen turned as it is: lying flat, a bump would turn the mat out from under every finger. */
@Composable
fun StaysTurned() = DisposableEffect(Unit) {
    StayingTurned.begin()
    onDispose(StayingTurned::end)
}

/** Nothing here, as what pops up is no window of its own on an iPhone. */
@Composable
fun LetsTouchesThrough() = Unit
