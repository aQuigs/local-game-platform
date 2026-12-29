package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Fireworks
import com.sqftware.gamenight.table.Recent
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.SharedPaper
import com.sqftware.gamenight.table.fileAt
import com.sqftware.gamenight.ui.phone.decoded
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

/** A picture, read with only every so many of its pixels each way. */
internal data class Scan(val picture: String, val every: Int)

/** The pictures drawn last, so many bytes of them, since those of a whole set would fill a phone's memory. */
internal object Scans {
    private const val ROOM = 48 * 1024 * 1024
    private val lock = SynchronizedObject()
    private val kept = Recent<Scan, ImageBitmap>(ROOM) { 4 * it.width * it.height }

    /** Those at hand. */
    val atHand: Map<Scan, ImageBitmap> get() = synchronized(lock) { kept.all.toMap() }

    /** Null for a card that this app has no picture of. */
    operator fun get(scan: Scan): ImageBitmap? =
        synchronized(lock) { kept[scan] } ?: read(scan)?.also { synchronized(lock) { kept[scan] = it } }

    private fun read(scan: Scan): ImageBitmap? {
        val own = fileAt(scan.picture)?.let { decoded(it, scan.every) } ?: return null
        val shared = SharedPaper.all[scan.picture] ?: return own

        return own.on(shared.papers.map { get(scan.copy(picture = it)) ?: return null }, shared, SharedPaper.SQUARE / scan.every)
    }
}

private val plain = Paint()
private val onlyOn = Paint().apply { blendMode = BlendMode.SrcAtop }
private val inPlace = Paint().apply { blendMode = BlendMode.Src }

/** The whole card, as [SharedPaper] says, with a square so many pixels wide. */
private fun ImageBitmap.on(papers: List<ImageBitmap>, shared: SharedPaper, square: Int): ImageBitmap {
    val card = ImageBitmap(width, height)

    Canvas(card).run {
        // Not by drawImage, which draws a paper in another size if it was read before the density of the display changed
        drawImageRect(this@on, paint = plain)
        papers.forEach { drawImageRect(it, paint = onlyOn) }
        for (patch in shared.patches) {
            val at = IntOffset(patch.left, patch.top) * square.toFloat()
            val size = IntSize(patch.right - patch.left, patch.bottom - patch.top) * square
            drawImageRect(this@on, at, size, at, size, inPlace)
        }
        val ink = Paint().apply {
            color = Color(0xFF000000 or shared.ink.toLong())
            blendMode = BlendMode.DstOver
        }
        drawRect(0f, 0f, width.toFloat(), height.toFloat(), ink)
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
    val last = remember(scan) { Scans.atHand.filterKeys { it.copy(every = scan.every) == scan }.minByOrNull { (drawn, _) -> drawn.every } }
    var picture by remember(scan) { mutableStateOf(last?.value) }
    var isRead by remember(scan) { mutableStateOf(picture != null) }

    LaunchedEffect(scan) {
        if (last?.key == scan) return@LaunchedEffect
        picture = withContext(Dispatchers.IO) { Scans[scan] }
        isRead = true
    }

    val lies = if (isTurned) Modifier.wrapContentSize(unbounded = true).size(across, width).rotate(90f) else Modifier
    picture?.let { Image(it, contentDescription = null, Modifier.fillMaxSize().then(lies), contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.Medium) }
    if (isRead && picture == null) PrintedLine(card.name.shown(), width / 7, TextStyle(textAlign = TextAlign.Center))
}
