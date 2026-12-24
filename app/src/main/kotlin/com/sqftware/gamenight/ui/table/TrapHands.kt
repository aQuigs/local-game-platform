package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.platform.Softly
import com.sqftware.gamenight.table.ChainReaction
import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.ContraptionPlan
import com.sqftware.gamenight.table.LoosePiece
import com.sqftware.gamenight.table.Placement
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// All as in the page's contraption.js, but in dp on the screen

private val plan = ContraptionPlan.drawn
private const val TURN = 2 * PI.toFloat()

/** How often at most the host is told what becomes of the trap, and how long what was let go of is shown as it was left before what the host shows stands, in seconds. */
private const val SAYS = 0.1f
private const val AHEAD = 1f

/** How much of the pace of a finger on the crank is in what that evens out to after a sixtieth of a second. */
private const val EVENS = 0.2f

/** A [pace] in turns a second evened out with so much of a turn [around] in so many [seconds], which comes to the same however often a screen is drawn. */
internal fun evened(pace: Float, around: Float, seconds: Float) = pace + (around / seconds - pace) * (1 - (1 - EVENS).pow(seconds * 60))

/** How many turns a second jolt nothing, how much each more than that does, and how much of what a finger does the crank turns once it pulls the stop sign back. */
private const val STEADY = 1.2f
private const val JOLTS = 500
private const val HARD = 0.22f

/** How fast a marble rolls, in centimeters a second, to be heard as loud and as quick as recorded. */
private const val ROLLS = 15f

/** How far a finger turns the trap, in radians, how fast it goes on by itself at most and how soon that is over, how near and far it is looked at, and how low and high. */
private const val TURNS = 0.0085f
private const val SPINS = 5f
private const val SLOWS = 4f
private const val NEAR = 3.5f
private const val FAR = 0.45f
private const val LOW = 0.06f
private const val HIGH = 1.5f

/** How soon the eye is where it is wanted, by itself and for a finger that waits for it, and how far turned from there a trap turns back as a piece is picked up. */
private const val GOES = 4f
private const val HASTES = 7f
private const val ASTRAY = 0.6f

/** What is in the hand: how far from the bottom its tray is and how large, how near that a finger picks it up, how far over the finger it is carried, and how near its place it goes on, or goes there by itself once let go. */
private const val PALM = 84f
private const val TRAY = 66f
private const val PICKS = 96f
private const val OVER = 54f
private const val ON = 52f
private const val TOWARD = 210f

/** How large it is in its tray, how near the piece that is set or the axle of the crank a finger moves those, and how quickly what is in the hand comes to its tray and to a finger. */
private const val LARGE = 104f
private const val REACH = 110f
private const val COMES = 9f
private const val CARRIED = 24f

/** How far a part is put on from, how fast it falls there, and how much of that it bounces back. */
private const val DROPS = 2.2f
private const val WEIGHS = 160f
private const val BOUNCES = -0.28f

/** How long one that was just put on is looked at, in seconds. */
private const val ADMIRED = 1f

/** Where the foot of the cage is as it hangs, as it is down and one tooth of its post from the next, how far it is pulled to come off, and how tall it is under its ring. */
private const val HANGS = 16.2f
private const val DOWN = 0.65f
private const val TOOTH = 0.75f
private const val PULLED = 2.2f
private const val RING = 6.4f

private val Ghost = floatArrayOf(1f, 1f, 1f, 0.32f)
private val Dark = floatArrayOf(0.03f, 0.09f, 0.06f, 0.72f)
private val Rim = floatArrayOf(1f, 1f, 1f, 0.75f)

private val Mice = plan.solid.mice.map(::linear)

/** What a player is at: the next part to put on, a loose piece, or the crank once all of those are set. */
internal sealed interface Step {
    /** What is put on by hand, the part of that [number] as it is seen there. */
    sealed interface Put : Step {
        val number: Int
    }

    data class Part(override val number: Int) : Put

    data class Loose(val piece: LoosePiece) : Put {
        override val number get() = plan.loose.getValue(piece).hand
    }

    data object Crank : Step
}

/** What the first finger on the trap holds, if anything but the trap itself. */
private sealed interface Grip {
    /** What waits in the hand. */
    data object Carries : Grip

    /** The [piece] that is set, from where the finger was as that [was] so, or the cage its foot so far [up]. */
    data class Sets(val piece: LoosePiece, val from: Offset, val was: Offset, val up: Float) : Grip

    /** The crank, from where the finger was as that was last turned. */
    data class Cranks(val from: Offset) : Grip

    /** Nothing any more, until it is lifted. */
    data object Spent : Grip
}

/** What waits in the hand: where on the screen, how large by now, and whether it goes on to its place by itself. */
private class InHand(val step: Step.Put, var at: Offset, var grown: Float = 0f, var goes: Boolean = false)

/** What falls [to] where it belongs from so far [up], bouncing a little. */
private class Falling(val step: Step.Put, var up: Float, val to: Float? = null, var speed: Float = 0f, var bounces: Int = 0)

private class Sway(var by: Float = 0f, var speed: Float = 0f)

private fun Offset.nears(other: Offset) = (this - other).getDistance()

private fun part(number: Int) = plan.solid.parts.getValue("$number")

/** How far each of two ways goes [to] there, as a finger that is seen to go so means it. One that points at whoever looks goes nowhere. */
private fun solved(one: Offset, two: Offset, to: Offset): Offset {
    val (a, c) = one
    val (b, d) = two
    val (first, both, second) = Triple(a * a + c * c + 60, a * b + c * d, b * b + d * d + 60)
    val (x, y) = a * to.x + c * to.y to b * to.x + d * to.y

    return Offset(second * x - both * y, first * y - both * x) / (first * second - both * both)
}

/**
 * The trap as one screen shows it: as its host last had it, or while a seat here [may hold it][offered], as this screen moves it by itself, of which the host is [told][say]. Anyone may
 * turn their own view of it. All of it goes by the time of the frames it is drawn in, and it has itself [drawn again][redraw] for as long as anything moves.
 */
internal class TrapHands(private val say: (Contraption) -> Unit, private val hear: (Heard) -> Unit, private val keep: (Cue, Float) -> Unit, private val redraw: () -> Unit) {
    /** What its player is at, and whether the crank can be turned, for the row of its pieces. */
    var step by mutableStateOf<Step>(Step.Crank)
        private set
    var isSet by mutableStateOf(false)
        private set

    private var shows: Contraption? = null
    private var going: ChainReaction? = null
    private var since = 0f
    private var mice = emptyList<Int>()

    private var own: Contraption? = null
    private var told: Contraption? = null
    private var toldAt = 0f
    private var turnedTo: Step? = null
    /** How much further than its whole degrees the crank has turned. */
    private var over = 0f

    private var stances = Stance(0f, emptyMap()).let { it to it }
    private var glides = 0f to 0f

    private var eye: Gaze? = null
    private var yaw = 0f
    private var pitch = 0f
    private var zoom = 1f
    private var spin = Offset.Zero
    private var isHasty = false

    private val fingers = linkedMapOf<Long, Offset>()
    private var grip: Grip? = null
    /** The one that holds it. Another may rest on it meanwhile. */
    private var holder = 0L
    private var pinched = 1f
    private var pace = 0f
    private var movedAt = 0f

    private var hand: InHand? = null
    private var falling: Falling? = null
    private var addedAt = -ADMIRED
    private val sways = LoosePiece.entries.associateWith { Sway() }
    private var high = HANGS
    private var highSpeed = 0f

    private var now = 0f
    private var drawnAt = 0f
    private var large = Size(1f, 1f)
    private val later = mutableListOf<Pair<Float, () -> Unit>>()

    private val trap get() = own ?: shows ?: Contraption()
    private val Contraption.missing get() = LoosePiece.entries.firstOrNull { it !in lies }
    private val isOffPost get() = high < HANGS
    private val frame get() = (now - since) * ChainReaction.FRAMES
    private val palm get() = Offset(large.width / 2, large.height - PALM)
    private val finger get() = fingers.getValue(holder)

    /** Whether a part was put on only now, and nothing else is in the hand yet. */
    private val isAdmired get() = hand == null && now - addedAt < ADMIRED

    /** What there is to look at: a part that was just put on, the next one, or whatever its player holds or turned to, or else is missing, or the crank once nothing is. */
    private fun at() = trap.run { if (isAdmired) Step.Part(built) else if (!isBuilt) Step.Part(built + 1) else held?.let(Step::Loose) ?: turnedTo ?: missing?.let(Step::Loose) ?: Step.Crank }

    private fun mark() {
        step = at()
        isSet = trap.isBuilt && trap.isSet
    }

    private fun home(put: Step.Put, scene: TrapScene) = if (put is Step.Loose) plan.loose.getValue(put.piece).home.aloft else scene.at[put.number]?.at ?: Aloft(0f, 0f, 0f)

    private fun middle(put: Step.Put, scene: TrapScene) = home(put, scene) + part(put.number).middle.aloft

    /** All that there is to see. Its pieces lie as they are first put on until someone sets them, once it is whole. */
    private fun scene(): TrapScene {
        val by = if (glides.second > 0) ((now - glides.first) / glides.second).coerceIn(0f, 1f) else 1f
        val stance = between(stances.first, stances.second, by)
        val isHandled = shows?.isBuilt == true && (own != null || trap.told > 0)
        val lies = if (isHandled || going != null) stance.lies else plan.loose.mapValues { (_, one) -> one.first.offset }

        return TrapScene(stance.copy(lies = lies), going, frame) { sways.getValue(it).by }
    }

    private fun goal(scene: TrapScene): Gaze {
        val step = at()
        val view = if (going != null) plan.views.getValue(scene.shot()) else when (step) {
            // From where a part is put on, so that it and what is around it are in sight
            is Step.Part -> part(step.number).run { ContraptionPlan.View(middle(step, scene).let { listOf(it.x, it.z, -it.y) }, toward = listOf(-0.15f, 0.75f, 1f), wide = maxOf(size * 1.7f, 18f), tall = maxOf(size * 1.2f, 15f)) }
            is Step.Loose -> plan.views.getValue(step.piece.name)
            Step.Crank -> plan.views.getValue("CRANK")
        }

        return scene.gaze(view, large.width / large.height)
    }

    /** Has the eye go on to where it is wanted for so many seconds, and the trap turn on as a finger left it. Says whether it is there. */
    private fun gaze(to: Gaze, seconds: Float): Boolean {
        val eye = (eye ?: to).toward(to, 1 - exp(-seconds * if (isHasty) HASTES else GOES)).also { eye = it }

        if (fingers.isEmpty()) {
            yaw += spin.x * seconds
            pitch += spin.y * seconds
            spin *= exp(-seconds * SLOWS)
        }
        pitch = pitch.coerceIn(LOW - eye.pitch, HIGH - eye.pitch)

        return spin.getDistance() < 0.01f && (eye.look - to.look).let { sqrt(it dot it) } + abs(eye.far - to.far) < 0.05f && abs(eye.yaw - to.yaw) + abs(eye.pitch - to.pitch) < 0.002f
    }

    private fun Gaze.turned() = copy(yaw = yaw + this@TrapHands.yaw, pitch = pitch + this@TrapHands.pitch, far = far / zoom)

    /** Goes on from how a finger had turned it, to be seen from the side that is best for what is at hand. */
    private fun straighten() {
        eye = eye?.turned()?.run { copy(yaw = (yaw + TURN / 2).mod(TURN) - TURN / 2) }
        yaw = 0f
        pitch = 0f
        zoom = 1f
        spin = Offset.Zero
    }

    /** Turns to a piece or the crank, which is then looked at from its own side. */
    fun turnTo(next: Step) {
        if (turnedTo != next) straighten()
        turnedTo = next
        isHasty = true
        reach()
        redraw()
    }

    private fun CourtCamera.solved(from: Aloft, ways: List<List<Float>>, by: Offset): Offset {
        val middle = see(from)
        val (one, two) = ways.map { see(from + it.aloft) - middle }

        return solved(one, two, by)
    }

    /** Where around the axle of the crank a finger is, from its top, where its handle goes around. */
    private fun CourtCamera.around(finger: Offset): Float {
        val way = toward(finger)
        val from = eye + way * ((-plan.turns.near - eye.y) / way.y) - plan.turns.CRANK.aloft

        return atan2(from.x, from.z)
    }

    /** Has the next piece or part wait in the hand, or nothing if there is none, or it is on its post. */
    private fun reach() {
        // Whether there is another part to put on is the host's to say
        val next = own?.takeIf { going == null && falling == null && it.built == shows?.built }?.run { if (!isBuilt) Step.Part(built + 1) else (turnedTo as? Step.Loose)?.takeIf { it.piece !in lies } ?: missing?.let(Step::Loose) }

        if (next == null || next == Step.Loose(LoosePiece.CAGE) && isOffPost) hand = null else if (hand?.step != next) hand = InHand(next, palm)
        mark()
    }

    /** What a finger there takes hold of, if anything: what waits in the hand, the crank, or the piece that is being set. */
    private fun touched(sight: CourtCamera, scene: TrapScene, finger: Offset): Grip? {
        val own = own?.takeIf { going == null && falling == null } ?: return null
        if (hand?.at?.nears(finger)?.let { it < PICKS } == true) return Grip.Carries

        val step = at()
        if (step == Step.Crank) {
            val axle = plan.turns.CRANK.aloft
            val (middle, top) = sight.see(axle) to sight.see(axle + Aloft(0f, 0f, plan.turns.arm))

            return Grip.Cranks(finger).takeIf { own.isSet && finger.nears(middle) < maxOf(REACH, 1.6f * top.nears(middle)) }
        }

        val piece = (step as? Step.Loose)?.piece ?: return null
        val isOn = piece == LoosePiece.CAGE && isOffPost
        val lies = own.lies[piece]?.offset ?: Offset.Zero.takeIf { isOn } ?: return null
        val number = plan.loose.getValue(piece).number
        val at = when {
            isOn -> plan.turns.POST.aloft + Aloft(0f, 0f, high + RING / 2)
            piece == LoosePiece.BUCKET -> scene.at.getValue(number).at + Aloft(0f, 0f, 0.8f)
            else -> scene.at.getValue(number).at + part(number).middle.aloft
        }

        return Grip.Sets(piece, finger, lies, high).takeIf { sight.see(at).nears(finger) < REACH }
    }

    /** So much on a screen with room, and less where its tray is as near as that to its [place], as on a phone turned sideways: at most so large a [part] of the way there. */
    private fun within(most: Float, place: Offset, part: Float = 1 / 3f) = minOf(most, palm.nears(place) * part)

    /** Moves what is in the hand after the finger, as large there as it takes to be seen, and ever more as it really is the nearer it comes to its place. Says how near that is. */
    private fun carry(hand: InHand, sight: CourtCamera, scene: TrapScene, seconds: Float): Pair<Thing, Float> {
        val part = part(hand.step.number)
        val home = middle(hand.step, scene)
        val place = sight.see(home)
        val isCarried = grip == Grip.Carries
        val to = if (isCarried) finger - Offset(0f, within(OVER, place)) else if (hand.goes) place else palm

        hand.at = lerp(hand.at, to, 1 - exp(-seconds * if (isCarried) CARRIED else COMES))
        hand.grown = lerp(hand.grown, 1f, 1 - exp(-seconds * COMES))

        val off = hand.at.nears(place)
        val on = within(ON, place)
        val near = 1 - ((off - on) / maxOf(1f, palm.nears(place) - on)).coerceIn(0f, 1f)
        val real = near * near * (3 - 2 * near)
        val far = (home - sight.eye).let { sqrt(it dot it) }
        val deep = lerp(far * 0.4f, far, real)
        val grown = lerp(minOf(LARGE * deep / (part.size * sight.focal), 0.9f) * hand.grown, 1f, real)
        val pose = Pose(sight.eye + sight.toward(hand.at) * deep - part.middle.aloft * grown, tip = if (hand.step == Step.Loose(LoosePiece.BOOT)) -sways.getValue(LoosePiece.BOOT).by else 0f)

        if (off < if (isCarried) on else 6f) putOn(hand.step, place)
        return Thing("${hand.step.number}", pose.placed(scene.yaws[hand.step.number] ?: 0f, grown)) to real
    }

    /** What was in the hand has come to its place: a part falls into it, and a piece is set from there on, still under the finger. */
    private fun putOn(step: Step.Put, place: Offset) {
        val trap = own ?: return
        hand = null

        when (step) {
            is Step.Part -> {
                own = trap.copy(built = step.number)
                falling = Falling(step, DROPS)
                addedAt = now
                if (grip != null) grip = Grip.Spent
                tell()
                stands()
            }
            is Step.Loose -> {
                val first = plan.loose.getValue(step.piece).first.offset

                own = trap.copy(held = step.piece, lies = trap.lies + (step.piece to first.placement))
                sways.getValue(step.piece).run {
                    by = 0f
                    speed = if (step.piece == LoosePiece.BUCKET) 2.2f else 1f
                }
                if (step.piece == LoosePiece.CAGE) high = HANGS
                hear(Cue.PART_SET)
                if (grip != null) grip = Grip.Sets(step.piece, place + Offset(0f, within(OVER, place)), first, HANGS) else settle(step.piece)
            }
        }
        show(0f)
    }

    private val Offset.placement get() = Placement((x * Placement.FINE).roundToInt(), (y * Placement.FINE).roundToInt())

    /** Moves the piece that is set as far as the finger has gone since it took hold of that. */
    private fun set(grip: Grip.Sets, sight: CourtCamera, scene: TrapScene) {
        val trap = own ?: return
        val one = plan.loose.getValue(grip.piece)
        val held = if (grip.piece == LoosePiece.CAGE) lift(grip, sight) ?: return else grip
        val from = if (grip.piece == LoosePiece.CAGE) plan.turns.POST.aloft + Aloft(0f, 0f, HANGS + RING / 2) else (scene.at[one.number] ?: return).at
        val by = sight.solved(from, one.drags, finger - held.from)
        val (along, aside) = one.reach.map { (least, most) -> least..most }
        val lie = Offset((held.was.x + by.x).coerceIn(along), if (one.aside == null) 0f else (held.was.y + by.y).coerceIn(aside))

        // What is quickly moved sways after it
        trap.lies[grip.piece]?.let { sways.getValue(grip.piece).speed -= ((lie.x - it.offset.x) * 3).coerceIn(-0.5f, 0.5f) }
        own = trap.copy(held = grip.piece, lies = trap.lies + (grip.piece to lie.placement))
    }

    /** The cage goes up its post with a click at each tooth, and at the tip it hangs to one side or the other until it is pulled well down. Nothing is held of one that is off the tip. */
    private fun lift(held: Grip.Sets, sight: CourtCamera): Grip.Sets? {
        val wants = held.up + sight.solved(plan.turns.POST.aloft + Aloft(0f, 0f, held.up + RING / 2), plan.loose.getValue(LoosePiece.CAGE).drags, finger - held.from).y
        val before = high

        highSpeed = 0f
        high = if (wants > HANGS - (if (before >= HANGS) PULLED else 0f)) HANGS else maxOf(DOWN, wants)
        if (floor(high / TOOTH) != floor(before / TOOTH)) hear(Softly(Cue.TOOTH_CAUGHT, 50))
        if (isOffPost) {
            own = own?.run { copy(held = null, lies = lies - LoosePiece.CAGE) }
            return null
        }
        // From where the finger is as it comes to the tip
        return if (before < HANGS) Grip.Sets(LoosePiece.CAGE, finger, Offset.Zero, HANGS).also { grip = it } else held
    }

    /** Turns the crank by as much as a finger went around its axle in so many seconds, forward alone. Too fast, and that jolts the board. The last of it is heavy. */
    private fun crank(grip: Grip.Cranks, sight: CourtCamera, seconds: Float) {
        val trap = own ?: return
        // Both from where it is looked at now, since that may be on its way
        val around = ((sight.around(finger) - sight.around(grip.from) + TURN / 2).mod(TURN) - TURN / 2).coerceAtLeast(0f) / TURN
        val turned = trap.turned + over
        val next = (turned + around * 360 * lerp(1f, HARD, minOf(1f, 6 * wind(turned)))).coerceAtMost(Contraption.SNAPS.toFloat())

        this.grip = Grip.Cranks(finger)
        pace = evened(pace, around, seconds)
        over = next % 1
        own = trap.copy(turned = next.toInt(), jolt = maxOf(trap.jolt, ((pace - STEADY) * JOLTS).roundToInt().coerceAtMost(Contraption.WORST)))
        keep(Cue.CRANK_TURNING, pace.coerceAtMost(1f))
    }

    /** Tells the host how the trap is now, if that is news. */
    private fun tell() {
        val now = own?.takeIf { it != told } ?: return

        own = now.copy(told = now.told + 1).also {
            told = it
            say(it)
        }
    }

    /** Goes on from what the host [shown], once that has all that it was told, but for what is in hand. */
    private fun take(shown: Contraption) {
        val mine = own
        if (mine != null && shown.told < mine.told) return

        told = shown
        val held = (grip as? Grip.Sets)?.piece
        own = when {
            mine != null && held != null -> shown.copy(held = mine.held, lies = shown.lies - held + mine.lies.filterKeys { it == held })
            mine != null && grip is Grip.Cranks -> shown.copy(turned = mine.turned, jolt = mine.jolt)
            else -> shown.also { over = 0f }
        }
    }

    /** Lets go of whatever is held. A piece that is in its place is the host's to say whether it stays, and one still in the hand goes back to its tray, or on if it is near. */
    private fun letGo(sight: CourtCamera, scene: TrapScene) {
        val left = grip
        grip = null
        pace = 0f
        when (left) {
            Grip.Carries -> hand?.let {
                val place = sight.see(middle(it.step, scene))
                it.goes = it.at.nears(place) < within(TOWARD, place, 0.6f)
            }
            is Grip.Cranks -> {
                keep(Cue.CRANK_TURNING, 0f)
                tell()
            }
            is Grip.Sets -> if (left.piece == LoosePiece.CAGE && isOffPost) {
                highSpeed = -1f
                tell()
            } else {
                settle(left.piece)
            }
            Grip.Spent, null -> Unit
        }
    }

    /** It is out of the hand, and rocks for a while. */
    private fun settle(piece: LoosePiece) {
        own = own?.copy(held = null)
        if (turnedTo == null) turnedTo = Step.Loose(piece)
        sways.getValue(piece).speed += plan.loose.getValue(piece).sways[2] * 2
        tell()
        hear(Softly(Cue.PART_SET, 50))

        // On to the crank, once the last of them is seen to stay, however late the host may be to say that it has it
        later += now + AHEAD to { if (own?.isSet == true && grip == null && turnedTo == Step.Loose(piece)) turnTo(Step.Crank) }
        stands()
    }

    /** Has what the host shows stand after a while, unless something else is done until then: it may not have taken what it was just told. */
    private fun stands() {
        val count = own?.told

        later += now + AHEAD to {
            if ((grip == null || grip == Grip.Spent) && own?.told == count) shows?.let {
                own = it
                told = it
            }
            reach()
        }
    }

    /** What goes on by itself for so many seconds: how what was let go of sways, how the cage comes down its post, and how something falls. */
    private fun move(seconds: Float) {
        for ((piece, sway) in sways) {
            val (quick, slows) = plan.loose.getValue(piece).sways
            sway.speed += (-quick * quick * sway.by - 2 * slows * sway.speed) * seconds
            sway.by = (sway.by + sway.speed * seconds).coerceIn(-0.5f, 0.5f)
        }

        if (highSpeed != 0f) {
            val before = floor(high / TOOTH)
            highSpeed -= 500 * seconds
            high += highSpeed * seconds
            if (floor(high / TOOTH) != before) {
                highSpeed *= 0.62f
                hear(Softly(Cue.TOOTH_CAUGHT, 60))
            }
            if (high <= DOWN) {
                high = DOWN
                highSpeed = 0f
                hear(Softly(Cue.CAGE_LANDED, 60))
            }
        }

        val falling = falling ?: return
        falling.speed -= WEIGHS * seconds
        falling.up += falling.speed * seconds
        if (falling.up > (falling.to ?: 0f)) return
        if (falling.to == null) hear(Softly(Cue.PART_SET, if (falling.bounces > 0) 30 else 100))
        falling.up = falling.to ?: 0f
        falling.speed *= BOUNCES
        if (++falling.bounces > 2) {
            this.falling = null
            turnedTo = null
            reach()
        }
    }

    private val isMoving get() = falling != null || highSpeed != 0f || later.isNotEmpty() || sways.values.any { abs(it.by) > 0.001f || abs(it.speed) > 0.01f }

    /** Has a piece fall that the host says did not stay: the cage down its post, and any other to the board. */
    private fun fell(piece: LoosePiece) {
        if (piece == LoosePiece.CAGE) {
            high = HANGS - 0.02f
            highSpeed = -1f
        } else {
            falling = Falling(Step.Loose(piece), 0f, to = 1 - plan.loose.getValue(piece).run { lying(first[0], 0f) }[1])
        }
        hand = null
    }

    /** All that is seen of the trap, each part where it is. */
    private fun things(scene: TrapScene, carried: Thing?): List<Thing> {
        val built = if (going != null) Contraption.PARTS else trap.built
        val at = scene.at.toMutableMap()
        if (going == null && trap.isBuilt && isOffPost && LoosePiece.CAGE !in trap.lies) at[24] = Pose(plan.turns.POST.aloft + Aloft(0f, 0f, high + RING), lean = 0.02f * sin(high * 4.2f))
        falling?.let { at[it.step.number] = (at[it.step.number] ?: Pose(home(it.step, scene))).run { copy(at = this.at + Aloft(0f, 0f, it.up)) } }

        fun put(part: Int, pose: Pose, over: FloatArray? = null) = pose.placed(scene.yaws[part] ?: 0f).let { if (over == null) Thing("$part", it) else Thing("$part", it, over = over) }

        return buildList {
            // Those that never move are where they are shaped
            for (part in 0..built) (at[part] ?: Pose(Aloft(0f, 0f, 0f)).takeIf { part !in plan.solid.moves })?.let { add(put(part, it)) }
            if (built >= 6) add(band(scene.yaws.getValue(6)))
            for ((mouse, spot) in mice.zip(plan.under)) add(Thing("MOUSE", Pose(spot.aloft).placed(spot[3]), tint = Mice[mouse]))
            carried?.let(::add)
            add(Thing(FELT, Pose(Aloft(25f, -25f, -0.55f)).placed()))
            hand?.step?.takeIf { it == at() }?.let { add(put(it.number, (at[it.number] ?: Pose(Aloft(0f, 0f, 0f))).copy(at = home(it, scene)), Ghost)) }
        }
    }

    /** The rubber band, from the hook on the lever, which is turned so far, to its peg. */
    private fun band(yaw: Float): Thing {
        val from = plan.turns.BAR.aloft + plan.turns.hook.aloft.turned(yaw)
        val way = plan.turns.peg.aloft - from
        val side = Aloft(-way.y, way.x, 0f).let { it * (0.42f / sqrt(it dot it)) }

        return Thing("BAND", column(way) + column(Aloft(0f, 0f, 1f)) + column(side) + column(from, 1f))
    }

    /** A way or a place as a shader has it, to the right, up and near. */
    private fun column(at: Aloft, more: Float = 0f) = floatArrayOf(at.x, at.z, -at.y, more)

    /** The tray that what is in the hand waits in, before everything else. */
    private fun tray(hand: InHand, sight: CourtCamera, look: Aloft): List<Thing> {
        val deep = (look - sight.eye).let { sqrt(it dot it) }
        val size = TRAY * deep / sight.focal * hand.grown
        val place = column(sight.right * size) + column(sight.upward * size) + column(sight.forward * -size) + column(sight.eye + sight.toward(palm) * deep, 1f)

        return listOf(Thing("TRAY", place, over = Dark), Thing("RIM", place, over = Rim))
    }

    /** What is seen of it on a screen so [wide], at a [time] in seconds. */
    fun sight(wide: Size, time: Float): SolidSight {
        val passed = (time - drawnAt).coerceAtLeast(0.001f)
        val seconds = minOf(passed, 0.05f)
        large = wide
        now = time
        drawnAt = time

        later.filter { (at) -> at <= now }.also(later::removeAll).forEach { (_, then) -> then() }
        if (grip !is Grip.Cranks) repeat(4) { move(seconds / 4) }
        val scene = scene()
        val isThere = gaze(goal(scene), seconds)
        val sight = checkNotNull(eye).turned().camera(large)

        when (val grip = grip) {
            is Grip.Sets -> set(grip, sight, scene)
            is Grip.Cranks -> crank(grip, sight, passed)
            else -> Unit
        }
        if (grip != null && grip != Grip.Spent) keepTold()

        val hand = hand
        val (carried, real) = hand?.let { carry(it, sight, scene, seconds) } ?: (null to 0f)
        val isBefore = carried != null && real < 0.55f
        val before = if (hand == null || !isBefore) emptyList() else (if (grip == Grip.Carries || hand.goes) emptyList() else tray(hand, sight, checkNotNull(eye).look)) + checkNotNull(carried)
        val rolls = going?.rolling(frame)
        if (rolls != null) keep(Cue.GUTTER_ROLLING, (rolls / ROLLS).coerceAtMost(1f))

        val isWaiting = hand == null || !hand.goes && grip == null && hand.grown > 0.99f && hand.at.nears(palm) < 0.5f
        val isOver = going?.let { now - since > it.millis / 1000f + 2 } != false
        val isGliding = now - glides.first < glides.second
        if (!isThere || fingers.isNotEmpty() || isMoving || isAdmired || !isWaiting || !isOver || isGliding) redraw()

        mark()
        return SolidSight(sight, things(scene, carried?.takeUnless { isBefore }), before)
    }

    /** Has what a finger moves seen at once, and told every so often. Once the crank has snapped, it is out of the hand. */
    private fun keepTold() {
        val isSnapped = own?.hasSnapped == true
        show(0f)
        if (!isSnapped && now - toldAt < SAYS) return

        toldAt = now
        tell()
        if (isSnapped) {
            grip = Grip.Spent
            keep(Cue.CRANK_TURNING, 0f)
        }
    }

    /** Draws the trap as it now is, on its way there in so many seconds. */
    private fun show(taking: Float) {
        val to = Stance(trap).let { if (own != null) it.copy(turned = it.turned + over) else it }
        if (to != stances.second) {
            val by = if (glides.second > 0) ((now - glides.first) / glides.second).coerceIn(0f, 1f) else 1f
            stances = between(stances.first, stances.second, by) to to
            glides = now to taking
        }
        redraw()
    }

    /** The trap as its host now [shown] it, and how it goes off, if it does, seen here from when that comes, or else once it has. While this is [offered], a seat here builds it, or sets and cranks it. Its [time] is in seconds, as that of a frame. */
    fun show(shown: Contraption, reaction: ChainReaction?, under: List<Int>, offered: Boolean, time: Float) {
        val before = shows?.let { trap }

        now = time
        if (reaction == null) {
            if (going != null) keep(Cue.GUTTER_ROLLING, 0f)
            going = null
        } else if (reaction != going) {
            // Seen from its start only by those who saw the trap before it
            since = if (before != null) now else now - reaction.millis / 1000f - 2
            going = reaction
            high = HANGS
            isHasty = true
            turnedTo = null
            hand = null
            falling = null
        }

        val lost = before?.takeIf { going == null && shown.falls > it.falls }?.let { was -> LoosePiece.entries.firstOrNull { it in was.lies && it !in shown.lies } }
        if (before != null && own == null && shown.built > before.built) {
            falling = Falling(Step.Part(shown.built), DROPS)
            addedAt = now
        }
        shows = shown
        mice = under
        if (offered) {
            take(shown)
        } else {
            if (grip is Grip.Cranks) keep(Cue.CRANK_TURNING, 0f)
            own = null
            grip = null
            hand = null
            turnedTo = null
        }
        lost?.let(::fell)
        reach()
        show(if (own == null) GLIDE_MILLIS / 1000f else if (grip != null) 0f else 0.2f)
    }

    fun down(id: Long, at: Offset) {
        fingers[id] = at
        spin = Offset.Zero
        movedAt = now
        if (fingers.size > 1) {
            pinched = spread()
        } else {
            val scene = scene()
            holder = id
            grip = eye?.let { touched(it.turned().camera(large), scene, at) }
            if (grip == Grip.Carries) hand?.let(::pickUp)
        }
        redraw()
    }

    private fun spread() = fingers.values.take(2).let { (one, two) -> one.nears(two) }

    fun move(id: Long, at: Offset, seconds: Float) {
        val was = fingers.put(id, at) ?: return
        movedAt = now
        redraw()
        if (grip != null) return

        if (fingers.size > 1) {
            zoom = (zoom * spread() / pinched).coerceIn(FAR, NEAR)
            pinched = spread()
        }
        val by = (at - was) * (TURNS / fingers.size)
        yaw -= by.x
        pitch += by.y
        spin = Offset((-by.x / seconds).coerceIn(-SPINS, SPINS), (by.y / seconds).coerceIn(-SPINS, SPINS))
    }

    fun up(id: Long) {
        // What it did last may be yet to be seen
        val eye = eye
        if (eye != null && id == holder) (grip as? Grip.Sets)?.let { set(it, eye.turned().camera(large), scene()) }

        fingers.remove(id)
        if (fingers.size > 1) pinched = spread()
        redraw()
        if (if (grip != null) id != holder else fingers.isNotEmpty()) return
        // One that rested before it was lifted leaves the trap where it is
        if (now - movedAt > 0.09f) spin = Offset.Zero
        if (eye != null) letGo(eye.turned().camera(large), scene())
        reach()
    }

    /** Has the view go to where what is in the hand belongs, unless that is well in sight. */
    private fun pickUp(hand: InHand) {
        hand.goes = false
        isHasty = true
        if (hand.step is Step.Loose && at() != hand.step) turnTo(hand.step) else if (abs(yaw) + abs(pitch) > ASTRAY || zoom !in 0.8f..1.6f) straighten()
    }
}
