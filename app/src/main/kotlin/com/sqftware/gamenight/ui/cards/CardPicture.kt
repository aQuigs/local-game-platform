package com.sqftware.gamenight.ui.cards

import android.graphics.Color.parseColor
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.PathParser
import com.sqftware.gamenight.cards.Rank
import com.sqftware.gamenight.cards.cardPictures
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/** How wide a card is in [cardPictures]. */
private const val WIDTH = 100f

/** The pictures of [cardPictures], by the rank of the cards they are on. */
private val pictures: Map<Rank, Picture> by lazy {
    val svg = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(cardPictures.byteInputStream()).documentElement

    svg.all("symbol").associate { Rank.valueOf(it.getAttribute("id")) to Picture(it) }
}

val Rank.isPictured: Boolean get() = this in pictures

/** The picture on a card of a [rank] that has one, with [ink] for the color of its suit. */
@Composable
fun CardPicture(rank: Rank, ink: Color, modifier: Modifier = Modifier) {
    val picture = pictures.getValue(rank)

    Canvas(modifier) {
        scale(size.width / WIDTH, pivot = Offset.Zero) {
            for (shape in picture.shapes) {
                drawPath(shape.outline, shape.fill.takeOrElse { ink })
                drawPath(shape.outline, shape.stroke.takeOrElse { ink }, style = picture.line)
            }
        }
    }
}

/** Shapes painted one over another. */
private class Picture(symbol: Element) {
    val shapes = symbol.all("path").map(::Shape)
    val line = Stroke(symbol.getAttribute("stroke-width").toFloat(), cap = StrokeCap.Round, join = StrokeJoin.Round)
}

private class Shape(path: Element) {
    val outline = PathParser().parsePathString(path.getAttribute("d")).toPath()
    val fill = path.paint("fill")
    val stroke = path.paint("stroke")
}

private fun Element.all(tag: String) = getElementsByTagName(tag).let { found -> List(found.length) { found.item(it) as Element } }

/** Unspecified where it is the color of the card's suit. */
private fun Element.paint(attribute: String) = when (val paint = getAttribute(attribute)) {
    "none" -> Color.Transparent
    "currentColor" -> Color.Unspecified
    else -> Color(parseColor(paint))
}
