package com.sqftware.gamenight.ui.table

import android.graphics.Paint
import android.graphics.RuntimeShader
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import com.sqftware.gamenight.table.MarbleLook
import com.sqftware.gamenight.table.Spun
import com.sqftware.gamenight.table.spins

/** How long a frame is seen, in seconds, over which one that spins is smeared. */
private const val FRAME = 1 / 60f

private const val MAIN = """
uniform vec2 middle;
uniform float radius;
uniform float pixels;

half4 main(vec2 point) {
    return half4(marble((point - middle) / radius * vec2(1.0, -1.0), pixels));
}
"""

private val Axes = listOf(Aloft(1f, 0f, 0f), Aloft(0f, 1f, 0f), Aloft(0f, 0f, 1f))

/** Draws marbles, however they are turned, with the shader that the page has too, in its marbles.js. */
internal class MarblePicture {
    private val shader = RuntimeShader(MarbleLook.shader + MAIN)
    private val paint = Paint()

    /**
     * A marble that looks so, turned as its host has [spun] it, with its middle [at] there and its [radius] in what [scope] is measured in, which is so
     * many [pixels]. [seen] is how a way in its game shows there: to the right, up and toward the eye.
     */
    fun draw(scope: DrawScope, look: MarbleLook, spun: Spun, at: Offset, radius: Float, pixels: Float, seen: (Aloft) -> Aloft) {
        val turn = spun.turn
        val smear = seen(spun.spins.run { Aloft(x.toFloat(), y.toFloat(), z.toFloat()) } * FRAME)
        val reach = radius * (1 + 1 / pixels)

        shader.setFloatUniform("axes", Axes.flatMap { axis -> seen(turn.of(axis)).run { listOf(x, y, z) } }.toFloatArray())
        shader.setFloatUniform("blur", smear.x, smear.y, smear.z)
        shader.setFloatUniform("glass", look.glass.toFloatArray())
        shader.setFloatUniform("inks", look.inks.toFloatArray())
        shader.setFloatUniform("isClear", if (look.isClear) 1f else 0f)
        shader.setFloatUniform("middle", at.x, at.y)
        shader.setFloatUniform("radius", radius)
        shader.setFloatUniform("pixels", pixels)
        paint.shader = shader
        scope.drawContext.canvas.nativeCanvas.drawRect(at.x - reach, at.y - reach, at.x + reach, at.y + reach, paint)
    }
}
