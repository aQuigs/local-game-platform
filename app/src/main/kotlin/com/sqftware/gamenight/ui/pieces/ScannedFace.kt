package com.sqftware.gamenight.ui.pieces

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.core.graphics.createBitmap
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Fireworks
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.SharedPaper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A picture, read with only every so many of its pixels each way. */
internal data class Scan(val picture: String, val every: Int)

/** The pictures drawn last, so many bytes of them, since those of a whole set would fill a phone's memory. */
internal object Scans : LruCache<Scan, Bitmap>(48 * 1024 * 1024) {
    override fun sizeOf(scan: Scan, picture: Bitmap) = picture.byteCount

    /** Null for a card that this app has no picture of. */
    override fun create(scan: Scan): Bitmap? {
        val own = ScannedCard::class.java.getResourceAsStream("/${scan.picture}")?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = scan.every })
        } ?: return null
        val shared = SharedPaper.all[scan.picture] ?: return own

        return own.on(shared.papers.map { get(scan.copy(picture = it)) ?: return null }, shared, SharedPaper.SQUARE / scan.every)
    }
}

private val onlyOn = Paint().apply { blendMode = BlendMode.SRC_ATOP }
private val inPlace = Paint().apply { blendMode = BlendMode.SRC }

/** The whole card, as [SharedPaper] says, with a square so many pixels wide. */
private fun Bitmap.on(papers: List<Bitmap>, shared: SharedPaper, square: Int): Bitmap {
    val card = createBitmap(width, height)

    Canvas(card).run {
        // Or a paper read before the display's density changed would be drawn in another size
        density = Bitmap.DENSITY_NONE
        drawBitmap(this@on, 0f, 0f, null)
        papers.forEach { drawBitmap(it, 0f, 0f, onlyOn) }
        for (patch in shared.patches) {
            val place = with(patch) { Rect(left * square, top * square, right * square, bottom * square) }
            drawBitmap(this@on, place, place, inPlace)
        }
        drawColor(0xff000000.toInt() or shared.ink, BlendMode.DST_OVER)
    }

    return card
}

/**
 * All of [card], [width] wide, or its name where there is no picture of it. It is read as large as it is drawn, which takes too long for a frame, so until then a
 * card is as it was drawn last, in whatever size, or blank. One that [isTurned] lies on its side, with its top to the right.
 */
@Composable
internal fun ScannedFace(card: ScannedCard, width: Dp, isTurned: Boolean = false) {
    Fireworks.of(card)?.let { return FireworksFace(it) }

    val across = if (isTurned) width / CARD_ASPECT else width
    val pixels = with(LocalDensity.current) { across.toPx() }
    val scan = Scan(card.set.picture(card.card), listOf(4, 2).firstOrNull { card.set.wide / it >= pixels } ?: 1)
    val last = remember(scan) { Scans.snapshot().filterKeys { it.copy(every = scan.every) == scan }.minByOrNull { (drawn, _) -> drawn.every } }
    var picture by remember(scan) { mutableStateOf(last?.value) }
    var isRead by remember(scan) { mutableStateOf(picture != null) }

    LaunchedEffect(scan) {
        if (last?.key == scan) return@LaunchedEffect
        picture = withContext(Dispatchers.IO) { Scans[scan] }
        isRead = true
    }

    val lies = if (isTurned) Modifier.wrapContentSize(unbounded = true).size(across, width).rotate(90f) else Modifier
    picture?.let { Image(remember(it) { it.asImageBitmap() }, contentDescription = null, Modifier.fillMaxSize().then(lies), contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.Medium) }
    if (isRead && picture == null) PrintedLine(card.name.shown(), width / 7, TextStyle(textAlign = TextAlign.Center))
}
