package com.sqftware.gamenight.ui.pieces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import com.sqftware.gamenight.table.Timer
import kotlin.math.ceil
import kotlin.time.DurationUnit
import kotlinx.coroutines.delay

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

private val Timer.share get() = (-end.elapsedNow() / lasts).toFloat().coerceIn(0f, 1f)

/** How many seconds there are, at so much [left]. */
internal fun Timer.seconds(left: Float): Int = ceil(lasts.toDouble(DurationUnit.SECONDS) * left).toInt()
