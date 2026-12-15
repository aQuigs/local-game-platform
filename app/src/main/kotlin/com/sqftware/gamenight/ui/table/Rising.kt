package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.times
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.toSize
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tower
import com.sqftware.gamenight.ui.pieces.LocalOnItsBase
import com.sqftware.gamenight.ui.pieces.Stand
import com.sqftware.gamenight.ui.pieces.Upright
import com.sqftware.gamenight.ui.pieces.lying
import com.sqftware.gamenight.ui.pieces.standingIn
import kotlin.math.PI
import kotlin.math.cos
import kotlinx.coroutines.delay

internal val InAndOut = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

/**
 * How a tower gets up from the table to loom over it, and lies down again, with the table as it was [before] that for as long as it is in sight. The table can be touched
 * from the start, and the tower once it stands. All is where it is on screen.
 */
internal class Rising(private var isUp: Boolean, private val drawn: Drawn) {
    // State, for what was drawn while it stood to be drawn anew as it lies down
    private var lies: () -> Lair? by mutableStateOf({ null })
    private var zooms = false
    var last: TableUi? = null
    var before: TableUi? by mutableStateOf(null)
        private set

    /** Where the table begins, and where the tower is once it stands. */
    val corner: Offset get() = drawn.corner
    var standing: Stand? by mutableStateOf(null)

    /** How far up it is, and is to be. */
    var part: Float by mutableFloatStateOf(end)
        private set
    private val end get() = if (isUp) 1f else 0f
    val isUpright: Boolean by derivedStateOf { part >= Upright }
    val stands: Boolean get() = before == null

    /** How far what looms stands on has come from the base of the tower, once that is upright, to where it lies. */
    val settled: Float get() = if (stands) 1f else ((part - Upright) / (1 - Upright)).coerceIn(0f, 1f)

    val board: Rect? get() = lies()?.board
    val lying: Stand? get() = lies()?.stand
    val now: Stand? get() = standing?.let { lying?.toward(it, part) }

    /** Takes the table as it now is from the one that was drawn [last], before that is drawn anew. */
    fun turn(now: TableUi, animated: Boolean) = apply {
        val (up, down) = if (now.view.looming != null) now.view to last?.view else last?.view to now.view
        val lay = down?.let(drawn::lying)

        isUp = up === now.view
        zooms = isUp && drawn.look != Look.Whole
        before = last.takeIf { animated && up?.looming?.pieces?.singleOrNull() is Tower }
        lies = { if (isUp) lay else drawn.lying(now.view) }
        if (before == null) part = end
    }

    suspend fun run() {
        if (before == null) return

        awaitMotion()
        // Its board, if looked at closely, is seen whole first
        if (zooms) delay(ZOOM_MILLIS.toLong())
        animate(part, end, animationSpec = tween(if (isUp) Tower.GETS_UP else Tower.LIES_DOWN, easing = InAndOut)) { value, _ -> part = value }
        before = null
    }
}

/** Where a tower lies, and where the board is that it lies on. */
private class Lair(val stand: Stand, val board: Rect)

/** Where its tower lies on the board that is drawn, if it has one, once all of that is seen. */
private fun Drawn.lying(view: TableView): Lair? {
    val tower = view.piles.firstOrNull { it.pieces.singleOrNull() is Tower } ?: return null
    val board = view.board?.run { Size(columns.toFloat(), rows.toFloat()) } ?: return null
    val place = piles[purse(seat = null)] ?: return null
    val fit = ContentScale.Fit.computeScaleFactor(board, place.box.size)
    val whole = centered(place.middle, board * fit)

    return piles[tower.id]?.let { Lair(lying(look.whole(it.middle, whole), fit.scaleX), whole) }
}

@Composable
internal fun rememberRising(ui: TableUi, animated: Boolean): Rising {
    val isUp = ui.view.looming != null
    val drawn = LocalFlight.current.drawn
    val rising = remember { Rising(isUp, drawn) }

    remember(isUp) { rising.turn(ui, animated) }
    SideEffect { rising.last = ui }
    LaunchedEffect(isUp) { rising.run() }

    return rising
}

/**
 * The table as it is seen while the eye comes down to it: it grows with the tower about the foot of that and lies ever flatter, its board under the tower, while all else on it
 * fades before it can leave the screen. It is only drawn so, and touched where it comes to lie.
 */
internal fun Modifier.beneath(rising: Rising): Modifier = if (rising.before == null) this else drawWithContent {
    val now = rising.now ?: return@drawWithContent drawContent()
    val (from, board) = checkNotNull(rising.lying) to checkNotNull(rising.board).translate(-rising.corner)
    val grown = now.scale / from.scale
    val rest = (1 - (grown - 1) / Tower.AWAY).coerceAtLeast(0f)

    withTransform({
        (now.foot(rising.part) - from.at).let { translate(it.x, it.y) }
        scale(grown, grown * cos(rising.part * PI.toFloat() / 2), from.at - rising.corner)
    }) {
        clipRect(board.left, board.top, board.right, board.bottom) { this@drawWithContent.drawContent() }
        if (rest > 0) drawContext.canvas.withSaveLayer(Rect(-rising.corner, Offset(size.width, size.height) * 2f), Paint().apply { alpha = rest }) {
            clipRect(board.left, board.top, board.right, board.bottom, ClipOp.Difference) { this@drawWithContent.drawContent() }
        }
    }
}.graphicsLayer()

/**
 * What looms over the table stands on, where its [stone] lies, as it is seen on the way: nothing until the tower is upright, then its base, which comes away from it into that,
 * unless that is its own base under it.
 */
@Composable
internal fun Modifier.underfoot(rising: Rising, stone: Rect?): Modifier {
    var corner by remember { mutableStateOf(Offset.Zero) }

    return onGloballyPositioned { corner = it.positionInRoot() }.graphicsLayer {
        if (rising.stands) return@graphicsLayer
        alpha = if (rising.isUpright) 1f else 0f
        val lies = stone?.translate(corner) ?: return@graphicsLayer
        val (now, stands) = (rising.now ?: return@graphicsLayer) to (rising.standing ?: return@graphicsLayer)
        // As far from the tower's base as it is to lie once that stands, and growing with the tower, so that a stone that is that base never leaves it
        val toward = Rect(now.base.topLeft + (lies.topLeft - stands.base.topLeft) * (now.scale / stands.scale), now.base.size * (lies.width / stands.base.width))
        val seen = lerp(now.base, toward, rising.settled)
        val grown = seen.width / lies.width

        transformOrigin = TransformOrigin(0f, 0f)
        scaleX = grown
        scaleY = grown
        translationX = seen.left - corner.x - (lies.left - corner.x) * grown
        translationY = seen.top - corner.y - (lies.top - corner.y) * grown
    }
}

/** Where what looms over the table stands, and how it is seen before and after. */
@Composable
internal fun Modifier.standing(rising: Rising): Modifier {
    val density = LocalDensity.current
    val onItsBase = LocalOnItsBase.current

    return onGloballyPositioned { place -> rising.standing = density.standingIn(place.size.toSize(), onItsBase).run { copy(at = at + place.positionInRoot()) } }
        .graphicsLayer { seen(rising, onItsBase) }
}

private fun GraphicsLayerScope.seen(rising: Rising, onItsBase: Boolean) {
    val (stands, now) = (rising.standing ?: return) to (rising.now ?: return)
    val anchor = standingIn(size, onItsBase).at

    alpha = rising.settled
    transformOrigin = TransformOrigin(anchor.x / size.width, anchor.y / size.height)
    scaleX = now.scale / stands.scale
    scaleY = scaleX
    translationX = now.at.x - stands.at.x
    translationY = now.at.y - stands.at.y
}
