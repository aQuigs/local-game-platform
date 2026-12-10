package com.sqftware.gamenight.ui.pieces

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.BoardPictures
import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.Frame
import com.sqftware.gamenight.table.Person
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Portrait
import com.sqftware.gamenight.ui.Picture
import com.sqftware.gamenight.ui.picturesIn

private const val FALL_MILLIS = 200

/** How far over one that has fallen lies, in degrees. */
private const val FOLD = 55f

/** How dark it is there, in the shade of those that stand. */
private const val SHADE = 0.35f

/** A card's [edge], and what is behind whoever is on it, from its [middle] to its [rim]. */
private class Stock(val edge: Color, val middle: Color, val rim: Color)

private val Red = Stock(Color.White, Color(0xFFF4A79E), Color(0xFFC9302C))
private val Blue = Stock(Color.White, Color(0xFF8DB7F2), Color(0xFF2456B8))
private val Loose = Stock(Color(0xFFE6B820), Color(0xFFA9ADB5), Color(0xFF2B2F36))

private val Frame?.stock get() = when (this) {
    Frame.RED -> Red
    Frame.BLUE -> Blue
    null -> Loose
}

private val Band = Color(0xFF14121A)

private val CardColor.color get() = when (this) {
    CardColor.RED -> Color(0xFFB8403A)
    CardColor.YELLOW -> Color(0xFFE5A41C)
    CardColor.GREEN -> Color(0xFF3F8A4F)
    CardColor.BLUE -> Color(0xFF2F7F96)
}

private val faces by lazy { picturesIn(BoardPictures.portraits) }

/** As [Card.spoken][spoken]. */
fun Portrait?.spoken(): String = when {
    this == null -> "Face-down card"
    isUp -> person.word
    else -> "Flipped down"
}

internal object PortraitLook : PieceLook(R.string.board, aspect = 1.3f, corner = 0.06f, R.plurals.pieces_described) {
    override val isCounted get() = false
    override val besideBoard get() = 0.55f
    override val pick get() = R.string.table_pick_face

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) =
        (piece as? Portrait).let { PortraitFace(it, width, modifier, it.spoken().takeIf { speaks }) }
}

/** One portrait [width] wide, as [PlayingCard] is one card, which falls over its foot as it is flipped down. */
@Composable
fun PortraitFace(portrait: Portrait?, width: Dp, modifier: Modifier = Modifier, said: String? = portrait.spoken()) {
    // One that comes into view does not fall again
    val fall = key(portrait == null) { animateFloatAsState(if (portrait?.isUp == false) 1f else 0f, tween(FALL_MILLIS, easing = FastOutLinearInEasing)) }
    // On edge halfway, when its other side comes into view
    val isOver by remember(fall) { derivedStateOf { fall.value > 0.5f } }
    val stock = portrait?.frame.stock

    Box(modifier.size(width, width * PieceKind.PORTRAIT.look.aspect).clearAndSetSemantics { if (said != null) contentDescription = said }) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(width * 0.03f)
                .hinged { if (isOver) -FOLD - (90 - FOLD) * 2 * (1 - fall.value) else -180 * fall.value }
                .shadow(if (isOver) 0.dp else 3.dp, RoundedCornerShape(width * 0.06f), clip = true)
                .drawWithContent {
                    drawContent()
                    drawRect(Color.Black, alpha = SHADE * fall.value)
                }
                .background(stock.edge)
                .padding(if (portrait?.backdrop == null) width * 0.06f else 0.dp),
        ) {
            when {
                portrait == null -> Back(stock.edge, Color.White, width)
                isOver -> Back(stock.rim, Color.White.copy(alpha = 0.4f), width)
                else -> portrait.backdrop?.let { Printed(portrait.person, it.color, width) } ?: Front(portrait.person, portrait.frame, width)
            }
        }
    }
}

@Composable
private fun Front(person: Person, frame: Frame?, width: Dp) {
    val stock = frame.stock

    Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(stock.middle, stock.rim)))) {
        Picture(faces.getValue("FACE_$person"), Modifier.align(Alignment.TopCenter).size(width * 0.8f, width * 0.88f))
        PrintedLine(person.word, width * 0.17f, TextStyle(Color.White, fontWeight = FontWeight.Bold, shadow = Shadow(blurRadius = 4f)), Modifier.align(Alignment.BottomCenter))
    }
}

/** In front of a [backdrop], under a band with their name on it, as large as that lets it be. */
@Composable
private fun Printed(person: Person, backdrop: Color, width: Dp) {
    Column(Modifier.fillMaxSize().background(backdrop), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().weight(1f).background(Band), Alignment.Center) {
            PrintedLine(person.word, width * minOf(0.15f, 1.65f / person.word.length), TextStyle(Color.White, fontWeight = FontWeight.Medium, fontFamily = Lettering))
        }
        Picture(faces.getValue("FACE_$person"), Modifier.size(width * 0.94f, width * 1.034f))
    }
}

@Composable
private fun Back(color: Color, ink: Color, width: Dp) {
    Box(Modifier.fillMaxSize().background(color), Alignment.Center) {
        PrintedLine("?", width * 0.5f, TextStyle(ink, fontWeight = FontWeight.Bold))
    }
}
