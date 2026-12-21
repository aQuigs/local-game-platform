package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutBack
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.SlotScreen
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.chips
import com.sqftware.gamenight.table.short
import com.sqftware.gamenight.table.signed
import com.sqftware.gamenight.ui.pieces.ChipStack
import com.sqftware.gamenight.ui.pieces.OutlinedLine
import com.sqftware.gamenight.ui.theme.LocalTableColors

/** When the chips that bets are paid go on to whoever bet them, in milliseconds, which is heard. */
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
private val SumOfOther = 26.dp

/** How far a player's own sum rises while it is seen, for how high it is. */
private const val RISE = 0.6f

fun payoutTag(place: PileId) = "payout:$place"

/** A [win]: chips come from over the table to each bet that won, and go on to whoever bet them. How much that is in all is said [isLarge] in the middle of the table, or else over what is said of their chips, for their name to be seen. */
class Payout(private val win: Win, private val isLarge: Boolean) : Passing {
    private val purse = purse(win.seat)
    private val progress = Animatable(0f)

    override suspend fun run() {
        progress.animateTo(1f, tween(PAYOUT_MILLIS, easing = LinearEasing))
    }

    @Composable
    override fun Draw(drawn: Drawn) {
        for ((index, bet) in win.bets.entries.withIndex()) {
            val (place, amount) = bet
            val late = LATER * minOf(index, MOST_LATER)

            ChipStack(
                chips(amount),
                PaidChip,
                Modifier.graphicsLayer {
                    val here = drawn.piles[place]?.middle
                    val going = Going.part(progress.value)
                    val isSeen = here != null && progress.value > late && going < 1

                    alpha = if (isSeen) 1f else 0f
                    if (here != null) {
                        val come = lerp(Offset(here.x, drawn.corner.y), here, FastOutSlowInEasing.transform(Coming.part(progress.value - late)))

                        centerOn(lerp(come, drawn.piles[purse]?.middle ?: here, FastOutSlowInEasing.transform(going)) - drawn.corner)
                    }
                }.clearAndSetSemantics { testTag = payoutTag(place) },
                number = amount,
            )
        }

        Said("+${win.sum.short}", purse, progress.asState(), drawn, isLarge)
    }
}

/** How many pennies [seat] has [more], said over what is said of theirs. */
private class Gain(seat: Seat, private val more: Int) : Passing {
    private val purse = purse(seat)
    private val progress = Animatable(0f)

    override suspend fun run() {
        progress.animateTo(1f, tween(PAYOUT_MILLIS, easing = LinearEasing))
    }

    override fun replaces(other: Passing) = other is Gain && other.purse == purse

    @Composable
    override fun Draw(drawn: Drawn) = Said("${more.signed}¢", purse, progress.asState(), drawn)
}

/** A [sum] that comes up over a [purse], or large in the middle of the table, and is gone again. */
@Composable
private fun Said(sum: String, purse: PileId, progress: State<Float>, drawn: Drawn, isLarge: Boolean = false) = Box(
    Modifier.graphicsLayer {
        val chips = drawn.piles[purse].takeUnless { isLarge }
        val middle = if (isLarge) drawn.middle else chips?.middle
        val risen = if (isLarge) this.size.height * RISE * progress.value else 0f
        val size = EaseOutBack.transform(Springing.part(progress.value))

        alpha = if (middle == null || size == 0f) 0f else 1 - Fading.part(progress.value)
        scaleX = size
        scaleY = size
        rotationZ = chips?.turn ?: 0f
        if (middle != null) centerOn(middle - drawn.corner - Offset(0f, risen))
    }.clearAndSetSemantics { testTag = payoutTag(purse) },
) { OutlinedLine(sum, if (isLarge) Sum else SumOfOther, LocalTableColors.current.playable) }

/** Large where it is [own], but for what a slot machine has just counted up itself. */
internal fun payouts(before: TableView, now: TableView, own: Seat?): List<Passing> =
    wins(before, now, own).map { Payout(it, isLarge = it.seat == own && now.piles.none { pile -> pile.pieces.any { piece -> piece is SlotScreen } }) } + gains(before, now).map { (seat, more) -> Gain(seat, more) }
