package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Handled
import com.sqftware.gamenight.platform.Handling
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Control
import com.sqftware.gamenight.table.Gadget
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.ui.KeepUpright
import com.sqftware.gamenight.ui.pieces.PictureSheet
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emptyFlow

/** How high its pictures are, in what its parts are measured by. */
private const val HIGH = 1000f
private const val WIDE = 800f

private val body = PictureSheet(R.drawable.gadget_body)

/** For how long, and how far, a part is seen to turn with the whole device. */
private val TURNED = 180.milliseconds
private const val TURN = 90f

/** How the device is felt to be handled, which a toy on it answers to as if it were the thing held. */
val LocalHandling = staticCompositionLocalOf { Handling { emptyFlow() } }

private val Handled.control get() = when (this) {
    Handled.TWISTED -> Control.TWIST
    Handled.SHAKEN -> Control.SHAKE
}

/** How a hand moves a part, and [far] enough for it to count: in degrees for one that twists. */
private enum class Motion(val control: Control, picture: Int, val far: Float, private val most: Float) {
    PRESS(Control.PRESS, R.drawable.gadget_press, far = 0f, most = 22f),
    TWIST(Control.TWIST, R.drawable.gadget_twist, far = 45f, most = 360f),
    PULL(Control.PULL, R.drawable.gadget_pull, far = 80f, most = 160f),
    FLICK(Control.FLICK, R.drawable.gadget_flick, far = 60f, most = 70f),
    ;

    val picture = PictureSheet(picture)

    /** How far a finger has brought it that came down at [from] and is now [at] another place. */
    fun moved(part: Gadget.Part, from: Offset, at: Offset) = when (this) {
        PRESS -> most
        TWIST -> (part.area.center.let { (at - it).degrees - (from - it).degrees } + 540) % 360 - 180
        PULL -> (at.y - from.y).coerceIn(0f, most)
        FLICK -> (at - from).getDistance().coerceAtMost(most)
    }

    fun DrawScope.draw(part: Gadget.Part, moved: Float, picture: DrawScope.() -> Unit) = withTransform({
        if (this@Motion == TWIST) rotate(moved, part.area.center * (size.height / HIGH)) else translate(top = moved * size.height / HIGH)
    }) { picture() }
}

private val Offset.degrees get() = atan2(y, x) * 180 / PI.toFloat()

private val Gadget.Part.area get() = Rect(Offset(x.toFloat(), y.toFloat()), Size(width.toFloat(), height.toFloat()))

internal val GadgetBoard = Whole(HIGH / WIDE) { pile, ui, touches, modifier ->
    val here = ui.seats.firstOrNull { it.here }?.seat

    Held(pile, modifier) { control -> here?.let { seat -> touches.offers[seat]?.uses?.get(control)?.let { touches.onMove(seat, it) } } }
}

/** A gadget whose parts go with the finger on them, each used once a touch. */
@Composable
private fun Held(pile: PileView, modifier: Modifier, onUse: (Control) -> Unit) {
    val gadget = pile.pieces.firstOrNull() as? Gadget ?: return
    val parts = Motion.entries.mapNotNull { motion -> gadget.parts.firstOrNull { it.control == motion.control }?.let { motion to it } }
    var moving by remember { mutableStateOf<Pair<Motion, Float>?>(null) }
    val use by rememberUpdatedState(onUse)
    val resources = LocalResources.current
    val handling = LocalHandling.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    KeepUpright()

    LaunchedEffect(handling, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            handling.handled().collectLatest { handled ->
                use(handled.control)

                if (handled == Handled.TWISTED) {
                    moving = Motion.TWIST to TURN
                    delay(TURNED)
                    moving = null
                }
            }
        }
    }

    Box(
        modifier
            .testTag(pileTag(pile.id))
            .semantics { contentDescription = pile.label.shown() }
            // A pull near the edge of the screen is not a swipe out of the app
            .systemGestureExclusion()
            .pointerInput(gadget) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val scale = HIGH / size.height
                    val from = down.position * scale
                    // Some are touched over one another, where the nearer is meant
                    val (motion, part) = parts.filter { from in it.second.area }.minByOrNull { (it.second.area.center - from).getDistance() } ?: return@awaitEachGesture
                    var at = from
                    var isUsed = false

                    do {
                        val moved = motion.moved(part, from, at)
                        moving = motion to moved
                        if (!isUsed && abs(moved) >= motion.far) {
                            isUsed = true
                            use(part.control)
                        }

                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                        change?.consume()
                        at = (change?.position ?: break) * scale
                    } while (change.pressed)
                    moving = null
                }
            }
            .drawBehind {
                fun DrawScope.put(sheet: PictureSheet) = with(sheet) { draw(sheet.read(resources), picture = 0) }

                put(body)
                for ((motion, part) in parts) with(motion) { draw(part, moving?.takeIf { it.first == motion }?.second ?: 0f) { put(motion.picture) } }
            },
    )
}
