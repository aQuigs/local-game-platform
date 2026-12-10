package com.sqftware.gamenight.ui.pieces

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Flap
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind

/** How far over a shut one lies, in degrees, and how long it takes to fall. */
private const val FOLD = 60f
private const val FALL_MILLIS = 160

/** How dark it is there, in the shade of those that stand. */
private const val SHADE = 0.2f

private val Maple = listOf(Color(0xFFEFCF9B), Color(0xFFD3A565), Color(0xFFA97840))
private val Burned = Color(0xFF4A2410)

/** As [Card.spoken][spoken]. */
fun Flap.spoken(): String = if (isUp) "Up" else "Shut"

internal object FlapLook : PieceLook(R.string.tiles, aspect = 2.2f, corner = 0.16f, R.plurals.flaps_described) {
    override val turn get() = R.string.table_turn_flap

    // Every flap is seen
    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        (piece as? Flap)?.let { FlapFace(it, width, modifier, it.spoken().takeIf { speaks }) }
    }
}

/** Turned so many [degrees] over its foot. */
internal fun Modifier.hinged(degrees: () -> Float): Modifier = graphicsLayer {
    rotationX = degrees()
    transformOrigin = TransformOrigin(0.5f, 1f)
    cameraDistance = 40f
}

/** One wooden tile [width] wide, as [PlayingCard] is one card, which falls over its foot as it is shut. */
@Composable
fun FlapFace(flap: Flap, width: Dp, modifier: Modifier = Modifier, said: String? = flap.spoken()) {
    val fallen by animateFloatAsState(if (flap.isUp) 0f else 1f, tween(FALL_MILLIS, easing = FastOutLinearInEasing))

    Box(modifier.size(width, width * PieceKind.FLAP.look.aspect).clearAndSetSemantics { if (said != null) contentDescription = said }) {
        Box(
            Modifier
                .matchParentSize()
                .padding(2.dp)
                .hinged { -FOLD * fallen }
                .drawWithCache {
                    val corner = CornerRadius(size.width * 0.16f)
                    val wood = Brush.verticalGradient(0f to Maple[0], 0.7f to Maple[1], 1f to Maple[2])
                    val edge = 2.dp.toPx()

                    onDrawBehind {
                        drawRoundRect(Color.Black, Offset(0f, edge), size, corner, alpha = 0.45f)
                        drawRoundRect(wood, size = size, cornerRadius = corner)
                        for (line in 1..5) {
                            val x = size.width * (line / 6f + 0.04f * (line % 2))
                            drawLine(Burned, Offset(x, edge), Offset(x + edge, size.height - edge), 1.dp.toPx(), alpha = 0.09f)
                        }
                        drawRoundRect(Color.White, Offset(edge, edge / 2), Size(size.width - edge * 2, edge), corner, alpha = 0.5f)
                        drawRoundRect(Color.Black, size = size, cornerRadius = corner, alpha = SHADE * fallen)
                    }
                },
            Alignment.Center,
        ) {
            // Sized from the tile, as a card's rank is from the card
            val style = with(LocalDensity.current) {
                TextStyle(Burned, (width * 0.6f).toSp(), FontWeight.Bold, fontFamily = FontFamily.Serif, shadow = Shadow(Color.White.copy(alpha = 0.5f), Offset(0f, 1.dp.toPx())))
            }

            Text("${flap.number}", style = style, softWrap = false)
        }
    }
}
