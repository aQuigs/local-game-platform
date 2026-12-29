package com.sqftware.gamenight.ui.phone

import android.content.res.Resources
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.asComposeShader
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.decodeToImageBitmap
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.graphics.skiaPaint
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.sqftware.gamenight.ui.imageOf
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Color4f
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Gradient
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.VertexMode

/** What works out each point of a picture by its [source], in the language that every phone's shaders share, from what it was [set] last. */
internal class Shading(source: String) {
    private val own = RuntimeShaderBuilder(RuntimeEffect.makeForShader(source))

    val shader: Shader get() = own.makeShader().asComposeShader()

    fun set(name: String, vararg values: Float) = own.uniform(name, values)
}

/** As on Android. Skia takes no more of an array than all of it. */
internal fun Canvas.drawTriangles(spots: FloatArray, tints: IntArray?, triangles: ShortArray, count: Int, paint: Paint, on: FloatArray? = null, corners: Int = spots.size / 2) {
    // Without a picture for them to tint, they would tint the paint's own color, which is black where nobody chose it
    val blend = if (paint.shader == null) BlendMode.DST else BlendMode.MODULATE

    skiaCanvas.drawVertices(VertexMode.TRIANGLES, spots.first(2 * corners), tints?.first(corners), on?.first(2 * corners), triangles.first(count), blend, paint.skiaPaint)
}

private fun FloatArray.first(count: Int) = if (size == count) this else copyOf(count)

private fun IntArray.first(count: Int) = if (size == count) this else copyOf(count)

private fun ShortArray.first(count: Int) = if (size == count) this else copyOf(count)

/** Draws the first so many of the lines whose [ends] are at four numbers each. */
internal fun Canvas.drawLines(ends: FloatArray, count: Int, paint: Paint) {
    skiaCanvas.drawLines(ends.first(4 * count), paint.skiaPaint)
}

private val Smoothly = FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR)

/** Paints with a [picture] that stays smooth when it is drawn far smaller than it is. */
internal fun smooth(picture: ImageBitmap): Shader =
    Image.makeFromBitmap(picture.asSkiaBitmap()).makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, Smoothly).asComposeShader()

/** Goes through the colors of [stops] from one circle out to another, which Compose has only about one middle. */
internal fun widening(from: Offset, fromRadius: Float, to: Offset, toRadius: Float, stops: List<Pair<Float, Color>>): Shader {
    val colors = stops.map { (_, color) -> Color4f(color.red, color.green, color.blue, color.alpha) }.toTypedArray()

    return org.jetbrains.skia.Shader.makeTwoPointConicalGradient(
        from.x, from.y, fromRadius, to.x, to.y, toRadius,
        Gradient(Gradient.Colors(colors, stops.map { (at) -> at }.toFloatArray(), FilterTileMode.CLAMP)),
    ).asComposeShader()
}

/** Of these [pixels], each 0xAARRGGBB, so many across. */
internal fun imageOf(pixels: IntArray, wide: Int): ImageBitmap {
    val bytes = ByteArray(4 * pixels.size) { (pixels[it / 4] shr 8 * (it % 4)).toByte() }

    return Image.makeRaster(ImageInfo(wide, pixels.size / wide, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL), bytes, 4 * wide).toComposeImageBitmap()
}

/** What is in a [file], with only [every] so many of its pixels each way. */
internal fun decoded(file: ByteArray, every: Int): ImageBitmap? {
    val whole = Image.makeFromEncoded(file)
    if (every == 1) return whole.toComposeImageBitmap()

    val less = Bitmap().apply { allocN32Pixels(whole.width / every, whole.height / every) }
    org.jetbrains.skia.Canvas(less).drawImageRect(whole, Rect(0f, 0f, whole.width.toFloat(), whole.height.toFloat()), Rect(0f, 0f, less.width.toFloat(), less.height.toFloat()), Smoothly, null, strict = true)

    return less.asComposeImageBitmap()
}

/** The picture of that [id], from an image or an SVG. */
internal fun Resources.picture(id: Int): ImageBitmap = read(id).let { if (pathOf(id).endsWith(".svg")) imageOf(it.decodeToString()) else it.decodeToImageBitmap() }

/** The app's own font of that [id], as heavy as [weight] where it comes in more than one. */
internal fun fontIn(id: Int, weight: FontWeight = FontWeight.Normal): Font =
    androidx.compose.ui.text.platform.Font(Resources.pathOf(id), { Resources.read(id) }, weight, FontStyle.Normal, FontVariation.Settings(weight, FontStyle.Normal))
