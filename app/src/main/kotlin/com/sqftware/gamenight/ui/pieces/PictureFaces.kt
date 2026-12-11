package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.PictureCard
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Token

private const val TOKENS_ACROSS = 6
private const val TOKENS_DOWN = 2
private val tokens = PictureSheet(R.drawable.tokens, TOKENS_ACROSS, TOKENS_DOWN, room = 1f)

private const val CARDS_ACROSS = 7
private const val CARDS_DOWN = 3
private val cards = PictureSheet(R.drawable.picturecards, CARDS_ACROSS, CARDS_DOWN, room = 1f)

private val Paper = Color(0xFFE9E2D0)
private val Back = Color(0xFF2B5D46)
private val BackLine = Color(0xFF7FA58F)

internal object TokenLook : PieceLook(R.string.board, aspect = 1f, corner = 0.5f, R.plurals.pieces_described) {
    override val isCounted get() = false
    override val pick get() = R.string.table_pick_piece

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val token = piece as? Token ?: return
        val said = token.name.shown().takeIf { speaks }

        Box(modifier.size(width).clearAndSetSemantics { if (said != null) contentDescription = said }.pictured(tokens, token.picture, TOKENS_ACROSS, TOKENS_DOWN))
    }
}

internal object PictureCardLook : PieceLook(R.string.cards, aspect = 1.5f, corner = 0.06f, R.plurals.pile_described) {
    override val pick get() = R.string.table_pick_card

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val card = piece as? PictureCard
        val name = card?.name?.shown()

        CardFrame(isBack = false, width, modifier, (name ?: "Face-down card").takeIf { speaks }, dimmed, aspect, corner) {
            if (card == null || name == null) {
                Box(Modifier.fillMaxSize().background(Back).padding(width * 0.08f).border(width * 0.02f, BackLine, RoundedCornerShape(width * 0.05f)))
            } else {
                Column(Modifier.fillMaxSize().background(Paper), Arrangement.SpaceEvenly, Alignment.CenterHorizontally) {
                    PrintedLine(name, width * minOf(0.16f, 1.7f / name.length), TextStyle(Ink, fontWeight = FontWeight.Bold, fontFamily = Lettering))
                    Box(Modifier.size(width).pictured(cards, card.picture, CARDS_ACROSS, CARDS_DOWN))
                }
            }
        }
    }
}

private val mansion = PictureSheet(R.drawable.mansion, columns = 1, rows = 1, room = 1f)

@Composable
internal fun Modifier.pictured(board: PrintedBoard): Modifier = when (board) {
    PrintedBoard.MANSION -> pictured(mansion, picture = 0, across = 1, down = 1)
}

@Composable
private fun Modifier.pictured(sheet: PictureSheet, picture: Int, across: Int, down: Int): Modifier {
    val pictures = sheet.read(LocalResources.current)
    val (row, column) = picture.mod(across * down).let { it / across to it % across }

    return drawBehind { with(sheet) { draw(pictures, column, row) } }
}
