package com.sqftware.gamenight.ui

import android.graphics.Color.parseColor
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.decodeToImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.util.Base64
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/** The symbols of [svg], by what they are called. */
internal fun picturesIn(svg: String): Map<String, Picture> = read(svg).all("symbol").associate { it.getAttribute("id") to Picture(it) }

/** All of [svg] in its own size, for one of so many paths that drawing them with each frame would take too long. */
internal fun imageOf(svg: String): ImageBitmap {
    val drawing = read(svg)
    val size = Size(drawing.number("width"), drawing.number("height"))
    val image = ImageBitmap(size.width.toInt(), size.height.toInt())
    val pictures = drawing.all("image").associate { "#${it.getAttribute("id")}" to it.image() }

    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), size) {
        for (each in drawing.all("*").filter { it.parentNode == drawing }) {
            when (each.tagName) {
                "use" -> drawImage(pictures.getValue(each.getAttribute("href")), Offset(each.number("x"), each.number("y")), colorFilter = each.referred("filter")?.recoloring())
                "path" -> {
                    val hole = each.referred("clip-path")?.all("path")?.single()

                    if (hole == null) draw(each) else clipPath(hole.shape()) { draw(each) }
                }
            }
        }
    }

    return image
}

private fun DrawScope.draw(path: Element) {
    val shape = path.shape()

    path.paint("fill")?.let { drawPath(shape, it) }
    path.paint("stroke")?.let { drawPath(shape, it, style = path.line()) }
}

/** What a path of a symbol is painted with. */
internal class Paints(val fill: Brush?, val stroke: Brush?, val width: Float)

/** A symbol of an SVG made of them. */
internal class Picture(private val symbol: Element) {
    private val drawings = mutableMapOf<Any, ImageVector>()

    /** Of one that is a single path. */
    val path: Path get() = symbol.all("path").single().shape()

    /** With [ink] for whatever it leaves the color of open. */
    fun drawnIn(ink: Color): ImageVector =
        drawnIn(ink) { Paints(it.paint("fill", ink), it.paint("stroke", ink), it.getAttribute("stroke-width").ifEmpty { symbol.getAttribute("stroke-width") }.toFloat()) }

    /** In a [material] that gives each path its [paints]. */
    fun drawnIn(material: Any, paints: (Element) -> Paints): ImageVector = drawings.getOrPut(material) {
        val (width, height) = symbol.getAttribute("viewBox").split(' ').takeLast(2).map(String::toFloat)
        val drawing = ImageVector.Builder(defaultWidth = width.dp, defaultHeight = height.dp, viewportWidth = width, viewportHeight = height)

        for (path in symbol.all("path")) {
            val painted = paints(path)

            drawing.addPath(
                addPathNodes(path.getAttribute("d")),
                fill = painted.fill,
                stroke = painted.stroke,
                strokeLineWidth = painted.width,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }

        drawing.build()
    }
}

@Composable
internal fun Picture(picture: Picture, modifier: Modifier = Modifier, ink: Color = Color.Black) {
    Image(rememberVectorPainter(picture.drawnIn(ink)), contentDescription = null, modifier, contentScale = ContentScale.FillBounds)
}

private fun Element.all(tag: String) = getElementsByTagName(tag).let { found -> List(found.length) { found.item(it) as Element } }

private fun Element.number(attribute: String) = getAttribute(attribute).toFloat()

private fun Element.shape(): Path = PathParser().parsePathString(getAttribute("d")).toPath().also { if (getAttribute("fill-rule") == "evenodd") it.fillType = PathFillType.EvenOdd }

private fun Element.image(): ImageBitmap = Base64.getDecoder().decode(getAttribute("href").substringAfter(',')).decodeToImageBitmap()

/** Of one in the colors that are seen, as `sRGB` has it: what an SVG adds to a color is out of 1, and here out of 255. */
private fun Element.recoloring(): ColorFilter {
    val values = all("feColorMatrix").single().getAttribute("values").split(' ').map(String::toFloat)

    return ColorFilter.colorMatrix(ColorMatrix(FloatArray(values.size) { if (it % 5 == 4) values[it] * 255 else values[it] }))
}

private fun Element.line() = Stroke(
    number("stroke-width"),
    cap = if (getAttribute("stroke-linecap") == "round") StrokeCap.Round else StrokeCap.Butt,
    join = if (getAttribute("stroke-linejoin") == "miter") StrokeJoin.Miter else StrokeJoin.Round,
    pathEffect = if (hasAttribute("stroke-dasharray")) PathEffect.dashPathEffect(getAttribute("stroke-dasharray").split(' ').map(String::toFloat).toFloatArray()) else null,
)

private fun Element.paint(attribute: String, ink: Color = Color.Black): Brush? = when (getAttribute(attribute)) {
    "", "none" -> null
    "currentColor" -> SolidColor(ink)
    else -> referred(attribute)?.gradient() ?: SolidColor(color(attribute, "$attribute-opacity"))
}

private fun Element.color(attribute: String, opacity: String) = Color(parseColor(getAttribute(attribute))).copy(alpha = if (hasAttribute(opacity)) number(opacity) else 1f)

/** What an [attribute] names as `url(#its-id)`, which an SVG has before all that it draws. */
private fun Element.referred(attribute: String): Element? {
    val id = getAttribute(attribute).takeIf { it.startsWith("url(#") }?.removeSurrounding("url(#", ")") ?: return null

    return generateSequence(ownerDocument.documentElement.firstChild) { it.nextSibling }.filterIsInstance<Element>().first { it.getAttribute("id") == id }
}

/** Given in the units of what it paints. */
private fun Element.gradient(): Brush {
    val colors = all("stop").map { it.number("offset") to it.color("stop-color", "stop-opacity") }.toTypedArray()

    return if (tagName == "linearGradient") Brush.linearGradient(*colors, start = Offset(number("x1"), number("y1")), end = Offset(number("x2"), number("y2")))
    else Brush.radialGradient(*colors, center = Offset(number("cx"), number("cy")), radius = number("r")).also {
        if (hasAttribute("gradientTransform")) (it as ShaderBrush).transform = Matrix().apply { scale(y = getAttribute("gradientTransform").removeSurrounding("scale(1 ", ")").toFloat()) }
    }
}

private fun read(svg: String): Element = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(svg.byteInputStream()).documentElement
