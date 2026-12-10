package com.sqftware.gamenight.ui.pieces

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind

/**
 * How a kind of piece is shown: what it is [called], how tall it is and how round its [corner]s are, in its widths, and how a
 * pile of so many is [described].
 */
abstract class PieceLook(@param:StringRes val called: Int, val aspect: Float, val corner: Float, @param:PluralsRes val described: Int) {
    /** Whether its face takes up all of it, so that neither another piece nor a count can lie on it. */
    open val isAllFace: Boolean get() = false

    /** One [piece], or with none one that is not seen. It is read aloud if it [speaks]. */
    @Composable
    abstract fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean)
}

val PieceKind.look: PieceLook get() = when (this) {
    PieceKind.CARD -> CardLook
    PieceKind.DIE -> DieLook
}

private object CardLook : PieceLook(R.string.cards, CARD_ASPECT, CARD_CORNER, R.plurals.pile_described) {
    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean) =
        (piece as? Card).let { PlayingCard(it, width, modifier, it.spoken().takeIf { speaks }, dimmed) }
}

private object DieLook : PieceLook(R.string.dice, aspect = 1f, DIE_CORNER, R.plurals.dice_described) {
    override val isAllFace get() = true

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean) =
        (piece as? Die).let { DieFace(it, width, modifier, it.spoken().takeIf { speaks }, dimmed) }
}
