package com.sqftware.gamenight.ui.table

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.ui.pieces.ChipStack

/** How wide a chip is, and how far it lies out past the corner of its pile, in card widths. */
internal const val CHIP = 0.55f
private const val OUT = 0.1f

fun chipsTag(id: PileId) = "chips:${pileTag(id)}"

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
            ChipStack(chips, card * CHIP, Modifier.testTag(chipsTag(pile.id)))
        }
    }
}
