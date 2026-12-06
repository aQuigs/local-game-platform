package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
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
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.PileView
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.ui.HowToPlayMark
import com.sqftware.gamenight.ui.cards.CARD_ASPECT
import com.sqftware.gamenight.ui.cards.PlayingCard
import com.sqftware.gamenight.ui.theme.LocalTableColors
import androidx.compose.ui.semantics.Role as SemanticsRole

/**
 * A seat as the table shows it. [here] is a seat played on this device, whose piles can be touched, and [away] one whose
 * player's device has lost its line.
 */
data class SeatUi(val seat: Seat, val name: String, val toAct: Boolean, val here: Boolean, val away: Boolean = false)

/** Everything the table draws. It works nothing out about the game: the rules have already said what may be done. */
data class TableUi(
    val view: TableView,
    val seats: List<SeatUi>,
    /** What each seat played on this device may do now. */
    val moves: Map<Seat, List<CardMove>>,
    val holdup: Holdup? = null,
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

/** Cards spread out to pick from overlap no further than this much of a card apart, and scroll once that is not enough. */
private const val CLOSEST_SPREAD = 0.45f

/** How far a picked card stands out of its pile. */
private val Lift = 10.dp

/** A row of cards nobody here sees is drawn as this many backs and a count, where more would say nothing more. */
private const val BACKS_SHOWN = 3

/** A seat that picks its cards is given this much more of the table than the seats it only watches. */
private const val PICKING_SEAT_WEIGHT = 1.5f

/** How strongly the name of a seat whose player is away is drawn. */
private const val AWAY_ALPHA = 0.6f

/** The height kept beside a seat's name for what it can do with its cards, whether or not there is anything now. */
private val ControlsHeight = 48.dp

fun pileTag(id: PileId) = "pile:${id.name}:${id.seat?.index ?: "table"}"

fun cardTag(id: PileId, position: Int) = "card:${id.name}:${id.seat?.index ?: "table"}:$position"

/** How a pile answers a touch from a seat played on this device. */
private sealed interface Touch {
    /** The whole pile is touched, to turn its top card. */
    class Turn(val onTurn: () -> Unit) : Touch

    /** Its cards are touched one by one, each picked or put back as [offer] allows. */
    class Cards(val offer: Offer, val onTouch: (position: Int) -> Unit) : Touch
}

/**
 * Any card game's table: each seat's piles on its own side, and the piles nobody owns in the middle. The first seat played
 * on this device sits nearest; the others follow in order across the far side. [onHowToPlay] is given where there is
 * something to read of how the game is played.
 */
@Composable
fun CardTable(ui: TableUi, onMove: (Seat, CardMove) -> Unit, modifier: Modifier = Modifier, onHowToPlay: (() -> Unit)? = null) {
    val near = ui.seats.firstOrNull { it.here } ?: ui.seats.first()
    val nearAt = ui.seats.indexOf(near)
    val far = ui.seats.drop(nearAt + 1) + ui.seats.take(nearAt)

    val picked = remember { mutableStateMapOf<Seat, Pick>() }
    val offers = ui.seats.filter { it.here }.associate { it.seat to Offer(ui.view, ui.moves[it.seat].orEmpty(), picked[it.seat]) }

    // A pick the table has dropped stays dropped, rather than coming back should its cards be offered again
    SideEffect {
        offers.forEach { (seat, offer) -> if (offer.pick == null) picked.remove(seat) }
    }

    val touches = offers.flatMap { (seat, offer) ->
        val turns = offer.flips.map { (pile, flip) -> pile to Touch.Turn { onMove(seat, flip) } }
        val picks = offer.sources.map { pile ->
            pile to Touch.Cards(offer) { position ->
                // Worked out from what is picked as the touch lands: two may land before the table is drawn again
                val now = Offer(ui.view, ui.moves[seat].orEmpty(), picked[seat])

                now.touch(pile, position)?.let { picked[seat] = it } ?: picked.remove(seat)
            }
        }

        // A pile whose cards are picked answers each card, so it cannot also be touched whole. No game asks for both yet
        turns + picks
    }.toMap()

    // Only a table with nobody else's seat played here has the room to give: across the table sits another player
    val nearWeight = if (ui.view.pilesOf(near.seat).any { it.pickedFrom(near) } && far.none { it.here }) PICKING_SEAT_WEIGHT else 1f

    Column(modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (seat in far) {
                // A far seat played on this device belongs to someone sitting across the phone, who reads it from there
                val facing = if (seat.here) Modifier.graphicsLayer { rotationZ = 180f } else Modifier
                val edge = if (seat.here) Alignment.Bottom else Alignment.Top

                SeatArea(seat, ui, touches, offers[seat.seat], { onMove(seat.seat, it) }, edge, Modifier.weight(1f).then(facing))
            }
        }

        Middle(ui.view, ui.seats, touches)

        SeatArea(near, ui, touches, offers[near.seat], { onMove(near.seat, it) }, Alignment.Bottom, Modifier.weight(nearWeight).fillMaxWidth(), onHowToPlay)
    }
}

private fun TableView.pilesOf(seat: Seat?) = piles.filter { it.id.seat == seat }

/** What the game calls a pile, as the name reads inside a sentence. */
private fun TableView.named(id: PileId) = piles.firstOrNull { it.id == id }?.label.orEmpty().lowercase()

/**
 * Whether this pile is laid out for a player at this device to pick cards from: a spread pile of [seat]'s when that seat
 * is played here, or one nobody owns. Whether a play is offered there now is left out of it, so that the table does not
 * shift as turns come and go.
 */
private fun PileView.pickedFrom(seat: SeatUi?) = layout == PileLayout.SPREAD && seat?.here != false

/**
 * One seat's side of the table: its name at the table's edge and its piles toward the middle. A seat that picks its
 * cards here has, beside its name, what it can do with them: its [offer], made through [onMove].
 */
@Composable
private fun SeatArea(
    seat: SeatUi,
    ui: TableUi,
    touches: Map<PileId, Touch>,
    offer: Offer?,
    onMove: (CardMove) -> Unit,
    edge: Alignment.Vertical,
    modifier: Modifier,
    onHowToPlay: (() -> Unit)? = null,
) {
    val piles = ui.view.pilesOf(seat.seat)
    // Kept for any seat that picks its cards, whether or not it can now, so that they do not shift as its turn comes
    val controls = offer?.takeIf { piles.any { pile -> pile.pickedFrom(seat) } || it.picks || it.takes.isNotEmpty() || ui.holdup != null }

    Column(
        modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(Gap, edge),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val title = @Composable {
            if (controls != null) {
                // Each takes only the room it needs, up to its share: the name keeps a quarter however many controls there are
                Row(Modifier.fillMaxWidth().heightIn(min = ControlsHeight), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    SeatName(seat, Modifier.weight(1f, fill = false))
                    // A seat to act is waited on itself, even in the moment before what it is offered can be touched
                    val waitingOn = if (seat.toAct) emptyList() else ui.seats.filter { it.toAct }

                    Controls(ui.view, controls, waitingOn, ui.holdup, onMove, Modifier.weight(3f, fill = false))
                }
            } else {
                SeatName(seat)
            }
        }
        val name = @Composable {
            if (onHowToPlay != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Gap)) {
                    HowToPlayMark(onHowToPlay)
                    title()
                }
            } else {
                title()
            }
        }
        // Weighted so the name is given its room first, and the cards fit themselves to what height is left
        val cards = @Composable { PileRow(piles, touches, Modifier.weight(1f, fill = false), seat, firstLineLast = edge == Alignment.Bottom) }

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

/**
 * What a seat can do with its cards now, each in a control of its own: play what it has picked, onto the pile named, or
 * take a pile. The words name piles as the game does, so they read right for whatever game the piles belong to. Controls
 * that do not fit side by side take another line, since one out of reach is a move that cannot be made. A seat with
 * nothing to do is told the seats the table is [waitingOn], and one at a table that has a [holdup] is offered its way out.
 */
@Composable
private fun Controls(view: TableView, offer: Offer, waitingOn: List<SeatUi>, holdup: Holdup?, onMove: (CardMove) -> Unit, modifier: Modifier = Modifier) {
    val hint = when {
        holdup?.words != null -> holdup.words

        // Until a pick is a whole play there is nothing to press, which a player new to the table should not have to guess
        offer.picks -> stringResource(R.string.table_pick).takeIf { offer.ready.isEmpty() }

        // What the game says may be meant for seats still to act, as when all choose at once and this one has chosen
        waitingOn.isNotEmpty() -> waitingWords(waitingOn)

        else -> null
    }

    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(Gap, Alignment.End), itemVerticalAlignment = Alignment.CenterVertically) {
        for (take in offer.takes) {
            val words = @Composable { Text(stringResource(R.string.table_take, view.named(take.from))) }

            // Beside cards to pick, taking is the lesser choice. With none, it is all there is to do, and says so
            if (offer.picks) OutlinedButton(onClick = { onMove(take) }) { words() } else Button(onClick = { onMove(take) }) { words() }
        }

        for (play in offer.ready) {
            Button(onClick = { onMove(play) }) { Text(stringResource(R.string.table_play_to, view.named(play.to))) }
        }

        if (hint != null) {
            Text(hint, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (holdup != null) {
            OutlinedButton(onClick = holdup.onWayOut) { Text(holdup.wayOut) }
        }
    }
}

@Composable
private fun SeatName(seat: SeatUi, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (seat.toAct) {
            val waiting = waitingWords(listOf(seat))
            Box(Modifier.size(8.dp).clip(CircleShape).background(LocalTableColors.current.playable).semantics { contentDescription = waiting })
        }
        // Under the name, not beside it: at a full table there is hardly room across for the name
        Column(Modifier.alpha(if (seat.away) AWAY_ALPHA else 1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                seat.name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (seat.toAct) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (seat.away) {
                Text(stringResource(R.string.table_away), style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
}

/**
 * Piles side by side in the order the game gives them, on as many lines as they need. [seat] is the seat they belong to,
 * if any. A pile its player picks cards out of has a line to itself, where they can be told apart and touched.
 * [firstLineLast] is for a seat whose edge of the table is below its cards, so that its first piles stay nearest its
 * player.
 */
@Composable
private fun PileRow(
    piles: List<PileView>,
    touches: Map<PileId, Touch>,
    modifier: Modifier = Modifier,
    seat: SeatUi? = null,
    firstLineLast: Boolean = false,
) {
    val shown = piles.filter { it.layout != PileLayout.ASIDE }
    if (shown.isEmpty()) {
        return
    }

    val labelHeight = with(LocalDensity.current) { MaterialTheme.typography.labelSmall.lineHeight.toDp() } + LabelGap

    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val packed = shown.filterNot { it.pickedFrom(seat) }
        val widthInCards = packed.sumOf { it.widthInCards.toDouble() }.toFloat()
        val fitsWidth = if (packed.isEmpty()) MaxCardWidth else ((maxWidth - Gap * (packed.size - 1)) / widthInCards).coerceIn(MinCardWidth, MaxCardWidth)
        val lines = shown.inLines(maxWidth, fitsWidth, seat)

        // A short window, such as a phone on its side, has less height than those lines need at that width
        val lineHeight = (maxHeight - Gap * (lines.size - 1)) / lines.size
        val lift = if (shown.any { it.pickedFrom(seat) }) Lift else 0.dp
        val cardWidth = min(fitsWidth, (lineHeight - labelHeight - lift) / CARD_ASPECT).coerceAtLeast(SmallestCardWidth)

        Column(verticalArrangement = Arrangement.spacedBy(Gap), horizontalAlignment = Alignment.CenterHorizontally) {
            for (line in if (firstLineLast) lines.reversed() else lines) {
                Row(horizontalArrangement = Arrangement.spacedBy(Gap), verticalAlignment = Alignment.Top) {
                    for (pile in line) {
                        val width = if (pile.pickedFrom(seat)) this@BoxWithConstraints.maxWidth else cardWidth * pile.widthInCards

                        PileSlot(pile, cardWidth, width, seat, touches[pile.id])
                    }
                }
            }
        }
    }
}

private val PileView.widthInCards get() = if (layout == PileLayout.STACK) 1f else ROW_WIDTH_IN_CARDS

/** Starts another line whenever the next pile would not fit in [room], and for every pile [seat]'s player picks cards out of. */
private fun List<PileView>.inLines(room: Dp, cardWidth: Dp, seat: SeatUi?): List<List<PileView>> {
    val lines = mutableListOf(mutableListOf<PileView>())
    var used = 0.dp

    for (pile in this) {
        val width = if (pile.pickedFrom(seat)) room else cardWidth * pile.widthInCards
        if (lines.last().isNotEmpty() && used + Gap + width > room) {
            lines += mutableListOf<PileView>()
            used = 0.dp
        }

        used += if (lines.last().isEmpty()) width else Gap + width
        lines.last() += pile
    }

    return lines
}

/**
 * One pile and its name, [width] wide. A pile touched whole to make its move is ringed; one whose cards are picked rings
 * each card that can be.
 */
@Composable
private fun PileSlot(pile: PileView, cardWidth: Dp, width: Dp, seat: SeatUi?, touch: Touch?) {
    val colors = LocalTableColors.current
    val shape = RoundedCornerShape(cardWidth * 0.09f)
    val holds = pluralStringResource(R.plurals.pile_described, pile.cards.size, pile.label, pile.cards.size)
    // Every seat has a pile of the same name, so read aloud a pile also says whose it is
    val described = if (seat == null) holds else stringResource(R.string.pile_owned, seat.name, holds)
    val turn = touch as? Touch.Turn
    val cards = touch as? Touch.Cards
    // More backs than a few say no more than their number does, unless they lie there to be picked from
    val crowd = pile.layout != PileLayout.STACK && cards == null && !pile.pickedFrom(seat) && pile.cards.size > BACKS_SHOWN && pile.cards.all { it == null }
    // Room over the cards for the picked ones to stand out into, kept whether or not any does, so that nothing shifts
    val lift = if (pile.pickedFrom(seat)) Lift else 0.dp

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(LabelGap)) {
        Box(
            Modifier
                .size(width, cardWidth * CARD_ASPECT + lift)
                .testTag(pileTag(pile.id))
                .semantics { contentDescription = described }
                .then(if (turn == null) Modifier else Modifier.border(2.dp, colors.playable, shape).clickable(onClick = turn.onTurn)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            when {
                pile.cards.isEmpty() -> Box(Modifier.size(min(width, cardWidth * ROW_WIDTH_IN_CARDS), cardWidth * CARD_ASPECT).border(1.dp, colors.slot, shape))

                crowd -> {
                    CardRow(pile.copy(cards = pile.cards.take(BACKS_SHOWN)), cardWidth, width, cards = null)
                    Count(pile.cards.size)
                }

                pile.layout == PileLayout.STACK -> {
                    // Only the top of a stack shows, so that is the one card that can be picked off it
                    val top = pile.cards.lastIndex

                    PlayingCard(pile.cards.last(), cardWidth, Modifier.testTag(cardTag(pile.id, top)).picking(cards, pile.id, top, colors.playable, shape))
                    if (pile.cards.size > 1) {
                        Count(pile.cards.size)
                    }
                }

                else -> CardRow(pile, cardWidth, width, cards, apart = pile.pickedFrom(seat))
            }
        }
        Text(pile.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Clip)
    }
}

/** How many cards a pile holds, over its corner, where the cards drawn do not show it. */
@Composable
private fun BoxScope.Count(cards: Int) {
    Text(
        cards.toString(),
        Modifier
            .align(Alignment.TopEnd)
            .padding(2.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(horizontal = 6.dp, vertical = 1.dp),
        style = MaterialTheme.typography.labelSmall,
    )
}

/**
 * A pile's cards side by side in [width], each one showing. They overlap to fit. Cards lying [apart] to be picked from
 * sit clear of each other while there is room, and scroll rather than overlap past telling apart. With [cards], each
 * one that can be touched is ringed, and those picked stand out of the row.
 */
@Composable
private fun CardRow(pile: PileView, cardWidth: Dp, width: Dp, cards: Touch.Cards?, apart: Boolean = false) {
    val colors = LocalTableColors.current
    val shape = RoundedCornerShape(cardWidth * 0.09f)
    val last = pile.cards.lastIndex
    val fits = if (last > 0) (width - cardWidth) / last else 0.dp
    val step = if (apart) fits.coerceIn(cardWidth * CLOSEST_SPREAD, cardWidth + Gap / 2) else fits
    val needs = cardWidth + step * last
    // As far as its cards reach, in whole pixels. Each card is placed and sized to the nearest one, so a width rounded on
    // its own can end a pixel short of the last card, which then never comes wholly into view however far the row scrolls
    val reach = with(LocalDensity.current) { ((step * last).roundToPx() + cardWidth.roundToPx()).toDp() }

    Box(
        Modifier
            // Where no room was kept over the row, a picked card stands out of its place into the gap above
            .wrapContentHeight(Alignment.Bottom, unbounded = true)
            .then(if (needs > width) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
    ) {
        Box(Modifier.size(reach, cardWidth * CARD_ASPECT + Lift)) {
            pile.drawn().forEachIndexed { place, position ->
                val picked = cards?.offer?.isPicked(pile.id, position) == true

                PlayingCard(
                    pile.cards[position],
                    cardWidth,
                    Modifier
                        .offset(x = step * place, y = if (picked) 0.dp else Lift)
                        .testTag(cardTag(pile.id, position))
                        .picking(cards, pile.id, position, colors.playable, shape),
                )
            }
        }
    }
}

/**
 * The positions of a pile's cards in the order they are drawn. A seat's cards spread out to pick from are easiest to read
 * in rank order, whatever order they came in, so they are drawn in it wherever every face shows. Each keeps its own
 * position, which is what a move names. Cards nobody owns stay as the game laid them, where the order may mean something.
 */
private fun PileView.drawn(): List<Int> {
    val faces = cards.filterNotNull()
    val sorted = layout == PileLayout.SPREAD && id.seat != null && faces.size == cards.size

    return if (sorted) faces.indices.sortedWith(compareBy({ faces[it].rank }, { faces[it].suit })) else cards.indices.toList()
}

/**
 * Lets the card at [position] in [pile] be picked or put back by a touch, if it can be: ringed as anything that may be
 * touched is, and more heavily once picked.
 */
private fun Modifier.picking(cards: Touch.Cards?, pile: PileId, position: Int, ring: Color, shape: Shape): Modifier {
    if (cards == null || !cards.offer.canTouch(pile, position)) {
        return this
    }

    val picked = cards.offer.isPicked(pile, position)

    return border(if (picked) 4.dp else 2.dp, ring, shape).toggleable(value = picked, role = SemanticsRole.Checkbox, onValueChange = { cards.onTouch(position) })
}

/** The piles nobody owns, what the game has to say, and a count of any cards that have left play. */
@Composable
private fun Middle(view: TableView, seats: List<SeatUi>, touches: Map<PileId, Touch>) {
    val shared = view.pilesOf(seat = null)
    val aside = shared.filter { it.layout == PileLayout.ASIDE && it.cards.isNotEmpty() }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        PileRow(shared, touches)

        // Kept to a height whether or not there is anything to say, so the seats do not shift as notices come and go
        Box(Modifier.heightIn(min = 28.dp), contentAlignment = Alignment.Center) {
            view.notice?.let { notice ->
                Text(
                    notice.about(seats.firstOrNull { it.seat == notice.seat }?.name),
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

/** A notice as it is said: of the player called [name], when it is about one. */
fun Notice.about(name: String?): String = listOfNotNull(name, text).joinToString(" ")
