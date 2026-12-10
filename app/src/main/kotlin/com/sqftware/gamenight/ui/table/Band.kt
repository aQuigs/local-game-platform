package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.table.PileId

/** The widest a card lying on the table is drawn. */
internal val TableCard = 70.dp

internal fun Modifier.turned(turned: Boolean) = if (turned) rotate(180f) else this

@Composable
fun Band(strip: Strip, touches: Map<PileId, Touch>, name: Dp, middle: Dp, modifier: Modifier, alignment: Alignment) {
    BoxWithConstraints(modifier.fillMaxWidth(), alignment) {
        val room = strip.room(maxWidth)
        val fit = strip.fit(maxWidth, maxHeight, name, middle)

        Row(horizontalArrangement = Arrangement.spacedBy(Gap * 2)) {
            for (group in strip.groups) {
                Column(Modifier.width(room).turned(group.turned), Arrangement.spacedBy(Gap), Alignment.CenterHorizontally) {
                    for (line in strip.lines(group, fit.lines, fit.most)) {
                        val step = line.step(room, fit.card)

                        Row(horizontalArrangement = Arrangement.spacedBy(line.between(step, fit.card))) {
                            for (spot in line.spots) {
                                SpotPiles(spot, group.seat, touches, fit.card, fit.card * line.heightInCards(spot), step, line.showing(step, fit.card))
                            }
                        }
                    }
                }
            }
        }
    }
}
