package com.sqftware.gamenight.ui.table

import android.graphics.RuntimeShader
import androidx.compose.ui.geometry.Offset
import com.sqftware.gamenight.table.IceBlock
import com.sqftware.gamenight.table.IceTray
import com.sqftware.gamenight.table.IceView.COS
import com.sqftware.gamenight.table.IceView.EYE
import com.sqftware.gamenight.table.IceView.FOCAL
import com.sqftware.gamenight.table.IceView.MIDDLE_X
import com.sqftware.gamenight.table.IceView.MIDDLE_Y
import com.sqftware.gamenight.table.IceView.SIN
import com.sqftware.gamenight.table.Quaternion
import com.sqftware.gamenight.table.Vector3
import kotlin.math.PI
import kotlin.math.abs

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

/** So many tenths of a degree. */
private fun about(axis: Vector3, tenths: Int) = Quaternion.about(axis, tenths * PI / 1800)

internal fun IceBlock.floe(): Floe {
    val turned = (about(Vector3(1.0, 0.0, 0.0), -tip) * about(Vector3(0.0, 1.0, 0.0), lean) * about(Vector3(0.0, 0.0, 1.0), turn)).turn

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

/** All the uniforms of the shader of icetray.glsl, for [scene]. */
internal fun RuntimeShader.show(scene: IceScene) {
    setFloatUniform("at", scene.blocks.flatMap { it.middle.run { listOf(x, y, z, it.half) } }.toFloatArray())
    setFloatUniform("turn", scene.blocks.flatMap { it.turn.run { listOf(i, j, k, w) } }.toFloatArray())
    setFloatUniform("aimed", (scene.aimed ?: 0) - 1f)
    scene.mallet?.run { setFloatUniform("mallet", x, y, z, BACK * (z / MALLET_HIGH).coerceIn(0f, 1f)) } ?: setFloatUniform("mallet", 0f, 0f, 0f, -1f)
    setFloatUniform("mark", scene.mark.x, scene.mark.y, scene.mark.z)
    setFloatUniform("finger", scene.finger.x, scene.finger.y, scene.shown)
}
