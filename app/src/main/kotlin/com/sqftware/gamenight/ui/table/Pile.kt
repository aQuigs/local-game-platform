package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.round
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Block
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Handling
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.inHand
import com.sqftware.gamenight.table.Prop
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.isToRead
import com.sqftware.gamenight.ui.pieces.around
import com.sqftware.gamenight.ui.pieces.ChipStacks
import com.sqftware.gamenight.ui.pieces.LocalDeck
import com.sqftware.gamenight.ui.pieces.CARD_CORNER
import com.sqftware.gamenight.ui.pieces.OutlinedLine
import com.sqftware.gamenight.ui.pieces.TokenFace
import com.sqftware.gamenight.ui.pieces.look
import com.sqftware.gamenight.ui.pieces.outline
import com.sqftware.gamenight.ui.theme.LocalTableColors

/** How far a picked card stands out of its pile. */
internal val Lift = 10.dp

/** How far a piece so wide is lifted: no more than a part of itself, for a small one on a board to stay clear of what is above it. */
internal fun liftOf(width: Dp) = minOf(Lift, width * 0.2f)

/** The ring around what can be touched, drawn twice as heavy around a card that is picked. */
internal val Ring = 2.dp

/** How much smaller a card is drawn that lies sideways, for its place to be as wide as it was with little of it over those beside it. */
private const val SIDEWAYS = 0.8f

/** How much is seen of what is told of a card to look past. */
private const val FADED_TAG = 0.5f

/** How much is seen in a hand of a piece that is tried on the board. */
private const val TRIED = 0.3f

/** Where a tally is on a card with words to read under its picture, and how large the card is that it is sized for, in the heights of that one. */
private val AmidPicture = BiasAlignment(0f, -0.2f)
private const val AMID_PICTURE = 0.36f

/** Of the counters on a card, and what is written on them. */
private val CounterGold = Color(0xFFF2C230)
private val CounterInk = Color(0xFF2B1D00)

fun pileTag(id: PileId) = "pile:${id.name}:${id.seat?.index ?: "table"}"

fun pieceTag(id: PileId, position: Int) = "piece:${id.name}:${id.seat?.index ?: "table"}:$position"

fun tagTag(id: PileId, position: Int) = "tag:${pieceTag(id, position)}"

/** What a squared-up [pile] shows: its top piece, over the one that was until that lands. */
internal fun Flight.topOf(pile: PileView): List<Int> {
    val landed = if (isUnderWay) pile.pieces.indices.lastOrNull { !isArriving(PiecePlace(pile.id, it)) } else null

    return listOfNotNull(landed, pile.pieces.indices.lastOrNull()).distinct()
}

/** A pile in its place, with any that lie over it or around it, in so much [height], and the name of one that is squared up, of which so much is [showing]. */
@Composable
fun SpotPiles(spot: Spot, owner: SeatUi?, touches: Map<PileId, Touch>, card: Dp, height: Dp, step: Dp, showing: Dp) {
    if (spot.vacant && spot.pile.id !in touches) {
        // Still there to be read out, which takes a size
        Box(Modifier.size(1.dp).pile(spot.pile, owner, touch = null, card))
        return
    }

    val width = spot.width(card, step)
    val flight = LocalFlight.current

    @Composable
    fun Row(pile: PileView, positions: List<Int>, modifier: Modifier) {
        val places = pile.places
        val spots = spot.spots.takeIf { pile == spot.pile }
        val size = DpSize(width, card * spot.high)
        val piece = spots?.let { width * it.space } ?: card

        fun Density.at(index: Int) = when {
            spots != null -> spots.at(places[index]).let { (across, down) -> Offset((size.width * across - piece / 2).toPx(), (size.height * down - piece / 2).toPx()) }
            spot.loose -> spot.inHandful(index) * card.toPx()
            spot.held -> Offset(spreadOf(spot, card, width).x(places[index], scroll = 0f), 0f)
            spot.stacked || spot.heaped -> Offset.Zero
            spot.rows > 1 -> spot.inRows(index).let { Offset((step * it.x).toPx(), (card * (spot.head + spot.rowStep * it.y)).toPx()) }
            else -> Offset((step * places[index]).toPx(), (card * spot.head).toPx())
        }

        // Several dice, or two large ones, leave a tally no room at their side
        val tallyAbove = card > TableCard || LocalTallyAbove.current

        PilePieces(pile, positions, owner, touches[pile.id], piece, modifier.size(size), countedIn = if (spot.loose) width else showing.takeIf { spot.stacked && spot.look.isCounted }, tallyAbove, turn = { spot.turn }, handling = spot.handling.takeIf { pile == spot.pile }, shows = spot.shows, at = { at(it) }) {
            if (spots != null) pile.on?.let {
                // Clipped once it is turned, or that would be to where it lay
                val turned = if (spot.isUpright) Modifier.requiredSize(size.height, size.width).rotate(-90f) else Modifier

                TokenFace(it, Modifier.size(size).then(turned).clip(RoundedCornerShape(card * CARD_CORNER)), speaks = false)
            }
            if (spot.head > 0 && pile == spot.pile) {
                if (spot.headingRoom > 0) Heading(pile.heading, card, Modifier.size(width, card * spot.headingRoom))
                if (spot.head > spot.headingRoom) NumberedPlaces(pile, card, step, card * spot.headingRoom, card * spot.head)
            }
        }
    }

    @Composable
    fun Own(modifier: Modifier = Modifier) = Row(spot.pile, if (spot.stacked) flight.topOf(spot.pile) else spot.shown, modifier.slot(spot.pile, card))

    if (spot.chains.isNotEmpty()) {
        Chains(spot, owner, touches, card) { Own(it) }
        return
    }

    if (spot.around.isNotEmpty()) {
        Box(Modifier.size(card * spot.widthInCards, card * spot.heightInCards), Alignment.Center) {
            Own()
            for (spoke in spot.around) {
                // As long as it is, whatever room there would be for it unturned
                val column = Modifier.absoluteOffset(card * spoke.middle.x, card * spoke.middle.y).rotate(spoke.turn).requiredSize(card, card * spoke.length).slot(spoke.pile, card)

                PilePieces(spoke.pile, spoke.pile.pieces.indices.toList(), owner, touches[spoke.pile.id], card, column, countedIn = null, at = { Offset(0f, (card * spoke.start(it)).toPx()) })
            }
        }
        return
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(max(width, card * spot.widthInCards), height), if (spot.over == null) Alignment.Center else Alignment.TopStart) {
            if (spot.held) {
                Hand(spot, owner, touches[spot.pile.id], card, width)
            } else {
                Own()
            }

            spot.over?.let { over ->
                // With no cards of its own it must not lie in the way of those under it
                val clear = over.pieces.isEmpty() && over.id !in touches

                Row(over, over.pieces.indices.toList(), Modifier.padding(top = card * if (clear) spot.look.aspect else spot.peek))
            }
        }

        if (spot.named) {
            // On a heap there is no telling where a count would be clear of its cards
            val count = spot.pile.pieces.size.takeIf { spot.heaped && it > 1 }

            Text(listOfNotNull(spot.pile.label, count).joinToString(" "), Modifier.wrapContentSize(unbounded = true).readOutWithItsPile(), style = MaterialTheme.typography.pileName, softWrap = false)
        }
    }
}

/** The chains that go out from a pile, and [middle], which draws the pile itself. */
@Composable
private fun Chains(spot: Spot, owner: SeatUi?, touches: Map<PileId, Touch>, card: Dp, middle: @Composable (Modifier) -> Unit) {
    val corner = Offset(0.5f, spot.look.aspect / 2)

    // In any language, or the halves that touch would not be those that match
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(Modifier.size(card * spot.widthInCards, card * spot.heightInCards)) {
            fun at(middle: Offset) = (middle - spot.bounds.topLeft - corner).let { Modifier.offset(card * it.x, card * it.y) }

            middle(at(Offset.Zero))
            for (chain in spot.chains) {
                val touch = touches[chain.pile.id]

                if (chain.pile.pieces.isEmpty()) {
                    val place = at(chain.first.middle).rotate(chain.first.turn).size(card, card * spot.look.aspect)

                    Box((if (touch == null) place else place.slot(chain.pile, card)).pile(chain.pile, owner, touch, card))
                } else {
                    PilePieces(chain.pile, chain.pile.pieces.indices.toList(), owner, touch, card, Modifier.matchParentSize(), countedIn = null, turn = { chain.laid[it].turn }, at = {
                        (chain.laid[it].middle - spot.bounds.topLeft - corner) * card.toPx()
                    })
                }
            }
        }
    }
}

/** The outline of a piece, where there is none but a pile has its place. */
@Composable
internal fun Modifier.slot(pile: PileView, card: Dp): Modifier =
    if (pile.pieces.isEmpty() && pile.spaces.isEmpty() && (pile.label.isNotEmpty() || pile.layout == PileLayout.CHAIN)) emptyPlace(pile, card) else this

/** The outline of a place for a card so wide of [pile]. */
@Composable
internal fun Modifier.emptyPlace(pile: PileView, card: Dp, wide: Dp = 1.dp): Modifier = border(wide, LocalTableColors.current.slot, RoundedCornerShape(card * pile.kind.look.corner))

/**
 * A pile's cards at these [positions] in it, the first of them lying [at] 0 with its [turn], and so on, over what is printed [under] them. Those of a
 * hand that is handled go to where its [handling] has them, and a touch that does nothing else with one here is to [onLift] it. So much of each
 * [shows] over the row under it, in card widths.
 */
@Composable
fun PilePieces(pile: PileView, positions: List<Int>, owner: SeatUi?, touch: Touch?, card: Dp, modifier: Modifier, countedIn: Dp?, tallyAbove: Boolean = false, turn: (Int) -> Float = { 0f }, handling: Handling? = null, onLift: ((position: Int) -> Unit)? = null, shows: Float = pile.kind.look.aspect, at: Density.(Int) -> Offset, under: @Composable () -> Unit = {}) {
    Box(modifier.pile(pile, owner, touch, card)) {
        under()
        if (handling != null) HandledPieces(pile, handling, touch, card, onLift, at) else positions.forEachIndexed { index, position ->
            // As large as ever, even where there is only room for it turned
            PilePiece(pile, position, if (pile.layout == PileLayout.LOOSE) card * LOOSE_WIDTH else card, touch, Modifier.offset { at(index).round() }.wrapContentSize(Alignment.TopStart, unbounded = turn(index) != 0f).rotate(turn(index)), shows)
            pile.counts.getOrNull(position)?.let { count ->
                val over = Modifier.offset { at(index).round() }

                when {
                    // A card or a tile with a picture is there to be read, so its count keeps to a corner
                    pile.place is PilePlace.Cell && (pile.kind.isCard || pile.kind.look.isMeshed) -> Counters(count, card, over)
                    pile.place is PilePlace.Cell -> CountOver(count, card, over.size(card, card * pile.kind.look.aspect))
                    count == 1 -> Unit
                    // It would hide so small a piece, which then says nothing of what there are so many of, and at its head what is in the corner of the next
                    card < SMALLEST_COUNTED -> Count(count, over.zIndex(1f).offset(card * 0.6f, Gap / 2).height(card * pile.kind.look.aspect), Alignment.BottomStart, isSmall = true)
                    // Over the next piece, where there is little room between them
                    else -> Count(count, over.zIndex(1f).offset(Gap, -Gap).width(card))
                }
            }
            pile.counters[position]?.let {
                val over = Modifier.offset { at(index).round() }

                if (pile.kind == PieceKind.TOKEN) CountOver(it, max(card, SMALLEST_COUNTED * 0.7f), over.requiredSize(card)) else Counters(it, card, over)
            }
        }

        when {
            countedIn == null -> Unit
            pile.pieces.lastOrNull() is Die -> CountBeside(pile.pieces.size, Modifier.align(Alignment.CenterStart))
            // Clear of what lies in a hollow
            pile.pieces.size > 1 -> Count(pile.pieces.size, (if (pile.isHollow) Modifier.offset(Gap, -Gap) else Modifier).width(countedIn).readOutWithItsPile())
        }

        // What is seen to come from somewhere says what it comes to only once it is there
        val tally = pile.tally.takeIf { pile.sources.isEmpty() || LocalFlight.current.isSettled(PiecePlace(pile.id, pile.pieces.lastIndex)) }.orEmpty()
        if (pile.pieces.lastOrNull() is ScannedCard) FootTally(tally, card * pile.kind.look.aspect * AMID_PICTURE, Modifier.align(AmidPicture)) else if (pile.kind == PieceKind.CARD) FootTally(tally, card, Modifier.align(Alignment.BottomCenter)) else Tally(tally, tallyAbove)
        if (pile.isToBetOn) {
            Bets(pile, card, Modifier.matchParentSize())
        } else if (!pile.isForChips) {
            Stake(pile, owner, card, Modifier.align(Alignment.BottomStart))
        } else if (pile.chips.isNotEmpty()) {
            ChipStacks(pile.chips, card * CHIP, card, Modifier.align(Alignment.Center).testTag(chipsTag(pile.id)))
        }
    }
}

/** What a pile is to a touch and to a screen reader, which is told whose it is, since every seat has one of the same name. */
@Composable
fun Modifier.pile(pile: PileView, owner: SeatUi?, touch: Touch?, card: Dp): Modifier {
    // A pile whose game gives it no name is only counted
    val holds = (listOf(pluralStringResource(pile.kind.look.described, pile.pieces.size, pile.label, pile.pieces.size)) + pile.bets).joinToString().removePrefix(", ")
    val described = if (owner == null) holds else stringResource(R.string.pile_owned, owner.name, holds)

    val drawn = testTag(pileTag(pile.id)).drawnAs(pile.id)
    if (pile.isAmongOthers) return drawn

    val isOpen = LocalReading.current.pile == pile.id

    val aimedAt = if (LocalPremoves.current.aims(pile.id)) stringResource(R.string.premove_goes_here) else null

    return drawn
        // Read out as one thing, with the faces it shows, unless its cards are to be picked one by one
        .semantics(mergeDescendants = touch !is Touch.Pieces) {
            contentDescription = described
            aimedAt?.let { stateDescription = it }
        }
        // Even where nothing around a pile shows that it can be touched: this one is unlike the others
        .then(if (aimedAt != null && pile.ringedCard == null) Modifier.ringed(pile, card, Ahead, bold = true) else Modifier)
        // A touch closes one that is open, whatever it would do to it where it lies
        .then(if (touch is Touch.Whole && !isOpen) Modifier.touched(touch, pile, card) else Modifier.read(pile, isOpen))
}

@Composable
internal fun Modifier.touched(whole: Touch.Whole, pile: PileView, card: Dp): Modifier {
    val picked = stringResource(R.string.piece_picked)

    // A heap can be touched wherever its cards may lie, though it counts as no larger than one
    val touching = if (pile.ringedCard != null) {
        Modifier
            .requiredSize(card * HeapSize.width, card * HeapSize.height)
            .clickable(interactionSource = null, indication = null, onClick = whole.onTouch)
            .wrapContentSize()
            .size(card, card * pile.kind.look.aspect)
    } else {
        // Not for what it lies over, and what is touched as it is printed is so by its board
        if (pile.isOutlined) Modifier.semantics { onClick { whole.onTouch().let { true } } } else (pile.cut?.takeIf { pile.place is PilePlace.Cell }?.let { Modifier.clip(it) } ?: Modifier).clickable(onClick = whole.onTouch)
    }

    return offset(y = if (whole.lifted && !pile.kind.look.isFilling) -liftOf(card) else 0.dp)
        .then(if (pile.isLoose) Modifier.dotted() else if (pile.isWashed) Modifier.washed() else if (pile.ringedCard == null && !pile.isUnringed(whole)) Modifier.ringed(whole, pile, card) else Modifier)
        .semantics { if (whole.lifted) stateDescription = picked }
        .then(touching)
}

@Composable
private fun Modifier.ringed(whole: Touch.Whole, pile: PileView, card: Dp): Modifier = if (whole.isRinged) ringed(pile, card, touchable, whole.lifted) else this

/** Around all of [pile], or the card that stands for it: [bold] around one that is lifted, and in [Ahead] around where a move set aside goes. */
private fun Modifier.ringed(pile: PileView, card: Dp, color: Color, bold: Boolean): Modifier {
    if (pile.kind.look.isMarker) return background(color.copy(alpha = 0.32f)).ringed(Ring * 1.5f, color, corner = 0.dp, inset = Ring * 0.75f)

    val cell = pile.place as? PilePlace.Cell
    val inset = when {
        cell?.isTriangle == true -> Ring * 2
        cell != null && pile.layout == PileLayout.STACK && !pile.isFilled -> cell.beside(card, pile.kind.look)
        else -> 0.dp
    }
    // A hollow is as round as can be, and with pieces that lie on a card it is that which is touched
    val corner = if (pile.isHollow) 3f else if (pile.on != null) CARD_CORNER else pile.kind.look.corner

    return ringed(if (bold || pile.isFilled) Ring * 2 else Ring, color, card * corner, inset, pile.outline)
}

/** Whether its piece fills all of its square, and what is done to that has to leave those beside it in sight. */
private val PileView.isFilled get() = (place as? PilePlace.Cell)?.run { shade == Shade.FIELD || shade == Shade.BARE && columns * rows == 1 && kind.isCard } == true && pieces.isNotEmpty()

/** Plain to see on any floor. */
private val Wash = Color(0xF2FFB300)
private val WashEdge = Color(0xFF4A2A00)

private fun Modifier.washed() = background(Wash).border(1.5.dp, WashEdge)

private fun Modifier.dotted() = drawBehind { drawCircle(Color.White, size.width * 0.12f, alpha = 0.35f) }

/** What a piece of it is cut to, as its look has it, where it lies. */
private val PileView.pieceCut: Shape? get() = if ((place as? PilePlace.Cell)?.shade == Shade.BETWEEN_DOTS) Diamond else kind.look.cut(isTurned = (place as? PilePlace.Cell)?.shade == Shade.TRIANGLE_DOWN)

/** Likewise for all of it, which for a stack goes on up to its top piece. */
internal val PileView.cut: Shape? get() {
    val raised = if (layout == PileLayout.STACK) kind.look.rise * (pieces.size - 1) else 0f

    return pieceCut?.let { if (raised > 0) it.raised(raised) else it }
}

/** From where it is to so many of its widths further up. */
private fun Shape.raised(by: Float) = GenericShape { size, direction ->
    val foot = Path().apply { addOutline(createOutline(size, direction, Density(1f))) }

    op(foot, Path().apply { addPath(foot, Offset(0f, -size.width * by)) }, PathOperation.Union)
}

/** What a ring goes around. */
private val PileView.outline: Shape? get() = when (val piece = pieces.singleOrNull()) {
    is Panel -> piece.make.look.outline
    is Prop -> piece.outline
    else -> null
} ?: cut

/** The card that is ringed for the whole of its pile. A heap lies every which way and a chain turns back, and no ring goes around it. */
private val PileView.ringedCard: Int? get() = pieces.indices.lastOrNull().takeIf { isThrown || isAmongOthers }

/** Whether nothing around it shows that it can be touched: the front of an upright board does, in a tray, along a printed edge, on a board of lines, in an empty hole of a grid or among cards to choose from, but where a picked one goes, so can all the others, a felt says where one can bet, a peg in its hole is only taken back, and a space is lit as it is printed. */
private fun PileView.isUnringed(whole: Touch.Whole) = isToBetOn || isLit || (place as? PilePlace.Cell)?.run { isUpright || shade.plastic != null || shade.print != null || shade == Shade.PRINTED || shade == Shade.CHOICE && !whole.takesPick || shade == Shade.CROSSING || shade == Shade.BETWEEN_DOTS || shade == Shade.GRID && pieces.isEmpty() || shade == Shade.PEGHOLE && pieces.isNotEmpty() } == true

private val PileView.isOutlined get() = (place as? PilePlace.Cell)?.shade == Shade.OUTLINED

/** Whether its space lights up as it is printed, in place of a ring. */
internal val PileView.isLit get() = isOutlined && !kind.look.isInSquare

/** Whether all of it shows that it can be touched: a ring would fill so small a space. */
private val PileView.isWashed get() = (place as? PilePlace.Cell)?.run { shade == Shade.BARE && columns * rows == 1 } == true && !kind.isCard

/** Whether pieces from a hand are laid in it with no board under them, where they can go nearly anywhere and only a hint of that leaves them in sight. */
private val PileView.isLoose get() = isWashed && kind.look.rack != null

/** Whether there may be pieces of other piles between its own, so that each of those is touched and read out for the whole of it. */
internal val PileView.isAmongOthers get() = isChained && pieces.isNotEmpty()

/** A piece of this pile, whose cards may not be of the table's deck. */
@Composable
internal fun PileView.Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) =
    CompositionLocalProvider(LocalDeck provides (deck ?: LocalDeck.current)) { kind.look.Face(piece, width, modifier, speaks, dimmed, step) }

/** The piece at [position] in [pile], of which so much [shows], in its widths, for a tag to lie on. Where pieces are picked, one that no play holds is dimmed, and off a board shakes at a touch that does nothing else. */
@Composable
fun PilePiece(pile: PileView, position: Int, width: Dp, touch: Touch?, modifier: Modifier = Modifier, shows: Float = pile.kind.look.aspect) {
    val piece = pile.pieces[position]
    val offer = (touch as? Touch.Pieces)?.offer
    val playable = offer?.canPlay(pile.id, position) == true
    val unplayable = offer != null && !playable
    val canTouch = offer?.canTouch(pile.id, position) == true
    val isCarried = offer?.pick?.let { it.from == pile.id && position in pile.carried(it.positions) } == true
    val isAside = LocalPremoves.current.holds(PiecePlace(pile.id, position))
    // Which lies where it goes already, and only its place is here, but for as long as a finger has it
    val isTried = offer?.tried != null && isCarried && !LocalFlight.current.drawn.isDragging(pile.id)
    // One that takes up all of its place would cover what is above it
    val lift = if (isTried || !isCarried && !isAside || pile.kind.look.isFilling) 0.dp else if (pile.isFilled) Ring else liftOf(width)
    val lean = pile.lean(position)
    val tumble = rememberTumble(pile, position)
    val turning = rememberTurning(pile, position)
    val rolling = turning?.takeIf { pile.kind.look.rolls && !it.isDone }
    val face = if (rolling != null) piece else turning?.faceOf(piece) ?: piece
    // A column or a tower is read out by its count and its top piece, and what is strewn about by its count
    val under = pile.place is PilePlace.Cell && when (pile.layout) {
        PileLayout.ROW, PileLayout.SPREAD, PileLayout.SUPPLY, PileLayout.FAN -> false
        PileLayout.HEAP -> true
        else -> position < pile.pieces.lastIndex
    }
    val step = tumble?.step ?: 0
    // On a board a ring tells what can be picked, if any does, and the pieces under that one are its own
    val dimmed = position in pile.faded || unplayable && offer.dims(pile.id) && (pile.place !is PilePlace.Cell || pile.layout == PileLayout.SUPPLY)

    val isBack = piece == null && (pile.deck ?: LocalDeck.current).back != null
    // A tint would not show on a picture, as the back of a scanned deck is too, but is enough for one that is new in a hand
    val glow = pile.glow[position].let { if (turning == null) it else turning.glowOf(it) }
    val around = glow?.takeIf { isBack || piece is ScannedCard && (it == Glow.THREATENED || pile.place is PilePlace.Cell) }

    pile.Face(
        if (offer?.isPicked(pile.id, position) == true) face?.inHand else face,
        width,
        modifier
            .offset(width * lean, width * lean * -0.8f - lift)
            .then(sideways(position in pile.sideways))
            .then(if (unplayable && !canTouch && pile.place !is PilePlace.Cell && !pile.isToRead && !pile.isHandled) Modifier.refusing(PiecePlace(pile.id, position), pile.secret.isNotEmpty()) else Modifier)
            .then(if (isTried) Modifier.alpha(TRIED) else Modifier.drawnAs(PiecePlace(pile.id, position)))
            .testTag(pieceTag(pile.id, position))
            .then(if (isAside || isCarried && !offer.isPicked(pile.id, position)) Modifier.ringed(Ring * 2, if (isAside) Ahead else touchable, width * pile.kind.look.corner) else Modifier)
            .then(if (around != null) Modifier.ringed(Ring * 2, around.color, width * pile.kind.look.corner) else Modifier)
            .then(if (canTouch) Modifier.picking(touch, pile, position, width) else Modifier)
            .then(if (touch is Touch.Whole && pile.isAmongOthers) Modifier.clickable(onClick = touch.onTouch) else Modifier)
            .rotate(lean * 60)
            .then(tumble?.motion ?: rolling?.rolling(isComing = true) ?: turning?.motion ?: Modifier)
            .then(if ((pile.place as? PilePlace.Cell)?.isTriangle == false && !pile.isLoose) Modifier else Modifier.tinted(glow.takeIf { around == null }, pile.cut ?: RoundedCornerShape(width * pile.kind.look.corner), LocalTableColors.current.dimmed.takeIf { dimmed }))
            .then(if (touch is Touch.Whole && position == pile.ringedCard) Modifier.ringed(touch, pile, width) else Modifier)
            .then(if (position == pile.ringedCard && LocalPremoves.current.aims(pile.id)) Modifier.ringed(pile, width, Ahead, bold = true) else Modifier),
        // A back says nothing its pile's count does not, unless it is to be picked
        speaks = step == 0 && face == piece && (piece != null || playable) && !under,
        dimmed,
        step,
    )
    rolling?.let { pile.Face(it.was, width, modifier.then(it.rolling(isComing = false)), speaks = false, dimmed, step) }
    pile.tags[position]?.let { CardTag(it, width, modifier.offset(y = -lift).size(width, width * shows).zIndex(1f), Modifier.testTag(tagTag(pile.id, position)).unlessDragged(PiecePlace(pile.id, position)).alpha(if (position in pile.faded) FADED_TAG else 1f)) }
}

/** Turned a quarter in its place, or back, for all to see it go. */
@Composable
private fun sideways(isSideways: Boolean): Modifier {
    val turned = animateFloatAsState(if (isSideways) 1f else 0f)
    val lies by remember { derivedStateOf { turned.value > 0f } }

    return if (!isSideways && !lies) Modifier else Modifier.graphicsLayer {
        rotationZ = 90 * turned.value
        scaleX = lerp(1f, SIDEWAYS, turned.value)
        scaleY = scaleX
    }
}

/** A piece that is to be looked at, where no board under it shows that. What is written on it keeps its color, and one that is dimmed by some [shade] is tinted under that. */
private fun Modifier.tinted(glow: Glow?, shape: Shape, shade: Color?): Modifier {
    val tint = when (glow) {
        null -> return this
        Glow.THREATENED -> Color(0xFFFFBDB5)
        Glow.MOVED, Glow.WON -> Color(0xFFFFE9A8)
    }

    return drawWithContent {
        drawContent()
        drawOutline(shape.createOutline(size, layoutDirection, this), shade?.compositeOver(tint) ?: tint, blendMode = BlendMode.Darken)
    }
}

@Composable
internal fun Modifier.picking(pieces: Touch.Pieces, pile: PileView, position: Int, width: Dp): Modifier {
    val picked = pieces.offer.isPicked(pile.id, position)
    // What there are only words for among what lies before someone else, as a gift to them, nobody has to be told of all the time
    val isQuiet = pile.id.seat.let { it != null && it != pieces.seat } && !pieces.offer.dims(pile.id) && pieces.offer.playing(pile.id, position) == null

    val isRinged = picked || !isQuiet && pieces.offer.shows(pile.id, position) && pile.kind.look.rack == null && pile.layout != PileLayout.SUPPLY

    return when {
        !isRinged || pile.isLit && !pile.kind.look.isFilling -> toPick(pieces, pile, position)
        // A printed space shows no ring around its cell, so the piece itself has one
        pile.isLit -> toPick(pieces, pile, position).contoured(if (picked) Ring else Ring / 2, touchable)
        else -> ringed(if (picked) Ring * 2 else Ring, touchable, width * pile.kind.look.corner, shape = (pile.pieces[position] as? Block)?.outline ?: (if (pile.pieces.size > 1) pile.pieceCut else pile.outline)).toPick(pieces, pile, position)
    }
}

/** Touched to pick the piece at [position], or to put it back. */
@Composable
internal fun Modifier.toPick(pieces: Touch.Pieces, pile: PileView, position: Int): Modifier {
    val picked = pieces.offer.isPicked(pile.id, position)
    val state = stringResource(if (picked) R.string.piece_picked else R.string.piece_can_be_picked)
    val touching = stringResource(if (!picked) R.string.piece_pick else if (pieces.offer.tried != null) R.string.table_turn_piece else R.string.piece_put_back)

    return semantics {
        stateDescription = state
        onClick(touching, action = null)
    }.toggleable(value = picked, role = Role.Checkbox, onValueChange = { pieces.onTouch(position) })
}

/** Drawn outside, so that it hides nothing, such as the rank in a card's corner, but for an [inset]. */
internal fun Modifier.ringed(width: Dp, color: Color, corner: Dp, inset: Dp = 0.dp, shape: Shape? = null): Modifier = drawBehind {
    val stroke = width.toPx()
    val out = stroke - inset.toPx() * 2
    val outline = (shape ?: RoundedCornerShape(corner + width / 2)).createOutline(Size(size.width + out, size.height + out), layoutDirection, this)

    // With a dark edge, to be seen on anything light
    for ((ink, thickness) in listOf(Color.Black.copy(alpha = 0.75f) to stroke + 2.dp.toPx(), color to stroke)) {
        translate(-out / 2, -out / 2) { drawOutline(outline, ink, style = Stroke(thickness)) }
    }
}

/** Ringed along the edge of its own picture, whatever shape that has. */
private fun Modifier.contoured(width: Dp, color: Color): Modifier = drawWithContent {
    // With a dark edge, as `ringed` has
    for ((ink, reach) in listOf(Color.Black.copy(alpha = 0.75f) to (width + 1.dp).toPx(), color to width.toPx())) {
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(-reach, -reach, size.width + reach, size.height + reach), Paint().apply { colorFilter = ColorFilter.tint(ink) })
            for (turn in 0 until 360 step 45) around(Offset.Zero, reach, turn.toFloat()).let { (x, y) -> translate(x, y) { this@drawWithContent.drawContent() } }
            canvas.restore()
        }
    }
    drawContent()
}

/** For words on screen that a pile's own description says too. */
internal fun Modifier.readOutWithItsPile() = semantics { hideFromAccessibility() }

/** How many pieces one stands for, to the left of it. */
@Composable
private fun CountBeside(pieces: Int, modifier: Modifier) {
    val beside = Modifier.offset(-Gap).width(0.dp).wrapContentWidth(Alignment.End, unbounded = true)

    Text(stringResource(R.string.dice_count, pieces), modifier.then(beside).readOutWithItsPile(), style = MaterialTheme.typography.headlineLarge, softWrap = false)
}

/** How many a [piece] so wide on a board stands for, over its foot, outlined to be read on one of any color. */
@Composable
private fun CountOver(count: Int, piece: Dp, modifier: Modifier) {
    Box(modifier.readOutWithItsPile().wrapContentSize(Alignment.BottomCenter, unbounded = true)) { OutlinedLine("$count", piece * 0.54f) }
}

/** How many counters lie on a [card] so wide, in the corner that no card beside it covers, and smaller on a small one. */
@Composable
private fun Counters(count: Int, card: Dp, modifier: Modifier) {
    val type = MaterialTheme.typography.pileName.run { copy(fontSize = fontSize * (card / WIDE_ENOUGH).coerceIn(0.75f, 1f), lineHeight = fontSize) }

    Badge(modifier.offset(-Gap, -Gap).wrapContentSize(Alignment.TopStart, unbounded = true).border(1.dp, CounterInk, CircleShape), CounterGold, CounterInk) { Text("$count", style = type, fontWeight = FontWeight.Bold) }
}

/** The narrowest card with its counters written in full size. */
private val WIDE_ENOUGH = 40.dp

/** The narrowest piece that is still seen under how many it stands for. */
private val SMALLEST_COUNTED = 32.dp

/** How many cards a pile holds. On cards too small for it, it stands out past them, on the other side from where it is [aligned]. */
@Composable
internal fun Count(cards: Int, modifier: Modifier, aligned: Alignment = Alignment.TopEnd, isSmall: Boolean = false) {
    val type = MaterialTheme.typography.pileName

    Text(
        cards.toString(),
        modifier
            .wrapContentSize(aligned, unbounded = true)
            .padding(2.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(horizontal = if (isSmall) 3.dp else 6.dp, vertical = 1.dp),
        style = if (isSmall) type.run { copy(fontSize = fontSize * 0.75f, lineHeight = fontSize) } else type,
        softWrap = false,
    )
}
