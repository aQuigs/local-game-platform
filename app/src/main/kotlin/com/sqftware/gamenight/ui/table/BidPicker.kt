package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Bid
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Offer
import com.sqftware.gamenight.ui.pieces.DIE_CORNER
import com.sqftware.gamenight.ui.pieces.DieFace
import com.sqftware.gamenight.ui.pieces.CardFrame
import com.sqftware.gamenight.ui.pieces.SuitMark
import com.sqftware.gamenight.ui.theme.LocalTableColors

private val Touchable = 48.dp
private val CountWidth = 36.dp
private val LargestDie = 38.dp
private val NarrowestFace = 32.dp

fun bidTag(bid: Bid) = "bid:${bid.face ?: bid.suit}"

/** A choice of one of the bids that [offer] holds, if any, by its count and by what it is of, across [width]. */
@Composable
fun BidPicker(offer: Offer, width: Dp, onChoose: (Move) -> Unit) {
    fun onPick(bid: Bid) = onChoose(offer.bids.getValue(bid))

    val picked = offer.bid ?: return
    val faces = offer.bidKinds.takeIf { it.size > 1 }.orEmpty()
    val beside = (width - Touchable * 2 - CountWidth - Gap) / faces.size
    // Faces too narrow to touch beside the count are as wide as a row of their own allows, and so wrap into one under it
    val across = if (beside < NarrowestFace) width / faces.size else beside
    val die = min(LargestDie, across - Gap).coerceAtLeast(Gap)

    @Composable
    fun Step(sign: String, words: String, by: Int) {
        val next = offer.nearest(picked.count + by, picked)?.takeIf { it != picked }

        FilledTonalIconButton({ next?.let(::onPick) }, Modifier.semantics { contentDescription = words }, enabled = next != null) {
            Text(sign, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleLarge)
        }
    }

    FlowRow(Modifier.fillMaxWidth(), Arrangement.Center, itemVerticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Step("−", stringResource(R.string.bid_fewer), by = -1)
            Text("${picked.count}", Modifier.width(CountWidth).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, softWrap = false)
            Step("+", stringResource(R.string.bid_more), by = 1)
        }

        Row(Modifier.selectableGroup()) {
            for (face in faces) {
                val selected = face.isLike(picked)
                val ring = if (selected) Modifier.ringed(Ring * 2, LocalTableColors.current.playable, die * DIE_CORNER) else Modifier
                val choice = Modifier.selectable(selected, role = Role.RadioButton) { offer.nearest(picked.count, face)?.let(::onPick) }

                Box(Modifier.size(min(Touchable, across), Touchable).testTag(bidTag(face)).then(choice), Alignment.Center) {
                    BidFace(face, die, ring)
                }
            }
        }
    }
}

/** What is bid on: the face of a die, or on paper the suit that would be trump. */
@Composable
private fun BidFace(bid: Bid, width: Dp, modifier: Modifier) {
    bid.face?.let { return DieFace(Die(it), width, modifier) }

    val colors = LocalTableColors.current
    val suit = bid.suit

    CardFrame(isBack = false, width, modifier, said = suit?.word ?: stringResource(R.string.bid_no_trump), dimmed = false, aspect = 1f, corner = DIE_CORNER) {
        if (suit == null) {
            Text("NT", Modifier.align(Alignment.Center), colors.cardInk, style = MaterialTheme.typography.labelLarge)
        } else {
            SuitMark(suit, if (suit.isRed) colors.cardRed else colors.cardInk, width * 0.6f, Modifier.align(Alignment.Center))
        }
    }
}
