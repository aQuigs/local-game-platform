package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.sqftware.gamenight.table.PiecePlace

/** Longer than a line nearby takes to answer, so that only a slow one is ever seen to. The page has the same. */
private const val SLOW_MILLIS = 300

private const val FADE_MILLIS = 200

/** How much is seen of a piece that the host is slow to confirm. */
private const val FAINT = 0.65f

/** The [places] of pieces that a move here has put where the host has yet to confirm, and how much of them is [seen]: all, until the host is slow to. */
class Unsure(val places: Set<PiecePlace> = emptySet(), val seen: () -> Float = { 1f })

val LocalUnsure = compositionLocalOf { Unsure() }

@Composable
fun rememberUnsure(places: Set<PiecePlace>): Unsure {
    val isFaint = places.isNotEmpty()
    val seen by animateFloatAsState(if (isFaint) FAINT else 1f, tween(FADE_MILLIS, delayMillis = if (isFaint) SLOW_MILLIS else 0), label = "unsure")

    return remember(places) { Unsure(places) { seen } }
}
