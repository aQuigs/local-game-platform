package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.em
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Headshot
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.Role

private const val COLUMNS = 5
private val sheet = PictureSheet(R.drawable.headshots, COLUMNS, rows = 4, room = 1f)

/** How tall a space on a board is, for its width: a square picture under a band. */
private const val BAND = 0.17f
internal const val SPACE_ASPECT = 1 + BAND

private val Ink = Color(0xFF131118)
private val Print = Color(0xFF45444A)
private val Title = TextStyle(Ink, fontWeight = FontWeight.Medium, fontFamily = Lettering)

internal object HeadshotLook : PieceLook(R.string.board, aspect = 1.4f, corner = 0.05f, R.plurals.pieces_described) {
    override val isCounted get() = false
    override val atSeat get() = 0.9f
    override val pick get() = R.string.table_pick_face

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val shot = piece as? Headshot
        val said = (shot?.role?.word ?: "Face-down card").takeIf { speaks }

        when {
            shot == null -> CardFrame(isBack = false, width, modifier, said, dimmed, aspect, corner) { MarqueeBack(width) }
            shot.traits == null -> Space(shot, width, modifier.clearAndSetSemantics { if (said != null) contentDescription = said })
            else -> CardFrame(isBack = false, width, modifier, said, dimmed, aspect, corner) { HeadshotCard(shot, width) }
        }
    }
}

/** Under a black band, which also goes up its side if there is an aside. */
@Composable
private fun Space(shot: Headshot, width: Dp, modifier: Modifier) {
    val band = width * BAND
    val side = if (shot.aside.isEmpty()) width * 0f else band
    val name = shot.role.word

    Box(modifier.size(width, width * SPACE_ASPECT).clip(RoundedCornerShape(width * 0.08f)).background(Ink)) {
        Likeness(shot.role, width, Modifier.absolutePadding(left = side, top = band).fillMaxSize().clip(RoundedCornerShape(width * 0.02f)), Alignment.Center)
        Box(Modifier.absolutePadding(left = side).size(width - side, band), Alignment.Center) { PrintedLine(name, width * minOf(0.14f, 1.6f / name.length), Title.copy(Color.White)) }
        Box(Modifier.width(side).fillMaxHeight(), Alignment.Center) {
            PrintedLine(shot.aside, width * 0.09f, Title.copy(Color.White, fontWeight = FontWeight.Bold), Modifier.wrapContentSize(unbounded = true).rotate(-90f))
        }
    }
}

@Composable
private fun HeadshotCard(shot: Headshot, width: Dp) {
    val traits = shot.traits.orEmpty()

    Column(Modifier.fillMaxSize().background(Color.White).padding(top = width * 0.06f), horizontalAlignment = Alignment.CenterHorizontally) {
        Likeness(shot.role, width * 0.88f, Modifier.size(width * 0.88f, width * 0.8f).clip(RoundedCornerShape(width * 0.08f)), Alignment.TopCenter)

        Row(Modifier.padding(top = width * 0.01f), Arrangement.spacedBy(width * 0.02f), Alignment.Bottom) {
            PrintedLine(shot.role.word, width * 0.115f, Title)
            if (shot.aside.isNotEmpty()) PrintedLine("(${shot.aside})", width * 0.058f, TextStyle(Ink, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic))
        }

        Text(
            traits,
            Modifier.wrapContentSize(unbounded = true),
            style = TextStyle(Print, with(LocalDensity.current) { (width * minOf(0.09f, 1.9f / traits.lines().maxOf { it.length })).toSp() }, textAlign = TextAlign.Center, lineHeight = 1.15.em),
        )
    }
}

/** As much of the picture, so [wide], as [modifier] leaves room for. */
@Composable
private fun Likeness(role: Role, wide: Dp, modifier: Modifier, alignment: Alignment) {
    val picture = sheet.read(LocalResources.current)

    Box(modifier) {
        Box(Modifier.wrapContentSize(alignment, unbounded = true).size(wide).drawBehind { with(sheet) { draw(picture, role.ordinal % COLUMNS, role.ordinal / COLUMNS) } })
    }
}
