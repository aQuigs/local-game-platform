package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.heard
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.platform.Softly
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.BlockTower
import com.sqftware.gamenight.table.BlockTower.Stage
import com.sqftware.gamenight.table.Feel
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Stacking
import com.sqftware.gamenight.table.WoodBlock.Companion.LONG
import com.sqftware.gamenight.table.WoodBlock.Companion.THICK
import com.sqftware.gamenight.table.WoodBlock.Companion.WIDE
import com.sqftware.gamenight.ui.pieces.PictureSheet
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlinx.coroutines.flow.collectLatest

// All as in the page's blocktower.js: lengths of the tower are in millimeters to the right, away and up from the middle of the table, and those on the
// screen in dp

/** How far a finger goes before it drags rather than taps, and how far around a block it still means it. */
private const val SLOP = 6f
private const val NEARBY = 9f

/** How wide the tower is with a block out on either side, and how much of the board that is while one is taken, and while it is laid. */
private const val ACROSS = 106.0
private const val TAKES = 0.68
private const val LAYS = 0.56

/** How much is seen from top to bottom, in degrees, and in radians from how far around the tower at first, and from how high up as a block is taken, as it is laid and as the tower falls. */
private const val FOV = 24f
private const val AROUND = 0.72
private const val LOW = 0.3
private const val HIGH = 0.72
private const val HEAP = 0.45

/**
 * How far a finger turns the table that goes all across it, in radians, and what of the way to where it is to be seen from it goes in a tick, around and any
 * other way. As the tower falls it takes so many ticks to set off, and looks so many seconds ahead, or it would get to where blocks land after them.
 */
private const val TURNS = 2.6
private const val SWINGS = 0.35
private const val MOVES = 0.12
private const val SETS_OFF = 12.0
private const val LEADS = 0.2

/** How much of the table is seen under the tower, and of the room over it, and how near to where it is to be seen from is there. */
private const val OFF = 34.0
private const val HEADROOM = 26.0
private const val SOONEST = 0.002

private const val TICK_NANOS = (Stacking.TICK * 1e9).toLong()

/** How many ticks blocks are seen on their way to where the host shows them. */
private const val GLIDES = GLIDE_MILLIS / (1000 * Stacking.TICK)

/** How quick wood that slides is heard at its softest, of as recorded, and how much quicker at its loudest. */
private const val SLOWEST = 0.85f
private const val QUICKER = 0.35f

/** How loud wood that slides is heard at its loudest, of as recorded, which is about as loud as a block that is laid. */
private const val LOUDEST = 0.3f

private val Corners = RoundedCornerShape(12.dp)
private val sheet = PictureSheet(R.drawable.jenga)

/** All the width and height there is. */
internal val BlockTowerBoard = Whole(aspect = 3f, isAsWide = true) { pile, ui, touches, modifier -> Towering(pile, ui, touches, modifier) }

/** Where the tower is looked at from: [around] it and from [above], at the height [look] over a place of the table, with so many dp to a millimeter. */
private data class Viewpoint(val around: Double, val above: Double, val look: Double, val scale: Double, val x: Double = 0.0, val y: Double = 0.0) {
    fun toward(to: Viewpoint, by: Double) = Viewpoint(
        around + (to.around - around) * SWINGS,
        above + (to.above - above) * by,
        look + (to.look - look) * by,
        scale + (to.scale - scale) * by,
        x + (to.x - x) * by,
        y + (to.y - y) * by,
    )

    fun isAt(to: Viewpoint): Boolean {
        fun isNear(one: Double, other: Double) = abs(one - other) < SOONEST * maxOf(1.0, abs(other))

        return isNear(around, to.around) && isNear(above, to.above) && isNear(look, to.look) && isNear(scale, to.scale) && isNear(x, to.x) && isNear(y, to.y)
    }

    fun camera(size: Size): CourtCamera {
        val far = size.height / 2 / tan(FOV / 2 * PI / 180) / scale
        val out = cos(above) * far

        return CourtCamera(Aloft((x + sin(around) * out).toFloat(), (y - cos(around) * out).toFloat(), (look + sin(above) * far).toFloat()), Aloft(x.toFloat(), y.toFloat(), look.toFloat()), FOV, size)
    }
}

/** A way a block goes, on the table and as it is [seen] on the screen for each millimeter. */
private class Way(val x: Double, val y: Double, val seen: Offset) {
    fun isAlong(drag: Offset) = abs(seen.x * drag.x + seen.y * drag.y) / seen.getDistance()

    /** How far along it a [drag] goes, in millimeters. */
    fun part(drag: Offset) = ((seen.x * drag.x + seen.y * drag.y) / (seen.x * seen.x + seen.y * seen.y)).toDouble()
}

/** A block being pulled a [main] way, and a little the [other]: how much farther it goes than the finger, how far it has come on by itself, and where the hand has it. */
private class Pull(val main: Way, val other: Way, val gear: Double) {
    var crept = 0.0
    var x = 0.0
    var y = 0.0
}

/** A finger on the board: where it came down, or began to drag, and [picked] what, if it may take that. [sight] is how the tower was seen then. */
private class Finger(var from: Offset, val sight: Viewpoint, val picked: Touched?) {
    var at = from
    var isDrag = false
    var pull: Pull? = null

    /** How far from what is under it the block goes that it carries. */
    var over: Pair<Double, Double>? = null
}

/** How the tower is seen on this screen, and moved by it while it is in the hand of a player here, and as it falls, which is not told. */
private class TowerInView(private var shows: BlockTower) {
    var size by mutableStateOf(Size.Zero)

    /** Where the left and the right edge of the screen are, from the left of the board. */
    var edges = 0f..0f

    /** Whether anything still moves, and how many ticks it has. */
    var isAwake by mutableStateOf(true)
    var ticks by mutableIntStateOf(0)
        private set

    private var hear: (Heard) -> Unit = {}
    private var keep: (Heard, Float, Float) -> Unit = { _, _, _ -> }
    private var tell: ((BlockTower) -> Unit)? = null

    /** The tower as this screen moves it by itself, and what was heard of it last, or else its blocks are where the host shows them. */
    private var own: Stacking? = null
    private var heard = shows
    private var blocks = shows.blocks()

    /** How loud its wood is heard to slide, in percent, and for how many more ticks its blocks are on their way to where the host shows them. */
    private var rubs = 0
    private var coming = 0.0

    private var around = AROUND
    private var sight: Viewpoint? = null

    /** How high up a finger has asked to look in this turn. */
    private var wanted: Double? = null
    private var finger: Finger? = null

    private val stage get() = own?.stage ?: shows.stage
    private val high get() = shows.levels.size * THICK

    /** The tower as its host [shows] it now, in the hand of a player here if there is anyone to [tell] what becomes of it. */
    fun show(shows: BlockTower, hear: (Heard) -> Unit, keep: (Heard, Float, Float) -> Unit, tell: ((BlockTower) -> Unit)?) {
        if (shows.turn != this.shows.turn) {
            wanted = null
            finger = null
        }
        // Nothing slides as a board opens, or as the same is shown once more, as after a line was down
        if (shows.told != this.shows.told || shows.turn != this.shows.turn) coming = GLIDES
        if (shows !== this.shows || (tell == null) != (this.tell == null)) isAwake = true
        this.shows = shows
        this.hear = hear
        this.keep = keep
        this.tell = tell

        val own = own
        if (tell == null && shows.stage != Stage.FELL) this.own = null else if (own == null || own.turn != shows.turn || own.told < shows.told) begin(shows)
    }

    /** Has this screen move the tower by itself from now on, from how it is told. */
    private fun begin(piece: BlockTower) {
        own = Stacking(piece).also {
            heard = it.heard
            blocks = it.blocks
        }
    }

    /** Has the blocks lie where they are seen on their way to where the host shows them, unless this screen moves them. */
    fun lie(told: List<List<Int>>) {
        if (own == null) blocks.zip(told) { block, at -> block.put(at) }
    }

    /**
     * Where it is to be looked at from: from the side, as near as fits, as a block is taken, at the one in hand if it is another player's; from above as it is
     * laid; and once it falls all that still stands and all of the heap but the few that went the farthest, though never without any that fell, and never
     * nearer again.
     */
    private fun goal(): Viewpoint {
        val across = minOf(size.width, size.height).toDouble()

        return when (stage) {
            Stage.FELL -> {
                val places = blocks.map { it.ahead(LEADS) }
                val x = places.sumOf { it.first } / places.size
                val y = places.sumOf { it.second } / places.size
                val far = places.map { hypot(it.first - x, it.second - y) }.sorted()
                val fallen = blocks.filter { it.z < shows.rest[it.at][2] / BlockTower.FINE - BlockTower.DROPS }
                val wide = maxOf(far[far.size - 7], fallen.minOfOrNull { hypot(it.x - x, it.y - y) } ?: 0.0)
                val tall = blocks.maxOf { it.z }
                val scale = minOf(across / (1.8 * wide + 130), size.height / (tall + 130))

                Viewpoint(around, HEAP, look = maxOf(40.0, tall / 2), minOf(scale, sight?.scale ?: scale), x, y)
            }

            Stage.TAKE -> {
                val scale = across * TAKES / ACROSS
                val seen = size.height / scale / 2
                val least = minOf(high / 2, seen - OFF)
                val most = maxOf(high / 2, high + HEADROOM - seen)
                val another = if (tell == null) shows.held?.let { blocks[it].z } else null

                Viewpoint(around, LOW, (wanted ?: another ?: most).coerceIn(least, most), scale)
            }

            else -> Viewpoint(around, HIGH, high - 6, across * LAYS / ACROSS)
        }
    }

    fun touch(at: Offset) {
        val own = own
        val seen = sight ?: return
        val isTaking = tell != null && own?.stage == Stage.TAKE && !own.isHeld

        finger = Finger(at, goal(), if (own != null && isTaking) meant(own, seen.camera(size), at) else null)
        isAwake = true
    }

    fun move(at: Offset) {
        finger?.at = at
    }

    /** The finger is [lifted][isLifted], or taken away, as by another app, which lays nothing down. */
    fun lift(isLifted: Boolean) {
        val finger = finger ?: return
        val own = own

        this.finger = null
        if (finger.isDrag && (isLifted || stage == Stage.TAKE)) own?.release() else if (isLifted && finger.picked != null && own != null) tap(own, finger.picked)
    }

    /** What a finger there means: the block under it, or the nearest beside it, that may be taken. */
    private fun meant(own: Stacking, camera: CourtCamera, at: Offset): Touched? = (listOf(Offset.Zero) + List(8) { Offset(cos(it * PI / 4).toFloat(), sin(it * PI / 4).toFloat()) * NEARBY })
        .firstNotNullOfOrNull { aside -> touched(blocks, camera.eye, camera.toward(at + aside))?.takeIf { own.mayTake(it.block) } }

    /** Presses a block lightly where it was touched, straight in, or one that is touched on its top along its long side. */
    private fun tap(own: Stacking, picked: Touched) {
        val axis = if (picked.face == 2) 0 else picked.face
        val side = if (picked.grip[axis] < 0) -1 else 1
        val axes = blocks[picked.block].axes

        own.hold(picked.block, picked.grip)
        own.tap(-axes[3 * axis] * side, -axes[3 * axis + 1] * side)
    }

    /** Begins to pull a block the way a finger sets off: along its long side, or out sideways by its long face. */
    private fun grab(own: Stacking, finger: Finger, picked: Touched, camera: CourtCamera) {
        val block = blocks[picked.block]
        val drag = finger.at - finger.from
        fun point(axis: Int) = listOf(block.x, block.y, block.z).mapIndexed { c, middle ->
            (middle + picked.grip.indices.sumOf { picked.grip[it] * block.axes[3 * it + c] } + if (axis >= 0 && c < 2) block.axes[3 * axis + c] else 0.0).toFloat()
        }.let { (x, y, z) -> camera.see(x, y, z) }
        val (along, aside) = List(2) { Way(block.axes[3 * it], block.axes[3 * it + 1], point(it) - point(-1)) }
        val isAside = picked.face == 1 && aside.isAlong(drag) > along.isAlong(drag) * 1.03f
        val main = if (isAside) aside else along
        val isRight = main.seen.x * main.part(drag) > 0
        val room = (if (isRight) edges.endInclusive - finger.at.x else finger.at.x - edges.start) - Feel.BRINK

        finger.pull = Pull(main, if (isAside) along else aside, gear = ((if (isAside) WIDE else LONG) / maxOf(room / abs(main.seen.x), 1f)).coerceIn(1.0, Feel.GEARS))
        finger.from = finger.at
        finger.isDrag = true
        own.hold(picked.block, picked.grip)
    }

    /** Has the block go with the finger, and on by itself while that rests at an edge of the screen. */
    private fun pull(own: Stacking, finger: Finger, pull: Pull) {
        val drag = finger.at - finger.from
        val far = pull.main.part(drag)
        val edge = if (finger.at.x > edges.endInclusive - Feel.BRINK) 1 else if (finger.at.x < edges.start + Feel.BRINK) -1 else 0

        pull.crept = (pull.crept + edge * sign(pull.main.seen.x) * Feel.CREEP * Stacking.TICK).coerceIn(-LONG, LONG)
        val along = far * pull.gear + pull.crept
        val aside = (pull.other.part(drag - pull.main.seen * far.toFloat()) * Feel.ASIDE).coerceIn(-Feel.ASIDE_MOST, Feel.ASIDE_MOST)
        pull.x += (pull.main.x * along + pull.other.x * aside - pull.x) * Feel.FOLLOWS
        pull.y += (pull.main.y * along + pull.other.y * aside - pull.y) * Feel.FOLLOWS
        own.drag(pull.x, pull.y)
    }

    /** Has what is carried go as far over the top as the finger goes there. */
    private fun carry(own: Stacking, finger: Finger, camera: CourtCamera) {
        val way = camera.toward(finger.at)
        val by = (high - camera.eye.z) / way.z
        val x = camera.eye.x + way.x * by
        val y = camera.eye.y + way.y * by
        val over = finger.over ?: (own.over.first - x to own.over.second - y).also { finger.over = it }

        finger.isDrag = true
        own.aim(over.first + x, over.second + y)
    }

    /** Turns the table under the finger, and looks higher up or lower down. */
    private fun turn(finger: Finger) {
        val drag = finger.at - finger.from

        around = finger.sight.around - drag.x / size.width * TURNS
        if (stage == Stage.TAKE) wanted = finger.sight.look + drag.y / finger.sight.scale
    }

    /** A tick on, of what the finger does and the tower, which is heard and told to the host. */
    fun tick() {
        val finger = finger
        val own = own
        val was = stage
        val camera = (sight ?: goal()).camera(size)

        if (finger != null && finger.picked == null && (was != Stage.LAY || tell == null)) {
            turn(finger)
        } else if (finger != null && own != null) {
            val pull = finger.pull
            when {
                own.isWaiting -> carry(own, finger, camera)
                was != Stage.TAKE || finger.picked == null -> Unit
                pull != null -> pull(own, finger, pull)
                (finger.at - finger.from).getDistance() > SLOP -> grab(own, finger, finger.picked, camera)
            }
        }

        if (own != null) {
            own.tick()
            own.hits.forEach { hear(Softly(Cue.BLOCK_KNOCKED, it)) }
            own.heard.heard(heard).forEach { (cue, _) -> hear(cue) }
            heard = own.heard

            val report = tell?.let { own.report(shows) }
            if (report != null) tell?.invoke(report)
            // It falls from where the host is told that it does, as on every other screen
            if (report?.stage == Stage.FELL && was != Stage.FELL) begin(report.copy(thick = shows.thick, levels = shows.levels, rest = shows.rest))
        }
        slide(this.own?.rubs ?: if (coming > 0) shows.rubs else 0)
        coming--

        val goal = goal()
        val pace = if (stage == Stage.FELL) minOf(1.0, (this.own?.waited ?: 0) / SETS_OFF) else 1.0
        sight = sight?.toward(goal, MOVES * pace) ?: goal
        isAwake = this.finger != null || rubs > 0 || coming > 0 || this.own?.isSettled(shows) == false || sight?.isAt(goal) == false
        ticks++
    }

    /** Has its wood heard as it slides here, or as its host was told for as long as it is seen on its way to there, though it may catch for a tick. */
    private fun slide(now: Int) {
        if (rubs == 0 && now == 0) return

        rubs = maxOf(now, rubs / 4)
        keep(Cue.BLOCK_SLIDING, LOUDEST * sqrt(rubs / 100f), SLOWEST + QUICKER * rubs / 100)
    }

    /** Has nothing heard any more, as the tower is gone. */
    fun hush() {
        if (rubs > 0) keep(Cue.BLOCK_SLIDING, 0f, 1f)
    }

    fun draw(wood: WoodPicture, canvas: android.graphics.Canvas) {
        val camera = (sight ?: goal().also { sight = it }).camera(size)
        val held = (own?.block ?: shows.held)?.takeIf { stage == Stage.LAY }?.let(blocks::get)
        val top = held?.let { Stacking.top(shows.levels.map { level -> level - it.at }, blocks) }

        wood.draw(canvas, camera, blocks, finger?.picked?.block?.takeIf { stage == Stage.TAKE }, held?.takeIf { top?.isUnder(it) == true }, top?.under ?: 0.0)
    }
}

/**
 * The tower as the newest snapshot has it. While a seat here may hold it, this screen moves it by itself, in the hand of its player, and so it does as it
 * falls. Anyone may turn their own view of it. Another finger does nothing while one is down.
 */
@Composable
private fun Towering(table: PileView, ui: TableUi, touches: Touches, modifier: Modifier) {
    val pile = table.latest(ui.newest)
    val piece = pile.pieces.firstOrNull() as? BlockTower ?: return
    val (seat, hold) = touches.offers.firstNotNullOfOrNull { (seat, offer) -> offer.hold?.takeIf(offer::isLive)?.let { seat to it } } ?: (null to null)
    val hear by rememberUpdatedState(LocalHeard.current)
    val keep by rememberUpdatedState(LocalKept.current)
    val tower = remember(piece.thick) { TowerInView(piece) }
    val lies = gliding(piece.lies) { from, to, by -> from.zip(to) { was, now -> was.zip(now) { one, other -> lerp(one, other, by) } } }
    val picture = sheet.read(LocalResources.current)
    val density = LocalDensity.current.density
    val wood = remember(picture) { WoodPicture(picture) }

    SideEffect { tower.show(piece, { hear(it) }, { heard, part, pace -> keep(heard, part, pace) }, if (seat == null || hold == null) null else { told -> touches.onMove(seat, hold.copy(held = told)) }) }

    LaunchedEffect(tower) {
        snapshotFlow { tower.isAwake && !tower.size.isEmpty() }.collectLatest { if (it) everyTick(TICK_NANOS, times = 0L..4, { withFrameNanos { now -> now } }, tower::tick) }
    }

    DisposableEffect(tower) { onDispose(tower::hush) }

    Box(
        modifier
            .testTag(pileTag(pile.id))
            .semantics { contentDescription = pile.label.shown() }
            .systemGestureExclusion()
            .clip(Corners)
            .onGloballyPositioned {
                val left = it.positionInRoot().x

                if (tower.size != it.size.toSize() / density) tower.isAwake = true
                tower.size = it.size.toSize() / density
                tower.edges = -left / density..(it.findRootCoordinates().size.width - left) / density
            }
            .pointerInput(tower) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var isLifted = false

                    try {
                        down.consume()
                        tower.touch(down.position / density)
                        isLifted = drag(down.id) {
                            it.consume()
                            tower.move(it.position / density)
                        }
                    } finally {
                        tower.lift(isLifted)
                    }
                }
            }
            .drawBehind {
                tower.ticks
                tower.lie(lies())
                scale(density, Offset.Zero) { drawIntoCanvas { tower.draw(wood, it.nativeCanvas) } }
            },
    )
}
