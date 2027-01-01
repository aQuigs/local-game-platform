package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.WordCard
import com.sqftware.gamenight.ui.SizedText
import com.sqftware.gamenight.ui.pieces.Lettering
import com.sqftware.gamenight.ui.pieces.LocalDeck

/** How tall a card of [Deck.CLUES] is, for its width. */
private const val CLUES_TALL = 1.4f

/** A [WordCard] lying on its own, as large as fits, as its deck prints it. */
internal val WordCardWhole = Whole(aspect = CLUES_TALL, share = 0.55f) { pile, _, _, modifier ->
    val card = pile.pieces.firstOrNull() as? WordCard

    if (card != null) {
        val tagged = modifier.testTag(pileTag(pile.id))

        if (LocalDeck.current == Deck.CLUES) CluesCard(card, tagged) else WordCardFace(card, tagged)
    }
}

private val Border = Color(0xFF97A8D9)
private val Panel = Color(0xFFFBFAF4)
private val HeadingInk = Color(0xFF3B2B8C)
private val ClueInk = Color(0xFF4B4A48)

/** The fill of a heading's oval, and its rim. */
private val Dye.heading: Pair<Color, Color> get() = when (this) {
    Dye.YELLOW -> Color(0xFFF6EA2C) to Color(0xFFF0B12C)
    Dye.GREEN -> Color(0xFFB6D93C) to Color(0xFF66AC2F)
    Dye.BLUE -> Color(0xFFC3E3EE) to Color(0xFF1E9BD6)
    Dye.PURPLE -> Color(0xFFEAC3E5) to Color(0xFF883A93)
    else -> Color(0xFFF8B44C) to Color(0xFFEC6A2D)
}

/** Each clue in capitals under its heading, on white, under the name of the game; any but the one that is read faded. */
@Composable
private fun CluesCard(card: WordCard, modifier: Modifier) = BoxWithConstraints(modifier, Alignment.Center) {
    val width = min(maxWidth, maxHeight / CLUES_TALL)
    val said = listOfNotNull(card.lines.getOrNull(card.at)).ifEmpty { card.lines }.joinToString(". ") { "${it.mark}: ${it.word}" }

    Column(
        Modifier.size(width, width * CLUES_TALL).shadow(4.dp, RoundedCornerShape(width * 0.06f)).background(Border).padding(width * 0.05f).clearAndSetSemantics { contentDescription = said.shown(300) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(painterResource(R.drawable.balderdashlogo), null, Modifier.fillMaxWidth(0.72f).height(width * 0.17f))
        Column(Modifier.weight(1f).fillMaxWidth().background(Panel, RoundedCornerShape(width * 0.04f)).padding(vertical = width * 0.02f)) {
            card.lines.forEachIndexed { index, (mark, color, word) ->
                Column(Modifier.weight(1f).alpha(if (card.at < 0 || index == card.at) 1f else 0.35f)) {
                    Heading(mark.shown(), color, width)
                    SizedText(
                        word.shown(Move.Write.LONGEST).uppercase(),
                        Modifier.weight(1f).padding(start = width * 0.07f, end = width * 0.04f),
                        style = TextStyle(ClueInk, fontFamily = Lettering, lineHeight = 1.1.em),
                        maxLines = 3,
                        autoSize = TextAutoSize.StepBased(5.sp, with(LocalDensity.current) { (width * if (index == card.at) 0.065f else 0.05f).toSp() }),
                    )
                }
            }
        }
    }
}

/** An oval of [color] with [mark] in it, and a line of the same color on from it to the edge of the card. */
@Composable
private fun Heading(mark: String, color: Dye, width: Dp) {
    val (fill, rim) = color.heading
    val oval = RoundedCornerShape(50)

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width * 0.5f, width * 0.075f).border(width * 0.008f, rim, oval).background(fill, oval).padding(horizontal = width * 0.03f), Alignment.Center) {
            SizedText(
                mark,
                style = TextStyle(HeadingInk, fontFamily = Lettering, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(5.sp, 40.sp),
            )
        }
        Box(Modifier.weight(1f).height(width * 0.006f).background(rim))
    }
}
