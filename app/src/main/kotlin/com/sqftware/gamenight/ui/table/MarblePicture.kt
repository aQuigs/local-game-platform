package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.sqftware.gamenight.table.MarbleLook
import com.sqftware.gamenight.table.Spun
import com.sqftware.gamenight.table.spins
import com.sqftware.gamenight.ui.phone.Shading
import com.sqftware.gamenight.ui.theme.LocalTableColors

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

/** What draws the marbles of a game that has these [looks], of the make that the host likes. */
@Composable
internal fun marblePicture(looks: List<MarbleLook>): MarblePicture {
    val make = LocalTableColors.current.marbles

    return remember(looks, make) { MarblePicture(looks.map { it.made(make) }) }
}

/** Draws marbles that have these [looks], however they are turned, with the shader that the page has too, in its marbles.js. */
internal class MarblePicture(private val looks: List<MarbleLook>) {
    private val shader = Shading(MarbleLook.shader + MAIN)
    private val paint = Paint()

    /**
     * A marble of the look in that [place], turned as its host has [spun] it, with its middle [at] there and its [radius] in what [scope] is measured in, which is so
     * many [pixels]. [seen] is how a way in its game shows there: to the right, up and toward the eye.
     */
    fun draw(scope: DrawScope, place: Int, spun: Spun, at: Offset, radius: Float, pixels: Float, seen: (Aloft) -> Aloft) {
        val look = looks[place]
        val turn = spun.turn
        val smear = seen(spun.spins.run { Aloft(x.toFloat(), y.toFloat(), z.toFloat()) } * FRAME)
        val reach = radius * (1 + 1 / pixels)

        shader.set("axes", *Axes.flatMap { axis -> seen(turn.of(axis)).run { listOf(x, y, z) } }.toFloatArray())
        shader.set("blur", smear.x, smear.y, smear.z)
        shader.set("glass", *look.glass.toFloatArray())
        shader.set("inks", *look.inks.toFloatArray())
        shader.set("isClear", if (look.isClear) 1f else 0f)
        shader.set("middle", at.x, at.y)
        shader.set("radius", radius)
        shader.set("pixels", pixels)
        paint.shader = shader.shader
        scope.drawContext.canvas.drawRect(at.x - reach, at.y - reach, at.x + reach, at.y + reach, paint)
    }
}
