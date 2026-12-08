package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.sqftware.gamenight.R
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileView
import com.sqftware.gamenight.cards.Suit
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.ui.HowToPlayMark
import com.sqftware.gamenight.ui.Mark
import com.sqftware.gamenight.ui.cards.CARD_ASPECT
import com.sqftware.gamenight.ui.cards.SuitMark
import kotlin.math.min

/** A card in hand is this much wider than one on the table may be, and one at another player's seat as much narrower. */
internal const val NEARER = 1.4f

/** The room that the way to read how to play takes of the table's corner. */
private val Corner = 26.dp

/** How far that is drawn out into the table's margin, to be clear of the line under the names. */
private val Out = 8.dp

/** Any card game's table, in strips from the far side of it to the near one, with the hand in [order]. */
@Composable
fun CardTable(
    ui: TableUi,
    onMove: (Seat, CardMove) -> Unit,
    modifier: Modifier = Modifier,
    onHowToPlay: (() -> Unit)? = null,
    order: HandOrder = HandOrder.RANK,
    onOrder: ((HandOrder) -> Unit)? = null,
) {
    val plan = TablePlan(ui.view, ui.seats, order)
    val touches = rememberTouches(ui, onMove)

    @Composable
    fun Controls(seat: SeatUi, modifier: Modifier = Modifier, mark: @Composable () -> Unit = {}) =
        ControlRow(seat, ui, touches.offers.getValue(seat.seat), { onMove(seat.seat, it) }, modifier, mark)

    Box(modifier.fillMaxSize().padding(start = 12.dp, top = 12.dp, end = 12.dp, bottom = Gap)) {
        BoxWithConstraints {
            val inHand = min(TableCard * NEARER, maxHeight / 5 / CARD_ASPECT)

            Column(Modifier.fillMaxSize(), Arrangement.spacedBy(Gap)) {
                AmongTheCards {
                    // Among many, a seat has too little width for all there is to say of it
                    val lines = if (ui.view.facts.isNotEmpty() && plan.farTable.groups.size > 2) 2 else 1

                    Row(horizontalArrangement = Arrangement.spacedBy(Gap * 2)) {
                        for (group in plan.farTable.groups) {
                            val seat = checkNotNull(group.seat)
                            // Clear of the corner, and still in the middle where there is only one
                            val clear = Modifier.padding(start = if (plan.farTable.groups.size == 1) Corner else 0.dp, end = if (group == plan.farTable.groups.last()) Corner else 0.dp)

                            if (seat.here) Controls(seat, Modifier.weight(1f).then(clear).turned(group.turned)) else FarSeat(seat, ui.view, lines, clear, Modifier.weight(1f))
                        }
                    }

                    Strips(plan, ui, touches.piles, Modifier.weight(1f))
                }

                Controls(plan.near) {
                    if (plan.hand != null && onOrder != null) {
                        OrderMark(order.other, onOrder)
                    }
                }
                plan.hand?.let { Hand(it, plan.near, touches.piles[it.pile.id], if (it.shown.isEmpty()) 1.dp else inHand, this@BoxWithConstraints.maxWidth) }
            }
        }

        onHowToPlay?.let { HowToPlayMark(it, Modifier.align(Alignment.TopEnd).offset(Out, -Out)) }
    }
}

@Composable
private fun OrderMark(to: HandOrder, onOrder: (HandOrder) -> Unit) = when (to) {
    HandOrder.RANK -> Mark(stringResource(R.string.table_by_rank), { onOrder(to) }) { Text("2·3", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelSmall) }
    HandOrder.SUIT -> Mark(stringResource(R.string.table_by_suit), { onOrder(to) }) { SuitMark(Suit.SPADES, LocalContentColor.current, 14.dp) }
}

/** The cards on the table, with what is said of them. Each strip has the height its cards need, and what is over is shared out. */
@Composable
private fun Strips(plan: TablePlan, ui: TableUi, touches: Map<PileId, Touch>, modifier: Modifier) {
    val type = MaterialTheme.typography

    BoxWithConstraints(modifier) {
        val name = with(LocalDensity.current) { type.labelSmall.lineHeight.toDp() }
        val lines = plan.aside.size + if (ui.view.facts.isEmpty()) 0 else 1
        val said = with(LocalDensity.current) { type.titleMedium.lineHeight.toDp() } + name * lines + Gap * (plan.strips.size + lines)
        val middle = plan.middleCard(maxWidth, maxHeight - said, name)

        Column(Modifier.fillMaxSize(), Arrangement.spacedBy(Gap)) {
            @Composable
            fun Across(strip: Strip, alignment: Alignment) {
                if (!strip.isBare) {
                    Band(strip, touches, name, middle, Modifier.weight(strip.height(this@BoxWithConstraints.maxWidth, name, middle).value), alignment)
                }
            }

            Across(plan.farTable, Alignment.TopCenter)
            Across(plan.farMiddle, Alignment.BottomCenter)
            Across(plan.shared, Alignment.Center)
            Words(ui.view.notice, ui.seats)
            if (ui.view.facts.isNotEmpty()) {
                SmallPrint(ui.view.factsOf(seat = null), Modifier.fillMaxWidth())
            }
            plan.aside.forEach { Aside(it) }
            Across(plan.nearMiddle, Alignment.TopCenter)
            Across(plan.nearTable, Alignment.BottomCenter)
        }
    }
}

/**
 * Words that share the table with the cards. A table is read by its cards, which are as large as there is room for, so
 * a player's font scale enlarges these only so far.
 */
@Composable
fun AmongTheCards(content: @Composable () -> Unit) {
    val device = LocalDensity.current

    CompositionLocalProvider(LocalDensity provides Density(device.density, min(device.fontScale, 1.3f)), content)
}

/** What the game has to say, in room kept for it, so that nothing shifts as it comes and goes. */
@Composable
private fun Words(notice: Notice?, seats: List<SeatUi>) {
    Text(
        notice?.about(seats.firstOrNull { it.seat == notice.seat }?.name).orEmpty(),
        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
}

/** A count of cards that have left play, whose line is kept before there are any. */
@Composable
private fun Aside(pile: PileView) {
    SmallPrint(if (pile.cards.isEmpty()) "" else stringResource(R.string.table_aside, pile.label, pile.cards.size), Modifier.fillMaxWidth().testTag(pileTag(pile.id)))
}

/** A notice as it is said: of the player called [name], when it is about one. */
fun Notice.about(name: String?): String = listOfNotNull(name, text).joinToString(" ")
