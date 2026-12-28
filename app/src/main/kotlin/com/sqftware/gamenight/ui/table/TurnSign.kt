package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.ui.theme.Gilded
import com.sqftware.gamenight.ui.theme.LitRail
import com.sqftware.gamenight.ui.theme.LocalTableColors

private const val COMES_MILLIS = 250

/** Room for a name with a hint under it, and for a button beside them. */
internal val BarHeight = 56.dp

/** What a player here can do, on a bar of gold while it [isLit], which comes out from its start. */
@Composable
internal fun BarRow(isLit: Boolean, height: Dp = BarHeight, content: @Composable RowScope.() -> Unit) = Gilded(isLit) {
    val out by animateFloatAsState(if (isLit) 1f else 0f, tween(COMES_MILLIS))
    // Gone at once, as the words on it are in the colors of the cloth again
    val bar = if (isLit) Modifier.tagged(LocalTableColors.current.playable, corner = 12.dp) { out } else Modifier

    Row(Modifier.height(height).then(bar), Arrangement.spacedBy(Gap), Alignment.CenterVertically, content)
}

/** The rail around the table, which lights up as it [isLit], twice to be noticed, and then less, to be played by. */
@Composable
internal fun TurnRim(isLit: Boolean) {
    val light = animateFloatAsState(if (isLit) STAYS_LIT else 0f, if (isLit) Pulse else tween(COMES_MILLIS))
    // Its glow is as large as the table, and slow to blur even for a rim that is never lit
    val isDark by remember { derivedStateOf { light.value == 0f } }

    if (!isDark) LitRail { light.value }
}

private const val STAYS_LIT = 0.6f

private val Pulse = keyframes {
    durationMillis = 1_600
    1f at 250
    0.35f at 700
    1f at 1_150
}
