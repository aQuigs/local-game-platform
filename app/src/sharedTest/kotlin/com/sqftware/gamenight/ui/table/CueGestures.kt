package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp

/** A finger that goes from one place to another, each in shares of how wide and high it all is. */
internal fun SemanticsNodeInteraction.dragged(from: Offset, to: Offset) = performTouchInput {
    fun at(share: Offset) = Offset(share.x * width, share.y * height)

    down(at(from))
    for (step in 1..10) moveTo(at(from + (to - from) * (step / 10f)), delayMillis = 20)
    up()
}

/** Draws the cue back and pushes it on for so many milliseconds, back to where it was but for so many dp [aside], or as far as [until], a share of the way there. */
internal fun SemanticsNodeInteraction.stroke(millis: Int, aside: Int = 0, until: Float = 1f, slips: Int = 0) = performTouchInput {
    val (ball, back) = Offset(centerX, height * 0.2f) to Offset(centerX, height * 0.7f)

    down(ball)
    for (step in 1..10) moveTo(ball + (back - ball) * (step / 10f), delayMillis = 20)
    for (step in 1..10) moveTo(back + (ball + Offset(aside.dp.toPx(), 0f) - back) * (until * step / 10f), delayMillis = millis / 10L)
    // As a finger does that settles before it lifts
    if (slips > 0) for (by in listOf(1, -slips)) moveBy(Offset(0f, by.dp.toPx()), delayMillis = 16)
    up()
}
