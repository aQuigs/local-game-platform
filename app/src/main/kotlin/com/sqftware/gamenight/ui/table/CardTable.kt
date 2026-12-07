package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.sqftware.gamenight.R
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.PileView
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.ui.cards.CARD_ASPECT
import com.sqftware.gamenight.ui.cards.PlayingCard
import com.sqftware.gamenight.ui.theme.LocalTableColors

/** A seat as the table shows it. [here] is a seat played on this device, whose piles can be touched. */
data class SeatUi(val seat: Seat, val name: String, val toAct: Boolean, val here: Boolean)

/** Everything the table draws. It works nothing out about the game: the rules have already said what may be done. */
data class TableUi(
    val view: TableView,
    val seats: List<SeatUi>,
    /** What each seat played on this device may do now. */
    val moves: Map<Seat, List<CardMove>>,
)

private val MaxCardWidth = 72.dp

/** Below this a card's rank is hard to read and its pile hard to touch, so a seat's piles take another line instead. */
private val MinCardWidth = 40.dp

/** However little room there is, a card is drawn at least this wide rather than not at all. */
private val SmallestCardWidth = 16.dp
private val Gap = 8.dp
private val LabelGap = 2.dp

/** A row of cards is given the room of this many cards and overlaps them to fit. */
private const val ROW_WIDTH_IN_CARDS = 1.8f

fun pileTag(id: PileId) = "pile:${id.name}:${id.seat?.index ?: "table"}"

/**
 * Any card game's table: each seat's piles on its own side, and the piles nobody owns in the middle. The first seat played
 * on this device sits nearest; the others follow in order across the far side.
 */
@Composable
fun CardTable(ui: TableUi, onMove: (Seat, CardMove) -> Unit, modifier: Modifier = Modifier) {
    val near = ui.seats.firstOrNull { it.here } ?: ui.seats.first()
    val nearAt = ui.seats.indexOf(near)
    val far = ui.seats.drop(nearAt + 1) + ui.seats.take(nearAt)

    // One move per pile, so far: two moves made by touching the same pile would need the table to ask which was meant
    val plays = ui.moves.flatMap { (seat, moves) -> moves.mapNotNull { move -> move.pileToTouch()?.let { it to { onMove(seat, move) } } } }.toMap()

    Column(modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (seat in far) {
                // A far seat played on this device belongs to someone sitting across the phone, who reads it from there
                val facing = if (seat.here) Modifier.graphicsLayer { rotationZ = 180f } else Modifier
                val edge = if (seat.here) Alignment.Bottom else Alignment.Top

                SeatArea(seat, ui.view.pilesOf(seat.seat), plays, edge, Modifier.weight(1f).then(facing))
            }
        }

        Middle(ui.view, ui.seats, plays)

        SeatArea(near, ui.view.pilesOf(near.seat), plays, Alignment.Bottom, Modifier.weight(1f).fillMaxWidth())
    }
}

private fun TableView.pilesOf(seat: Seat?) = piles.filter { it.id.seat == seat }

/**
 * The pile a player touches to make this move, or null for a move the table cannot offer yet. Exhaustive, so a new kind of
 * move does not compile until the table says which it is.
 */
private fun CardMove.pileToTouch(): PileId? = when (this) {
    is CardMove.Flip -> from

    // Not offered yet: a play names cards, where a touch so far names only a pile, and a take belongs with the plays
    is CardMove.Play, is CardMove.Take -> null
}

@Composable
private fun SeatArea(seat: SeatUi, piles: List<PileView>, plays: Map<PileId, () -> Unit>, edge: Alignment.Vertical, modifier: Modifier) {
    Column(
        modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(Gap, edge),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val name = @Composable { SeatName(seat) }
        // Weighted so the name is given its room first, and the cards fit themselves to what height is left
        val cards = @Composable { PileRow(piles, plays, Modifier.weight(1f, fill = false), seat.name, firstLineLast = edge == Alignment.Bottom) }

        // The name sits at the table's edge, with the cards toward the middle
        if (edge == Alignment.Top) {
            name()
            cards()
        } else {
            cards()
            name()
        }
    }
}

@Composable
private fun SeatName(seat: SeatUi) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (seat.toAct) {
            val waiting = stringResource(R.string.table_waiting_on, seat.name)
            Box(Modifier.size(8.dp).clip(CircleShape).background(LocalTableColors.current.playable).semantics { contentDescription = waiting })
        }
        Text(
            seat.name,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (seat.toAct) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Piles side by side in the order the game gives them, on as many lines as they need. [owner] is the name of the seat they
 * belong to. [firstLineLast] is for a seat whose edge of the table is below its cards, so that its first piles stay
 * nearest its player.
 */
@Composable
private fun PileRow(
    piles: List<PileView>,
    plays: Map<PileId, () -> Unit>,
    modifier: Modifier = Modifier,
    owner: String? = null,
    firstLineLast: Boolean = false,
) {
    val shown = piles.filter { it.layout != PileLayout.ASIDE }
    if (shown.isEmpty()) {
        return
    }

    val labelHeight = with(LocalDensity.current) { MaterialTheme.typography.labelSmall.lineHeight.toDp() } + LabelGap

    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val widthInCards = shown.sumOf { it.widthInCards.toDouble() }.toFloat()
        val fitsWidth = ((maxWidth - Gap * (shown.size - 1)) / widthInCards).coerceIn(MinCardWidth, MaxCardWidth)
        val lines = shown.inLines(maxWidth, fitsWidth)

        // A short window, such as a phone on its side, has less height than those lines need at that width
        val lineHeight = (maxHeight - Gap * (lines.size - 1)) / lines.size
        val cardWidth = min(fitsWidth, (lineHeight - labelHeight) / CARD_ASPECT).coerceAtLeast(SmallestCardWidth)

        Column(verticalArrangement = Arrangement.spacedBy(Gap), horizontalAlignment = Alignment.CenterHorizontally) {
            for (line in if (firstLineLast) lines.reversed() else lines) {
                Row(horizontalArrangement = Arrangement.spacedBy(Gap), verticalAlignment = Alignment.Top) {
                    for (pile in line) {
                        PileSlot(pile, cardWidth, owner, plays[pile.id])
                    }
                }
            }
        }
    }
}

private val PileView.widthInCards get() = if (layout == PileLayout.ROW) ROW_WIDTH_IN_CARDS else 1f

/** Starts another line whenever the next pile would not fit in [room]. */
private fun List<PileView>.inLines(room: Dp, cardWidth: Dp): List<List<PileView>> {
    val lines = mutableListOf(mutableListOf<PileView>())
    var used = 0.dp

    for (pile in this) {
        val width = cardWidth * pile.widthInCards
        if (lines.last().isNotEmpty() && used + Gap + width > room) {
            lines += mutableListOf<PileView>()
            used = 0.dp
        }

        used += if (lines.last().isEmpty()) width else Gap + width
        lines.last() += pile
    }

    return lines
}

/** One pile and its name. With [play], it is ringed and touching it makes the move the rules allow from it. */
@Composable
private fun PileSlot(pile: PileView, cardWidth: Dp, owner: String?, play: (() -> Unit)?) {
    val colors = LocalTableColors.current
    val shape = RoundedCornerShape(cardWidth * 0.09f)
    val width = cardWidth * pile.widthInCards
    val holds = pluralStringResource(R.plurals.pile_described, pile.cards.size, pile.label, pile.cards.size)
    // Every seat has a pile of the same name, so read aloud a pile also says whose it is
    val described = if (owner == null) holds else stringResource(R.string.pile_owned, owner, holds)

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(LabelGap)) {
        Box(
            Modifier
                .size(width, cardWidth * CARD_ASPECT)
                .testTag(pileTag(pile.id))
                .semantics { contentDescription = described }
                .then(if (play == null) Modifier else Modifier.border(2.dp, colors.playable, shape).clickable(onClick = play)),
        ) {
            when {
                pile.cards.isEmpty() -> Box(Modifier.fillMaxSize().border(1.dp, colors.slot, shape))
                pile.layout == PileLayout.ROW -> CardRow(pile, cardWidth, width)
                else -> CardStack(pile, cardWidth)
            }
        }
        Text(pile.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Clip)
    }
}

@Composable
private fun BoxScope.CardStack(pile: PileView, cardWidth: Dp) {
    PlayingCard(pile.cards.last(), cardWidth)

    if (pile.cards.size > 1) {
        Text(
            pile.cards.size.toString(),
            Modifier
                .align(Alignment.TopEnd)
                .padding(2.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .padding(horizontal = 6.dp, vertical = 1.dp),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun CardRow(pile: PileView, cardWidth: Dp, width: Dp) {
    val last = pile.cards.lastIndex
    val step = if (last > 0) (width - cardWidth) / last else 0.dp
    val first = if (last > 0) 0.dp else (width - cardWidth) / 2

    pile.cards.forEachIndexed { position, card ->
        PlayingCard(card, cardWidth, Modifier.offset(x = first + step * position))
    }
}

/** The piles nobody owns, what the game has to say, and a count of any cards that have left play. */
@Composable
private fun Middle(view: TableView, seats: List<SeatUi>, plays: Map<PileId, () -> Unit>) {
    val shared = view.pilesOf(seat = null)
    val aside = shared.filter { it.layout == PileLayout.ASIDE && it.cards.isNotEmpty() }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        PileRow(shared, plays)

        // Kept to a height whether or not there is anything to say, so the seats do not shift as notices come and go
        Box(Modifier.heightIn(min = 28.dp), contentAlignment = Alignment.Center) {
            view.notice?.let { notice ->
                val about = seats.firstOrNull { it.seat == notice.seat }?.name
                Text(
                    listOfNotNull(about, notice.text).joinToString(" "),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            }
        }

        for (pile in aside) {
            Text(
                stringResource(R.string.table_aside, pile.label, pile.cards.size),
                Modifier.testTag(pileTag(pile.id)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
