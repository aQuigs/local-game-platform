package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role as SemanticsRole
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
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
import com.sqftware.gamenight.ui.cards.CARD_CORNER
import com.sqftware.gamenight.ui.cards.PlayingCard
import com.sqftware.gamenight.ui.cards.spoken
import com.sqftware.gamenight.ui.theme.LocalTableColors
import kotlin.math.min
import kotlin.math.roundToInt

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

/** Cards lying apart to be picked from are kept at least this wide, to be touched, at the cost of their piles' names. */
private val MinPickedCardWidth = 48.dp

/** Piles are named only while that leaves their cards at least this wide: any less, and what the cards show is lost instead. */
private val MinNamedCardWidth = 20.dp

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

/** The rings around what can be touched, and around a card that is picked. */
private val TouchableRing = 2.dp
private val PickedRing = 4.dp

/** How far in a row of more cards than fit fades out, at each edge that some of them lie beyond. */
private val EdgeFade = 32.dp

/** Beside the pile a seat picks from, its others are only for looking at, and are drawn this much smaller. */
private const val OTHERS_SCALE = 0.75f

/** A row of cards nobody here sees is drawn as this many backs and a count, where more would say nothing more. */
private const val BACKS_SHOWN = 3

/** The cards of a seat that picks from them are given this much more of the table than the seats it only watches. */
private const val PICKING_SEAT_WEIGHT = 1.25f

/** The most of the table's height that the piles nobody owns take. */
private const val MIDDLE_SHARE = 0.17f

/** How strongly the name of a seat whose player is away is drawn. */
private const val AWAY_ALPHA = 0.6f

/**
 * The most that a player's font scale enlarges the words among the cards. A table is read by its cards, which are drawn
 * as large as there is room for: labels any larger than this take that room from them.
 */
private const val MAX_TABLE_FONT_SCALE = 1.3f

/**
 * The least width of words that are read out as they change. A change is read out only of something that was on screen
 * before it, and a text with nothing to say yet would be too narrow to count as there.
 */
private val UnsaidWidth = 1.dp

/** The height kept beside a seat's name for what it can do with its cards, whether or not there is anything now. */
private val ControlsHeight = 48.dp

/** The most of the line it shares with its seat's name that a seat's controls take. */
private const val CONTROLS_SHARE = 2 / 3f

fun pileTag(id: PileId) = "pile:${id.name}:${id.seat?.index ?: "table"}"

fun cardTag(id: PileId, position: Int) = "card:${id.name}:${id.seat?.index ?: "table"}:$position"

/** How a pile answers a touch from a seat played on this device. */
private sealed interface Touch {
    /** The whole pile is touched, to make the one move that can mean. */
    class Whole(val onTouch: () -> Unit) : Touch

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
        val wholes = offer.touches.map { (pile, move) -> pile to Touch.Whole { onMove(seat, move) } }
        val picks = offer.sources.map { pile ->
            pile to Touch.Cards(offer) { position ->
                // Worked out from what is picked as the touch lands: two may land before the table is drawn again
                val now = Offer(ui.view, ui.moves[seat].orEmpty(), picked[seat])

                now.touch(pile, position)?.let { picked[seat] = it } ?: picked.remove(seat)
            }
        }

        wholes + picks
    }.toMap()

    // Only a table with nobody else's seat played here has the room to give: across the table sits another player
    val nearWeight = if (ui.view.pilesOf(near.seat).any { it.pickedFrom(near) } && far.none { it.here }) PICKING_SEAT_WEIGHT else 1f

    Column(modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (seat in far) {
                // A far seat played on this device belongs to someone sitting across the phone, who reads it from there
                val facing = if (seat.here) Modifier.graphicsLayer { rotationZ = 180f } else Modifier
                val edge = if (seat.here) Alignment.Bottom else Alignment.Top

                SeatArea(seat, ui, touches, edge, Modifier.weight(1f).then(facing)) { SeatTitle(seat, ui, offers[seat.seat], { onMove(seat.seat, it) }) }
            }
        }

        AmongTheCards { Middle(ui.view, ui.seats, touches) }

        val title = @Composable { SeatTitle(near, ui, offers[near.seat], { onMove(near.seat, it) }, onHowToPlay) }
        val nearest = Modifier.weight(nearWeight).fillMaxWidth()

        // With its title outside, what that grows by is taken from the whole table and not from this seat's cards alone.
        // Seats across from each other on one phone each have theirs, so that they have the same room
        if (far.none { it.here }) {
            SeatArea(near, ui, touches, Alignment.Bottom, nearest)
            title()
        } else {
            SeatArea(near, ui, touches, Alignment.Bottom, nearest, title)
        }
    }
}

/** Words that share the table with the cards, rather than being a control. */
@Composable
private fun AmongTheCards(content: @Composable () -> Unit) {
    val device = LocalDensity.current

    CompositionLocalProvider(LocalDensity provides Density(device.density, min(device.fontScale, MAX_TABLE_FONT_SCALE)), content)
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

/** Whether one player has this device to themselves, rather than everyone playing around it. */
private val TableUi.inOnePlayersHands get() = seats.count { it.here } == 1

/** One seat's side of the table: its [title], if that is here, at the table's edge and its piles toward the middle. */
@Composable
private fun SeatArea(seat: SeatUi, ui: TableUi, touches: Map<PileId, Touch>, edge: Alignment.Vertical, modifier: Modifier, title: @Composable () -> Unit = {}) {
    Column(
        modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(Gap, edge),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Weighted so the title is given its room first, and the cards fit themselves to what height is left
        val room = Modifier.weight(1f, fill = false)
        val cards = @Composable { AmongTheCards { PileRow(ui.view.pilesOf(seat.seat), touches, room, seat, firstLineLast = edge == Alignment.Bottom) } }

        if (edge == Alignment.Top) {
            title()
            cards()
        } else {
            cards()
            title()
        }
    }
}

/**
 * A seat's name. One that picks its cards here, or has this device to itself, has beside it what it can do: its [offer],
 * made through [onMove]. [onHowToPlay] is given where the way to read how the game is played goes here too.
 */
@Composable
private fun SeatTitle(seat: SeatUi, ui: TableUi, offer: Offer?, onMove: (CardMove) -> Unit, onHowToPlay: (() -> Unit)? = null) {
    // Kept whether or not there is anything to do now, so that the cards do not shift as the seat's turn comes. A seat
    // that only turns cards has none on a phone everyone plays around: its deck is as near, and there is no room for more
    val controls = offer?.takeIf { ui.inOnePlayersHands || ui.view.pilesOf(seat.seat).any { pile -> pile.pickedFrom(seat) } || it.picks || it.takes.isNotEmpty() }
    val name = @Composable {
        if (onHowToPlay == null) {
            AmongTheCards { SeatName(seat) }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Gap)) {
                HowToPlayMark(onHowToPlay)
                AmongTheCards { SeatName(seat) }
            }
        }
    }

    if (controls == null) {
        name()
    } else {
        // A seat to act is waited on itself, even in the moment before what it is offered can be touched
        val waitingOn = if (seat.toAct) emptyList() else ui.seats.filter { it.toAct }

        ControlBar(
            name,
            hint = { Hint(controls, waitingOn, ui.holdup) },
            buttons = { Controls(ui.view, controls, ui.holdup, onMove) },
        )
    }
}

/**
 * A line with a [name] at its start, and at its end a [hint] and then [buttons]. Where the hint and the buttons do not
 * fit side by side it goes over the line, rather than making the line itself taller: each bit of height is taken from
 * the cards. The name has all the room the others leave, which is some however much they need.
 */
@Composable
private fun ControlBar(name: @Composable () -> Unit, hint: @Composable () -> Unit, buttons: @Composable () -> Unit) {
    Layout(listOf(name, hint, buttons)) { (names, hints, sets), constraints ->
        val width = constraints.maxWidth
        val gap = Gap.roundToPx()
        val most = (width * CONTROLS_SHARE).roundToInt()

        val set = sets.single().measure(Constraints(maxWidth = most))
        val setAndGap = if (set.width == 0) 0 else set.width + gap
        val beside = (most - setAndGap).coerceAtLeast(UnsaidWidth.roundToPx())
        val over = set.width > 0 && hints.single().maxIntrinsicWidth(Constraints.Infinity) > beside
        val said = hints.single().measure(Constraints(maxWidth = if (over) width else beside))
        val called = names.single().measure(Constraints(maxWidth = width - setAndGap - if (over) 0 else said.width + gap))

        val top = if (over) said.height else 0
        val line = maxOf(ControlsHeight.roundToPx(), called.height, set.height, if (over) 0 else said.height)

        layout(width, top + line) {
            fun Placeable.onTheLine(x: Int) = placeRelative(x, top + (line - height) / 2)

            called.onTheLine(0)
            set.onTheLine(width - set.width)
            if (over) said.placeRelative(width - said.width, 0) else said.onTheLine(width - setAndGap - said.width)
        }
    }
}

/** What a seat with nothing to press is told: what to do, the seats the table is [waitingOn], or what [holdup] it has. */
@Composable
private fun Hint(offer: Offer, waitingOn: List<SeatUi>, holdup: Holdup?) {
    val yourTurn = stringResource(R.string.table_your_turn)
    val hint = when {
        holdup?.words != null -> holdup.words

        // Until a pick is a whole play there is nothing to press, which a player new to the table should not have to guess
        offer.picks -> stringResource(R.string.table_pick).takeIf { offer.ready.isEmpty() }

        // What the game says may be meant for seats still to act, as when all choose at once and this one has chosen
        waitingOn.isNotEmpty() -> waitingWords(waitingOn)

        else -> null
    }

    Text(
        hint.orEmpty(),
        Modifier.widthIn(min = UnsaidWidth).semantics {
            liveRegion = LiveRegionMode.Polite
            // Shown by its control alone, which is not read out as it comes
            if (!offer.picks && (offer.takes.isNotEmpty() || offer.onlyTurn != null)) contentDescription = yourTurn
        },
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.End,
    )
}

/**
 * What a seat can do with its cards now, each in a control of its own: play what it has picked, onto the pile named,
 * take a pile, or turn a card where that is all there is to do. The words name piles as the game does, so they read
 * right for whatever game the piles belong to. Controls that do not fit side by side take another line, since one out of
 * reach is a move that cannot be made. A seat at a table that has a [holdup] is offered its way out.
 */
@Composable
private fun Controls(view: TableView, offer: Offer, holdup: Holdup?, onMove: (CardMove) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap, Alignment.End), itemVerticalAlignment = Alignment.CenterVertically) {
        for (take in offer.takes) {
            val words = @Composable { Text(stringResource(R.string.table_take, view.named(take.from))) }

            // Beside cards to pick, taking is the lesser choice. With none, it is all there is to do, and says so
            if (offer.picks) OutlinedButton(onClick = { onMove(take) }) { words() } else Button(onClick = { onMove(take) }) { words() }
        }

        for (play in offer.ready) {
            // From one pile of a seat's own to another, cards are laid out rather than played
            val words = if (play.to.seat != null && play.to.seat == play.from.seat) R.string.table_lay else R.string.table_play_to

            Button(onClick = { onMove(play) }) { Text(stringResource(words, view.named(play.to))) }
        }

        offer.onlyTurn?.let { turn ->
            Button(onClick = { onMove(turn) }) { Text(stringResource(R.string.table_turn)) }
        }

        if (holdup != null) {
            OutlinedButton(onClick = holdup.onWayOut) { Text(holdup.wayOut) }
        }
    }
}

@Composable
private fun SeatName(seat: SeatUi) {
    val color = LocalContentColor.current.copy(alpha = if (seat.away) AWAY_ALPHA else 1f)

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (seat.toAct) {
                val waiting = waitingWords(listOf(seat))
                Box(Modifier.size(8.dp).clip(CircleShape).background(LocalTableColors.current.playable).semantics { contentDescription = waiting })
            }
            Text(
                seat.name,
                color = color,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (seat.toAct) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // Under the name, not beside it: at a full table there is hardly room across for the name. Its line is kept even
        // with nothing to say, so that a player's cards do not change size as they come and go
        if (!seat.here) {
            Text(
                if (seat.away) stringResource(R.string.table_away) else "",
                Modifier.reachingInto(Gap),
                color = color,
                style = MaterialTheme.typography.labelSmall.small(),
                softWrap = false,
            )
        }
    }
}

/** At most this [share] of the height there is. */
private fun Modifier.noTallerThan(share: Float) = layout { measurable, constraints ->
    val placed = measurable.measure(constraints.copy(maxHeight = (constraints.maxHeight * share).roundToInt()))

    layout(placed.width, placed.height) { placed.place(0, 0) }
}

/** Takes up less height than it is drawn with, by the [gap] that is left under it. */
private fun Modifier.reachingInto(gap: Dp) = layout { measurable, constraints ->
    val placed = measurable.measure(constraints)

    layout(placed.width, (placed.height - gap.roundToPx()).coerceAtLeast(0)) { placed.place(0, 0) }
}

/** These words at their smallest, for where there is hardly room for them. */
private fun TextStyle.small() = copy(fontSize = 9.sp, lineHeight = 11.sp, letterSpacing = 0.sp)

/**
 * Piles side by side in the order the game gives them, on as many lines as they need. [seat] is the seat they belong to,
 * if any. The pile its player picks cards out of has a line to itself, where they can be told apart and touched.
 * [firstLineLast] is for a seat whose edge of the table is below its cards, so that its first piles stay nearest its
 * player. The piles are named in words as large as there is room for, or else not at all: never in words cut short.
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

    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val label = MaterialTheme.typography.labelSmall

    // A seat plays its piles in the order the game gives them, so it picks from the first that has cards. Until then the
    // rest are for looking at. Of piles nobody owns, any may be picked from
    val spread = shown.filter { it.pickedFrom(seat) }
    val apart = if (seat == null) spread else listOfNotNull(spread.firstOrNull { it.cards.isNotEmpty() } ?: spread.firstOrNull())
    val others = shown - apart
    val scale = if (seat == null || apart.isEmpty()) 1f else OTHERS_SCALE

    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val widthInCards = others.sumOf { it.widthInCards.toDouble() }.toFloat()
        val fitsWidth = if (others.isEmpty()) MaxCardWidth else ((maxWidth - Gap * (others.size - 1)) / widthInCards).coerceIn(MinCardWidth, MaxCardWidth * scale)

        fun laidOut(label: TextStyle?): PileLines {
            // Measured rather than worked out: a large system font does not scale every size alike
            val names = shown.associateWith { pile -> label?.let { with(density) { measurer.measure(pile.label, it, maxLines = 1).size.toSize().toDpSize() } } ?: DpSize.Zero }
            val labelHeight = if (label == null) 0.dp else names.values.maxOf { it.height } + LabelGap
            val lines = (if (seat == null) shown else apart + others).inLines(maxWidth) { if (it in apart) maxWidth else max(fitsWidth * it.widthInCards, names.getValue(it).width) }

            // With no names between them, lines need less to be told apart
            val gap = if (label == null) Gap / 2 else Gap

            // A short window has less height than those lines need at that width
            val cardsHeight = maxHeight - gap * (lines.size - 1) - labelHeight * lines.size - Lift * apart.size
            val fitsHeight = cardsHeight / (CARD_ASPECT * (apart.size + scale * (lines.size - apart.size)))
            val apartCard = min(MaxCardWidth, fitsHeight)
            val otherCard = min(fitsWidth, fitsHeight * scale)

            return PileLines(
                lines,
                gap,
                label,
                apartCard = apartCard.coerceAtLeast(SmallestCardWidth),
                otherCard = otherCard.coerceAtLeast(SmallestCardWidth),
                hasRoom = otherCard >= MinNamedCardWidth && (apart.isEmpty() || apartCard >= MinPickedCardWidth) && names.values.all { it.width <= maxWidth },
            )
        }

        val laid = listOf(label, label.small()).map(::laidOut).firstOrNull { it.hasRoom } ?: laidOut(label = null)

        Column(verticalArrangement = Arrangement.spacedBy(laid.gap), horizontalAlignment = Alignment.CenterHorizontally) {
            for (line in if (firstLineLast) laid.lines.reversed() else laid.lines) {
                Row(horizontalArrangement = Arrangement.spacedBy(Gap), verticalAlignment = Alignment.Top) {
                    for (pile in line) {
                        if (pile in apart) {
                            PileSlot(pile, laid.apartCard, this@BoxWithConstraints.maxWidth, seat, touches[pile.id], laid.label, apart = true)
                        } else {
                            PileSlot(pile, laid.otherCard, laid.otherCard * pile.widthInCards, seat, touches[pile.id], laid.label)
                        }
                    }
                }
            }
        }
    }
}

/** Piles on [lines] with a [gap] between them, named in [label] if at all: how wide that leaves their cards, and whether it [hasRoom] for both. */
private class PileLines(val lines: List<List<PileView>>, val gap: Dp, val label: TextStyle?, val apartCard: Dp, val otherCard: Dp, val hasRoom: Boolean)

private val PileView.widthInCards get() = if (layout == PileLayout.STACK) 1f else ROW_WIDTH_IN_CARDS

/** Starts another line whenever the next pile would not fit in [room]. */
private fun List<PileView>.inLines(room: Dp, width: (PileView) -> Dp): List<List<PileView>> {
    val lines = mutableListOf(mutableListOf<PileView>())
    var used = 0.dp

    for (pile in this) {
        if (lines.last().isNotEmpty() && used + Gap + width(pile) > room) {
            lines += mutableListOf<PileView>()
            used = 0.dp
        }

        used += if (lines.last().isEmpty()) width(pile) else Gap + width(pile)
        lines.last() += pile
    }

    return lines
}

/**
 * One pile, [width] wide, and its name in [label] if that is shown. Its cards lie [apart] if they are the ones being
 * picked from. A pile touched whole to make its move is ringed; one whose cards are picked rings each card that can be.
 */
@Composable
private fun PileSlot(pile: PileView, cardWidth: Dp, width: Dp, seat: SeatUi?, touch: Touch?, label: TextStyle?, apart: Boolean = false) {
    val colors = LocalTableColors.current
    val corner = cardWidth * CARD_CORNER
    val holds = pluralStringResource(R.plurals.pile_described, pile.cards.size, pile.label, pile.cards.size)
    // Every seat has a pile of the same name, so read aloud a pile also says whose it is
    val described = if (seat == null) holds else stringResource(R.string.pile_owned, seat.name, holds)
    val whole = touch as? Touch.Whole
    val cards = touch as? Touch.Cards
    // More backs than a few say no more than their number does, unless they lie there to be picked from
    val crowd = pile.layout != PileLayout.STACK && cards == null && !pile.pickedFrom(seat) && pile.cards.size > BACKS_SHOWN && pile.cards.all { it == null }
    // Room over the cards for the picked ones to stand out into, kept whether or not any does, so that nothing shifts
    val lift = if (apart) Lift else 0.dp

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(LabelGap)) {
        Box(
            Modifier
                .size(width, cardWidth * CARD_ASPECT + lift)
                .testTag(pileTag(pile.id))
                // Read out as one thing, with the faces it shows, unless its cards are to be picked one by one
                .semantics(mergeDescendants = cards == null) { contentDescription = described }
                .then(if (whole == null) Modifier else Modifier.ringed(TouchableRing, colors.playable, corner).clickable(onClick = whole.onTouch)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            when {
                pile.cards.isEmpty() -> Box(Modifier.size(min(width, cardWidth * ROW_WIDTH_IN_CARDS), cardWidth * CARD_ASPECT).border(1.dp, colors.slot, RoundedCornerShape(corner)))

                crowd -> {
                    CardRow(pile.copy(cards = pile.cards.take(BACKS_SHOWN)), cardWidth, width, cards = null)
                    Count(pile.cards.size)
                }

                pile.layout == PileLayout.STACK -> {
                    // Only the top of a stack shows, so that is the one card that can be picked off it
                    PileCard(pile, pile.cards.lastIndex, cardWidth, cards)
                    if (pile.cards.size > 1) {
                        Count(pile.cards.size)
                    }
                }

                else -> CardRow(pile, cardWidth, width, cards, apart)
            }
        }
        if (label != null) {
            Text(pile.label, Modifier.readOutWithItsPile(), style = label, softWrap = false, maxLines = 1)
        }
    }
}

/** For words on screen that a pile's own description says too. */
private fun Modifier.readOutWithItsPile() = semantics { hideFromAccessibility() }

/**
 * How many cards a pile holds, over its corner, where the cards drawn do not show it. On cards too small for it, it
 * stands out past them.
 */
@Composable
private fun BoxScope.Count(cards: Int) {
    Text(
        cards.toString(),
        Modifier
            .align(Alignment.TopEnd)
            .wrapContentSize(unbounded = true)
            .padding(2.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(horizontal = 6.dp, vertical = 1.dp)
            .readOutWithItsPile(),
        style = MaterialTheme.typography.labelSmall,
        softWrap = false,
    )
}

/**
 * A pile's cards side by side in [width], each one showing. They overlap to fit. Cards lying [apart] to be picked from
 * sit clear of each other while there is room, and scroll rather than overlap past telling apart. With [cards], each
 * one that can be touched is ringed, and those picked stand out of the row. A row that scrolls shows one that can be
 * played, if there is any.
 */
@Composable
private fun CardRow(pile: PileView, cardWidth: Dp, width: Dp, cards: Touch.Cards?, apart: Boolean = false) {
    val last = pile.cards.lastIndex
    val fits = if (last > 0) (width - cardWidth) / last else 0.dp
    val step = if (apart) fits.coerceIn(cardWidth * CLOSEST_SPREAD, cardWidth + Gap / 2) else fits
    val scrolls = cardWidth + step * last > width
    val scroll = rememberScrollState()
    val drawn = pile.drawn()
    // As far as its cards reach, in whole pixels. Each card is placed and sized to the nearest one, so a width rounded on
    // its own can end a pixel short of the last card, which then never comes wholly into view however far the row scrolls
    val reach = with(LocalDensity.current) { ((step * last).roundToPx() + cardWidth.roundToPx()).toDp() }

    if (scrolls && cards != null) {
        val density = LocalDensity.current
        val playable = drawn.indices.filter { cards.offer.canPlay(pile.id, drawn[it]) }

        // Only as these change, so that a player who then scrolls them out of view is left to
        LaunchedEffect(pile.cards, playable) { with(density) { scroll.showOneOf(playable, last, step.toPx(), cardWidth.toPx(), width.toPx()) } }
    }

    Box(
        Modifier
            // Where no room was kept over the row, a picked card stands out of its place into the gap above
            .wrapContentHeight(Alignment.Bottom, unbounded = true)
            // With room at either end for the ring of a picked card, which a scrolled row would cut off
            .then(if (scrolls) Modifier.fadedAtTheEdges(scroll, MaterialTheme.colorScheme.background).horizontalScroll(scroll).padding(horizontal = PickedRing) else Modifier),
    ) {
        Box(Modifier.size(reach, cardWidth * CARD_ASPECT + Lift)) {
            drawn.forEachIndexed { place, position ->
                val picked = cards?.offer?.isPicked(pile.id, position) == true

                PileCard(pile, position, cardWidth, cards, Modifier.offset(x = step * place, y = if (picked) 0.dp else Lift))
            }
        }
    }
}

/**
 * Scrolls a row of cards to the first of [places], unless one of them is in view already or the player is scrolling it.
 * The cards lie [step] apart, each over the one before it, up to the one at [last].
 */
private suspend fun ScrollState.showOneOf(places: List<Int>, last: Int, step: Float, cardWidth: Float, width: Float) {
    val inView = value.toFloat()..value + width
    val seen = places.any { it * step in inView && it * step + (if (it == last) cardWidth else min(step, cardWidth)) in inView }

    if (places.isEmpty() || seen || isScrollInProgress) {
        return
    }

    // To the middle, where what can be played after it shows too
    animateScrollTo((places.first() * step - (width - cardWidth) / 2).roundToInt().coerceAtLeast(0))
}

/** Fades what scrolls into [background] toward each edge with more beyond it, and less so the nearer its end is. */
private fun Modifier.fadedAtTheEdges(scroll: ScrollState, background: Color): Modifier = drawWithContent {
    drawContent()

    val fade = EdgeFade.toPx()
    // A ring is drawn outside its card, and so outside the row
    val ring = PickedRing.toPx()

    fun fadeOut(from: Float, to: Float, beyond: Int) = drawRect(
        Brush.horizontalGradient(listOf(background.copy(alpha = 0f), background.copy(alpha = min(1f, beyond / fade))), startX = from, endX = to),
        topLeft = Offset(min(from, to), -ring),
        size = Size(fade, size.height + 2 * ring),
    )

    fadeOut(from = fade, to = 0f, beyond = scroll.value)
    fadeOut(from = size.width - fade, to = size.width, beyond = scroll.maxValue - scroll.value)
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
 * The card at [position] in [pile]. With [cards], it is picked or put back by a touch if it can be: ringed as anything
 * that may be touched is, and more heavily once picked. One that no play holds is dimmed.
 */
@Composable
private fun PileCard(pile: PileView, position: Int, width: Dp, cards: Touch.Cards?, modifier: Modifier = Modifier) {
    val card = pile.cards[position]
    val playable = cards != null && cards.offer.canPlay(pile.id, position)
    val touch = if (cards != null && cards.offer.canTouch(pile.id, position)) Modifier.picking(cards, pile.id, position, width) else Modifier

    PlayingCard(
        card,
        width,
        modifier.testTag(cardTag(pile.id, position)).then(touch),
        // A back says nothing its pile's count does not, unless it is to be picked
        said = if (card == null && !playable) null else card.spoken(),
        dimmed = cards != null && !playable,
    )
}

@Composable
private fun Modifier.picking(cards: Touch.Cards, pile: PileId, position: Int, width: Dp): Modifier {
    val picked = cards.offer.isPicked(pile, position)
    val state = stringResource(if (picked) R.string.card_picked else R.string.card_can_be_picked)
    val touching = stringResource(if (picked) R.string.card_put_back else R.string.card_pick)

    return ringed(if (picked) PickedRing else TouchableRing, LocalTableColors.current.playable, width * CARD_CORNER)
        .semantics {
            stateDescription = state
            onClick(touching, action = null)
        }
        .toggleable(value = picked, role = SemanticsRole.Checkbox, onValueChange = { cards.onTouch(position) })
}

/** Rings what has corners this round. It is drawn outside, so that it hides nothing, such as the rank in a card's corner. */
private fun Modifier.ringed(width: Dp, color: Color, corner: Dp): Modifier = drawBehind {
    val stroke = width.toPx()

    drawRoundRect(
        color,
        topLeft = Offset(-stroke / 2, -stroke / 2),
        size = Size(size.width + stroke, size.height + stroke),
        cornerRadius = CornerRadius(corner.toPx() + stroke / 2),
        style = Stroke(stroke),
    )
}

/** The piles nobody owns, what the game has to say, and a count of any cards that have left play. */
@Composable
private fun Middle(view: TableView, seats: List<SeatUi>, touches: Map<PileId, Touch>) {
    val shared = view.pilesOf(seat = null)

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // A short table has other seats' cards to find room for too
        PileRow(shared, touches, Modifier.noTallerThan(MIDDLE_SHARE))

        // Kept to a height whether or not there is anything to say, so the seats do not shift as notices come and go
        Box(Modifier.heightIn(min = 28.dp), contentAlignment = Alignment.Center) {
            Text(
                view.notice?.let { notice -> notice.about(seats.firstOrNull { it.seat == notice.seat }?.name) }.orEmpty(),
                Modifier.widthIn(min = UnsaidWidth).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }

        for (pile in shared.filter { it.layout == PileLayout.ASIDE }) {
            Text(
                // With none yet, its line is still kept, so that the first to leave play does not resize the table
                if (pile.cards.isEmpty()) "" else stringResource(R.string.table_aside, pile.label, pile.cards.size),
                Modifier.testTag(pileTag(pile.id)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A notice as it is said: of the player called [name], when it is about one. */
fun Notice.about(name: String?): String = listOfNotNull(name, text).joinToString(" ")
