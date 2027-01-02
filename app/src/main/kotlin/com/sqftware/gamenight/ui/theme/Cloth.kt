package com.sqftware.gamenight.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection.Ltr
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.sqftware.gamenight.ui.phone.imageOf
import com.sqftware.gamenight.ui.phone.restingKeyboard
import kotlin.math.abs
import kotlin.random.Random

private val Wood = Brush.linearGradient(listOf(Color(0xFF3B2318), Color(0xFF21120C), Color(0xFF2F1B12)))
internal val Inlay = Color(0x88D9B26A)
private val InlayWidth = 1.5.dp
private val Rail = 6.dp
private val RailShape = RoundedCornerShape(28.dp)

/** A whole screen of the table: its felt, in a wooden rail, with [content] on it. */
@Composable
fun Cloth(content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme

    Surface(Modifier.fillMaxSize()) {
        // A surface stretches what is directly on it, which would undo a test's smaller screen
        Box {
            Box(
                Modifier
                    .matchParentSize()
                    .background(Wood)
                    .padding(Rail)
                    .felt(scheme.surface, scheme.surfaceVariant, RailShape)
                    .innerShadow(RailShape, Shadow(radius = 24.dp, color = Color.Black, alpha = 0.6f))
                    .border(InlayWidth, Inlay, RailShape),
            )
            content()
        }
    }
}

/** Keeps what is on a [Cloth] clear of its rail, and of what the system draws over it but a keyboard: one up for the chat would leave some games too little room to be drawn. */
@Composable
fun Modifier.insideRail(): Modifier = windowInsetsPadding(inside())

/**
 * Keeps what is [insideRail] over the device's keyboard too, but at [least] so high: with less room over the keyboard, the top of it is out of sight. It is laid
 * out once for where the keyboard comes to rest, and only moved along with it until then.
 */
@Composable
fun Modifier.overKeyboard(least: Dp): Modifier {
    val keyboard = WindowInsets.ime.exclude(inside())
    val resting = restingKeyboard().exclude(inside())

    return clipToBounds().layout { measurable, constraints ->
        val whole = constraints.maxHeight
        val high = maxOf(whole - resting.getBottom(this), minOf(least.roundToPx(), whole))
        val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = high))

        layout(placeable.width, whole) { placeable.place(0, whole - keyboard.getBottom(this@layout) - high) }
    }
}

@Composable
private fun inside(): WindowInsets = (Rail + InlayWidth).let { rail -> WindowInsets.systemBars.union(WindowInsets.displayCutout).union(WindowInsets(rail, rail, rail, rail)) }

/** How far it is out to the rail from what is [insideRail], on each side. */
class ToRail(val left: Dp, val top: Dp, val right: Dp, val bottom: Dp)

@Composable
fun toRail(): ToRail {
    val inside = inside().asPaddingValues()

    return ToRail(inside.calculateLeftPadding(Ltr) - Rail, inside.calculateTopPadding() - Rail, inside.calculateRightPadding(Ltr) - Rail, inside.calculateBottomPadding() - Rail)
}

/** Reaches [past] what is [insideRail] as far as the rail, but at the [top] only so far, where the system may tell the time. */
fun Modifier.outToRail(past: ToRail, top: Dp = 0.dp): Modifier = layout { measurable, constraints ->
    val (left, above, right, bottom) = listOf(past.left, top, past.right, past.bottom).map { it.roundToPx() }
    val placeable = measurable.measure(constraints.offset(left + right, above + bottom))

    layout(placeable.width - left - right, placeable.height - above - bottom) { placeable.place(-left, -above) }
}

/** Lights the inlay of the rail, and the felt beside it by so much [light], from a box [insideRail]. */
@Composable
fun LitRail(light: () -> Float) {
    val past = toRail()
    val bright = lerp(LocalTableColors.current.playable, Color.White, 0.2f)

    Box(
        Modifier
            .fillMaxSize()
            .outToRail(past, past.top)
            // The inlay is all lit long before the felt is
            .graphicsLayer { alpha = (light() * 3).coerceAtMost(1f) }
            .border(InlayWidth * 3, bright, RailShape)
            .graphicsLayer {
                alpha = light()
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .innerShadow(RailShape, Shadow(radius = 40.dp, color = bright)),
    )
}

/** Cuts off what is drawn farther [past] what is [insideRail] than that. */
fun Modifier.cutByRail(past: ToRail): Modifier = drawWithCache {
    val cloth = Rect(-past.left.toPx(), -past.top.toPx(), size.width + past.right.toPx(), size.height + past.bottom.toPx())
    val shape = Path().apply {
        addOutline(RailShape.createOutline(cloth.size, Ltr, this@drawWithCache))
        translate(cloth.topLeft)
    }

    onDrawWithContent { clipRect(cloth.left, 0f, cloth.right, cloth.bottom) { clipPath(shape) { this@onDrawWithContent.drawContent() } } }
}

/** A [cloth] where the light falls on it. What is [raised] off it is lighter still, or gold words would be hard to read there. */
internal fun lit(cloth: Color, raised: Color): Color = lerp(cloth, raised, 0.9f)

/** [cloth] with its nap, lit in the middle. */
fun Modifier.felt(cloth: Color, raised: Color, shape: Shape): Modifier = clip(shape).drawWithCache {
    val lit = lit(cloth, raised)
    val light = Brush.radialGradient(0f to lit, 0.55f to lerp(lit, cloth, 0.6f), 1f to lerp(cloth, Color.Black, 0.3f), radius = size.maxDimension * 0.6f)

    onDrawBehind {
        drawRect(light)
        drawRect(Nap)
    }
}

private const val TILE = 256

/** Soft specks, lighter and darker than the cloth they lie over. */
private val Nap: Brush by lazy {
    val random = Random(seed = 1)
    val specks = FloatArray(TILE * TILE) { random.nextFloat() - 0.5f }

    val pixels = IntArray(TILE * TILE) { at ->
        var tone = 0f
        // Each melts into those around it, past the edge into the next tile's, so that no seam shows
        for (y in 0..2) {
            for (x in 0..2) {
                tone += specks[(at / TILE + y) % TILE * TILE + (at % TILE + x) % TILE]
            }
        }

        // On dark cloth, white shows far more than black
        val strength = abs(tone) * if (tone > 0) 9 else 27
        (strength.toInt() shl 24) or if (tone > 0) 0xFFFFFF else 0
    }

    ShaderBrush(ImageShader(imageOf(pixels, TILE), TileMode.Repeated, TileMode.Repeated))
}
