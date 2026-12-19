package com.sqftware.gamenight.ui.table

import android.graphics.BlendMode
import android.graphics.Paint
import android.graphics.RuntimeShader
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntSize
import com.sqftware.gamenight.table.IceBlock
import com.sqftware.gamenight.table.IceTray
import com.sqftware.gamenight.table.IceView.COS
import com.sqftware.gamenight.table.IceView.EYE
import com.sqftware.gamenight.table.IceView.FOCAL
import com.sqftware.gamenight.table.IceView.MIDDLE_X
import com.sqftware.gamenight.table.IceView.MIDDLE_Y
import com.sqftware.gamenight.table.IceView.SIN
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// Seen as IceView has it, as is the page's icetray.js

private val Eye = EYE.let { (x, y, z) -> Aloft(x, y, z) }
private const val BLOCK = IceTray.BLOCK.toFloat()

private fun depth(at: Aloft) = (at.y - Eye.y) * COS - (at.z - Eye.z) * SIN

internal fun iceSeen(at: Aloft): Offset = depth(at).let { far -> Offset(MIDDLE_X + FOCAL * (at.x - Eye.x) / far, MIDDLE_Y - FOCAL * ((at.y - Eye.y) * SIN + (at.z - Eye.z) * COS) / far) }

/**
 * What the eye sees at a point of the picture: the top of the nearest block in the ice that is drawn there, as its place in the pile, and where on
 * it, or else where on the level of the ice. So a mallet lands where the finger is, however far the block under it has sunk or tilted.
 */
internal fun iceSeenAt(seen: Offset, blocks: List<Floe>): Pair<Int?, Aloft> {
    val ray = ((seen.x - MIDDLE_X) / FOCAL to (MIDDLE_Y - seen.y) / FOCAL).let { (aside, up) -> Aloft(aside, up * SIN + COS, up * COS - SIN) }

    return blocks.mapIndexedNotNull { index, block -> block.takeUnless { it.isOut }?.met(ray)?.let { index + 1 to it } }.minByOrNull { depth(it.second) }
        ?: (null to Eye + ray * (-Eye.z / ray.z))
}

/** How something is turned, as a quaternion. */
internal data class Turn(val i: Float, val j: Float, val k: Float, val w: Float) {
    operator fun times(first: Turn) = Turn(
        w * first.i + i * first.w + j * first.k - k * first.j,
        w * first.j - i * first.k + j * first.w + k * first.i,
        w * first.k + i * first.j - j * first.i + k * first.w,
        w * first.w - i * first.i - j * first.j - k * first.k,
    )

    /** Where a point is once it is turned so. */
    fun of(at: Aloft): Aloft = Aloft(i, j, k).let { axis -> at + (axis cross ((axis cross at) + at * w)) * 2f }

    /** So far [by] of the shorter way to another. */
    fun toward(to: Turn, by: Float): Turn {
        val far = if (i * to.i + j * to.j + k * to.k + w * to.w < 0) -by else by
        val near = 1 - by
        val mixed = Turn(i * near + to.i * far, j * near + to.j * far, k * near + to.k * far, w * near + to.w * far)
        val long = mixed.run { sqrt(i * i + j * j + k * k + w * w) }

        return mixed.run { Turn(i / long, j / long, k / long, w / long) }
    }

    companion object {
        /** So many tenths of a degree about an axis that is one long. */
        fun about(axis: Aloft, tenths: Int): Turn = (tenths * PI / 3600).toFloat().let { half -> (axis * sin(half)).run { Turn(x, y, z, cos(half)) } }
    }
}

/** A block where it is: its middle, and how it is turned. */
internal data class Floe(val middle: Aloft, val turn: Turn, val isBig: Boolean, val isOut: Boolean) {
    val half get() = if (isBig) 1f else 0.5f

    val top get() = middle + turn.of(Aloft(0f, 0f, 0.5f))

    /** How far a point is from over its middle, along whichever side that is more. */
    fun far(point: Aloft) = maxOf(abs(point.x - middle.x), abs(point.y - middle.y))

    /** Where a [ray] from the eye meets its top, if it does. */
    fun met(ray: Aloft): Aloft? {
        val facing = turn.of(Aloft(0f, 0f, 1f))
        val from = Eye + ray * (((top - Eye) dot facing) / (ray dot facing)) - top

        return (top + from).takeIf { abs(from dot turn.of(Aloft(1f, 0f, 0f))) < half && abs(from dot turn.of(Aloft(0f, 1f, 0f))) < half }
    }

    /** So far [by] of the way to where it is now. One that goes back into the ice is there at once. */
    fun toward(to: Floe, by: Float) = if (isOut && !to.isOut) to else to.copy(middle = between(middle, to.middle, by), turn = turn.toward(to.turn, by))
}

internal fun IceBlock.floe(): Floe {
    val turned = Turn.about(Aloft(1f, 0f, 0f), -tip) * Turn.about(Aloft(0f, 1f, 0f), lean) * Turn.about(Aloft(0f, 0f, 1f), turn)

    return Floe(Aloft(x / BLOCK, y / BLOCK, -down / BLOCK) + turned.of(Aloft(0f, 0f, -0.5f)), turned, isBig, isOut)
}

/** How high the mallet is before it comes down, and how far it is tipped back there, in radians. */
internal const val MALLET_HIGH = 1.9f
private const val BACK = 0.45f

/**
 * All that is seen at a moment: the [blocks], the one [aimed] at, the [mallet] by where its foot is, the [mark] it last left on the ice, less plain by its
 * height as it fades, and a [finger] that shows how to swing, as plain as [shown].
 */
internal data class IceScene(val blocks: List<Floe>, val aimed: Int?, val mallet: Aloft?, val mark: Aloft, val finger: Offset, val shown: Float)

/** How much of its detail the picture has while it moves, and once this phone has shown so many frames in a row that took so long. */
private const val MOVING = 0.7f
private const val SLOWLY = 0.45f
private const val LATE = 6
private val Late = 24_000_000L..200_000_000L

private const val MAIN = """
uniform float across;
uniform vec2 shift;
uniform float share;

half4 main(vec2 pixel) { return half4(traced((pixel + shift) * 1000.0 / across) * share); }
"""

/** Draws a tray with the shader that the page has too, and only once something in it has changed, since that is a lot of work. */
internal class IcePicture {
    private val shader = RuntimeShader(IceTray.shader + MAIN)
    private val paint = Paint()
    private var detail = MOVING
    private var drawnAt = 0L
    private var late = 0
    private var drawn: Any? = null

    /** Smoothly once it [isStill], or in a frame's time while it moves, with less detail, on a [layer] that keeps it. */
    fun draw(scope: DrawScope, scene: IceScene, isStill: Boolean, layer: GraphicsLayer) = with(scope) {
        val all = Triple(scene, isStill, size)

        if (all != drawn) {
            drawn = all
            show(scene)
            if (!isStill) pace()
            val share = if (isStill) 1f else detail
            layer.compositingStrategy = CompositingStrategy.Offscreen
            layer.record(IntSize((size.width * share).roundToInt(), (size.height * share).roundToInt())) {
                if (isStill) {
                    for (x in listOf(-0.25f, 0.25f)) for (y in listOf(-0.25f, 0.25f)) pass(x, y, share = 0.25f)
                } else {
                    pass()
                }
            }
        }
        scale(size.width / layer.size.width, Offset.Zero) { drawLayer(layer) }
    }

    private fun DrawScope.pass(x: Float = 0f, y: Float = 0f, share: Float = 1f) {
        shader.setFloatUniform("across", size.width)
        shader.setFloatUniform("shift", x, y)
        shader.setFloatUniform("share", share)
        paint.shader = shader
        paint.blendMode = if (share < 1) BlendMode.PLUS else BlendMode.SRC_OVER
        drawContext.canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint)
    }

    private fun show(scene: IceScene) = with(scene) {
        shader.setFloatUniform("at", blocks.flatMap { it.middle.run { listOf(x, y, z, it.half) } }.toFloatArray())
        shader.setFloatUniform("turn", blocks.flatMap { it.turn.run { listOf(i, j, k, w) } }.toFloatArray())
        shader.setFloatUniform("aimed", (aimed ?: 0) - 1f)
        mallet?.run { shader.setFloatUniform("mallet", x, y, z, BACK * (z / MALLET_HIGH).coerceIn(0f, 1f)) } ?: shader.setFloatUniform("mallet", 0f, 0f, 0f, -1f)
        shader.setFloatUniform("mark", mark.x, mark.y, mark.z)
        shader.setFloatUniform("finger", finger.x, finger.y, shown)
    }

    private fun pace() {
        val now = System.nanoTime()

        late = if (now - drawnAt in Late) late + 1 else 0
        drawnAt = now
        if (late > LATE) detail = SLOWLY
    }
}
