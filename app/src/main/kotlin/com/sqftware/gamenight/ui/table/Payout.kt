package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutBack
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.chips
import com.sqftware.gamenight.table.short
import com.sqftware.gamenight.ui.pieces.ChipStack
import com.sqftware.gamenight.ui.pieces.OutlinedLine
import com.sqftware.gamenight.ui.theme.LocalTableColors

/** When the chips that a layout has paid go on to whoever bet them, in milliseconds, which is heard. */
internal const val GOES_ON = 1_430

/** How long a win is seen, and the parts of that in which its chips come, its sum springs up and fades, and the chips go on. As in the page's `fly.js`. */
private const val PAYOUT_MILLIS = 2_200
private val Coming = 0f..0.2f
private val Springing = 0.12f..0.3f
private val Fading = 0.85f..1f
private val Going = GOES_ON.toFloat() / PAYOUT_MILLIS..0.85f

/** How much later the chips of each bet come than those of the one before, but for any past so many. */
private const val LATER = 0.04f
private const val MOST_LATER = 6

private val PaidChip = 30.dp
private val Sum = 52.dp
private val SumOfHand = 30.dp

/** How far a sum rises while it is seen, for how high it is. */
private const val RISE = 0.6f

fun payoutTag(place: PileId) = "payout:$place"

/** What bets have [won], by where they are: chips come to each from over the table, and go on [to] whoever bet them, or stay. A [gain] is said large [over] a place. */
class Payout(private val won: Map<PileId, Int>, private val gain: Int, private val over: PileId, private val to: PileId? = null) : Passing {
    private val progress = Animatable(0f)

    override suspend fun run() {
        progress.animateTo(1f, tween(PAYOUT_MILLIS, easing = LinearEasing))
    }

    @Composable
    override fun Draw(drawn: Drawn) {
        for ((index, bet) in won.entries.withIndex()) {
            val (place, amount) = bet
            val late = LATER * minOf(index, MOST_LATER)

            ChipStack(
                chips(amount),
                PaidChip,
                Modifier.graphicsLayer {
                    val here = drawn.piles[place]?.middle
                    val going = Going.part(progress.value)
                    val isSeen = here != null && progress.value > late && going < 1

                    alpha = if (!isSeen) 0f else if (to == null) 1 - going else 1f
                    if (here != null) {
                        val come = lerp(Offset(here.x, drawn.corner.y), here, FastOutSlowInEasing.transform(Coming.part(progress.value - late)))

                        centerOn(lerp(come, drawn.piles[to]?.middle ?: here, FastOutSlowInEasing.transform(going)) - drawn.corner)
                    }
                }.clearAndSetSemantics { testTag = payoutTag(place) },
                number = amount,
            )
        }

        if (gain <= 0) return

        Box(
            Modifier.graphicsLayer {
                // In the middle of a board, and clear of the cards of a hand
                val middle = drawn.piles[over]?.run { if (to == null) middle - Offset(0f, high / 2) else middle }
                val size = EaseOutBack.transform(Springing.part(progress.value))

                alpha = if (middle == null || size == 0f) 0f else 1 - Fading.part(progress.value)
                scaleX = size
                scaleY = size
                if (middle != null) centerOn(middle - drawn.corner - Offset(0f, this.size.height * RISE * progress.value))
            }.clearAndSetSemantics { testTag = payoutTag(over) },
        ) { OutlinedLine("+${gain.short}", if (to == null) SumOfHand else Sum, LocalTableColors.current.playable) }
    }
}

/** What has been won since [before]: all that [own] seat bet on a layout as one, and each hand for itself. */
internal fun payouts(before: TableView, now: TableView, own: Seat?): List<Payout> {
    val (bets, hands) = paid(before, now).partition { it.isToBetOn }

    return listOfNotNull(Payout(bets.associate { it.id to it.paid }, now.gained, over = purse(seat = null), to = purse(own)).takeIf { bets.isNotEmpty() }) + hands.map { Payout(mapOf(it.id to it.paid), it.paid, over = it.id) }
}
