package com.sqftware.gamenight.ui.table

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.ui.pieces.ChipStack
import com.sqftware.gamenight.ui.pieces.look
import com.sqftware.gamenight.ui.theme.LocalTableColors
import kotlin.math.sqrt

/** How wide a chip is, and how far it lies out past the corner of its pile, in card widths. */
internal const val CHIP = 0.55f
private const val OUT = 0.1f

/** How wide the chips of others on a place to bet are, for the width of its seat's own, how far behind those they lie at most, and how far from them their number can be read. */
private const val OF_OTHERS = 0.75f
private const val BEHIND = 0.6f
private const val CLEAR = 0.76f

/** How far the gold around a bet that won reaches past its chips, at least and by how much more as it beats, for how wide they are. */
private const val HALO = 0.1f
private const val HALO_BEATS = 0.12f

private fun DrawScope.ringedIn(gold: Color, past: Float) = drawRoundRect(gold, Offset(-past, -past), Size(size.width + past * 2, size.height + past * 2), CornerRadius(size.width / 2 + past))

/** In gold, which beats, once these chips [haveWon]. */
@Composable
private fun Modifier.ringed(haveWon: Boolean): Modifier {
    val beat by beating(haveWon)
    val gold = LocalTableColors.current.playable

    return if (haveWon) drawBehind { ringedIn(gold, size.width * (HALO + HALO_BEATS * beat)) } else this
}

fun chipsTag(id: PileId) = "chips:${pileTag(id)}"

fun theirsTag(id: PileId) = "theirs:${pileTag(id)}"

/**
 * What is bet on [pile], for the corner of it where cards show least. Chips come from their [owner] and go back there while
 * the pile has no cards, before a hand and after it. During one they come from the middle of the table and go there.
 */
@Composable
fun Stake(pile: PileView, owner: SeatUi?, card: Dp, modifier: Modifier) {
    val below = (owner?.here == true) == pile.pieces.isEmpty()

    AnimatedContent(
        pile.chips,
        modifier.offset(card * -OUT, card * OUT),
        transitionSpec = {
            fun away(height: Int) = if (below) height * 2 else height * -2

            (slideInVertically(initialOffsetY = ::away) + fadeIn()) togetherWith (slideOutVertically(targetOffsetY = ::away) + fadeOut()) using null
        },
        contentAlignment = Alignment.BottomCenter,
    ) { chips ->
        if (chips.isNotEmpty()) {
            ChipStack(chips, card * CHIP, Modifier.testTag(chipsTag(pile.id)).ringed(pile.paid > 0))
        }
    }
}

/** What lies on a place to bet, as it is read out. */
internal val PileView.bets: List<String>
    @Composable get() = if (!isToBetOn) emptyList() else listOf(R.string.bets_own to chips, R.string.bets_of_others to theirs).filter { (_, bet) -> bet.isNotEmpty() }.map { (words, bet) -> stringResource(words, bet.sum()) }

/**
 * What lies on a place to bet, each stack with what it comes to: its seat's own in the middle, of chips so [wide] however small the place is, and that
 * of all others smaller at its right, or past it in a long and narrow place, partly behind it where there is no more room.
 */
@Composable
internal fun Bets(pile: PileView, wide: Dp, modifier: Modifier) {
    if (pile.chips.isEmpty() && pile.theirs.isEmpty()) return

    BoxWithConstraints(modifier, AbsoluteAlignment.BottomLeft) {
        val look = pile.kind.look
        val others = wide * OF_OTHERS
        val hasRoomPast = (maxHeight - others * look.aspect) / 2 >= wide * CLEAR
        val across = ((maxWidth - others) / 2).coerceIn(if (hasRoomPast) 0.dp else wide * BEHIND, (wide + others) / 2)
        val up = wide * sqrt((CLEAR * CLEAR - (across / wide).let { it * it }).coerceAtLeast(0f))

        @Composable
        fun Bet(chips: List<Int>, width: Dp, across: Dp, up: Dp, tag: String, modifier: Modifier = Modifier) {
            if (chips.isEmpty()) return

            val under = (maxHeight - width * look.aspect) / 2 + up
            // As many as fit, for none to lie on what is above
            val fit = (((maxHeight - under) / width - 1) / look.rise).toInt().coerceAtLeast(1)

            ChipStack(
                chips.take(fit),
                width,
                Modifier.absoluteOffset((maxWidth - width) / 2 + across, -under).wrapContentSize(AbsoluteAlignment.BottomLeft, unbounded = true).testTag(tag).readOutWithItsPile().then(modifier),
                number = chips.sum(),
            )
        }

        Bet(pile.theirs, others, across, up, theirsTag(pile.id))
        Bet(pile.chips, wide, 0.dp, 0.dp, chipsTag(pile.id), Modifier.ringed(pile.paid > 0))
    }
}
