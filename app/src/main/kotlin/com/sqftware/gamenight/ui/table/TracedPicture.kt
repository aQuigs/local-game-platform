package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.IntSize
import com.sqftware.gamenight.ui.nanos
import com.sqftware.gamenight.ui.now
import com.sqftware.gamenight.ui.phone.Shading
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** How much of its detail a picture has while it moves, and once this phone has shown so many frames in a row that took so long. */
private const val MOVING = 0.7f
private const val SLOWLY = 0.45f
private const val LATE = 6
private val Late = 24_000_000L..200_000_000L

/** How long, in milliseconds, what a picture shows has to stay as it is before it is drawn in all its detail. */
private const val SETTLED = 100L

private const val MAIN = """
uniform float scale;
uniform vec2 shift;
uniform float share;

half4 main(vec2 pixel) { return half4(traced((pixel + shift) * scale) * share); }
"""

// Compiled once for each, since that is slow and every picture of one sets all it needs before it draws
private val Shaders = mutableMapOf<String, Shading>()

/** What traces [shader], which a phone refuses where a browser would take it, as by its limit on how long one may be with its loops written out. */
internal fun traced(shader: String): Shading = Shaders.getOrPut(shader) { Shading(shader + MAIN) }

/** All of the camera's uniforms, which traced.glsl has. */
internal fun Shading.show(camera: CourtCamera) {
    fun put(name: String, at: Aloft) = set(name, at.x, at.y, at.z)

    put("eye", camera.eye)
    put("forward", camera.forward)
    put("right", camera.right)
    put("upward", camera.upward)
    set("focal", camera.focal)
    set("middle", camera.middle.x, camera.middle.y)
}

/**
 * Draws what a shader that the page has too traces for each point of a picture, with its traced() and what it was given last, on a [layer] that keeps it, and
 * only once something in it has changed, since that is a lot of work.
 */
internal class TracedPicture(shader: String, private val layer: GraphicsLayer) {
    private val shader = traced(shader)
    private val paint = Paint()
    private var detail = MOVING
    private var drawnAt = 0L
    private var late = 0
    private var drawn: Any? = null

    /**
     * Smoothly once it [isStill], or in a frame's time while it moves, with less detail: as [show] has [scene], [within] so much of the whole, in a picture
     * that is so many [units] wide, or else as many as it has pixels. [show] may run again later, so it takes nothing from the scope it is drawn in.
     */
    fun draw(scope: DrawScope, scene: Any, isStill: Boolean, within: Rect = Rect(Offset.Zero, scope.size), units: Float? = null, show: Shading.() -> Unit) = with(scope) {
        val all = Triple(scene, isStill, within)
        val wide = within.width

        // What is drawn in all its detail stays until something changes
        if (all != drawn && drawn != Triple(scene, true, within)) {
            drawn = all
            if (!isStill) pace()
            val share = if (isStill) 1f else detail
            layer.compositingStrategy = CompositingStrategy.Offscreen
            // The layer records again by itself once Android has let its drawing go, as while the app is out of sight, when another picture may have shown last
            layer.record(IntSize((wide * share).roundToInt().coerceAtLeast(1), (within.height * share).roundToInt().coerceAtLeast(1))) {
                shader.show()
                shader.set("scale", (units ?: wide) / (wide * share))
                if (isStill) {
                    for (x in listOf(-0.25f, 0.25f)) for (y in listOf(-0.25f, 0.25f)) pass(x, y, share = 0.25f)
                } else {
                    pass()
                }
            }
        }
        translate(within.left, within.top) { scale(wide / layer.size.width, Offset.Zero) { drawLayer(layer) } }
    }

    private fun DrawScope.pass(x: Float = 0f, y: Float = 0f, share: Float = 1f) {
        shader.set("shift", x, y)
        shader.set("share", share)
        paint.shader = shader.shader
        paint.blendMode = if (share < 1) BlendMode.Plus else BlendMode.SrcOver
        drawContext.canvas.drawRect(0f, 0f, size.width, size.height, paint)
    }

    private fun pace() {
        val now = nanos()

        late = if (now - drawnAt in Late) late + 1 else 0
        drawnAt = now
        if (late > LATE) detail = SLOWLY
    }
}

/** A picture traced by [shader], kept for as long as the composition. */
@Composable
internal fun rememberTracedPicture(shader: String): TracedPicture {
    val layer = rememberGraphicsLayer()

    return remember(shader, layer) { TracedPicture(shader, layer) }
}

/** Whether what [scene] gives has stayed the same for a moment, so that it is worth drawing in all its detail. */
@Composable
internal fun settled(scene: () -> Any): State<Boolean> {
    val isStill = remember { mutableStateOf(false) }
    val now by rememberUpdatedState(scene)

    LaunchedEffect(Unit) {
        snapshotFlow { now() }.collectLatest {
            isStill.value = false
            delay(SETTLED)
            isStill.value = true
        }
    }
    return isStill
}
