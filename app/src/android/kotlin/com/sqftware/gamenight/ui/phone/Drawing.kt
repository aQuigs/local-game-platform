package com.sqftware.gamenight.ui.phone

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.RadialGradient
import android.graphics.RuntimeShader
import android.graphics.Shader.TileMode
import androidx.annotation.AnyRes
import androidx.annotation.FontRes
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.nativePaint
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.sqftware.gamenight.ui.imageOf

/** What works out each point of a picture by its [source], in the language that every phone's shaders share, from what it was [set] last. */
internal class Shading(source: String) {
    private val own = RuntimeShader(source)

    val shader: Shader get() = own

    fun set(name: String, vararg values: Float) = own.setFloatUniform(name, values)
}

/**
 * Draws so many corners of [triangles], each of which is one of the first [corners] of [spots], at two numbers each, with its own of [tints], or where that
 * is [on] the picture in [paint]. It takes no lists, as Compose's own does, which are too slow for thousands in each frame.
 */
internal fun Canvas.drawTriangles(spots: FloatArray, tints: IntArray?, triangles: ShortArray, count: Int, paint: Paint, on: FloatArray? = null, corners: Int = spots.size / 2) =
    nativeCanvas.drawVertices(android.graphics.Canvas.VertexMode.TRIANGLES, 2 * corners, spots, 0, on, 0, tints, 0, triangles, 0, count, paint.nativePaint)

/** Draws the first so many of the lines whose [ends] are at four numbers each. */
internal fun Canvas.drawLines(ends: FloatArray, count: Int, paint: Paint) = nativeCanvas.drawLines(ends, 0, 4 * count, paint.nativePaint)

/** Paints with a [picture] that stays smooth when it is drawn far smaller than it is. */
internal fun smooth(picture: ImageBitmap): Shader = BitmapShader(picture.asAndroidBitmap().apply { setHasMipMap(true) }, TileMode.CLAMP, TileMode.CLAMP)

/** Goes through the colors of [stops] from one circle out to another, which Compose has only about one middle. */
internal fun widening(from: Offset, fromRadius: Float, to: Offset, toRadius: Float, stops: List<Pair<Float, Color>>): Shader = RadialGradient(
    from.x, from.y, fromRadius, to.x, to.y, toRadius,
    LongArray(stops.size) { android.graphics.Color.pack(stops[it].second.toArgb()) }, FloatArray(stops.size) { stops[it].first }, TileMode.CLAMP,
)

/** Of these [pixels], each 0xAARRGGBB, so many across. */
internal fun imageOf(pixels: IntArray, wide: Int): ImageBitmap = Bitmap.createBitmap(pixels, wide, pixels.size / wide, Bitmap.Config.ARGB_8888).asImageBitmap()

/** What is in a [file], with only [every] so many of its pixels each way. */
internal fun decoded(file: ByteArray, every: Int): ImageBitmap? = BitmapFactory.decodeByteArray(file, 0, file.size, BitmapFactory.Options().apply { inSampleSize = every })?.asImageBitmap()

/** The picture of that [id], from an image or an SVG. */
internal fun Resources.picture(@AnyRes id: Int): ImageBitmap =
    if (getResourceTypeName(id) == "raw") imageOf(openRawResource(id).bufferedReader().use { it.readText() }) else ImageBitmap.imageResource(this, id)

/** The app's own font of that [id], as heavy as [weight] where it comes in more than one. */
internal fun fontIn(@FontRes id: Int, weight: FontWeight = FontWeight.Normal): Font = Font(id, weight, variationSettings = FontVariation.Settings(weight, FontStyle.Normal))
