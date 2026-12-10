package com.sqftware.gamenight.ui.pieces

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind

/** A [PlayingCard] or a [DieFace], whichever [kind] of piece it is. It is read aloud if it [speaks]. */
@Composable
fun PieceFace(piece: Piece?, kind: PieceKind, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean) = when (kind) {
    PieceKind.CARD -> (piece as? Card).let { PlayingCard(it, width, modifier, it.spoken().takeIf { speaks }, dimmed) }
    PieceKind.DIE -> (piece as? Die).let { DieFace(it, width, modifier, it.spoken().takeIf { speaks }, dimmed) }
}
