package com.sqftware.gamenight.ui.table

import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.rubbed
import com.sqftware.gamenight.table.Drawing
import com.sqftware.gamenight.table.Filings
import com.sqftware.gamenight.table.Groomed
import com.sqftware.gamenight.table.Grooming
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.ui.pieces.PictureSheet
import com.sqftware.gamenight.ui.pieces.put
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// All as in the page's filings.js, in millimeters across the window of the card and down it, or in widths of the card

private const val WIDE = Grooming.WIDE.toFloat()
private const val HIGH = Grooming.HIGH.toFloat()

/** How wide the window is and how high the title over it, and what is left of the card around it. */
private const val WINDOW = 0.955f
private const val TITLE = 254 / 1080f
private const val AROUND = (1 - WINDOW) / 2

private val Yellow = Color(0xFFE2D51D)
private val Edging = Color(0xFF23221F)
private val Corners = RoundedCornerShape(12.dp)

/** How thick a filing is, and where its shadow falls and how dark. Its shades take turns. */
private const val THICK = 0.26f
private val Shadow = Color(0x47281414)
private val Cast = Offset(0.18f, 0.26f)
private val Shades = listOf(Color(0xFF121110), Color(0xFF24221F), Color(0xFF3B3833)).map { it.toArgb() }

/** The magnet of whoever is here, and those of everyone else in turn, in the shape of the toy's: how far around and how long, and how far it leans, in degrees. */
private val Own = Color(0xFFC8202E)
private val Others = listOf(0xFF1F62B5, 0xFF2D8A46, 0xFFE08A1E, 0xFF7B3FA0, 0xFF13808A, 0xFFC2418C, 0xFF6B4A2B).map(::Color)
private const val AROUND_IT = 3.2f
private const val LONG = 26f
private const val LEANS = -24f

/** How far above a finger its magnet is, for it to be seen, and how far that goes for the next point of its stroke. */
private val Above = 46.dp
private const val APART = 2.4f

/** How much of the way to where it is now someone else's magnet goes in a frame, since word of it comes in bursts. */
private const val EASES = 0.35f

/** How much of a frame the filings may take, in nanoseconds: more while they are still catching up, when nothing can be done with them. */
private const val IN_TIME = 5_000_000L
private const val IN_TIME_BEHIND = 12_000_000L

/** In how many seconds an example draws what is new in it. */
private const val DRAWS = 1.5f

/** A shake: for how long the card goes from side to side and how far, how much later than the first the last hair starts to fall, and how long each takes, in seconds. */
private const val SWAYS = 0.45f
private const val SWAY = 1.6f
private const val LAST_FALLS = 0.3f
private const val FALLS = 0.42f

/** How fast a magnet goes, in millimeters a second, to be heard as loud and as quick as recorded, and how much of that anyone else's is. The slowest that is heard. */
private const val DRAGGED = 150f
private const val SOMEONE_ELSES = 0.2f
private const val UNHEARD = 3f

private val title = PictureSheet(R.drawable.willytitle)
private val face = PictureSheet(R.drawable.willyface)

/** Wooly Willy's card, with the hair that everyone's magnets move. */
internal val FilingsBoard = Whole(TITLE + WINDOW * HIGH / WIDE + AROUND) { pile, ui, _, modifier -> Card(pile, ui, modifier) }

/** Where on a card so [wide] the window is, and how large a millimeter in it. */
private class CardPlan(wide: Float) {
    val window = Rect(Offset(AROUND, TITLE) * wide, Size(WINDOW, WINDOW * HIGH / WIDE) * wide)
    val unit = window.width / WIDE

    /** Where in the window a place on the card is, or the nearest to it that is. */
    fun held(at: Offset) = ((at - window.topLeft) / unit).let { Offset(it.x.coerceIn(0f, WIDE), it.y.coerceIn(0f, HIGH)) }

    /** Where on the card a place in the window is. */
    fun onCard(at: Offset) = window.topLeft + at * unit
}

/** Where a place in the window of a card so [wide] is on it. */
internal fun windowAt(x: Float, y: Float, wide: Float): Offset = CardPlan(wide).onCard(Offset(x, y))

/**
 * The filings of the card numbered [sheet] as they move on this screen, whose player's magnet is that of the [hand]. They drop from where they
 * were on the card [before], which has just been shaken.
 */
private class CardInView(private val sheet: Int, private val hand: Int?, before: CardInView?) {
    private val groomed = Groomed(sheet, hand)

    /** Counts what is to be seen here that no drawing tells of, and what is to be drawn again. */
    var touches by mutableIntStateOf(0)
        private set
    var ticks by mutableIntStateOf(0)
        private set

    /** Where the magnet here is, and up to where its stroke is told of. */
    private var finger: Offset? = null
    private var told = Offset.Zero

    /** Where each magnet is seen that is down, and how fast the loudest of them goes. */
    private val magnets = mutableMapOf<Int, Offset>()
    private var speed = 0f

    private var fall = before?.let { Fall(it.groomed, groomed) }
    private var at = 0L

    /** How much of an example's drawing it has come to, and how much more it does in a second. */
    private var drawn = 0
    private var goal = 0
    private var pace = 0f

    private val corners = FloatArray(8 * Grooming.COUNT)
    private val shades = IntArray(4 * Grooming.COUNT) { Shades[it / 4 % Shades.size] }
    private val triangles = ShortArray(6 * Grooming.COUNT) { (it / 6 * 4 + Triangles[it % 6]).toShort() }

    /** Shows all of a [drawing] at once. */
    fun catchUp(drawing: Drawing) {
        drawn = drawing.size
        goal = drawn
        groomed.tell(drawing)
        while (groomed.isMoving) groomed.tick()
    }

    fun put(down: Offset, draw: (List<Int>) -> Unit) {
        if (groomed.isFarBehind || fall != null) return

        finger = down
        // First, since the last stroke may have been cut short
        go(down, listOf(Drawing.LIFT, point(down)), draw)
    }

    fun move(to: Offset, draw: (List<Int>) -> Unit) {
        if (finger == null) return

        finger = to
        touches++
        if ((to - told).getDistance() >= APART) go(to, listOf(point(to)), draw)
    }

    fun lift(draw: (List<Int>) -> Unit) = finger?.let {
        finger = null
        go(it, listOfNotNull(point(it).takeIf { _ -> it != told }, Drawing.LIFT), draw)
    }

    private fun point(at: Offset) = Grooming.point(at.x.toDouble(), at.y.toDouble())

    private fun go(to: Offset, entries: List<Int>, draw: (List<Int>) -> Unit) {
        told = to
        touches++
        entries.forEach(groomed::draw)
        draw(entries)
    }

    /** Nothing more is drawn on it. */
    fun end() {
        finger = null
        groomed.forget()
        touches++
    }

    /** Goes on to the frame at [now], with as much of the [drawing] as the host has told, or for an example at the pace that it was drawn, and [keep]s what is heard of it going. Says whether there is more to come. */
    fun tick(now: Long, drawing: Drawing, isExample: Boolean, keep: (part: Float) -> Unit): Boolean {
        val passed = if (at == 0L) 0f else (now - at) / 1e9f
        at = now

        if (isExample) {
            if (drawing.size > goal) pace = (drawing.size - drawn) / DRAWS
            goal = drawing.size
            drawn = min(drawn + ceil(pace * passed).toInt(), goal)
        } else {
            drawn = drawing.size
        }
        groomed.tell(if (drawn == drawing.size) drawing else Drawing(drawing.done.take(drawn)))

        val since = System.nanoTime()
        val inTime = if (groomed.isFarBehind) IN_TIME_BEHIND else IN_TIME
        groomed.tick { System.nanoTime() - since < inTime }

        val fastest = follow(passed)
        speed += (fastest - speed) * EASES
        if (speed < UNHEARD) speed = 0f
        keep(speed / DRAGGED)

        fall?.let { it.since += passed; if (it.isOver) fall = null }
        ticks++
        return (groomed.isMoving || drawn < goal || speed > 0 || fall != null).also { if (!it) at = 0 }
    }

    /** Moves each magnet that is down, and says how fast the loudest went for as long as has [passed]. */
    private fun follow(passed: Float): Float {
        var fastest = 0f

        for (one in 0 until Drawing.MOST_HANDS) {
            val goes = if (one == hand) finger else groomed.magnet(one)?.takeIf { it.isDown }?.let { Offset(it.x.toFloat(), it.y.toFloat()) }

            if (goes == null) {
                magnets -= one
                continue
            }
            val was = magnets[one]
            val seen = if (was == null || one == hand) goes else lerp(was, goes, EASES)
            magnets[one] = seen
            if (was != null && passed > 0) fastest = max(fastest, (seen - was).getDistance() / passed * if (one == hand) 1f else SOMEONE_ELSES)
        }

        return fastest
    }

    /** How far aside the card is, as it is shaken. */
    val aside: Float get() = fall?.aside ?: 0f

    /** Draws them on a canvas whose units are millimeters. */
    fun drawFilings(canvas: Canvas) {
        val shifts = magnets.mapNotNull { (hand, seen) -> groomed.magnet(hand)?.takeIf { it.isDown }?.let { it to Offset(seen.x - it.x.toFloat(), seen.y - it.y.toFloat()) } }
        val shown = groomed.shown
        val fall = fall

        for (i in 0 until Grooming.COUNT) {
            var x = groomed.x(i)
            var y = groomed.y(i)
            // Not an iterator for each filing in each frame
            for (at in shifts.indices) {
                val (magnet, shift) = shifts[at]
                val goes = shown.goesWith(magnet, i)
                x += shift.x * goes
                y += shift.y * goes
            }
            if (fall != null) {
                val done = fall.done(i)
                x = lerp(fall.x[i], x, done)
                y = lerp(fall.y[i], y, done)
            }

            val alongX = shown.c[i] * Grooming.LONG.toFloat() / 2
            val alongY = shown.s[i] * Grooming.LONG.toFloat() / 2
            val acrossX = -shown.s[i] * THICK / 2
            val acrossY = shown.c[i] * THICK / 2
            corner(4 * i, x - alongX - acrossX, y - alongY - acrossY)
            corner(4 * i + 1, x + alongX - acrossX, y + alongY - acrossY)
            corner(4 * i + 2, x + alongX + acrossX, y + alongY + acrossY)
            corner(4 * i + 3, x - alongX + acrossX, y - alongY + acrossY)
        }

        canvas.save()
        canvas.translate(Cast.x, Cast.y)
        canvas.drawVertices(Canvas.VertexMode.TRIANGLES, corners.size, corners, 0, null, 0, null, 0, triangles, 0, triangles.size, Dark)
        canvas.restore()
        canvas.drawVertices(Canvas.VertexMode.TRIANGLES, corners.size, corners, 0, null, 0, shades, 0, triangles, 0, triangles.size, Plain)
    }

    private fun corner(at: Int, x: Float, y: Float) {
        corners[2 * at] = x
        corners[2 * at + 1] = y
    }

    /** Whose magnets are down and where, with the one here last, over the others. */
    val wands get() = magnets.entries.sortedBy { it.key == hand }
}

/** How the filings drop from where they were on one card to where they are on the next: each to about as far across as it was, some later than others. */
private class Fall(from: Groomed, to: Groomed) {
    val x = FloatArray(Grooming.COUNT)
    val y = FloatArray(Grooming.COUNT)
    var since = 0f

    val isOver: Boolean get() = since >= LAST_FALLS + FALLS
    val aside: Float get() = SWAY * sin(since * 40) * max(0f, 1 - since / SWAYS)

    init {
        val were = (0 until Grooming.COUNT).sortedBy(from::x)
        (0 until Grooming.COUNT).sortedBy(to::x).forEachIndexed { rank, i ->
            x[i] = from.x(were[rank])
            y[i] = from.y(were[rank])
        }
    }

    /** How much of its way one has gone. */
    fun done(i: Int): Float = ((since - i % LATER / LATER.toFloat() * LAST_FALLS) / FALLS).coerceIn(0f, 1f).let { it * it }
}

/** In how many turns the hair falls. */
private const val LATER = 97

private val Triangles = intArrayOf(0, 1, 2, 0, 2, 3)
private val Dark = Paint().apply { color = Shadow.toArgb() }
private val Plain = Paint().apply { color = Color.White.toArgb() }

@Composable
private fun Card(pile: PileView, ui: TableUi, modifier: Modifier) {
    val sheet = (pile.pieces.firstOrNull() as? Filings)?.number ?: return
    val hand = if (ui.isExample) null else ui.seats.firstOrNull { it.here }?.seat?.index
    val isOwn = hand != null && ui.view.draws == sheet
    val last = remember { arrayOfNulls<CardInView>(1) }
    val card = remember(sheet, hand) { CardInView(sheet, hand, last[0]).also { last[0] = it } }
    val drawings by rememberUpdatedState(ui.drawings)
    val keep by rememberUpdatedState(LocalKept.current)
    val resources = LocalResources.current
    val pictures = listOf(title, face).map { it to it.read(resources) }
    val measurer = rememberTextMeasurer()
    val names = ui.seats.associate { it.seat.index to it.name }

    fun drawing() = drawings.all.value[sheet] ?: Drawing()
    fun colorOf(one: Int) = if (one == (hand ?: 0)) Own else Others[one % Others.size]

    LaunchedEffect(card) {
        if (ui.isExample) withContext(Dispatchers.Default) { card.catchUp(drawing()) }

        snapshotFlow { drawing().size to card.touches }.collect {
            do {
                val goesOn = withFrameNanos { now -> card.tick(now, drawing(), ui.isExample) { part -> min(part, 1f).let { keep(Cue.FILINGS_DRAGGED, sqrt(it), rubbed(it.toDouble()).toFloat()) } } }
            } while (goesOn)
        }
    }

    DisposableEffect(card) { onDispose { keep(Cue.FILINGS_DRAGGED, 0f, 1f) } }

    LaunchedEffect(card, isOwn) { if (hand != null && !isOwn) card.end() }

    val combing = if (!isOwn) Modifier else Modifier.systemGestureExclusion().pointerInput(card) {
        val draw = { entries: List<Int> -> drawings.draw(sheet, entries) }
        val plan = CardPlan(size.width.toFloat())
        fun held(at: Offset) = plan.held(at - Offset(0f, Above.toPx()))

        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            if (!drawing().isFull) card.put(held(down.position), draw)

            try {
                do {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break

                    if (change.positionChanged()) (change.historical.map { it.position } + change.position).forEach { card.move(held(it), draw) }
                    change.consume()
                } while (change.pressed)
            } finally {
                card.lift(draw)
            }
        }
    }

    Box(
        modifier
            .testTag(pileTag(pile.id))
            .semantics { contentDescription = pile.label.shown() }
            .shadow(6.dp, Corners)
            .then(combing)
            .drawBehind {
                card.ticks
                val plan = CardPlan(size.width)

                drawRect(Yellow)
                translate(left = card.aside * plan.unit) {
                    val (printed, bald) = pictures
                    put(printed.first, printed.second, Rect(Offset.Zero, Size(size.width, size.width * TITLE)))
                    plan.window.inflate(3.dp.toPx()).let { drawRect(Edging, it.topLeft, it.size) }
                    put(bald.first, bald.second, plan.window)

                    withTransform({
                        translate(plan.window.left, plan.window.top)
                        scale(plan.unit, plan.unit, Offset.Zero)
                    }) {
                        drawIntoCanvas { card.drawFilings(it.nativeCanvas) }
                    }
                }
                for ((one, at) in card.wands) wand(plan.onCard(at), plan.unit, colorOf(one))
                for ((one, at) in card.wands) if (one != hand) names[one]?.let { name(it, plan.onCard(at), plan.unit, colorOf(one), measurer) }
            },
    )
}

/** A ribbed magnet of the toy, with its near end [at] that place, a millimeter so large. */
private fun DrawScope.wand(at: Offset, unit: Float, color: Color) = withTransform({
    translate(at.x, at.y)
    rotate(LEANS, Offset.Zero)
    scale(unit, unit, Offset.Zero)
}) {
    val round = Size(2 * AROUND_IT, 0.9f * AROUND_IT)
    val shape = Path().apply {
        arcTo(Rect(Offset(-AROUND_IT, LONG - round.height / 2), round), 180f, -180f, forceMoveTo = true)
        arcTo(Rect(Offset(-AROUND_IT, -round.height / 2), round), 0f, -180f, forceMoveTo = false)
        close()
    }

    drawPath(shape, color)
    withTransform({ clipPath(shape) }) {
        for (rib in -RIBS..RIBS) {
            val middle = AROUND_IT * sin(rib / (RIBS + 0.5f) * PI.toFloat() / 2)
            drawRect(if (rib % 2 == 0) Color.Black.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.13f), Offset(middle - AROUND_IT * 0.06f, -AROUND_IT), Size(AROUND_IT * 0.13f, LONG + 2 * AROUND_IT))
        }
        drawRect(Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.4f), 0.35f to Color.White.copy(alpha = 0.3f), 1f to Color.Black.copy(alpha = 0.45f), startX = -AROUND_IT, endX = AROUND_IT), Offset(-AROUND_IT, -AROUND_IT), Size(2 * AROUND_IT, LONG + 2 * AROUND_IT))
    }
}

/** How many ribs a magnet has to either side of the middle one. */
private const val RIBS = 4

/** The [name] of whoever has the magnet [at] that place, beside it. */
private fun DrawScope.name(name: String, at: Offset, unit: Float, color: Color, measurer: TextMeasurer) {
    val text = measurer.measure(name, TextStyle(Color.White, 13.sp, FontWeight.Bold), TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = (size.width / 3).toInt()))
    val room = Offset(7.dp.toPx(), 2.dp.toPx())
    val box = Size(text.size.width + 2 * room.x, text.size.height + 2 * room.y)
    val corner = Offset((at.x + AROUND_IT * unit + 5.dp.toPx()).coerceAtMost(size.width - box.width), (at.y + 14.dp.toPx()).coerceIn(0f, size.height - box.height))

    drawRoundRect(color, corner, box, CornerRadius(box.height / 2))
    drawText(text, topLeft = corner + room)
}
