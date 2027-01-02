package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import com.sqftware.gamenight.platform.TurnSign
import com.sqftware.gamenight.table.Draft
import com.sqftware.gamenight.table.Handling
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Offer
import com.sqftware.gamenight.table.Pick
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Preview
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Timer
import com.sqftware.gamenight.ui.phone.HideAmongRecentApps
import com.sqftware.gamenight.ui.pieces.look

/**
 * A seat as the table shows it. [here] is a seat played on this device, whose piles can be touched, and [away] one whose
 * player's device has lost its line. One that [isNudged] has been since the table waits on it.
 */
data class SeatUi(val seat: Seat, val name: String, val toAct: Boolean, val here: Boolean, val away: Boolean = false, val isNudged: Boolean = false)

/**
 * Everything the table draws, with the [moves] each seat played on this device is offered, of which it can make those that
 * are [live], the version they were last [offered] at, the [peek] it takes to see its hand, the [timer] that is running, if any, what is drawn, and whether it [isRace] to move. The [newest] snapshot may
 * be newer than [view], for a pile that changes too often for the whole table to be drawn again. A touch on what the game says is an [onNotice].
 * A device with no seat here is [watching], which says what next, and is told when the seats are [apart], each at a table of its own that it is shown none of.
 * Pieces that a move here has put where the host has yet to confirm are [unsure], and all of what is shown [isAhead] of it until then.
 * The [moves] of a seat that waits are those it may set aside for its next turn, as its [premoves] say.
 * The hands that are handled where everyone can see lie as [handled] says, and [onHandle] has that of a seat here lie otherwise.
 * While it is the [turn] of the seat here, that is shown this way, and never at a table of seats that share a device.
 * What each seat has [chosen] or typed so far is kept there, if it is to outlast this table.
 * One that [isExample] is of a game that nobody here plays, whichever seat it is seen from.
 * Those the table waits on are nudged [onNudge], where any can be for now.
 * All but its marks is hidden while it [isCovered].
 * The [notes] are those of its [Guide][com.sqftware.gamenight.platform.Guide].
 * Words and numbers are typed on keys of its own, unless it [typesOnDevice].
 */
data class TableUi(
    val view: TableView,
    val seats: List<SeatUi>,
    val moves: Map<Seat, List<Move>>,
    val holdup: Holdup? = null,
    val live: Map<Seat, List<Move>> = moves,
    val offered: Map<Seat, Int> = emptyMap(),
    val peek: Peek? = null,
    val timer: Timer? = null,
    val drawings: Drawings = Drawings(),
    val newest: State<Snapshot?>? = null,
    val onNotice: (() -> Unit)? = null,
    val isRace: Boolean = false,
    val watching: String? = null,
    val apart: Boolean = false,
    val unsure: Set<PiecePlace> = emptySet(),
    val isAhead: Boolean = false,
    val premoves: Premoves = Premoves(),
    val turn: TurnSign? = null,
    val isExample: Boolean = false,
    val handled: Map<Seat, Handling> = emptyMap(),
    val onHandle: (Seat, change: (Handling) -> Handling) -> Unit = { _, _ -> },
    val chosen: MutableMap<Seat, Move>? = null,
    val notes: Map<String, List<String>> = emptyMap(),
    val onNudge: (() -> Unit)? = null,
    val isCovered: Boolean = false,
    val typesOnDevice: Boolean = false,
)

/** What the device's own keyboard types for a seat with this [offer], in a field over its buttons. */
internal fun TableUi.fieldFor(offer: Offer): Move.Write? = offer.typed?.takeIf { typesOnDevice && it.isPlain }

/** What there is to read on the back of a [piece], if anything. */
internal fun TableUi.noteOn(piece: Piece?): List<String>? = (piece as? PrintedCard)?.let { notes[it.print.name] }

/** The seat played on this device, or the first of them. */
val TableUi.here: Seat? get() = seats.firstOrNull { it.here }?.seat

/** These seats in turn from [near], which comes first. */
internal fun List<SeatUi>.inTurnFrom(near: SeatUi): List<SeatUi> = dropWhile { it != near } + takeWhile { it != near }

/** How a pile answers a touch. */
sealed interface Touch {
    /** The whole pile is touched, to make the one move that can mean, or to pick all that it [lifts]. One that [isRinged] shows that it can be, and what is picked goes to one that [takesPick]. */
    class Whole(val lifted: Boolean = false, val isRinged: Boolean = true, val takesPick: Boolean = false, val lifts: List<Int> = emptyList(), val onTouch: () -> Unit) : Touch

    /** Its pieces are touched one by one, each picked or put back as the [offer] to [seat] allows. */
    class Pieces(val offer: Offer, val seat: Seat? = null, val onTouch: (position: Int) -> Unit) : Touch
}

/** Whether each piece is only touched by itself, as each of a supply is, and each card that is spread out. */
internal val PileView.isApart get() = layout == PileLayout.SUPPLY || layout == PileLayout.SPREAD && kind.isCard

/** Whether what is picked goes to [pile]. */
internal fun Map<PileId, Touch>.takesPick(pile: PileId): Boolean = (this[pile] as? Touch.Whole)?.takesPick == true

/** The piece of [pile] that moves, where the whole of its cell is touched for it: its top one, unless it is spread out. */
fun Touch?.mover(pile: PileView): Int? =
    if (pile.isApart) null else (this as? Touch.Pieces)?.run { pile.pieces.indices.lastOrNull { offer.canPlay(pile.id, it) } } ?: pile.pieces.lastIndex

/** Whether all on its board is playing cards dealt out each alone in a bare cell, too close for a ring around each, as a tray's portraits are. */
private val TableView.isDealtOut get() = piles.any { it.place is PilePlace.Cell } && piles.all { pile -> (pile.place as? PilePlace.Cell)?.run { shade == Shade.BARE && columns * rows == 1 && pile.kind == PieceKind.CARD } ?: true }

/** What each seat played on this device is offered, how that has the piles answer a touch, which keys it lights [inPlace] of them, and how a seat chooses a bid or a score or what to write, touches a key, or makes a move. A form shows its [drafts], is written on where it is touched [onLine], and has a line read what the device's own keyboard [onRetype]s. */
class Touches(
    val offers: Map<Seat, Offer>,
    val piles: Map<PileId, Touch>,
    val onChoose: (Seat, Move?) -> Unit,
    val onKey: (Seat, Char) -> Unit,
    val onMove: (Seat, Move) -> Unit,
    val drafts: Map<PileId, Draft> = emptyMap(),
    val onLine: (PileId, Int) -> Unit = { _, _ -> },
    val onRetype: (Seat, Int, String) -> Unit = { _, _, _ -> },
) {
    val inPlace: Map<PileId, Move.Say> = offers.values.flatMap { it.inPlace.toList() }.toMap()

    /** Whether pieces of this [cell] of a board go off that too, and so are dragged about all of the table. */
    fun leave(cell: PileView): Boolean = cell.kind.look.rack != null || offers.values.any { cell.id in it.leaving }

    /** What is tried on [pile]. */
    fun tried(pile: PileId): Preview? = offers.values.firstNotNullOfOrNull { offer -> offer.tried?.takeIf { it.play.to == pile } }

    /** What a touch on [seat]'s name does, if one seat here can point at it: as with a pile, of several it would not say whose it was. */
    fun pointing(seat: Seat): (() -> Unit)? =
        offers.mapNotNull { (by, offer) -> offer.points[seat]?.takeIf(offer::isLive)?.let { by to it } }.singleOrNull()?.let { (by, point) -> { onMove(by, point) } }

    /** The first seat here that may make the move [of] its offer has, with it. */
    fun <M : Move> live(of: (Offer) -> M?): Pair<Seat, M>? = offers.firstNotNullOfOrNull { (seat, offer) -> of(offer)?.takeIf(offer::isLive)?.let { seat to it } }
}

@Composable
fun rememberTouches(ui: TableUi, onMove: (Seat, Move) -> Unit): Touches {
    val picked = remember { mutableStateMapOf<Seat, Pick>() }
    val chosen = ui.chosen ?: remember { mutableStateMapOf<Seat, Move>() }
    val drawn = LocalFlight.current.drawn
    // The table each seat last played a pick on, which is gone on the next, or once its moves are offered anew: a try refused again changes nothing else.
    // Where there are always more of it, as of a color of peg, it would otherwise stay picked
    val spent = remember { mutableMapOf<Seat, Pair<TableView, Int?>>() }
    val table = ui.view.withoutFacts
    fun isGone(seat: Seat) = spent[seat].let { it != null && it != table to ui.offered[seat] }
    fun offer(seat: Seat) = Offer(ui.view, ui.moves[seat].orEmpty(), picked[seat].takeUnless { isGone(seat) }, ui.live[seat].orEmpty(), chosen[seat], isWaitedOn = ui.holdup?.words == null && ui.seats.any { it.seat == seat && it.toAct })
    val offers = ui.seats.filter { it.here }.associate { it.seat to offer(it.seat) }

    // A pick the table has dropped stays dropped, rather than coming back should its cards be offered again. So does what
    // was chosen, but not while its hand is only hidden: its turn is not over
    SideEffect {
        offers.forEach { (seat, offer) ->
            val kept = offer.pick.takeUnless { isGone(seat) }
            // One that was turned lies as it did if the host refuses it
            if (kept == null && ui.isAhead && picked[seat]?.turn != null) Unit else if (kept == null) picked.remove(seat) else if (seat in picked && picked[seat] != kept) picked[seat] = kept
            // What is held to be laid is kept as it waits for its turn, and until the host says that it lies there
            val isKept = if (chosen[seat] is Move.Lay) offer.held != null || ui.isAhead else chosen[seat] in ui.moves[seat].orEmpty() + offer.typed || ui.peek?.isOpen == false
            if (!isKept) chosen.remove(seat)
        }
    }

    // Worked out from what is picked as the touch lands: two may land before the table is drawn again
    fun pick(seat: Seat, touched: Offer.() -> Pick?) {
        if (spent.remove(seat) != null) picked.remove(seat)
        offer(seat).touched()?.let { picked[seat] = it } ?: picked.remove(seat)
    }

    fun make(seat: Seat, move: Move) {
        // A score was chosen for the dice as they lay, and what was typed may be a secret
        if (move is Move.Roll || move is Move.Write) chosen.remove(seat)
        if ((move is Move.Play && move.turn == null || move is Move.PointAt && move.word != null || move is Move.Take && move.from == picked[seat]?.from) && !offer(seat).staysPicked) spent[seat] = table to ui.offered[seat]
        onMove(seat, move)
    }

    val turns = mutableSetOf<Move>()
    val bySeat = offers.map { (seat, offer) ->
        val picks = offer.picking.map { pile ->
            pile to Touch.Pieces(offer, seat) { position ->
                val aside = ui.premoves.queued?.first?.takeIf { ui.premoves.holds(PiecePlace(pile, position)) }

                when {
                    aside == null -> offer(seat).run {
                        // One that is dragged is only picked: where it is dropped says whether it goes
                        val made = swap(pile, position) ?: turning(pile, position) ?: playing(pile, position).takeUnless { it is Move.Play && drawn.isDragging(pile) }
                        if (made == null) pick(seat) { touch(pile, position) } else if (isLive(made)) make(seat, made)
                    }
                    // Touched again, a piece that is set aside is put back, until its turn has come: then that makes its move, as the button for it does
                    ui.premoves.offers(aside) -> {
                        picked.remove(seat)
                        ui.premoves.onTakeBack()
                    }
                    offer(seat).isLive(aside) -> make(seat, aside)
                }
            }
        }
        val lifts = offer.lifting.map { pile ->
            val isLifted = offer.pick?.from == pile

            pile to Touch.Whole(isLifted, isRinged = offer.showsMoves || isLifted, lifts = ui.view.pile(pile)?.pieces.orEmpty().indices.toList()) { pick(seat) { lift(pile) } }
        }
        val typed = offer.typed?.touched.orEmpty().filterKeys(offer.touches::containsKey).map { (pile, move) ->
            pile to Touch.Whole(lifted = move.text.length < offer.typed?.text.orEmpty().length) { offer(seat).typed?.touched?.get(pile)?.let { chosen[seat] = it } }
        }
        val tried = offer.tried?.let { it.play.to to Touch.Whole { pick(seat) { touch(it.from.pile, it.from.position) } } }
        // Whichever seat here turns it, it is turned
        val wholes = offer.touches.filterValues { it !is Move.Write && (it !is Move.Flip || turns.add(it)) }.map { (pile, move) -> pile to Touch.Whole(lifted = move !is Move.Play && move == ui.premoves.queued?.first, isRinged = move !is Move.Point && offer.shows(move) && !ui.view.isDealtOut, takesPick = pile in offer.ready) { make(seat, move) } }

        (picks + lifts + typed + wholes + listOfNotNull(tried)).toMap()
    }

    // A touch on a pile that several seats here may touch, as each may slap it, would not say whose it was
    val piles = bySeat.flatMap { it.toList() }.groupBy({ it.first }, { it.second }).filterValues { it.size == 1 }.mapValues { it.value.single() }

    val looks = if (ui.peek?.isOpen == false) ui.view.piles.filter { it.secret.isNotEmpty() }.associate { it.id to Touch.Whole(isRinged = false, onTouch = ui.peek.toggle) } else emptyMap()

    fun choose(seat: Seat, move: Move?) {
        if (move == null) chosen.remove(seat) else chosen[seat] = move
    }

    val drafts = rememberDrafts(ui, offers, ::make)

    fun key(seat: Seat, key: Char) {
        val now = offer(seat)

        when {
            now.fill != null -> drafts.type(seat, key)
            key == Draft.NEXT -> now.written?.takeIf(now::isLive)?.let { make(seat, it) }
            else -> now.type(key)?.let { choose(seat, it) } ?: now.keys[key]?.takeIf(now::isLive)?.let { make(seat, it) }
        }
    }

    if (ui.view.hasKeyboard || ui.peek != null) HideAmongRecentApps()

    // What is written goes ahead of a move that may end the writing
    return Touches(offers, piles + looks, ::choose, ::key, onMove = { seat, move -> drafts.send(seat); make(seat, move) }, drafts.shown, drafts::moveTo, drafts::retype)
}
