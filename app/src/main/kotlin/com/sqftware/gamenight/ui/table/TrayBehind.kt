package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Portrait
import com.sqftware.gamenight.ui.pieces.PortraitFace
import com.sqftware.gamenight.ui.pieces.look

/** How many portraits are side by side in it, and in how many rows: wide and low, to leave a board the height. */
private const val ACROSS = 8
private const val ROWS = 3

private val Rounded = RoundedCornerShape(6.dp)

/** The width of a portrait below which there is no counting those that are down. */
private val Countable = 5.dp

internal val TrayBehind = Whole(ROWS * PieceKind.PORTRAIT.look.aspect / ACROSS) { pile, _, _, modifier -> Behind(pile, modifier) }

/** A tray of portraits from across the table, of which only the backs are seen. */
@Composable
private fun Behind(pile: PileView, modifier: Modifier) {
    val portraits = pile.pieces.filterIsInstance<Portrait>()
    val plastic = portraits.firstOrNull()?.frame?.tray?.plastic ?: return

    BoxWithConstraints(modifier.testTag(pileTag(pile.id)).semantics { contentDescription = pile.label.shown() }, Alignment.Center) {
        val card = min((maxWidth - Frame * 2) / ACROSS, (maxHeight - Frame * 2) / (ROWS * PieceKind.PORTRAIT.look.aspect))

        if (card < Countable) return@BoxWithConstraints

        Column(Modifier.shadow(4.dp, Rounded).background(plastic).padding(Frame)) {
            for (row in portraits.chunked(ACROSS)) {
                Row {
                    for (portrait in row) {
                        Box(Modifier.padding(card * 0.05f).background(Opening, RoundedCornerShape(card * PieceKind.PORTRAIT.look.corner))) { PortraitFace(portrait, card * 0.9f, said = null) }
                    }
                }
            }
        }
    }
}
