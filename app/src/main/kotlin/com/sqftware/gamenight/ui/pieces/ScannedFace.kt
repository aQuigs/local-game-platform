package com.sqftware.gamenight.ui.pieces

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.ScannedCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** How many pixels wide each picture is, whatever its set. */
private const val SCANNED = 659

/** A picture, read with only every so many of its pixels each way. */
private data class Scan(val card: ScannedCard, val every: Int)

/** The pictures drawn last, so many bytes of them, since those of a whole set would fill a phone's memory. */
private object Scans : LruCache<Scan, Bitmap>(48 * 1024 * 1024) {
    override fun sizeOf(scan: Scan, picture: Bitmap) = picture.byteCount

    /** Null for a card that this app has no picture of. */
    override fun create(scan: Scan): Bitmap? = ScannedCard::class.java.getResourceAsStream("/${scan.card.set.picture(scan.card.card)}")?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = scan.every })
    }
}

/**
 * All of [card], [width] wide, or its name where there is no picture of it. It is read as large as it is drawn, which takes too long for a frame, so until then a
 * card is as it was drawn last, in whatever size, or blank.
 */
@Composable
internal fun ScannedFace(card: ScannedCard, width: Dp) {
    val pixels = with(LocalDensity.current) { width.toPx() }
    val scan = Scan(card, listOf(4, 2).firstOrNull { SCANNED / it >= pixels } ?: 1)
    val last = remember(scan) { Scans.snapshot().filterKeys { it.card == card }.minByOrNull { (drawn, _) -> drawn.every } }
    var picture by remember(scan) { mutableStateOf(last?.value) }
    var isRead by remember(scan) { mutableStateOf(picture != null) }

    LaunchedEffect(scan) {
        if (last != null && last.key.every <= scan.every) return@LaunchedEffect
        picture = withContext(Dispatchers.IO) { Scans[scan] }
        isRead = true
    }

    picture?.let { Image(remember(it) { it.asImageBitmap() }, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.Medium) }
    if (isRead && picture == null) PrintedLine(card.name.shown(), width / 7, TextStyle(textAlign = TextAlign.Center))
}
