package com.sqftware.gamenight.ui.pieces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import com.sqftware.gamenight.table.Timer
import kotlin.math.ceil
import kotlin.time.DurationUnit
import kotlinx.coroutines.delay

/** How often the timer of the table ticks, in milliseconds, if it does. */
internal val LocalTicks = staticCompositionLocalOf<Int?> { null }

private const val TICK_MILLIS = 250L

/** How much of its time this has left, from 1 down to 0, which is also all that one that is not running has. */
@Composable
internal fun Timer?.left(): State<Float> = key(this) {
    // Anew for each timer, or one that starts would find nothing left of the last
    produceState(initialValue = this?.share ?: 0f) {
        while (value > 0) {
            delay(TICK_MILLIS)
            value = this@left?.share ?: 0f
        }
    }
}

/** 1 for a moment at each tick of a timer that has one [every] so many milliseconds, and otherwise 0. It is no animation, since it is to be seen even where those are off. */
@Composable
internal fun atTick(every: Int?): State<Float> = produceState(initialValue = 0f, every) {
    value = 0f
    while (every != null) {
        value = 1f
        delay(every / 3L)
        value = 0f
        delay(every - every / 3L)
    }
}

private val Timer.share get() = (-end.elapsedNow() / lasts).toFloat().coerceIn(0f, 1f)

/** How many seconds there are, at so much [left]. */
internal fun Timer.seconds(left: Float): Int = ceil(lasts.toDouble(DurationUnit.SECONDS) * left).toInt()
