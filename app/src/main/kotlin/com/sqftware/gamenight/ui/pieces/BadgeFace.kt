package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Agent
import com.sqftware.gamenight.table.Badge
import com.sqftware.gamenight.table.PictureCard
import com.sqftware.gamenight.table.Piece

/** Two of each [Agent] in turn, and one of the last. */
private val agents = PictureSheet(R.drawable.agents, columns = 7)

private val Cream = Color(0xFFF3E3CC)
private val Faint = Color(0xFF8A7E6C)

/** How whoever a card stands for is marked on it, once known: in a color, and by a sign for those who cannot tell that. */
private val Agent?.mark: Pair<Color, String> get() = when (this) {
    Agent.RED -> Color(0xFFD60E1F) to "◆"
    Agent.BLUE -> Color(0xFF0067B0) to "●"
    Agent.ASSASSIN -> Color(0xFF1B1B19) to "✕"
    Agent.BYSTANDER, null -> Cream to ""
}

internal object BadgeLook : PieceLook(R.string.cards, aspect = 0.64f, corner = 0.06f, R.plurals.pile_described) {
    override val isAllFace get() = true
    override val pick get() = R.string.table_pick_card

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val said = when (piece) {
            is Badge -> listOfNotNull(piece.word.shown(), piece.agent?.name?.lowercase()).joinToString()
            is PictureCard -> piece.name.shown()
            else -> return
        }

        CardFrame(isBack = false, width, modifier, said.takeIf { speaks }, dimmed, aspect, corner) {
            if (piece is Badge) BadgeFace(piece, width) else if (piece is PictureCard) Box(Modifier.matchParentSize().pictured(agents, piece.picture))
        }
    }
}

/** As a badge: the word on a white strip, and upside down above it for those across the table. */
@Composable
private fun BoxScope.BadgeFace(card: Badge, width: Dp) {
    val word = card.word.shown().uppercase()
    val letters = word.map { if (it in "MW") 1.3f else if (it == 'I') 0.5f else 1f }.sum()
    val size = width * minOf(0.19f, 1.25f / letters)
    val (ink, sign) = card.agent.mark
    val faint = if (ink == Cream) Faint else Color.White

    Column(Modifier.matchParentSize().background(ink).padding(width * 0.06f)) {
        Row(Modifier.weight(1f).fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            PrintedLine(word, size * 0.7f, TextStyle(color = faint, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic), Modifier.rotate(180f))
            PrintedLine(sign, width * 0.14f, TextStyle(color = Color.White))
        }
        Box(Modifier.weight(1.35f).fillMaxWidth().background(Color.White), Alignment.Center) { PrintedLine(word, size, TextStyle(color = Color.Black, fontWeight = FontWeight.Bold)) }
    }
}
