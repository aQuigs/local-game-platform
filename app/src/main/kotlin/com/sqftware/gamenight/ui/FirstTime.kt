package com.sqftware.gamenight.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

/** Whether this phone has yet to show what a key names, which from then on it has. Nothing is new where the app has not said what was shown. */
val LocalFirstTime = staticCompositionLocalOf<(String) -> Boolean> { { false } }

/** Each touch of the screen, which puts away whatever tip shows. None is told of where the app has not said how. */
internal val LocalTouches = staticCompositionLocalOf<Flow<Unit>> { MutableSharedFlow() }

/** [content], shown what is new to its player as [first] says, whose tips go at their first touch anywhere on it. */
@Composable
fun ShowingOnce(first: (String) -> Boolean, content: @Composable () -> Unit) {
    val touches = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }

    // Before anything under it takes the touch, and left for it to
    val watched = Modifier.pointerInput(touches) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, PointerEventPass.Initial)
            touches.tryEmit(Unit)
        }
    }

    Box(watched, propagateMinConstraints = true) {
        CompositionLocalProvider(LocalFirstTime provides first, LocalTouches provides touches, content = content)
    }
}
