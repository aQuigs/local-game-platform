package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.TurnSign
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.Draft
import com.sqftware.gamenight.table.Laid
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Offer
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Timer
import com.sqftware.gamenight.table.isNamed
import com.sqftware.gamenight.table.pieces
import com.sqftware.gamenight.table.turns
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.SizedText
import com.sqftware.gamenight.ui.chat.LocalChat
import com.sqftware.gamenight.ui.chat.unread
import com.sqftware.gamenight.ui.listed
import com.sqftware.gamenight.ui.pieces.ink
import com.sqftware.gamenight.ui.pieces.left
import com.sqftware.gamenight.ui.pieces.look
import com.sqftware.gamenight.ui.theme.LocalTableColors
import kotlinx.coroutines.launch

/** A seat's name, or [words] in place of it, in so many [lines], on a tag while the table waits on it. A [partner]'s is always on one. */
@Composable
fun SeatName(seat: SeatUi, partner: Boolean = false, lines: Int = 1, words: String? = null) {
    val waiting = if (seat.toAct && words == null) waitingWords(listOf(seat)) else null
    val tag = if (seat.toAct) LocalTableColors.current.playable else if (partner) MaterialTheme.colorScheme.secondary else null
    val shown = if (seat.away) 0.7f else 1f

    SizedText(
        words ?: seat.name,
        // The tag fades by its color, since what is drawn within alpha() is cut off at the name's edges
        (if (tag == null) Modifier else Modifier.tagged(tag.copy(alpha = shown))).alpha(shown).semantics {
            if (waiting != null) contentDescription = waiting
            if (words != null) liveRegion = LiveRegionMode.Polite
        },
        color = if (tag == null) Color.Unspecified else LocalTableColors.current.cardInk,
        style = MaterialTheme.typography.seatName,
        fontWeight = if (seat.toAct) FontWeight.Bold else FontWeight.Normal,
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
        autoSize = MaterialTheme.typography.seatName.let { if (lines > 1) WholeWords(it) else TextAutoSize.StepBased(SmallestName, it.fontSize, 0.5.sp) },
    )
}

/** On a tag, or as large a [share] of one from its start, that reaches past it on both sides, rather than take room from a name at a crowded table or move those beside it. */
internal fun Modifier.tagged(color: Color, corner: Dp = Gap, share: () -> Float = { 1f }) = drawBehind {
    val past = Gap.toPx()

    drawRoundRect(color, Offset(-past, 0f), Size((size.width + 2 * past) * share(), size.height), CornerRadius(corner.toPx()))
}

/** A name shrinks to this before it is cut short. */
private val SmallestName = 11.sp
private const val LONGEST_UNBROKEN = 16

/** A seat played elsewhere, by name, over what the table keeps of it in so many [lines], across that [share] of its width, as large as of the others in its row, which share its [print]. Where it is [crowded], its tag alone says that it is a partner, unless it is waited on as others are. It is touched to point at it, if it can be. */
@Composable
fun FarSeat(seat: SeatUi, ui: TableUi, print: EvenPrint, lines: Int, share: Float, crowded: Boolean, onPoint: (() -> Unit)?, modifier: Modifier) {
    val away = stringResource(R.string.table_away)
    val partner = stringResource(R.string.table_partner)

    fun isPartner(of: SeatUi) = of.seat in ui.view.partners
    // One too long for a line in print that can be read is broken between its words
    fun facts(of: SeatUi) = listOfNotNull(away.takeIf { of.away }, partner.takeIf { isPartner(of) && (!crowded || of.toAct && ui.seats.count { it.toAct } > 1) }) + ui.view.factsOf(of.seat).map { if (it.length > LONGEST_UNBROKEN) it.replace(UNBROKEN, ' ') else it }

    Column(modifier.testTag(seatTag(seat.seat)).pointing(onPoint), horizontalAlignment = Alignment.CenterHorizontally) {
        // A name that shrinks to fit is not always as high to the pixel
        Box(Modifier.ringed(isPointedAt = onPoint != null).height(MaterialTheme.typography.seatName.height()).wrapContentHeight(unbounded = true)) { SeatName(seat, isPartner(seat)) }
        val isSecret = ui.view.facts.any { it.isSecret && seat.seat in it.seats }
        SmallPrint(facts(seat), Modifier.fillMaxWidth(share).drawnAs(purse(seat.seat)), lines = lines, isSecret = isSecret, print = print, beside = ui.seats.filterNot { it.here }.map(::facts))
    }
}

private fun Modifier.pointing(onPoint: (() -> Unit)?) = if (onPoint == null) this else clickable(onClick = onPoint)

@Composable
private fun Modifier.ringed(isPointedAt: Boolean) = if (isPointedAt) ringed(Ring, MaterialTheme.colorScheme.primary, corner = 12.dp, inset = 1.dp).padding(horizontal = 5.dp) else this

/** The room of so many [lines], kept even with nothing to say, so that nothing shifts as that changes. Each of the [facts] has its own where they allow. It shrinks, to more lines than that, before it is cut short, and so do those [beside] it, which share its [print]. */
@Composable
fun SmallPrint(facts: List<String>, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Center, lines: Int = 1, isSecret: Boolean = false, print: EvenPrint? = null, beside: List<List<String>> = emptyList()) {
    val style = MaterialTheme.typography.smallPrint.copy(lineHeight = 1.15.em)
    val wording = LocalWording.current

    fun said(facts: List<String>) = facts.map(wording::of).joinToString(if (facts.size <= lines) "\n" else "$UNBROKEN· ")

    SizedText(
        said(facts),
        modifier.height(MaterialTheme.typography.smallPrint.height() * lines),
        style = style,
        color = if (isSecret) LocalTableColors.current.playable else MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = align,
        overflow = TextOverflow.Ellipsis,
        autoSize = WholeWords(style, print, beside.map(::said).toSet()),
    )
}

/** As large as in [style] while every line ends between words, of which a fact is one, as do those of what is [beside] it by the same [print]. Compose's own sizing would sooner break one in two than shrink it. */
private data class WholeWords(private val style: TextStyle, private val print: EvenPrint? = null, private val beside: Set<String> = emptySet()) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit =
        largest(print?.size(beside, style, constraints, fontScale) ?: style.fontSize, fontScale) { performLayout(constraints, text, it).isWhole }
}

/** How large all of several texts can be and still be whole in as much room each, worked out once for all who say one of them. */
@Stable
class EvenPrint(private val measurer: TextMeasurer) {
    private var texts = emptySet<String>()
    private val sizes = mutableMapOf<Pair<TextStyle, Constraints>, TextUnit>()

    internal fun size(texts: Set<String>, style: TextStyle, constraints: Constraints, fontScale: Float): TextUnit {
        if (texts != this.texts) sizes.clear()
        this.texts = texts

        return sizes.getOrPut(style to constraints) {
            largest(style.fontSize, fontScale) { size -> texts.all { measurer.measure(it, style.copy(fontSize = size), constraints = constraints).isWhole } }
        }
    }
}

@Composable
fun rememberEvenPrint(): EvenPrint = rememberTextMeasurer().let { remember(it) { EvenPrint(it) } }

private const val SMALLEST = 5f

private fun largest(most: TextUnit, fontScale: Float, fits: (TextUnit) -> Boolean) = generateSequence(most.value) { it - 0.5f }.first { it <= SMALLEST / fontScale || fits(it.sp) }.sp

private val TextLayoutResult.isWhole: Boolean get() {
    val last = lineCount - 1

    return !hasVisualOverflow && !isLineEllipsized(last) && (0 until last).all { layoutInput.text[getLineEnd(it) - 1] in " \n" }
}

/** Seats narrower than this have what they can say over their names, so many words to a line. */
internal val Narrow = 240.dp
private const val NARROW_WORDS = 2

/** Those around a board that are narrower than this have room for no more than a name, in two lines. */
private val OnlyNamed = 80.dp

/** How far in from a button's sides its words are, from where there is little room to where there is enough, and how small words may be drawn for the sake of it. */
private val ButtonMargin = 4.dp..14.dp
private const val SMALLER = 0.75f
private val ButtonWidth = 56.dp

/** Room for the longest word of each way to turn a board. */
private val SwingsWidth = 224.dp

/** The narrowest a button is easily touched among others. */
private val LeastButton = 36.dp

/** A word to say is at least so wide, with so much room either side of it. */
private val LeastWord = 42.dp
private val WordPadding = 10.dp

/** More lines of words than this, and than the cards above have to spare, take more from the cards than they are worth, so they lie in pages. */
private const val MOST_LINES = 2

/** Each page of words has one of these under them. */
private val PageDot = 6.dp

/**
 * A seat played here, by name after its [mark], with what it is told and what it can do through [onMove], once it has chosen any bid through [onChoose] or typed through [onKey].
 * Its name is touched to point at it, if it can be. Its facts are left out where its lane has them. [isBesideBoard], it moves no cards as it grows. Words to say over it take as many lines as the height left leaves room for once a [reserve] is kept.
 */
@Composable
internal fun ControlRow(seat: SeatUi, ui: TableUi, offer: Offer, onMove: (Move) -> Unit, onChoose: (Move) -> Unit, onKey: (Char) -> Unit, onPoint: (() -> Unit)?, hasFacts: Boolean, isBesideBoard: Boolean, modifier: Modifier = Modifier, reserve: Dp? = null, onSwing: ((String) -> Unit)? = null, mark: @Composable () -> Unit = {}) = AmongTheCards {
    val shared = ui.seats.count { it.here } > 1
    // On a phone everyone plays around, a seat that only turns cards has its deck as near as any button, but one that has come to turn a piece on a board may not know to.
    // One only watched has nothing to do
    val controlled = seat.here && (!shared || !offer.onlyTurns || ui.view.hasBoard && !offer.isEmpty || ui.wayOut(seat) != null)

    val isOnBar = ui.turn == TurnSign.BAR

    // What names a move set aside is taller than the hint's line, so it is drawn over the card that the move lifts from the hand below
    BoxWithConstraints(modifier.fillMaxWidth().zIndex(if (ui.premoves.queued == null) 0f else 1f)) {
        val width = maxWidth
        val narrow = width < Narrow
        val onlyNamed = width < OnlyNamed && ui.view.hasBoard
        val line = (width - if (ui.peek == null) 0.dp else PeekSize) * 4 / 5
        val wording = LocalWording.current
        val bidding = offer.bids[offer.bid]
        val says = offer.says.map { Press(wording.of(it.word), offer, it, onMove, lesser = it.word != ui.view.silence && (ui.view.silence.isNotEmpty() || offer.picks && offer.counted.isEmpty() || bidding != null || ui.view.hasKeyboard || offer.write != null || offer.lay.isNotEmpty()), timer = ui.timer.takeIf { _ -> it.word == ui.view.silence }) }
        val turns = turns(offer, onChoose)
        // There for anyone who sees the board
        val swings = if (onSwing == null) emptyList() else ui.view.board?.turns.orEmpty().keys.map { Press(it, lesser = true) { onSwing(it) } }
        val others = (if (narrow) emptyList() else turns) + presses(seat, ui, offer, onMove) + listOfNotNull(bidding?.let { Press(wording.of(it.word), offer, it, onMove) })
        val chat = LocalChat.current
        val talk = chat?.confiding?.let { Press(stringResource(R.string.chat_talk, allOf(it.only)), lesser = true, unread = it.unread) { chat.open = it } }
        // Ahead of the rest, which stay where they are as these come and go
        val first = listOfNotNull(talk, offer.turn?.let { Press(ui.view.turning(it), offer, it, onMove) }) + wanted(offer, onMove)
        // Seats side by side on one phone say their words over their names, and do so in every hand, as a seat that bids does in every round, and one with secrets in every turn
        val keepsHeight = shared || bidding != null || ui.view.hasSecrets
        val resign = resigning(offer, onMove)
        val inline = !narrow && fits(listOfNotNull(resign) + first + says + others, line, least = if (keepsHeight) LeastButton else 0.dp)
        var paged by remember { mutableStateOf(false) }
        val beside = first + if (inline) says + others else others
        // Over words in pages, they would be as far from the name as those pages are high
        val byName = paged && reserve != null && !narrow && !inline

        @Composable
        fun Facts() = SmallPrint(ui.view.factsOf(seat.seat), Modifier.fillMaxWidth().wrapContentWidth(Alignment.Start).drawnAs(purse(seat.seat)), TextAlign.Start, lines = if (narrow) 2 else 1)

        Column(Modifier.keepingHeight(keepsHeight && !isBesideBoard, during = ui.view.sheet != null), if (hasFacts && !byName) Arrangement.SpaceBetween else Arrangement.Bottom) {
            if (hasFacts && !byName) Facts()

            Column {
                // Over the row, whose foot stays where it is: a finger may be holding the button there that brings these up
                when {
                    // On a line kept from the start, so that the board stays as it is when a piece is picked up
                    narrow && ui.view.piles.any { it.isLaidOn } -> Box(Modifier.height(48.dp)) {
                        Buttons(says + turns, width, Modifier.fillMaxWidth())
                    }
                    narrow -> says.chunkedFromLast(NARROW_WORDS).forEach { Buttons(it, width, Modifier.fillMaxWidth()) }
                    // Last of all, so as to know what height is left them
                    !inline -> Words(says, width, reserve, if (reserve == null) Modifier else Modifier.weight(1f, fill = false)) { paged = it }
                }
                BidPicker(offer, width, onChoose)
                val field = ui.fieldFor(offer)
                when {
                    field != null -> TypedField(field, onChoose) { onKey(Draft.NEXT) }
                    // Typed on the form itself
                    offer.fill != null && ui.typesOnDevice -> Unit
                    ui.view.hasKeyboard -> Keyboard(offer, ui.view.signs, onKey, if (isBesideBoard) max(width, LeastKeys) else width, isOver = ui.view.hasBoard)
                    ui.view.piles.any { it.kind == PieceKind.LETTER_DIE } -> TypedLine(offer.typed)
                }
                // Over the ways to turn the board, which stay where they are as these come and go
                if (controlled && swings.isNotEmpty()) Buttons(listOfNotNull(resign) + beside, width, Modifier.fillMaxWidth())
                if (hasFacts && byName) Facts()
                if (narrow && swings.isNotEmpty()) Swings(swings, width)

                BarRow(isOnBar, if (swings.isEmpty() || narrow) BarHeight else LeastButton * 2 + Gap * 3) {
                    ui.peek?.let { key(it.presses) { PeekButton(it, Modifier.align(Alignment.Bottom)) } }
                    Column(Modifier.weight(1f).testTag(seatTag(seat.seat)).pointing(onPoint)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Gap), verticalAlignment = Alignment.CenterVertically) {
                            mark()
                            Box(Modifier.ringed(isPointedAt = onPoint != null)) { SeatName(seat, lines = if (onlyNamed) 2 else 1, words = if (isOnBar && seat.seat !in offer.points) stringResource(R.string.table_your_turn) else null) }
                        }
                        if (controlled && !onlyNamed) {
                            val aside = ui.premoves.queued

                            val asked = hint(seat, ui, offer)
                            val waitedOn = ui.seats.filter { it.toAct }

                            // Over the hint, whose lines hold everything where it is
                            Box {
                                Hint(asked ?: waitingWords(waitedOn, areNudged = waitedOn.all { it.isNudged || it.away }), isSecret = ui.view.secretFacts.isNotEmpty(), ui.onNudge.takeIf { asked == null && aside == null }, Modifier.alpha(if (aside == null) 1f else 0f))
                                // By its last move, which is what it comes to
                                if (aside != null) PremoveChip(ui.naming(aside.moves.last(), seat.seat), ui.premoves.onTakeBack, Modifier.matchParentSize().wrapContentHeight(Alignment.Top, unbounded = true).wrapContentWidth(Alignment.Start))
                            }
                        } else if (seat.away) {
                            // As a far seat says of its player, on a device that only watches
                            SmallPrint(listOf(stringResource(R.string.table_away)), align = TextAlign.Start)
                        }
                    }
                    if (swings.isNotEmpty()) {
                        if (!narrow) Swings(swings, line)
                    } else if (controlled) {
                        // Farthest from the buttons pressed most, whose room it leaves as they go, for no tap meant for one of them to land on it
                        if (resign == null) Buttons(beside, line) else Buttons(listOf(resign) + lastBeside(beside), line)
                    }
                }
            }
        }
    }
}

/** In lines of [size], of which only the first may be short. */
private fun <T> List<T>.chunkedFromLast(size: Int): List<List<T>> = asReversed().chunked(size) { it.reversed() }.asReversed()

/**
 * More words to say than fit beside a name, [width] wide, as they flow from line to line. Where a [reserve] is to be kept under them, more lines
 * of them than [MOST_LINES], and than the height left leaves room for, lie in pages that swipe sideways, in the same order, as few as fit, which [onPaged] is told.
 */
@Composable
private fun Words(says: List<Press>, width: Dp, reserve: Dp?, modifier: Modifier = Modifier, onPaged: (Boolean) -> Unit) {
    val density = LocalDensity.current
    val lines = if (reserve == null) emptyList() else density.inLines(widths(says), width)
    val line = max(ButtonDefaults.MinHeight, MaterialTheme.typography.labelLarge.height())

    // Drawn smaller than they can be touched, to take as few lines as they can from the cards
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        if (reserve == null) Flowing(says) else BoxWithConstraints(modifier) {
            // In whole pixels, as each line and the gap after it are drawn, with the dots under them
            val most = with(density) { maxOf(MOST_LINES, (constraints.maxHeight - (reserve + PageDot).roundToPx()) / (line.roundToPx() + Gap.roundToPx())) }
            val pages = (lines.size + most - 1) / most
            SideEffect { onPaged(pages > 1) }

            if (pages <= 1) {
                Flowing(says)
            } else {
                // As many on each as leaves them as even as they can be
                val rows = (lines.size + pages - 1) / pages

                WordPages(lines.chunked(rows).map { page -> page.flatten().map(says::get) }, line, rows)
            }
        }
    }
}

@Composable
private fun Flowing(says: List<Press>) = FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(Gap, Alignment.CenterHorizontally), Arrangement.spacedBy(Gap)) {
    says.forEach { SayButton(it) }
}

/** [pages] of words in up to [rows] lines, each [line] high, which swipe sideways, over a dot for each that turns to it. Every page is as high as a full one, so that the cards stay where they are. */
@Composable
private fun WordPages(pages: List<List<Press>>, line: Dp, rows: Int) {
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    // In whole pixels, as each line and gap is drawn, or the last line would be cut short
    val height = with(LocalDensity.current) { (line.roundToPx() * rows + Gap.roundToPx() * (rows - 1)).toDp() }

    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Gap), Alignment.CenterHorizontally) {
        HorizontalPager(pager, Modifier.fillMaxWidth().height(height).testTag(WORD_PAGES), pageSpacing = Gap, verticalAlignment = Alignment.Top) { Flowing(pages[it]) }
        Row(Modifier.clearAndSetSemantics { testTag = WORD_DOTS }, Arrangement.spacedBy(Gap)) {
            repeat(pages.size) { page ->
                Box(Modifier.clickable(interactionSource = null, indication = null) { scope.launch { pager.animateScrollToPage(page) } }.size(PageDot).clip(CircleShape).background(if (page == pager.currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant))
            }
        }
    }
}

@Composable
private fun SayButton(press: Press) {
    val ahead = LocalPremoves.current.look(press.move)

    FilledTonalButton(press.onClick, Modifier.drawnAs(press).widthIn(min = LeastWord).testTag(press.tag).draining(press.timer), press.live, colors = ahead?.first ?: ButtonDefaults.filledTonalButtonColors().of(press.say?.color), border = ahead?.second, contentPadding = PaddingValues(horizontal = WordPadding)) { Text(press.words) }
}

/** Pixels to spare beside each word, for anything in how a row lays them out that [inLines] does not foresee. */
private const val SPARE = 2

/**
 * The lines that words of these [widths] take in [width], each as the indices of its words, as a row that flows from one line to the next lays
 * them out: in whole pixels, as it rounds each margin and gap, and each a little wider, so that they never take more lines than these.
 */
private fun Density.inLines(widths: List<Dp>, width: Dp): List<List<Int>> {
    val room = width.toPx().toInt()
    val gap = Gap.roundToPx()
    val lines = mutableListOf<MutableList<Int>>()
    var used = 0
    widths.forEachIndexed { index, words ->
        val each = maxOf(words.roundToPx() + WordPadding.roundToPx() * 2, LeastWord.roundToPx()) + SPARE
        if (lines.isEmpty() || used + gap + each > room) {
            lines += mutableListOf(index)
            used = each
        } else {
            lines.last() += index
            used += gap + each
        }
    }

    return lines
}

/** Where the words lie in pages, which a swipe turns. */
const val WORD_PAGES = "words"

/** The dots under those. */
const val WORD_DOTS = "dots"

/** It shrinks before it takes more than its row has left for it. One that [isSecret] is not read out to the room by itself. A touch on it may [nudge][onNudge] those it names. */
@Composable
private fun Hint(words: String, isSecret: Boolean, onNudge: (() -> Unit)?, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.hint
    var end by remember { mutableStateOf(Offset.Zero) }
    val nudges = if (onNudge == null) Modifier else Modifier.padding(end = TrailRoom).wrapContentWidth(Alignment.Start).clickable(onClickLabel = stringResource(R.string.table_nudge), role = Role.Button, onClick = onNudge).trailed(painterResource(R.drawable.ic_nudge)) { end }

    SizedText(
        words,
        modifier.fillMaxWidth().then(nudges).then(if (isSecret) Modifier else Modifier.semantics { liveRegion = LiveRegionMode.Polite }),
        style = style.copy(lineHeight = 1.2.em),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize),
        onTextLayout = { end = it.end() },
    )
}

/** What a seat is told of what it can do, or null where that is only whom the table waits on. */
@Composable
private fun hint(seat: SeatUi, ui: TableUi, offer: Offer): String? {
    val touchesPiles = offer.touchesPiles && offer.pick == null
    // Of all it is offered, as what it is to do is the same in the moment before it can be touched
    val moves = ui.moves[seat.seat].orEmpty()
    val flipped = moves.filterIsInstance<Move.Flip>().map { it.from }
    val turn = ui.view.piles.firstOrNull { it.id in flipped }?.kind?.look?.turn
    val taken = moves.filterIsInstance<Move.Take>().map { it.from }
    val choice = ui.view.piles.firstOrNull { it.place is PilePlace.Cell && it.id in taken }?.kind?.look?.pick

    return when {
        ui.holdup?.words != null -> ui.holdup.words
        ui.view.secretFacts.isNotEmpty() -> LocalWording.current.of(ui.view.secretFacts.joinToString(" · "))
        // Its turn has yet to come, whatever it may pick for it, unless only a touch on the table says where that goes
        ui.premoves.areOffered && (offer.ready.isEmpty() || offer.played != null) -> null
        seat.toAct && ui.peek?.isOpen == false && moves.isEmpty() -> stringResource(R.string.table_peek)
        offer.turn != null || offer.tried != null -> stringResource(R.string.table_turn_picked)
        // Which brings back what else there is to do, as what it asks for says
        offer.withheld.isNotEmpty() -> stringResource(R.string.table_held)
        // Unless a heading already says it, where that is done
        seat.toAct && ui.view.ask.isNotEmpty() -> if (ui.view.piles.any { it.heading == ui.view.ask }) "" else LocalWording.current.of(ui.view.ask)
        // As the board is tilted on this phone, which a phone that cannot tell how it is held leaves to a finger
        offer.tilt != null -> stringResource(if (LocalGravity.current?.up != null) R.string.table_tilt_phone else R.string.table_tilt_press)
        offer.points.isNotEmpty() && !offer.picks -> stringResource(R.string.table_point)
        offer.ready.size > 1 || offer.ready.isNotEmpty() && offer.played == null -> stringResource(R.string.table_tap)
        offer.score != null -> ""
        seat.toAct && offer.scores.isNotEmpty() -> stringResource(if (offer.keeps) R.string.table_keep_or_score else R.string.table_score_hint)
        // Until a pick is a whole play there is nothing to press, which a player new to the table should not have to guess
        !seat.toAct && moves.all { it is Move.PointAt || it is Move.Say || it is Move.Write } -> null
        offer.picks && offer.onlyTurn == null -> if (offer.ready.isEmpty() && !offer.staysPicked) ui.view.piles.first { it.id in offer.sources }.kind.let { stringResource(if (touchesPiles && it.isCard) R.string.table_pick_or_tap_pile else it.look.pick) } else ""
        seat.toAct && offer.turns.isNotEmpty() && turn != null -> stringResource(turn)
        seat.toAct && offer.turns.isNotEmpty() && null !in offer.turns -> stringResource(R.string.table_tap_named, oneOf(offer.turns.filterNotNull()))
        seat.toAct && choice != null -> stringResource(choice)
        seat.toAct && !offer.isEmpty -> if (touchesPiles || offer.turns.isNotEmpty()) stringResource(R.string.table_tap_pile) else if (ui.turn == TurnSign.BAR) "" else stringResource(R.string.table_your_turn)
        // A seat to act is waited on itself, even in the moment before what it is offered can be touched
        seat.toAct -> ""
        else -> null
    }
}

private fun oneOf(names: List<String>): String = names.listed("or")

/** As tall as it has been at its tallest while that was [kept], so that the cards beside it stay where they are as what it holds comes and goes, for as long as [during] is the same. */
@Composable
private fun Modifier.keepingHeight(kept: Boolean, during: Any): Modifier {
    val tallest = remember(during) { intArrayOf(0) }

    return layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minHeight = constraints.constrainHeight(tallest[0])))
        if (kept) tallest[0] = placeable.height

        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
}

/** A button that does something, which may be the [lesser] choice. One that is to [say] a word may have a color, or look like a key, and one that says itself once a [timer] is up drains as that runs. One into a talk tells of so much [unread] there. */
private class Press(val words: String, val lesser: Boolean, val tag: String = "", val live: Boolean = true, val move: Move? = null, val timer: Timer? = null, val isOnlyRoom: Boolean = false, val unread: Int = 0, val onClick: () -> Unit) {
    constructor(words: String, offer: Offer, move: Move, onMove: (Move) -> Unit, lesser: Boolean = false, timer: Timer? = null) : this(words, lesser, buttonTag(move), offer.isLive(move), move, timer, onClick = { onMove(move) })

    val say = move as? Move.Say
    val key = say?.takeIf { it.token != null }
}

/** Known by where it is on screen, for why what it says was refused to be said there. */
@Composable
private fun Modifier.drawnAs(press: Press): Modifier = press.say?.let { drawnAs(it.button) } ?: this

/** Over the part of a button whose time has run. */
private val Drained = Color.Black.copy(alpha = 0.4f)

/** Darkens a button from its end on, by as much of a [timer] as has run. */
@Composable
private fun Modifier.draining(timer: Timer?): Modifier {
    if (timer == null) return this
    val left = animateFloatAsState(timer.left().value, tween(easing = LinearEasing))

    return drawWithContent {
        drawContent()

        // As high as the button is drawn, which a finger may touch from a little beside it
        val high = minOf(size.height, ButtonDefaults.MinHeight.toPx())
        val button = Path().apply { addRoundRect(RoundRect(Rect(Offset(0f, (size.height - high) / 2), Size(size.width, high)), CornerRadius(high / 2))) }
        clipPath(button) { drawRect(Drained, Offset(size.width * left.value, 0f)) }
    }
}

private fun ButtonColors.of(color: CardColor?): ButtonColors =
    if (color == null) this else copy(containerColor = color.ink, contentColor = if (color == CardColor.YELLOW) Color.Black else Color.White)

/** One way out is enough for all the seats here. */
private fun TableUi.wayOut(seat: SeatUi): Holdup? = holdup?.takeIf { seat.seat == here }

/** How what is held to be laid can be turned. */
@Composable
private fun turns(offer: Offer, onChoose: (Move) -> Unit): List<Press> = if (offer.held == null) emptyList() else listOf(
    Press(stringResource(R.string.table_turn_piece), lesser = true) { offer.holding(Laid::turned)?.let(onChoose) },
    Press(stringResource(R.string.table_flip_piece), lesser = true) { offer.holding(Laid::flipped)?.let(onChoose) },
)

/** What the piece that is picked is there for. */
@Composable
private fun wanted(offer: Offer, onMove: (Move) -> Unit): List<Press> = offer.wanted.map { Press(LocalWording.current.of(checkNotNull(it.word)), offer, it, onMove) }

/** What a seat can do besides saying a word. Beside cards to pick, taking a pile is the lesser choice. With none, it is all there is to do, and says so. */
@Composable
private fun presses(seat: SeatUi, ui: TableUi, offer: Offer, onMove: (Move) -> Unit): List<Press> = buildList {
    offer.held?.let { add(Press(stringResource(R.string.table_place_piece), offer, it, onMove)) }
    offer.write?.let { write ->
        val written = offer.written?.takeIf(offer::isLive)

        // Where the table itself is touched to type, nothing else shows what has been
        val line = if (write.at.isEmpty()) "" else " ${offer.typed?.line}"

        add(Press(LocalWording.current.of(write.word) + line, lesser = false, buttonTag(write.copy(text = "")), live = written != null) { written?.let(onMove) })
    }
    offer.pressed.forEach { add(Press(ui.view.taking(it), offer, it, onMove, lesser = offer.picks)) }
    offer.counted.forEach { (play, made) -> add(Press(ui.playing(play, seat.seat), lesser = false, buttonTag(play), live = made?.let(offer::isLive) == true) { made?.let(onMove) }) }
    offer.alone?.let { add(Press(ui.playing(it, seat.seat), offer, it, onMove)) }
    offer.rolling?.let { add(Press(stringResource(R.string.table_roll), offer, it, onMove, lesser = offer.score != null)) }
    offer.score?.let { add(Press(stringResource(R.string.table_score, it.points), offer, it, onMove)) }
    offer.onlyTurn?.let { add(Press(ui.view.turning(it), offer, it, onMove)) }
    ui.wayOut(seat)?.let { add(Press(it.wayOut, lesser = true, onClick = it.onWayOut)) }
}

@Composable
private fun resigning(offer: Offer, onMove: (Move) -> Unit): Press? = offer.resign?.let { Press(LocalWording.current.of(it.word), offer, it, onMove, lesser = true) }

/** [presses], or only the room of the last there were. */
@Composable
private fun lastBeside(presses: List<Press>): List<Press> {
    val last = remember { mutableStateOf(emptyList<Press>()) }
    SideEffect { if (presses.isNotEmpty()) last.value = presses.map { Press(it.words, it.lesser, live = false, isOnlyRoom = true) {} } }

    return presses.ifEmpty { last.value }
}

@Composable
private fun widths(presses: List<Press>): List<Dp> {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge

    return with(LocalDensity.current) { presses.map { if (it.key != null) KeySize.width - ButtonMargin.start * 2 else measurer.measure(it.words, style).size.width.toDp() } }
}

private fun between(presses: List<Press>): Dp = Gap * (presses.size - 1)

/** Whether the words of [presses] can be read on one line in so much [room], each in a button at least so wide. */
@Composable
private fun fits(presses: List<Press>, room: Dp, least: Dp): Boolean =
    widths(presses).fold(between(presses)) { sum, words -> sum + maxOf(words * SMALLER + ButtonMargin.start * 2, least) } <= room

/** [presses] on one line, so that the cards stay where they are as these change. Short of [room], their margins shrink, and then their words. */
@Composable
private fun Buttons(presses: List<Press>, room: Dp, modifier: Modifier = Modifier) {
    if (presses.isEmpty()) return

    val widths = widths(presses)
    val margin = ((room - widths.fold(between(presses), Dp::plus)) / (presses.size * 2)).coerceIn(ButtonMargin)
    val largest = MaterialTheme.typography.labelLarge.fontSize

    // From the right, so that the last stay put as others come and go
    Row(modifier.widthIn(max = room), Arrangement.spacedBy(Gap, Alignment.End), Alignment.CenterVertically) {
        presses.zip(widths) { press, words ->
            if (press.key != null) {
                LitKey(press.key, press.onClick.takeIf { press.live }, Modifier.size(KeySize).alone())
                return@zip
            }

            if (press.isOnlyRoom) {
                Spacer(Modifier.width(maxOf(words + margin * 2, ButtonWidth)))
                return@zip
            }

            // As much of the line as its words need of it, so that all of them shrink alike
            val fit = Modifier.drawnAs(press).testTag(press.tag).unread(press.unread).weight((words + margin * 2).value, fill = false).widthIn(min = ButtonWidth).draining(press.timer)
            val margins = PaddingValues(horizontal = margin)
            val label: @Composable RowScope.() -> Unit = { SizedText(press.words, softWrap = false, maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = largest)) }

            val ahead = LocalPremoves.current.look(press.move)

            if (ahead != null) Button(press.onClick, fit, press.live, colors = ahead.first, border = ahead.second, contentPadding = margins, content = label) else if (press.lesser) OutlinedButton(press.onClick, fit, press.live, contentPadding = margins, content = label) else Button(press.onClick, fit, press.live, colors = ButtonDefaults.buttonColors().of(press.say?.color), contentPadding = margins, content = label)
        }
    }
}

/** The ways to turn a board, each over the one that undoes it, in no more than so much [room]. */
@Composable
private fun Swings(ways: List<Press>, room: Dp) = CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
    val largest = MaterialTheme.typography.labelLarge.fontSize

    Row(Modifier.width(min(room, SwingsWidth)), Arrangement.spacedBy(Gap)) {
        ways.chunked(2).forEach { pair ->
            Column(Modifier.weight(1f), Arrangement.spacedBy(Gap)) {
                pair.forEach { way ->
                    OutlinedButton(way.onClick, Modifier.fillMaxWidth().height(LeastButton), contentPadding = PaddingValues(horizontal = ButtonMargin.start)) {
                        SizedText(way.words, softWrap = false, maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = largest))
                    }
                }
            }
        }
    }
}

/** All that the seats here can do beside a board that has nothing else of the table around it, one under another. */
@Composable
internal fun WordsBeside(ui: TableUi, touches: Touches, modifier: Modifier) {
    val watching = if (ui.watching == null) "" else stringResource(R.string.table_watching)
    val waiting = ui.holdupWords().ifEmpty { watching }

    Column(modifier, Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        if (waiting.isNotEmpty()) Fitted(waiting, MaterialTheme.typography.labelMedium, lines = waiting.count { it == ' ' } + 1, Modifier.semantics { liveRegion = LiveRegionMode.Polite }.background(WordGround, WordShape).padding(horizontal = 6.dp, vertical = 4.dp))
        for (seat in ui.seats.filter { it.here }) {
            val offer = touches.offers.getValue(seat.seat)
            val onMove = { move: Move -> touches.onMove(seat.seat, move) }

            for (press in listOfNotNull(resigning(offer, onMove)) + offer.says.map { Press(LocalWording.current.of(it.word), offer, it, onMove) } + turns(offer) { touches.onChoose(seat.seat, it) } + wanted(offer, onMove) + presses(seat, ui, offer, onMove)) WordButton(press)
        }
        // Which a seat that is here has among its own
        if (ui.watching != null) ui.holdup?.let { WordButton(Press(it.wayOut, lesser = true, onClick = it.onWayOut)) }
        ui.peek?.let { key(it.presses) { PeekButton(it) } }
    }
}

private val WordShape = RoundedCornerShape(12.dp)
private val WordGround = Color(0xE617181B)
private val WordEdge = Color.White.copy(alpha = 0.35f)

/** Words no larger than they have the width for. */
@Composable
internal fun Fitted(words: String, style: TextStyle, lines: Int, modifier: Modifier = Modifier) =
    SizedText(words, modifier, style = style, textAlign = TextAlign.Center, softWrap = lines > 1, maxLines = lines, autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize))

/** As large as any other, with the first of several words over what may be a name. */
@Composable
private fun WordButton(press: Press) {
    val (over, words) = press.words.split(' ', limit = 2).let { if (press.say == null || it.size == 1) "" to press.words else it.first() to it.last() }

    Column(
        Modifier.fillMaxWidth().height(48.dp).testTag(press.tag).clip(WordShape).background(WordGround).border(1.dp, WordEdge, WordShape).clickable(enabled = press.live, role = Role.Button, onClick = press.onClick).padding(horizontal = 6.dp),
        Arrangement.Center,
        Alignment.CenterHorizontally,
    ) {
        if (over.isNotEmpty()) Text(over, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Fitted(words, MaterialTheme.typography.titleSmall, lines = if (over.isEmpty()) 2 else 1)
    }
}

fun seatTag(seat: Seat) = "seat:${seat.index}"

fun buttonTag(move: Move) = "button:$move"

@Composable
private fun TableView.taking(take: Move.Take) = take.word?.let(LocalWording.current::of) ?: stringResource(if (take.to.seat == null) R.string.table_move else R.string.table_take, named(take.from)).trim()

@Composable
private fun TableUi.playing(play: Move.Play, by: Seat): String = play.word?.let { word -> LocalWording.current.of(word) + if (play.isSpelled) " ${view.spelled(play)}" else "" } ?: when {
    // From one pile of a seat's own to another, cards are laid out rather than played
    play.to.seat == by && play.from.seat == by && view.pile(play.to)?.place != PilePlace.InMiddle -> stringResource(R.string.table_lay, view.named(play.to)).trim()
    else -> destination(play, by)?.let { stringResource(R.string.table_play_to, it) } ?: stringResource(R.string.table_play)
}

private fun TableView.spelled(play: Move.Play) = play.positions.joinToString("") { "${this[PiecePlace(play.from, it)]}" }.shown()

/** What a button calls the pile that cards are played to [by] a seat, if it has anything on screen to call it by. */
fun TableUi.destination(play: Move.Play, by: Seat): String? {
    val pile = view.pile(play.to)?.takeIf { it.place != PilePlace.InMiddle }

    // Every seat's pile goes by the same name, so another seat's is told by whose it is
    return pile?.let { seats.firstOrNull { it.seat == play.to.seat && it.seat != by }?.name ?: view.named(play.to).takeIf { pile.isNamed } }
}

/** What the move a seat has set aside is called: by what it plays where that has a short name, then by its word, by the space of a board it goes to, or as its button would. */
@Composable
private fun TableUi.naming(move: Move, by: Seat): String = when (move) {
    is Move.Say -> LocalWording.current.of(move.word)
    is Move.Roll -> stringResource(R.string.table_roll)
    is Move.Flip -> view.turning(move)
    is Move.Take -> view.taking(move)
    is Move.Play -> {
        val played = move.pieces.mapNotNull { view[it] }
        val space = view.pile(move.to)?.takeIf { it.place is PilePlace.Cell && move.word == null }

        when {
            played.isNotEmpty() && played.all { it is Card || it is ColorCard || it is Domino } -> played.joinToString(" ").withPlainSuits()
            space != null -> LocalWording.current.of(space.label).ifEmpty { stringResource(R.string.table_move, "").trim() }
            else -> playing(move, by)
        }
    }
    else -> ""
}

/** A card turned into a hand is drawn. */
@Composable
private fun TableView.turning(turn: Move.Flip) = turn.word?.let(LocalWording.current::of) ?: stringResource(if (pile(turn.to)?.layout == PileLayout.SPREAD) R.string.table_draw else R.string.table_turn)

/** What the game calls a pile, as the name reads inside a sentence. */
private fun TableView.named(id: PileId) = pile(id)?.label.orEmpty().lowercase()
