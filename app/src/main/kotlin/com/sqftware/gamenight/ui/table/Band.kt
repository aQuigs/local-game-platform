package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.cards.PileId

/** The widest a card lying on the table is drawn. */
internal val TableCard = 70.dp

internal fun Modifier.turned(turned: Boolean) = if (turned) rotate(180f) else this

/** One strip across the table: its [groups] side by side, in cards of the one size that fits the most crowded of them. */
@Composable
fun Band(groups: List<Group>, touches: Map<PileId, Touch>, modifier: Modifier, alignment: Alignment, most: Dp = TableCard) {
    if (groups.all { it.spots.isEmpty() }) {
        return
    }

    val name = with(LocalDensity.current) { MaterialTheme.typography.labelSmall.lineHeight.toDp() }

    BoxWithConstraints(modifier.fillMaxWidth(), alignment) {
        val room = (maxWidth - Gap * 2 * (groups.size - 1)) / groups.size
        val fit = groups.fit(room, maxHeight, name, most)

        Row(horizontalArrangement = Arrangement.spacedBy(Gap * 2)) {
            for (group in groups) {
                Column(Modifier.width(room).turned(group.turned), Arrangement.spacedBy(Gap), Alignment.CenterHorizontally) {
                    for (line in group.inLines(fit.lines)) {
                        val step = line.step(room, fit.card)

                        Row(horizontalArrangement = Arrangement.spacedBy(line.between(step, fit.card))) {
                            for (spot in line.spots) {
                                SpotPiles(spot, group.seat, touches, fit.card, step)
                            }
                        }
                    }
                }
            }
        }
    }
}
