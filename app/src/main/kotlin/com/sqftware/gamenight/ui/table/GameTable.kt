package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.TurnSign
import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Handling
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Offer
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.SideScore
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.pieces
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.Mark
import com.sqftware.gamenight.ui.MarkSize
import com.sqftware.gamenight.ui.SizedText
import com.sqftware.gamenight.ui.Wording
import com.sqftware.gamenight.ui.chat.ChatMark
import com.sqftware.gamenight.ui.chat.LocalChat
import com.sqftware.gamenight.ui.phone.phone
import com.sqftware.gamenight.ui.phone.screenHeight
import com.sqftware.gamenight.ui.pieces.CARD_ASPECT
import com.sqftware.gamenight.ui.pieces.ColorsMark
import com.sqftware.gamenight.ui.pieces.LocalDeck
import com.sqftware.gamenight.ui.pieces.LocalTicks
import com.sqftware.gamenight.ui.pieces.RisingTower
import com.sqftware.gamenight.ui.pieces.SuitMark
import com.sqftware.gamenight.ui.pieces.ink
import com.sqftware.gamenight.ui.pieces.look
import com.sqftware.gamenight.ui.theme.LocalTableColors
import com.sqftware.gamenight.ui.theme.cutByRail
import com.sqftware.gamenight.ui.theme.toRail
import kotlin.math.min

/** A card in a hand that has room for it is this much wider than one on the table may be, and one at another player's seat as much narrower. */
internal const val NEARER = 1.4f

/** As much of a tablet's height as a table takes, as it does of its [width][WidestTable]. */
private val TallestTable = 960.dp

/** Beside a board, a seat across the table that is narrower than this has as much height for what is said of it. */
private val Crowded = 60.dp

/** Beside a board, what a card in a hand is at least as wide as, and the height that it and the hand leave all else. */
private val HandCard = 48.dp
private val AroundBoard = 250.dp

/** The height that sets leave what lies at the seats across the table. */
private val BesideSets = 48.dp

/** The width of what lies beside a hand. */
private val BesideHand = 80.dp
private const val MOST_BESIDE_HAND = 0.4f

/** How far the line of marks reaches into the table's margin, to take less of its height. */
private val Out = 8.dp

private val Margin = 12.dp

/** Lower by as much as it is short of leaving [least] height over it, up to [deepest], which lies below the foot of what holds it. */
private fun Modifier.lowered(least: Dp?, deepest: Dp): Modifier = if (least == null) this else layout { measurable, constraints ->
    val placed = measurable.measure(constraints.copy(maxHeight = Constraints.Infinity))
    val depth = (placed.height - constraints.maxHeight + least.roundToPx()).coerceIn(0, deepest.roundToPx())

    layout(placed.width, placed.height - depth) { placed.place(0, 0) }
}

/** Any game's table, with the hand in [order], or what looms over it. Beside its [menu] may be marks to read [how to play][onGuide] and to see the last move [again], and across from it one for its [watchers]. */
@Composable
fun GameTable(
    shown: TableUi,
    onMove: (Seat, Move) -> Unit,
    modifier: Modifier = Modifier,
    menu: List<MenuItem> = emptyList(),
    watchers: List<String> = emptyList(),
    order: HandOrder = HandOrder.RANK,
    onOrder: ((HandOrder) -> Unit)? = null,
    racks: Racks = remember { Racks() },
    onNotebook: (() -> Unit)? = null,
    onGuide: (() -> Unit)? = null,
    again: Again? = null,
    animated: Boolean = phone().animates,
) {
    val reading = rememberReading(shown)
    val ui = shown.copy(view = shown.view.reading(reading.pile))

    CompositionLocalProvider(LocalFlight provides rememberFlight(ui.view, animated, own = ui.seats.singleOrNull { it.here }?.seat, ui.handled), LocalUnsure provides rememberUnsure(ui.unsure), LocalDeck provides ui.view.deck, LocalTicks provides ui.view.ticks, LocalPremoves provides ui.premoves, LocalReading provides reading, LocalTypist provides remember { Typist() }) {
        val rising = rememberRising(ui, animated)
        val past = toRail()
        val tables = listOfNotNull(rising.before, ui)
        val looms = tables.any { it.view.looming != null }
        val marksOver = looms || ui.isCovered
        val items by rememberUpdatedState(menu)
        val guide by rememberUpdatedState(onGuide)
        val replay by rememberUpdatedState(again)
        var turns by rememberSaveable { mutableStateOf(emptyList<String>()) }
        val hasMarks = LocalChat.current != null || again != null || onGuide != null || menu.isNotEmpty() || watchers.isNotEmpty()
        val audience by rememberUpdatedState(watchers)
        // One for either table, or an open one would close as a tower gets up or lies down
        val menuMark = remember {
            movableContentOf { isUpright: Boolean ->
                val marks = listOf<@Composable () -> Unit>(
                    { replay?.let { Mark(stringResource(R.string.table_replay), R.drawable.ic_replay, it.onTouch, isLive = it.isLive) } },
                    { guide?.let { Mark(stringResource(R.string.how_to_play), "?", it) } },
                    { if (items.isNotEmpty()) TableMenu(items) },
                )
                // The menu is in the corner either way, and stays open as the phone is turned
                val order = if (isUpright) marks.indices.reversed() else marks.indices

                if (replay?.isOn == true) ReplaySign(isUpright) else order.forEach { key(it) { marks[it]() } }
            }
        }

        val peopleMark = remember {
            movableContentOf { isUpright: Boolean ->
                LocalChat.current?.let { ChatMark(it) }
                WatchersMark(audience, isUpright)
            }
        }

        Box(modifier.fillMaxSize().then(if (looms) Modifier.cutByRail(past) else Modifier)) {
            TurnRim(isLit = ui.turn == TurnSign.RIM)
            UnderMarks(ui.isCovered) {
                tables.firstOrNull { it.view.looming == null }?.let { table ->
                    Seen(table === ui) { OpenTable(table, onMove, it.beneath(rising), { isUpright -> if (hasMarks) MarkLine(isUpright, isEmpty = marksOver, { peopleMark(isUpright) }) { menuMark(isUpright) } }, order, onOrder, racks, onNotebook, seesWhole = rising.before != null, turns, { turns += it }) }
                }
                if (rising.before != null) RisingTower({ rising.part }, { rising.now?.run { copy(at = at - rising.corner) } }, Modifier.matchParentSize())
                tables.firstOrNull { it.view.looming != null && (it === ui || rising.isUpright) }?.let { table ->
                    Seen(table === ui) { LoomingTable(table, onMove, rising, it) }
                }
            }
            if (ui.isCovered) Box(Modifier.matchParentSize().pointerInput(Unit) {})
            if (marksOver) MarksOver({ peopleMark(false) }) { menuMark(false) }
        }
    }
}

/** The [tables] that the marks lie over. While it [isCovered] nothing of them is seen or read out, but all is still there, as what was half done. */
@Composable
private fun UnderMarks(isCovered: Boolean, tables: @Composable BoxScope.() -> Unit) =
    Box(Modifier.fillMaxSize().then(if (isCovered) Modifier.alpha(0f).clearAndSetSemantics {} else Modifier), content = tables)

/** One of the tables that are drawn, which is read out and on which things move only if it [isNow], rather than how it was. */
@Composable
private fun Seen(isNow: Boolean, table: @Composable (Modifier) -> Unit) {
    val flight = LocalFlight.current
    val still = remember { Flight(Drawn(), emptyList()) }

    CompositionLocalProvider(LocalFlight provides if (isNow) flight else still) { table(if (isNow) Modifier else Modifier.clearAndSetSemantics {}) }
}

/** What is [laid] on a table under a line of [marks], or on a phone on its side, which has no height to spare, [beside][isBeside] it. */
@Composable
private fun Marked(marks: @Composable (isUpright: Boolean) -> Unit, isBeside: Boolean, modifier: Modifier, laid: @Composable BoxWithConstraintsScope.() -> Unit) = if (isBeside) {
    Row(modifier, Arrangement.spacedBy(Gap)) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight(), content = laid)
        marks(true)
    }
} else {
    Column(modifier, Arrangement.spacedBy(Gap)) {
        marks(false)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), content = laid)
    }
}

/** The marks of the [people] here and of the [menu] in one line, down the side of a table if it [isUpright]. It keeps its room while it [isEmpty]. */
@Composable
private fun MarkLine(isUpright: Boolean, isEmpty: Boolean, people: @Composable () -> Unit, menu: @Composable () -> Unit) {
    // Over a row that scrolls, which reaches as far up
    val line = Modifier.zIndex(1f).reaching(Out)

    if (isUpright) {
        // Down the side there is room for each to be touched as largely as any button, however small it is drawn
        Column(line.padding(start = Gap).width(MarkSize), Arrangement.spacedBy(Touchable - MarkSize)) {
            if (isEmpty) return@Column

            menu()
            people()
        }
    } else {
        Row(line.fillMaxWidth().padding(bottom = Gap).height(MarkSize), Arrangement.spacedBy(Gap)) {
            if (isEmpty) return@Row

            people()
            Spacer(Modifier.weight(1f))
            menu()
        }
    }
}

/** The table itself, in strips from the far side of it to the near one, under its [marks], with its board after its player's [turns]. */
@Composable
private fun OpenTable(
    ui: TableUi,
    onMove: (Seat, Move) -> Unit,
    modifier: Modifier,
    marks: @Composable (isUpright: Boolean) -> Unit,
    order: HandOrder,
    onOrder: ((HandOrder) -> Unit)?,
    racks: Racks,
    onNotebook: (() -> Unit)?,
    seesWhole: Boolean,
    turns: List<String>,
    onTurn: (String) -> Unit,
) {
    val drawn = LocalFlight.current.drawn
    val plan = TablePlan(ui.view, ui.seats, order, racks, drawn.played, seesWhole, ui.handled, ui.isAhead, isTall = screenHeight() >= TallPhone, turns)
    var tried by remember { mutableStateOf<Tried?>(null) }
    val touches = rememberTouches(ui) { seat, move ->
        // Not what is picked once the move is answered, which may be the next already. One only set aside has yet to leave
        if (!ui.premoves.offers(move)) {
            drawn.played = move.pieces
            tried = Tried.of(move, ui.newest?.value)
        }
        onMove(seat, move)
    }
    val isTyping = ui.typesOnDevice && touches.offers.values.any { it.fill != null || ui.fieldFor(it) != null }
    val rack = plan.hand?.takeIf { it.isKept }
    val handling = plan.hand?.handling
    val closeup = remember { Closeup() }
    // One for either layout, so that what is drawn whole goes on as it was as the phone is turned
    val wholeBoards = remember { movableContentOf { wholes: Wholes, table: TableUi, touched: Touches, place: Modifier -> wholes.Draw(table, touched, place) } }

    fun arrange(positions: List<Int>) = rack?.run { racks[plan.near.seat] = positions.map { RackPlace(pile.pieces[it], it) } } ?: Unit

    fun handle(change: (Handling) -> Handling) = ui.onHandle(plan.near.seat, change)

    SideEffect { if (rack == null) racks.clear() else racks[plan.near.seat] = rack.onRack }

    @Composable
    fun Controls(seat: SeatUi, modifier: Modifier = Modifier, isBesideBoard: Boolean = false, reserve: Dp? = null, onSwing: ((String) -> Unit)? = null, mark: @Composable () -> Unit = {}) =
        ControlRow(seat, ui, touches.offers[seat.seat] ?: Offer(ui.view, emptyList()), { touches.onMove(seat.seat, it) }, { touches.onChoose(seat.seat, it) }, { touches.onKey(seat.seat, it) }, touches.pointing(seat.seat), hasFacts = ui.view.facts.any { !plan.isTight || seat.seat in it.seats } && plan.lanes.isEmpty(), isBesideBoard, modifier, reserve, onSwing, mark)

    @Composable
    fun FarSeats(strip: Strip, most: Int = Int.MAX_VALUE) {
        if (strip.groups.isEmpty()) return

        val groups = strip.groups
        val lines = minOf(ui.view.linesOver(strip, plan), most)
        // No wider than over the longest row, so that what is said over each is as large
        val share = groups.size / plan.farRows.last().groups.size.toFloat()
        val print = rememberEvenPrint()

        Row(horizontalArrangement = Arrangement.spacedBy(Gap * 2)) {
            for (group in groups) {
                val seat = checkNotNull(group.seat)

                if (seat.here) Controls(seat, Modifier.weight(1f).turned(group.turned)) else FarSeat(seat, ui, print, lines, share, plan.isCrowded, touches.pointing(seat.seat), Modifier.weight(1f))
            }
        }
    }

    /** The first row of them, unless it scrolls, which has their names in it. */
    @Composable
    fun FarthestSeats(most: Int = Int.MAX_VALUE) {
        if (!plan.scrolls) FarSeats(plan.farTable, most)
    }

    /** Its words to say and its hand share what height the cards above can spare while they are [least] high, if they are to be no lower. */
    @Composable
    fun NearSeat(width: Dp, tallest: Dp, isBesideBoard: Boolean = false, least: Dp? = null) {
        val hand = plan.hand
        val largest = hand?.let { min(TableCard * NEARER, max(tallest / it.look.aspect, HandCard)) } ?: 0.dp
        // As high as the hand or rack is at its largest, so that the words on each page stay put as it grows
        val reserve = least?.let { it + Gap * 2 + if (hand == null) 0.dp else if (hand.look.isAllFace) tallest else largest * hand.look.aspect }

        Controls(plan.near, isBesideBoard = isBesideBoard, reserve = reserve, onSwing = onTurn) {
            onNotebook?.let { NotebookMark(it) }
            if (rack?.isShuffled == true) {
                Mark(stringResource(R.string.table_shuffle), R.drawable.shuffle, { racks[plan.near.seat] = racks[plan.near.seat].shuffled() })
            }
            handling?.let { lies ->
                Mark(stringResource(if (lies.isClosed) R.string.table_open_fan else R.string.table_close_fan), if (lies.isClosed) R.drawable.ic_fan_open else R.drawable.ic_fan_closed, { handle { it.copy(isClosed = !it.isClosed) } })
            }
            if (plan.hand?.look?.isSorted == true && handling == null && !plan.hand.isShuffled && plan.hand.deck !in Print.sheets && onOrder != null) {
                val colors = plan.hand.look.sortedBy ?: CardColor.entries.map { it.ink }.takeIf { plan.hand.pile.pieces.any { it is ColorCard } }

                OrderMark(order.other, colors) { by ->
                    rack?.run { arrange(pile.pieces.indices.sortedWith(compareBy(by.comparator(ui.view.acesLow, ui.view.highToLow)) { pile.pieces[it] })) }
                    onOrder(by)
                }
            }
        }
        ui.watching?.let { Watching(it, ui, Margin) }
        plan.hand?.let {
            val aside = when {
                !plan.isBesideHand -> 0.dp
                it.look.isAllFace -> min(tallest / CARD_ASPECT + Gap, width * MOST_BESIDE_HAND)
                // What was played from the hand has its place once that is empty
                it.shown.isEmpty() && plan.playedBeside > 0 -> width
                else -> min(BesideHand * plan.playedBeside.coerceAtLeast(1), width * MOST_BESIDE_HAND)
            }
            val room = width - aside

            if (it.look.isAllFace) {
                // As high however many there are, for what is over them to stay where it is
                Row(if (plan.isBesideHand) Modifier.height(tallest) else Modifier, verticalAlignment = Alignment.CenterVertically) {
                    if (plan.isBesideHand) Band(plan.nearTable, touches.piles, name = 0.dp, TableCard * NEARER, Modifier.size(aside, tallest), Alignment.Center)
                    Rack(it, plan.near, touches.piles[it.pile.id], room, tallest)
                }
                return@let
            }

            // Those that overlap are as wide beside a board however many there are, for that to stay where it is
            val (smallest, apart) = if (it.isAllFace) HandCard to SIDE_BY_SIDE.endInclusive else (if (plan.isTight) largest else TableCard) to OVERLAP.start
            val card = if (it.isSpent && !plan.isTight) 1.dp else handCard(it.shown.size, room - HandMargin * 2, smallest, largest, apart)
            val lowers = it.pile.kind.isCard && !it.isAllFace && !it.isSpent

            // Likewise, those side by side have as much height however many there are, under a board that is to stay where it is
            Row(Modifier.heightIn(min = if (plan.board?.isSteady == true) largest * it.look.aspect else 0.dp).lowered(if (lowers) least?.plus(Gap) else null, card * (it.look.aspect - CORNER)), verticalAlignment = Alignment.Bottom) {
                if (plan.isBesideHand) {
                    Band(plan.nearTable, touches.piles, name = 0.dp, TableCard, Modifier.size(aside, card * it.look.aspect), Alignment.BottomCenter)
                }
                Hand(it, plan.near, touches.piles[it.pile.id], card, room, handling?.numbers?.let { numbers -> { position -> handle { lies -> numbers[position].let { lies.put(up = if (it in lies.up) lies.up - it else lies.up + it) } } } })
            }
        }
    }

    val next = plan.sets.firstOrNull { it.pieces.isEmpty() }?.id
    val cells = plan.board?.cells?.values.orEmpty()
    val others = ui.view.piles.filter { it !in plan.wholes && it.id != plan.hand?.pile?.id && (it.place !is PilePlace.Cell || touches.leave(it)) }
    val from = others.filter { pile -> touches.piles[pile.id].let { it is Touch.Pieces || (it as? Touch.Whole)?.lifts?.isNotEmpty() == true } }
    val goals = ui.view.piles.filter { touches.piles.takesPick(it.id) }
    val ground = TableGround(
        plan.hand,
        from,
        to = plan.sets + cells + goals + from,
        next,
        touches.piles,
        drawn,
        isCovered = closeup::stays,
        isScrolled = { it == drawn.scrolling || plan.scrolls && it.seat != null && it.seat != plan.near.seat },
    ) { positions, raised ->
        handling?.numbers?.let { numbers -> handle { it.put(positions.map(numbers::get), it.up + raised.map(numbers::get)) } } ?: arrange(positions)
    }

    handling?.numbers?.let { numbers ->
        val pick = touches.offers[plan.near.seat]?.pick?.takeIf { it.from == plan.hand?.pile?.id }

        LiftPicked(pick?.positions.orEmpty().mapTo(mutableSetOf(), numbers::get), ::handle)
    }

    BoxWithConstraints(modifier.typedAt(isTyping).fillMaxSize().lookingClosely(closeup, ui, plan, touches, drawn).dragging(drawn.drag, ground, touches.piles).followingStrays(drawn), Alignment.Center) {
        val isOnSide = isBeside(maxWidth, maxHeight)
        val name = with(LocalDensity.current.amongTheCards()) { MaterialTheme.typography.pileName.lineHeight.toDp() }
        // Kept while it is played, for nothing to change sides as what is laid out grows
        val seated = remember(maxWidth, maxHeight, name, plan.isBoardBeside, ui.view.board, plan.wholes.map { it.kind }) { if (isOnSide) null else seatsBeside(plan, DpSize(maxWidth - Margin * 2, min(maxHeight, TallestTable) - Margin - Gap), name, ui.here) }
        val beside = isOnSide || seated != null

        // Over the seats there is height for the marks, which leave what is beside them the width
        Marked(if (seated == null) marks else { _ -> }, beside, Modifier.sizeIn(maxWidth = if (beside) Dp.Infinity else WidestTable, maxHeight = TallestTable).fillMaxSize().padding(start = Margin, top = Margin, end = Margin, bottom = Gap)) {
            if (beside) {
                // A hand needs all the width that a board leaves it
                val side = seated ?: max(if (plan.isLaidOn) BesideTall else max(maxWidth * 2 / 5, Narrow), if (plan.board == null || plan.hand == null) 0.dp else maxWidth - Gap * 2 - plan.board.width(maxHeight))

                Row(horizontalArrangement = Arrangement.spacedBy(Gap * 2)) {
                    if (!plan.isBoardBeside) {
                        Column(Modifier.weight(1f), Arrangement.spacedBy(Gap)) {
                            AmongTheCards {
                                FarthestSeats()
                                Strips(plan, plan.stripsBeside, board = null, ui, touches, wholeBoards, Modifier.weight(1f)) { FarSeats(it) }
                            }
                        }
                    } else if (plan.board == null) {
                        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight(), Alignment.Center) { wholeBoards(Wholes(plan.wholes, maxWidth, maxHeight, ui.here), ui, touches, Modifier) }
                    } else {
                        BoardCells(plan.board.lyingIn(DpSize(this@Marked.maxWidth - Gap * 2 - side, this@Marked.maxHeight)), ui.seats, touches, ui.timer, Modifier.weight(1f).fillMaxHeight())
                    }
                    Column(Modifier.width(side), Arrangement.spacedBy(Gap)) {
                        if (seated != null) marks(false)
                        AmongTheCards {
                            if (!plan.isBoardBeside) {
                                Box(Modifier.weight(1f), Alignment.BottomCenter) {
                                    plan.nearOnTable?.let {
                                        Band(it, touches.piles, MaterialTheme.typography.pileName.height(), TableCard, Modifier, Alignment.BottomCenter)
                                    }
                                }
                            } else {
                                // All but the board, which needs all the height there is
                                FarthestSeats(most = if (plan.farTable.room(side) < Crowded) (Crowded / MaterialTheme.typography.smallPrint.height()).toInt() else 2)
                                Strips(plan, plan.strips, board = null, ui, touches, wholeBoards, Modifier.weight(1f), if (plan.board == null) emptyList() else plan.wholes, hasHeight = seated != null) { FarSeats(it) }
                            }
                        }
                        NearSeat(side, tallest = this@Marked.maxHeight / if (plan.board == null) 3f else 5 * min(LocalDensity.current.fontScale, 1.3f), isBesideBoard = plan.board != null, least = if (plan.isBoardBeside) null else plan.nearTableHeight(side))
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(Gap)) {
                    AmongTheCards(tallyAbove = ui.view.board == null) {
                        FarthestSeats()
                        Strips(plan, plan.strips, plan.board, ui, touches, wholeBoards, Modifier.weight(1f)) { FarSeats(it) }
                    }
                    val name = MaterialTheme.typography.pileName.height()
                    NearSeat(this@Marked.maxWidth, tallest = this@Marked.run { if (!plan.isTight || plan.board?.isLaid == true && !plan.hasOwnCards) maxHeight / 5 else if (plan.hand?.look?.isAllFace == true) maxHeight / 7 else min(maxHeight / 5, maxHeight - maxWidth - AroundBoard - plan.besideBoard(maxWidth, name)) }, least = leastStrips(plan, ui, this@Marked.maxWidth))
                }
            }
        }

        Flying(LocalFlight.current, ui.view)
        PieceCloseup(closeup, ui)
        HoldTip(ui, drawn, plan.hand)
        RefusalTip(tried, ui.newest, drawn)
    }
}

/** Says what a touch sorts the hand by, and shows what it is sorted by now. */
@Composable
private fun OrderMark(to: HandOrder, colors: List<Color>?, onOrder: (HandOrder) -> Unit) = when (to) {
    HandOrder.RANK -> Mark(stringResource(if (colors != null) R.string.table_by_number else R.string.table_by_rank), { onOrder(to) }) {
        if (colors != null) ColorsMark(Modifier.size(16.dp), colors) else SuitMark(Suit.SPADES, LocalContentColor.current, 14.dp)
    }
    HandOrder.SUIT -> Mark(stringResource(if (colors != null) R.string.table_by_color else R.string.table_by_suit), { onOrder(to) }) { Text("2·3", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelSmall) }
}

/** The height that what is drawn whole has over a board, however little there is. */
private val LeastWhole = 64.dp

/** The width of a piece below which there is no telling what it is. */
private val Smallest = 12.dp

/** How much of the table's width a board does well with, where the seats beside it could use the height. */
private const val AMPLE = 0.9f

/**
 * How many lines what is said of a seat has over [strip]: the more seats there are, the less width each has. A printed board needs the room, and
 * cards that are all picture, or that pieces lie by, need all of it, but for what two facts of each in a narrow row take to be read.
 */
private fun TableView.linesOver(strip: Strip, plan: TablePlan) = when {
    plan.scrolls && plan.isWordy -> 2
    facts.isEmpty() || deck in Print.sheets || plan.isAllDrawn || plan.hasOwnCards -> 1
    plan.scrolls -> 2
    board != null -> if (plan.farRows.size > 1) 1 else 2
    else -> strip.groups.size / 2 + 1
}

/** How a seat's name, what is said of it or of the table, and a pile's name are written. */
internal val Typography.seatName get() = titleMedium.copy(lineHeight = 20.sp)
internal val Typography.smallPrint get() = seatName
internal val Typography.pileName get() = labelMedium

/** What a seat can do, of which two lines fit under its name without moving the table. */
internal val Typography.hint get() = labelLarge.copy(lineHeight = 18.sp)

/** Of one line. */
@Composable
internal fun TextStyle.height(): Dp = with(LocalDensity.current) { lineHeight.toDp() }

// A board and a hand have no height to spare for a line that is never used
private fun TableView.hasFactsAmid(plan: TablePlan) = facts.any { it.seats.isEmpty() || !plan.isTight && !plan.isFine }

/** The height of what is said among [strips], drawn at [density]: what is said in the middle, and of each row of seats across the table but the first, and the gaps between them. */
@Composable
private fun said(plan: TablePlan, strips: List<Strip>, ui: TableUi, density: Density): Dp = with(density) {
    val type = MaterialTheme.typography
    val seated = plan.rowsAmid.fold(0.dp) { sum, strip -> sum + saidOver(strip, plan, ui, density) + if (plan.scrolls) 0.dp else Gap }

    saidInMiddle(plan, ui, density) + Gap * strips.size + seated
}

/** The height of what is said of each seat over [strip], with the gap under it in a row that scrolls. */
@Composable
private fun saidOver(strip: Strip, plan: TablePlan, ui: TableUi, density: Density): Dp = with(density) {
    val type = MaterialTheme.typography

    type.seatName.lineHeight.toDp() + type.smallPrint.lineHeight.toDp() * ui.view.linesOver(strip, plan) + if (plan.scrolls) Gap else 0.dp
}

/** The height of what the game says, the facts and what is aside, with the gaps between them. */
@Composable
private fun saidInMiddle(plan: TablePlan, ui: TableUi, density: Density): Dp = with(density) {
    val type = MaterialTheme.typography
    val lines = plan.aside.size + if (ui.view.hasFactsAmid(plan)) 1 else 0
    // A list scrolls, so it can spare a second line, which would else come from what is said of the seats
    val noticed = if (plan.wholes.hasList) 2 else 1

    type.titleMedium.lineHeight.toDp() * noticed + (type.smallPrint.lineHeight.toDp() + Gap) * lines
}

/** The height of the cards on the table before the near seat, beside the rest of the table, where they keep their size. */
@Composable
private fun TablePlan.nearTableHeight(width: Dp): Dp = with(LocalDensity.current.amongTheCards()) { height(width, MaterialTheme.typography.pileName.lineHeight.toDp(), TableCard, listOfNotNull(nearOnTable)) }

/**
 * The least height that the strips take, among the cards, with cards in the middle [LeastMiddle] wide, or null where they hold what takes
 * all the height they have, as a board or a score sheet does, which leaves none for words to say or for the hand to give.
 */
@Composable
private fun leastStrips(plan: TablePlan, ui: TableUi, width: Dp): Dp? {
    if (plan.board != null || ui.view.sheet != null || plan.wholes.isNotEmpty() || plan.lanes.isNotEmpty() || plan.sets.isNotEmpty()) return null

    val density = LocalDensity.current.amongTheCards()

    return said(plan, plan.strips, ui, density) + plan.height(width, with(density) { MaterialTheme.typography.pileName.lineHeight.toDp() }, LeastMiddle)
}

/** The cards in [strips], and any [board] or [whole] piles amid them, with what is said of them, and the [seats] of every row across the table but the first. Each strip has the height its cards need, and what is over is shared out. Over a map, the near seat's card stands beside what lies in the middle. */
@Composable
private fun Strips(plan: TablePlan, all: List<Strip>, board: Board?, ui: TableUi, touches: Touches, boards: @Composable (Wholes, TableUi, Touches, Modifier) -> Unit, modifier: Modifier, whole: List<PileView> = plan.wholes, hasHeight: Boolean = false, seats: @Composable (Strip) -> Unit) {
    val type = MaterialTheme.typography
    val name = type.pileName.height()
    val hasFacts = ui.view.hasFactsAmid(plan)
    // Beside a map on a phone on its side, there is height enough for it to lie
    val standing = plan.standing.takeIf { board != null }
    val strips = if (standing == null) all else all - plan.nearTable
    val said = said(plan, strips, ui, LocalDensity.current)

    BoxWithConstraints(modifier) {
        val room = maxHeight - said - Gap - plan.besideShared
        val sheet = ui.view.sheet?.let { it.height(plan.seats.size, maxWidth, room) + Gap } ?: 0.dp
        // A board leaves what is drawn whole beside it enough to make out, and that takes no more than the board leaves
        val beside = board?.let { plan.besideBoard(maxWidth, name, spare = room - it.height(maxWidth * AMPLE, Dp.Infinity), strips) } ?: 0.dp
        val boarded = board?.let { it.height(maxWidth, room - beside - if (whole.isEmpty()) 0.dp else LeastWhole) + Gap } ?: 0.dp
        val wholes = Wholes(whole, maxWidth, room - boarded - beside, ui.here)
        val lanes = if (plan.lanes.isEmpty()) null else plan.lanes.fit(maxWidth, room)
        val sets = if (plan.sets.isEmpty()) 0.dp else room - BesideSets
        val middle = plan.middleCard(maxWidth, maxHeight - said - sheet - wholes.height - boarded - (lanes?.run { height + Gap } ?: 0.dp) - sets, name, strips)
        // The height of the middle, which the standing card is beside
        val amid = strips.filter { it == plan.shared || it == plan.nearMiddle }.let { plan.height(maxWidth, name, middle, it) + Gap * it.size } + saidInMiddle(plan, ui, LocalDensity.current)
        val (ours, theirs) = ui.view.scores.partition { plan.near.seat in it.side }

        Column(Modifier.fillMaxSize(), Arrangement.spacedBy(Gap, Alignment.CenterVertically)) {
            @Composable
            fun Across(strip: Strip, alignment: Alignment, ours: List<SideScore> = emptyList(), theirs: List<SideScore> = emptyList()) {
                // Beside a board there may be no room for any but cards, which are in play
                if (strip in strips && (plan.board == null || strip.hasCards || middle >= Smallest)) {
                    Row(Modifier.weight(strip.height(this@BoxWithConstraints.maxWidth, name, middle).value), verticalAlignment = Alignment.CenterVertically) {
                        ours.forEach { ScoreCards(it, ours = true, name) }
                        Band(strip, touches.piles, name, middle, Modifier.weight(1f).fillMaxHeight(), alignment)
                        theirs.forEach { ScoreCards(it, ours = false, name) }
                    }
                }
            }

            ui.view.sheet?.let { ScoreSheet(it, plan.seats, Modifier.height(sheet - Gap), touches, lookedAt = ui.lookedAt?.seat) }
            lanes?.let { Lanes(it, ui.view, touches.piles) }
            if (plan.scrolls) {
                val words = saidOver(plan.farTable, plan, ui, LocalDensity.current)
                val high = words + plan.farTable.height(this@BoxWithConstraints.maxWidth, name, middle)
                val print = rememberEvenPrint()

                SeatRow(plan.farTable, ui.lookedAt, touches.piles, name, middle, words, Margin, Modifier.weight(high.value)) {
                    FarSeat(it, ui, print, ui.view.linesOver(plan.farTable, plan), share = 1f, plan.isCrowded, touches.pointing(it.seat), Modifier.fillMaxWidth())
                }
            } else {
                Across(plan.farTable, Alignment.TopCenter)
                plan.farRows.drop(1).forEach {
                    seats(it)
                    Across(it, Alignment.TopCenter)
                }
            }
            if (plan.sets.isNotEmpty()) {
                Sets(plan.sets, touches.piles, Modifier.fillMaxWidth().height(sets - Gap))
            }
            plan.farMiddle.forEach { Across(it, Alignment.BottomCenter) }
            if (whole.isNotEmpty()) boards(wholes, ui, touches, Modifier.align(Alignment.CenterHorizontally))
            board?.let { BoardCells(it, ui.seats, touches, ui.timer, Modifier.fillMaxWidth().height(boarded - Gap)) }

            @Composable
            fun Middle() {
                Across(plan.shared, Alignment.Center, ours, theirs)
                if (ui.apart) {
                    Text(stringResource(R.string.table_apart), Modifier.fillMaxWidth(), MaterialTheme.colorScheme.onSurfaceVariant, style = type.titleMedium, textAlign = TextAlign.Center)
                } else {
                    Words(ui.view.notice, ui.seats, lines = if (hasHeight) 2 else if (ui.view.board != null || standing != null) 1 else null, ui.onNotice, Modifier.alpha(if (plan.board == null || LocalFlight.current.run { isSeen || !isNews(ui.view.notice) }) 1f else 0f))
                }
                if (hasFacts) {
                    SmallPrint(ui.view.factsOf(seat = null), Modifier.fillMaxWidth())
                }
                plan.aside.forEach { Aside(it) }
                Across(plan.nearMiddle, Alignment.TopCenter)
            }

            if (standing == null) {
                Middle()
            } else {
                Row(Modifier.weight(amid.value), Arrangement.spacedBy(Gap)) {
                    Band(standing, touches.piles, name, TableCard, Modifier.width(standing.width).fillMaxHeight(), Alignment.Center)
                    Column(Modifier.weight(1f), Arrangement.spacedBy(Gap, Alignment.CenterVertically)) { Middle() }
                }
            }
            Across(plan.nearAbreast ?: plan.nearTable, Alignment.BottomCenter)
        }
    }
}

/**
 * Words that share the table with the cards. A table is read by its cards, which are as large as there is room for, so
 * a player's font scale enlarges these only so far.
 */
@Composable
fun AmongTheCards(tallyAbove: Boolean = false, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDensity provides LocalDensity.current.amongTheCards(), LocalTallyAbove provides tallyAbove, content = content)
}

/** As text among the cards is drawn, following the font scale only so far. */
internal fun Density.amongTheCards() = Density(density, min(fontScale, 1.3f))

/** What the game has to say, in room kept for it, so that nothing shifts as it comes and goes. What is cheered is as large as it can be on one line, and what has room for only so many [lines] shrinks to fit on them. */
@Composable
private fun Words(notice: Notice?, seats: List<SeatUi>, lines: Int?, onTouch: (() -> Unit)?, modifier: Modifier) {
    val words = notice?.about(seats.firstOrNull { it.seat == notice.seat }?.name, LocalWording.current).orEmpty()
    val style = MaterialTheme.typography.titleMedium
    val cheered = notice?.sound == Sound.CHEER
    var end by remember { mutableStateOf(Offset.Zero) }
    val isAlone = onTouch != null && words.isEmpty()
    val told = stringResource(R.string.table_told)
    // Unbounded, or a part of a pixel too little for a line would have it at its smallest
    val room = if (lines != null) Modifier.height(style.height() * lines).wrapContentHeight(unbounded = true) else Modifier
    val opens = if (onTouch == null) Modifier else Modifier.clickable(onClickLabel = told, onClick = onTouch).trailed(painterResource(R.drawable.ic_history), isAlone) { end }

    SizedText(
        words,
        modifier.fillMaxWidth().then(opens).then(room).semantics { if (isAlone) contentDescription = told else liveRegion = LiveRegionMode.Polite }.then(if (cheered) Modifier.bumped(words) else Modifier),
        color = if (cheered) LocalTableColors.current.playable else Color.Unspecified,
        style = style,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        maxLines = if (cheered) 1 else lines ?: Int.MAX_VALUE,
        autoSize = if (cheered || lines != null) TextAutoSize.StepBased(style.fontSize * 0.45f, if (cheered) style.lineHeight * 0.85f else style.fontSize) else null,
        onTextLayout = { end = it.end() },
    )
}

/** Where the last word ends, halfway up its line. */
internal fun TextLayoutResult.end() = Offset(getLineRight(lineCount - 1), (getLineTop(lineCount - 1) + getLineBottom(lineCount - 1)) / 2)

private val TrailGap = 3.dp
private val TrailSize = 14.dp

/** What an icon needs beside words it is not to reach past. */
internal val TrailRoom = TrailGap + TrailSize

/** With [icon] right after the last word of what it says, at whose [end] it takes no room: beside words as wide as the table, it is in the margin. With no words, it [isAlone]. */
@Composable
internal fun Modifier.trailed(icon: Painter, isAlone: Boolean = false, end: () -> Offset): Modifier {
    val tint = ColorFilter.tint(MaterialTheme.colorScheme.onSurfaceVariant)

    return drawBehind {
        val side = (if (isAlone) 18.dp else TrailSize).toPx()

        translate(end().x + if (isAlone) -side / 2 else TrailGap.toPx(), end().y - side / 2) { with(icon) { draw(Size(side, side), colorFilter = tint) } }
    }
}

/** A count of cards that have left play, whose line is kept before there are any. */
@Composable
private fun Aside(pile: PileView) {
    SmallPrint(if (pile.pieces.isEmpty()) emptyList() else listOf(stringResource(R.string.table_aside, pile.label, pile.pieces.size)), Modifier.fillMaxWidth().testTag(pileTag(pile.id)))
}

private val suits = Regex("[${Suit.entries.joinToString("") { "${it.symbol}" }}]")

/** With its suits as plain type: a phone's own emoji for the black ones hardly shows on the felt. */
fun String.withPlainSuits(): String = replace(suits, "$0\uFE0E")

/** A notice as it is said in [wording]: of the player called [name], when it is about one. */
fun Notice.about(name: String?, wording: Wording): String = listOfNotNull(name, wording.of(text).withPlainSuits()).joinToString(" ")
