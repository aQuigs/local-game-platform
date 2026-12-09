package com.sqftware.gamenight.ui.pieces

import android.graphics.Color.parseColor
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.cards.CardPictures
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Rank
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

private val storybook by lazy { picturesIn(CardPictures.storybook) }
private val traditional by lazy { picturesIn(CardPictures.traditional) }

internal fun storybookPicture(rank: Rank): CardPicture? = storybook[rank.name]

/** A joker's picture, or half of a face card's: the other half is the same upside down. */
internal fun traditionalPicture(card: Card): CardPicture? = traditional[if (card.isJoker) "JESTER" else "${card.rank.name}_${card.suit.name}"]

private fun picturesIn(svg: String): Map<String, CardPicture> {
    val symbols = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(svg.byteInputStream()).documentElement.all("symbol")

    return symbols.associate { it.getAttribute("id") to CardPicture(it) }
}

/** A symbol of one of [CardPictures]. */
internal class CardPicture(private val symbol: Element) {
    private val drawings = mutableMapOf<Color, ImageVector>()

    /** With [ink] for the color of its suit. */
    fun drawnIn(ink: Color): ImageVector = drawings.getOrPut(ink) {
        val (width, height) = symbol.getAttribute("viewBox").split(' ').takeLast(2).map(String::toFloat)
        val drawing = ImageVector.Builder(defaultWidth = width.dp, defaultHeight = height.dp, viewportWidth = width, viewportHeight = height)

        for (path in symbol.all("path")) {
            drawing.addPath(
                addPathNodes(path.getAttribute("d")),
                fill = path.paint("fill", ink),
                stroke = path.paint("stroke", ink),
                strokeLineWidth = path.getAttribute("stroke-width").ifEmpty { symbol.getAttribute("stroke-width") }.toFloat(),
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }

        drawing.build()
    }
}

@Composable
internal fun CardPicture(picture: CardPicture, ink: Color, modifier: Modifier = Modifier) {
    Image(rememberVectorPainter(picture.drawnIn(ink)), contentDescription = null, modifier, contentScale = ContentScale.FillBounds)
}

private fun Element.all(tag: String) = getElementsByTagName(tag).let { found -> List(found.length) { found.item(it) as Element } }

private fun Element.paint(attribute: String, ink: Color) = when (val paint = getAttribute(attribute)) {
    "", "none" -> null
    "currentColor" -> SolidColor(ink)
    else -> SolidColor(Color(parseColor(paint)))
}
