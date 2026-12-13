package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight

private val Print = Color(0xFF0D0D0D)
private val Lit = listOf(Color.White, Color(0xFF7DFFE6))

/** As on the wheels of the real game, whose capitals are black and thin. */
internal val DiscWindow = PanelLook(Print, across = 0.94f, high = 1f, weight = FontWeight.Normal)

/** Lit up by each tick. */
internal val TickingTimer = PanelLook(Color.White, across = 1f, high = 1f, outline = CircleShape) { left ->
    val radius = size.width * 0.43f
    // In its rim, which is seen a little from the side
    val middle = Offset(size.width * 0.489f, size.height * 0.491f)

    drawCircle(Brush.radialGradient(Lit, middle, radius), radius, middle, alpha = left * 0.75f)
}
