package com.sqftware.gamenight.ui.table

import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.table.WoodBlock
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sqrt

// Draws blocks of wood on a table, all as in the page's wood.js, but that a canvas does not know what is in front: what lies behind is drawn first

/** The way to the light. */
private val ToLight = doubleArrayOf(-0.3115, -0.5191, 0.796)

/** The table, how much lighter it is in the middle and darker at its end, and how far off that is. */
private val Tabletop = Color(0.36f, 0.23f, 0.15f)
private const val NEAR_LIGHT = 1.12f
private const val FAR_LIGHT = 0.35f
private const val TABLE_ENDS = 800.0

/** Of the picture of the table, how many patches there are across and down, each of which is shaded evenly from one corner to the next. */
private const val PATCHES_ACROSS = 6
private const val PATCHES_DOWN = 16

/** The shadow of them all on the table, and where one that is carried would come down, so far over what is there. */
private val Shade = Color(0.05f, 0.02f, 0.01f)
private const val SHADOW = 0.42f
private const val UNDER = 0.5f
private const val OVER = 0.4

/** The lightest wood there is, since a tint can only darken a picture. */
private const val LIGHTEST = 1.6f

/** The edges of a block are drawn over with a line this many dp wide, since those of a patch are ragged. */
private val Edge = Color(0.42f, 0.31f, 0.2f, 0.6f)
private const val EDGE = 0.5f

/** A block is this much lighter with a finger on it. */
private const val POINTED_AT = 1.14

/** Two blocks are parted by a side of one that the other lies this far beyond, in millimeters, though they press into each other a little. */
private const val PARTED = -0.2

/** Half of the longest way through a block, and a little more. */
private const val WHOLE = 41.0

/** Which of its axes a face of a block looks along, and the two that its picture goes across and up by, one of [pictures] on jenga.webp by their left, top, width and height. */
private class Face(val axis: Int, val across: Int, val up: Int, val pictures: List<IntArray>)

private val Ends = Face(0, 1, 2, List(8) { intArrayOf(4 + it % 6 * 170, 272 + it / 6 * 110, 160, 100) })
private val Sides = Face(1, 0, 2, listOf(intArrayOf(4, 4, 500, 100), intArrayOf(516, 4, 500, 100)))
private val Wides = Face(2, 0, 1, listOf(intArrayOf(4, 112, 500, 150), intArrayOf(516, 112, 500, 150)))
private val Faces = listOf(Ends, Sides, Wides)

/** The corners of a face, by how far across and up. */
private val Across = intArrayOf(-1, 1, 1, -1)
private val Up = intArrayOf(-1, -1, 1, 1)

/** How far along an axis of a block a point is that is so far from its middle. */
private fun WoodBlock.along(axis: Int, x: Double, y: Double, z: Double) = x * axes[3 * axis] + y * axes[3 * axis + 1] + z * axes[3 * axis + 2]

/** How far a point of a [face] is from its block's middle, to the right, away or up as [c] counts them. */
private fun WoodBlock.off(face: Face, c: Int, out: Double, across: Double, up: Double) = axes[3 * face.axis + c] * out + axes[3 * face.across + c] * across + axes[3 * face.up + c] * up

/** Four-cornered patches to be drawn at once: where each corner is seen, where it is on the picture, and how it is tinted. */
private class Patches(most: Int) {
    private val seen = FloatArray(8 * most)
    private val on = FloatArray(8 * most)
    private val tints = IntArray(4 * most)
    private val triangles = ShortArray(6 * most) { (it / 6 * 4 + intArrayOf(0, 1, 2, 0, 2, 3)[it % 6]).toShort() }
    private var corners = 0
    private val edges = FloatArray(16 * most)

    fun corner(at: Offset, tint: Int, u: Float = 0f, v: Float = 0f) {
        seen[2 * corners] = at.x
        seen[2 * corners + 1] = at.y
        on[2 * corners] = u
        on[2 * corners + 1] = v
        tints[corners++] = tint
    }

    /** Draws them with [paint], and lines along their [edge] if it is given, and begins anew. */
    fun draw(canvas: Canvas, paint: Paint, edge: Paint? = null) {
        if (corners > 0) canvas.drawVertices(Canvas.VertexMode.TRIANGLES, 2 * corners, seen, 0, on, 0, tints, 0, triangles, 0, corners / 4 * 6, paint)
        if (edge != null) {
            for (corner in 0 until corners) {
                val next = if (corner % 4 == 3) corner - 3 else corner + 1
                seen.copyInto(edges, 4 * corner, 2 * corner, 2 * corner + 2)
                seen.copyInto(edges, 4 * corner + 2, 2 * next, 2 * next + 2)
            }
            canvas.drawLines(edges, 0, 4 * corners, edge)
        }
        corners = 0
    }
}

/** Draws blocks, with photos of real ones from [sheet] on them. */
internal class WoodPicture(sheet: ImageBitmap) {
    private val wood = Paint().apply {
        shader = BitmapShader(sheet.asAndroidBitmap().apply { setHasMipMap(true) }, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        isFilterBitmap = true
        colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setScale(LIGHTEST, LIGHTEST, LIGHTEST, 1f) })
    }
    private val plain = Paint()
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Edge.toArgb()
        strokeWidth = EDGE
    }
    private val shadow = Paint().apply { color = Color.Black.copy(alpha = SHADOW).toArgb() }
    private val patches = Patches(6 * 54)

    /** Draws [blocks] as [camera] sees them, the one numbered [pointedAt] lighter, and if one is [carried] over the top, where that would come [down], so high. */
    fun draw(canvas: Canvas, camera: CourtCamera, blocks: List<WoodBlock>, pointedAt: Int?, carried: WoodBlock?, down: Double) {
        ground(camera)
        patches.draw(canvas, plain)

        // It darkens the table once, however many blocks shade it there
        canvas.saveLayer(0f, 0f, camera.size.width, camera.size.height, shadow)
        for (block in blocks) for (face in Faces) shade(camera, block, face)
        patches.draw(canvas, plain)
        canvas.restore()

        for (next in backToFront(blocks.filter { it !== carried }, camera.eye)) {
            canvas.save()
            for (block in next.behind) canvas.clipOutPath(outline(camera, block))
            put(camera, next.block, next.block.at == pointedAt)
            patches.draw(canvas, wood, edge)
            canvas.restore()
        }
        // What is over the top is in front of all else
        if (carried != null) {
            for (corner in carried.footprint(down + OVER)) patches.corner(camera.see(corner), Shade.copy(alpha = UNDER).toArgb())
            patches.draw(canvas, plain)
            put(camera, carried, isPointedAt = false)
            patches.draw(canvas, wood, edge)
        }
    }

    /** All that is seen of a block. */
    private fun outline(camera: CourtCamera, block: WoodBlock) = Path().apply {
        eachSeen(camera, block) { face, side ->
            corners(block, face, side) { corner, x, y, z -> camera.see(x.toFloat(), y.toFloat(), z.toFloat()).let { if (corner == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
            close()
        }
    }

    private fun ground(camera: CourtCamera) {
        fun light(at: Offset): Int {
            val way = camera.toward(at)
            val far = if (way.z < 0) (-camera.eye.z / way.z).let { by -> hypot((camera.eye.x + way.x * by).toDouble(), (camera.eye.y + way.y * by).toDouble()) } else TABLE_ENDS
            val light = lerp(NEAR_LIGHT, FAR_LIGHT, (far / TABLE_ENDS).coerceAtMost(1.0).toFloat())

            return Color(Tabletop.red * light, Tabletop.green * light, Tabletop.blue * light).toArgb()
        }

        for (down in 0 until PATCHES_DOWN) for (across in 0 until PATCHES_ACROSS) for (corner in 0..3) {
            val at = Offset(camera.size.width * (across + (Across[corner] + 1) / 2) / PATCHES_ACROSS, camera.size.height * (down + (Up[corner] + 1) / 2) / PATCHES_DOWN)
            patches.corner(at, light(at))
        }
    }

    private inline fun corners(block: WoodBlock, face: Face, side: Int, put: (Int, Double, Double, Double) -> Unit) {
        for (corner in 0..3) {
            val out = side * block.half[face.axis]
            val across = Across[corner] * block.half[face.across]
            val up = Up[corner] * block.half[face.up]

            put(corner, block.x + block.off(face, 0, out, across, up), block.y + block.off(face, 1, out, across, up), block.z + block.off(face, 2, out, across, up))
        }
    }

    /** What the face shades of the table that the light falls on, of a block's two that look along the same axis. */
    private fun shade(camera: CourtCamera, block: WoodBlock, face: Face) = corners(block, face, sign(block.along(face.axis, ToLight[0], ToLight[1], ToLight[2])).toInt()) { _, x, y, z ->
        val high = maxOf(z, 0.0) / ToLight[2]

        patches.corner(camera.see((x - ToLight[0] * high).toFloat(), (y - ToLight[1] * high).toFloat(), 0f), Shade.toArgb())
    }

    /** Each face of a block that looks at the [camera], and to which side that is. */
    private inline fun eachSeen(camera: CourtCamera, block: WoodBlock, see: (Face, Int) -> Unit) {
        for (face in Faces) {
            val from = block.along(face.axis, camera.eye.x - block.x, camera.eye.y - block.y, camera.eye.z - block.z)
            if (abs(from) > block.half[face.axis]) see(face, if (from < 0) -1 else 1)
        }
    }

    private fun put(camera: CourtCamera, block: WoodBlock, isPointedAt: Boolean) = eachSeen(camera, block) { face, side -> put(camera, block, face, side, isPointedAt) }

    private fun put(camera: CourtCamera, block: WoodBlock, face: Face, side: Int, isPointedAt: Boolean) {
        val kind = block.at * 7919 + face.axis * 131 + if (side > 0) 17 else 0
        val (left, top, wide, tall) = face.pictures[(kind shr 1) % face.pictures.size]
        // The name stays upright, to be read from either side, and any other picture may be turned over
        val flipped = if (face === Sides) -side else if (kind and 8 != 0) 1 else -1
        val over = if (face === Sides || kind and 16 != 0) 1 else -1
        val lit = (0.66 + 0.5 * maxOf(0.0, side * block.along(face.axis, ToLight[0], ToLight[1], ToLight[2]))) * (0.93 + block.at * 37 % 16 / 110.0) * if (isPointedAt) POINTED_AT else 1.0
        val light = lit.toFloat()
        val tint = Color(light * 1.03f / LIGHTEST, light * (0.93f + 0.07f * light) / LIGHTEST, light * (0.8f + 0.2f * light) / LIGHTEST).toArgb()

        corners(block, face, side) { corner, x, y, z ->
            patches.corner(camera.see(x.toFloat(), y.toFloat(), z.toFloat()), tint, left + (Across[corner] * flipped + 1) / 2f * wide, top + (1 - Up[corner] * over) / 2f * tall)
        }
    }
}

/** A [block] that is drawn next, and those it is [behind] that are drawn already even so, as where blocks lie over each other in a ring. */
internal class Next(val block: WoodBlock, val behind: List<WoodBlock>)

/**
 * [blocks] with whatever lies behind before what hides some of it, as seen from [eye]. Between two that do not press into each other there is always a side
 * that parts them, and nearly always one of their own: the one on the eye's side of it is in front.
 */
internal fun backToFront(blocks: List<WoodBlock>, eye: Aloft): List<Next> {
    val far = DoubleArray(blocks.size) { blocks[it].run { sqrt((x - eye.x) * (x - eye.x) + (y - eye.y) * (y - eye.y) + (z - eye.z) * (z - eye.z)) } }
    val behind = Array(blocks.size) { IntArray(blocks.size) }
    val many = IntArray(blocks.size)

    for (i in blocks.indices) for (j in 0 until i) {
        val one = blocks[i]
        val other = blocks[j]
        // Only two that are seen one before the other matter
        val cos = ((one.x - eye.x) * (other.x - eye.x) + (one.y - eye.y) * (other.y - eye.y) + (one.z - eye.z) * (other.z - eye.z)) / (far[i] * far[j])
        val wide = WHOLE / far[i] + WHOLE / far[j]
        if (cos < 1 - wide * wide / 2) continue

        val front = front(one, other, eye)
        if (front > 0) behind[i][many[i]++] = j
        if (front < 0) behind[j][many[j]++] = i
    }

    val over = List(blocks.size) { mutableListOf<WoodBlock>() }
    val isBegun = BooleanArray(blocks.size)
    val isDrawn = BooleanArray(blocks.size)
    return buildList(blocks.size) {
        fun draw(block: Int) {
            if (isBegun[block]) return
            isBegun[block] = true
            for (at in 0 until many[block]) {
                val each = behind[block][at]
                if (isDrawn[each] || areBeside(blocks[block], blocks[each], eye)) continue
                if (isBegun[each]) over[each] += blocks[block] else draw(each)
            }
            isDrawn[block] = true
            add(Next(blocks[block], over[block]))
        }

        blocks.indices.sortedByDescending { far[it] }.forEach(::draw)
    }
}

/** Whether neither of two hides any of the other: a plane through the [eye] and an edge of either has one on each side. */
private fun areBeside(one: WoodBlock, other: WoodBlock, eye: Aloft): Boolean = (0 until 24).any { edge ->
    val by = if (edge < 12) one else other
    val to = if (edge < 12) other else one
    val along = 3 * (edge % 3)
    val across = (edge + 1) % 3
    val up = (edge + 2) % 3
    val wide = Across[edge / 3 % 4] * by.half[across]
    val high = Up[edge / 3 % 4] * by.half[up]
    val axes = by.axes
    val x = by.x - eye.x + wide * axes[3 * across] + high * axes[3 * up]
    val y = by.y - eye.y + wide * axes[3 * across + 1] + high * axes[3 * up + 1]
    val z = by.z - eye.z + wide * axes[3 * across + 2] + high * axes[3 * up + 2]
    val nx = axes[along + 1] * z - axes[along + 2] * y
    val ny = axes[along + 2] * x - axes[along] * z
    val nz = axes[along] * y - axes[along + 1] * x
    fun WoodBlock.out() = nx * (this.x - eye.x) + ny * (this.y - eye.y) + nz * (this.z - eye.z)
    val mine = by.out()

    // The plane may cut through the block whose edge it is, but for its outermost
    abs(mine) > 0.999 * by.reach(nx, ny, nz) && to.out() * sign(mine) < -to.reach(nx, ny, nz)
}

/** More than nothing if [one] may hide some of the [other], less if the other way around, and nothing if neither can. */
private fun front(one: WoodBlock, other: WoodBlock, eye: Aloft): Int {
    var widest = Double.NEGATIVE_INFINITY
    var front = 0

    for (each in 0..5) {
        val by = if (each < 3) one else other
        val to = if (each < 3) other else one
        val axis = each % 3
        val apart = by.along(axis, to.x - by.x, to.y - by.y, to.z - by.z)
        val gap = abs(apart) - by.half[axis] - to.reach(by.axes[3 * axis], by.axes[3 * axis + 1], by.axes[3 * axis + 2])
        // How far the eye is out along this side, on the way to the other
        val out = by.along(axis, eye.x - by.x, eye.y - by.y, eye.z - by.z) * sign(apart)
        val mine = if ((out > by.half[axis]) == (each < 3)) -1 else 1

        if (gap > PARTED && widest > PARTED && mine != front) return 0
        if (gap > widest) {
            widest = gap
            front = mine
        }
    }
    return front
}

/** Where a look falls on a block: its number, how far away that is, which of its axes the face there looks along, and where on it that is, from its middle along each. */
internal class Touched(val block: Int, val far: Double, val face: Int, val grip: List<Double>)

/** What is seen of [blocks] from [eye] along a [way]. */
internal fun touched(blocks: List<WoodBlock>, eye: Aloft, way: Aloft): Touched? = blocks.mapNotNull { block ->
    val at = List(3) { block.along(it, eye.x - block.x, eye.y - block.y, eye.z - block.z) }
    val by = List(3) { block.along(it, way.x.toDouble(), way.y.toDouble(), way.z.toDouble()) }
    val ends = List(3) { axis -> listOf(-1, 1).map { (it * block.half[axis] - at[axis]) / by[axis] }.sorted() }
    val face = (0..2).maxBy { ends[it].first() }
    val enters = ends[face].first()

    if (enters > 0 && enters < ends.minOf { it.last() }) Touched(block.at, enters, face, at.zip(by) { from, each -> from + each * enters }) else null
}.minByOrNull { it.far }

/** The corners of what a block covers of the level just under it, so [high]. */
internal fun WoodBlock.footprint(high: Double): List<Aloft> = List(4) { corner ->
    fun at(middle: Double, c: Int) = (middle + Across[corner] * axes[c] * WoodBlock.LONG / 2 + Up[corner] * axes[3 + c] * WoodBlock.WIDE / 2).toFloat()

    Aloft(at(x, 0), at(y, 1), high.toFloat())
}
