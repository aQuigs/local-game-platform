package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.Rank
import com.sqftware.gamenight.cards.SideScore
import com.sqftware.gamenight.cards.Suit
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.ui.cards.PlayingCard
import com.sqftware.gamenight.ui.theme.FaceStyle
import com.sqftware.gamenight.ui.theme.LocalTableColors

/** How the upper of two cards lies: so far right and down of the lower one, in card widths, turned so many degrees clockwise, and whether it is [up]. */
data class Cover(val right: Float, val down: Float, val turn: Float, val up: Boolean = false)

/** By how many marks of a five it leaves to be seen, as the traditional faces have them. */
private val COVERS = listOf(
    Cover(0f, 0f, 0f),
    Cover(0.225f, 0.135f, 30f),
    Cover(0f, 0.26f, 90f),
    Cover(0f, 0.74f, 90f),
    Cover(0.7f, 0.74f, 90f),
    Cover(0.8f, 0f, 0f),
)

private const val FIVE = 5

/** Past five, the marks of the upper card count too. Two fives show no more than ten. */
fun coverFor(points: Int): Cover = points.coerceIn(0, 2 * FIVE).let { if (it > FIVE) COVERS[it - FIVE].copy(up = true) else COVERS[it] }

/** The room two fives take however they lie, in card widths, and the widest that one is drawn. */
private const val ACROSS = 2.15f
private val Widest = TableCard * 0.65f

/** A side's points, on two fives as large as there is height for, over whether that side is [ours], in words [name] high. */
@Composable
fun ScoreCards(score: SideScore, ours: Boolean, name: Dp) = BoxWithConstraints {
    val (under, over) = Suit.entries.filter { it.isRed == Seat(0) in score.side }.map { Card(Rank.FIVE, it) }
    val cover = coverFor(score.points)
    val width = ((maxHeight - name) / ACROSS).coerceIn(1.dp, Widest)

    @Composable
    fun Five(card: Card?, part: Float, turn: Float = 0f) =
        PlayingCard(card, width, Modifier.absoluteOffset(width * cover.right * part, width * cover.down * part).rotate(turn), said = null)

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(width * ACROSS), Alignment.Center) {
            // Only these faces have a mark for each point
            CompositionLocalProvider(LocalTableColors provides LocalTableColors.current.copy(faceStyle = FaceStyle.TRADITIONAL)) {
                Five(under, part = -0.5f)
                Five(over.takeIf { cover.up }, part = 0.5f, cover.turn)
            }
        }
        Text(stringResource(if (ours) R.string.score_us else R.string.score_them, score.points), style = MaterialTheme.typography.pileName)
    }
}
