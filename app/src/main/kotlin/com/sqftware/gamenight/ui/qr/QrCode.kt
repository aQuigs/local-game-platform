package com.sqftware.gamenight.ui.qr

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.floor

// The light margin, in cells, that a camera finds a code by
private const val MARGIN = 4

/** [text] as a square for a camera to read, and as [described] for a player who does not see it. Dark on white in any theme: cameras expect that. */
@Composable
fun QrCode(text: String, described: String, modifier: Modifier = Modifier) {
    val cells = remember(text) { qrCells(text) }

    Canvas(modifier.aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(Color.White), described) {
        // In whole pixels, so that no light shows between two dark cells
        val cell = floor(size.width / (cells.size + 2 * MARGIN))
        val start = floor((size.width - cell * cells.size) / 2)

        cells.forEachIndexed { y, row ->
            row.forEachIndexed { x, dark -> if (dark) drawRect(Color.Black, Offset(start + x * cell, start + y * cell), Size(cell, cell)) }
        }
    }
}
