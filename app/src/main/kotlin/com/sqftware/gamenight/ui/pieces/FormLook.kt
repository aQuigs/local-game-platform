package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em

/** All there is to how a form looks: its paper, its inks and its type, the letter on it, and its timer. How it is laid out and written on is in FormSheet.kt. The page has the same under `.form` in style.css. */
internal object FormLook {
    val Paper = Color(0xFFFFFDF6)
    val Edge = Color(0xFFC9C2B0)
    val Rule = Color(0xFFCFC9BC)
    val Head = Color(0xFFC63F31)
    val OnHead = Color(0xFFFFFFFF)
    val Active = Color(0xFFFFE89A)
    val Asked = Color(0xFF55524B)
    val Written = Color(0xFF16161A)
    val Crossed = Color(0xFFB3261E)
    val Scored = Color(0xFF1B7F3B)

    val Asks = TextStyle(Asked, fontFamily = Lettering, fontWeight = FontWeight.Medium, lineHeight = 1.1.em)
    val Answer = TextStyle(Written, fontFamily = Lettering, fontWeight = FontWeight.Bold, lineHeight = 1.1.em)
    val Title = TextStyle(OnHead, fontFamily = Lettering, fontWeight = FontWeight.Bold, lineHeight = 1.1.em)

    private val TimeLeft = Color(0xFFFFFFFF)
    private val Dial = Color(0xFF26262A)
    private val Tile = RoundedCornerShape(6.dp)

    /** What every line starts with. */
    @Composable
    fun Start(letter: String, size: Dp) = Box(Modifier.size(size).background(Paper, Tile).border(1.5.dp, Edge, Tile), Alignment.Center) {
        Text(letter, style = Title.copy(color = Written, fontWeight = FontWeight.Black, fontSize = with(LocalDensity.current) { (size * 0.8f).toSp() }))
    }

    /** A dial with as much of it white as there is time [left], from 1 to 0. */
    fun Modifier.timerFace(left: () -> Float) = drawBehind {
        val rim = size.minDimension * 0.1f
        val dial = Size(size.minDimension - rim * 2, size.minDimension - rim * 2)

        drawCircle(Dial)
        drawArc(TimeLeft, -90f, 360 * left(), useCenter = true, Offset(rim, rim), dial)
    }
}
