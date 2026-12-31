package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.ui.phone.liesFlat

/** The widest a card lying on the table is drawn. */
internal val TableCard = 70.dp

/** Upside down where it is [turned] to be read from across the table, but not on a screen that nobody can sit across. */
@Composable
internal fun Modifier.turned(turned: Boolean) = if (turned && liesFlat()) rotate(180f) else this

@Composable
fun Band(strip: Strip, touches: Map<PileId, Touch>, name: Dp, middle: Dp, modifier: Modifier, alignment: Alignment) {
    BoxWithConstraints(modifier.fillMaxWidth(), alignment) {
        val room = strip.room(maxWidth)
        val fit = strip.fit(maxWidth, maxHeight, name, middle)

        Row(horizontalArrangement = Arrangement.spacedBy(Gap * 2)) {
            strip.groups.forEach { Piles(strip, it, fit, room, touches) }
        }
    }
}

/** Those of one [group] of a [strip], in so much [room]. */
@Composable
fun Piles(strip: Strip, group: Group, fit: Fit, room: Dp, touches: Map<PileId, Touch>) {
    Column(Modifier.width(room).turned(group.turned), Arrangement.spacedBy(strip.between), group.side) {
        for (line in strip.lines(group, fit.lines)) {
            val step = line.step(room, fit.card)

            // However empty, so that the others stay where they are
            Row(Modifier.heightIn(min = fit.card * line.heightInCards), Arrangement.spacedBy(line.between(step, fit.card))) {
                for (spots in line.spots.byOwner) {
                    val owner = spots.first().owner
                    // Still there to be read out, but with no room kept beside the rest
                    val (unseen, seen) = spots.partition { it.vacant && it.pile.id !in touches }

                    @Composable
                    fun Lying(spot: Spot) = SpotPiles(spot, owner ?: group.seat, touches, fit.card, fit.card * line.heightInCards(spot), step, line.showing(step, fit.card))

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(horizontalArrangement = Arrangement.spacedBy(if (group.joined) line.between(step, fit.card) else Gap)) {
                            seen.forEach { Lying(it) }
                        }
                        unseen.forEach { Lying(it) }

                        if (owner != null && spots.none { it.named }) {
                            val width = if (owner == group.seat) room else spots.fold(Gap * (spots.size - 1)) { sum, spot -> sum + spot.width(fit.card, step) }

                            Text(owner.name, Modifier.width(width).readOutWithItsPile(), style = MaterialTheme.typography.pileName, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}
