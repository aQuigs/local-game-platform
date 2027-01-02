package com.sqftware.gamenight.ui.phone

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.iphone.Notices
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

/** The keyboard as it is, as an iPhone does not say where it is going. */
@Composable
fun restingKeyboard(): WindowInsets = WindowInsets.ime

/** Whether the screen can lie between its players, as a phone's can. */
@Composable
fun liesFlat(): Boolean = true

/** Whether the app may show notices, which is all that it has to ask about: for the rest, an iPhone asks its player by itself as soon as the app does it. */
@Composable
fun askingThePlayer(onAnswer: (Boolean) -> Unit): (permission: String) -> Unit = { Notices.ask(onAnswer) }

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

/** Nothing here, as an iPhone has no way to ask its keyboard to learn nothing of the [content]. */
@Composable
fun UnlearnedTyping(content: @Composable () -> Unit) = content()
