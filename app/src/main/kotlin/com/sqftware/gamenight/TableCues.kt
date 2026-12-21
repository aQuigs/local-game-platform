package com.sqftware.gamenight

import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.CueSettings
import com.sqftware.gamenight.platform.Cues
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.Softly
import com.sqftware.gamenight.platform.Tune
import com.sqftware.gamenight.table.Alley
import com.sqftware.gamenight.table.BlockTower
import com.sqftware.gamenight.table.Hoops
import com.sqftware.gamenight.table.HorseRace
import com.sqftware.gamenight.table.HorseRace.Companion.GATE
import com.sqftware.gamenight.table.HorseRace.Companion.SLOWS
import com.sqftware.gamenight.table.HorseRace.Companion.WIRE
import com.sqftware.gamenight.table.IceTray
import com.sqftware.gamenight.table.Lenses
import com.sqftware.gamenight.table.Maze
import com.sqftware.gamenight.table.Monkeys
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Pond
import com.sqftware.gamenight.table.PopDie
import com.sqftware.gamenight.table.PrizeWheel
import com.sqftware.gamenight.table.Prop
import com.sqftware.gamenight.table.Ring
import com.sqftware.gamenight.table.RouletteWheel
import com.sqftware.gamenight.table.RouletteWheel.Companion.HOP
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.SlideBoard
import com.sqftware.gamenight.table.SlotScreen
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.SpringTray
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tiling
import com.sqftware.gamenight.table.Tower
import com.sqftware.gamenight.table.Tube
import com.sqftware.gamenight.table.Yard
import com.sqftware.gamenight.ui.table.ADDED_MILLIS
import com.sqftware.gamenight.ui.table.GLIDE_MILLIS
import com.sqftware.gamenight.ui.table.GOES_ON
import com.sqftware.gamenight.ui.table.addings
import com.sqftware.gamenight.ui.table.comparable
import com.sqftware.gamenight.ui.table.gains
import com.sqftware.gamenight.ui.table.isHollow
import com.sqftware.gamenight.ui.table.isTaken
import com.sqftware.gamenight.ui.table.isUpright
import com.sqftware.gamenight.ui.table.paid
import com.sqftware.gamenight.ui.table.rolled
import com.sqftware.gamenight.ui.table.travels
import com.sqftware.gamenight.ui.table.turnedOver
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.runningReduce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** So many dice sound like one that is rolled, and more like a handful. */
private const val A_FEW = 2

/** How far a ball or a puck goes from one view to the next, in tenths of a millimeter either way, for it to be heard rolling, as in `heard.js`. */
private const val ROLLED = 10

/** How long the recording of a ball that rolls lasts, which is not started again until it is over, as in the page's `main.js`. */
private val ROLLS = 770.milliseconds

/**
 * How far the fastest puck goes from one view to the next for its roll to be heard as loud as it was recorded, in tenths of a millimeter: as
 * far as one pushed at medium speed goes as it sets off, which is Rebound's 2 m/s over a tick of 66 ms, as in `heard.js`.
 */
private const val ROLLS_AS_RECORDED = 1_320.0

/** Halfway through the glide from one view to the next, which is as near as a view tells when in its tick something hit something, as in `heard.js`. */
private const val HALFWAY = GLIDE_MILLIS / 2

/** How long a cue may wait for its board to be seen to set off, after which it would come late, as all held up with it would, out of sight where nothing is drawn. */
private val TOO_LATE = 500.milliseconds

/** How long what is kept going takes to fade away once it is over, in so many steps, as in the page's `roll.js`. */
private val FADING = 600.milliseconds
private const val FADES = 12

/** How long a roll goes on for want of another view, as when the line to the host is lost, as in the page's `main.js`. */
private val STILL = 200.milliseconds

/** How much slower and quicker than recorded a roll may be heard, which is as far as Android plays one either way. */
private const val SLOWEST_PACE = 0.5
private const val FASTEST_PACE = 2.0

/**
 * What a player should know of, now that they are shown [now] and were last shown [before], if anything yet. It may be that it is
 * [seat]'s turn, which a phone everyone plays around tells nobody, and which it was already where it was [at the last turn][turn].
 */
fun cues(before: Snapshot?, now: Snapshot, seat: Seat?, turn: Snapshot? = before): List<Cue> = (before?.let { moves(it.view, now.view, seat) }.orEmpty() + listOfNotNull(
    now.view.notice?.takeIf { before != null && it != before.view.notice }?.sound?.cue,
    when {
        now.outcome != null -> Cue.GAME_OVER.takeIf { before != null && before.outcome == null }
        seat != null && (now.isTurnOf(seat) && turn?.isTurnOf(seat) != true || before != null && now.hasPassedTo(seat, before)) -> Cue.YOUR_TURN
        else -> null
    },
)).distinct()

/** The props that go their own way from now on, by where they are. */
private fun going(was: TableView, shown: TableView): Map<PileId, Prop> {
    val (before, now) = comparable(was, shown)

    return rolled(before, now).mapNotNull { place -> (now[place] as? Prop)?.let { place.pile to it } }.toMap()
}

/** What is heard of a prop, in milliseconds from its start, as `beats` in `heard.js` has it. A ball that comes down from low rattles. */
internal val Prop.beats: List<Pair<Heard, Int>> get() = when (this) {
    is RouletteWheel -> listOf(Cue.BALL_ROLLED to 0, Cue.BALL_STRUCK to strikes.first().at) + strikes.zipWithNext { from, to -> (if (from.high < HOP) Cue.BALL_RATTLED else Cue.BALL_STRUCK) to to.at }
    is PrizeWheel -> hits.map { Cue.PIN_PASSED to it }
    is PopDie -> hits.map { Cue.DIE_POPPED to it }
    is Tower -> hits.map { motor(left = millis - it) to it } + listOfNotNull(tune?.let { Tune(it) to 0 })
    is SlotScreen -> heard
    is HorseRace -> if (millis == 0) emptyList() else listOf(Cue.BUGLE_BLOWN to 0, Cue.GATE_OPENED to GATE) + (GATE until SLOWS - LAST_GALLOP step GALLOPS).map { Cue.HORSES_GALLOPED to it } + listOf(Cue.HORSES_SLOWED to SLOWS, Cue.CROWD_ROARED to WIRE - SWELLS)
    else -> hits.map { Cue.PROP_HIT to it }
}

/** What a prop keeps going as it sets off, as `keptOf` in `heard.js` has it. */
internal val Prop.keeps: List<Kept> get() = when (this) {
    is SlotScreen -> kept
    else -> emptyList()
}

/** How often horses are heard to gallop on, how long before they are slowed down that last is, and how long a crowd takes to roar its loudest. */
private const val GALLOPS = 2_300
private const val LAST_GALLOP = 600
private const val SWELLS = 6_500

/** A drum that has so long [left] to turn, and is not heard after that. */
private fun motor(left: Int) = when {
    left > Tower.TURNS -> Cue.MOTOR_TURNED
    left == Tower.TURNS -> Cue.MOTOR_STOPPED
    else -> Cue.MOTOR_STOPPED_SOON
}

/**
 * What is heard, as `later` in `heard.js` has it, of the marbles of a tube as they hit something, of chips that bets were paid as they go on to
 * whoever bet them, of a die as what is added to it turns it, of what a board that glides from one view to the next is seen to do as it glides, and
 * of lenses as they start to buzz. But nothing of a pile that a seat here was [offered] to hold, whose own screen moves it and is heard as it does.
 */
internal fun later(was: TableView, shown: TableView, offered: List<Move> = emptyList()): List<Pair<Heard, Int>> {
    val held = offered.filterIsInstance<Move.Hold>().map { it.pile }
    val (before, now) = comparable(was, shown).toList().map { view -> view.copy(piles = view.piles.filterNot { it.id in held }) }
    val (were, are) = listOf(before, now).map { view -> view.piles.flatMap { it.pieces }.filterIsInstance<Tube>() }
    val goOn = paid(before, now).isNotEmpty()
    val gliding = glided(before, now, Alley::heard) + glided(before, now, Ring::heard) + glided(before, now, Maze::heard) + glided(before, now, Pond::heard) + glided(before, now, Monkeys::heard) + glided(before, now, IceTray::heard) + glided(before, now, Hoops::heard) + glided(before, now, BlockTower::heard) + glided(before, now, SlotScreen::set)

    return (are - were.toSet()).flatMap { it.hits }.map { Cue.MARBLE_STRUCK to it } + listOfNotNull((Cue.CHIPS_MOVED to GOES_ON).takeIf { goOn }, (Cue.PIECE_TURNED to ADDED_MILLIS).takeIf { addings(before, now).isNotEmpty() }) + gliding.distinct() +
        wholes<Lenses>(before, now).filter { (then, lenses) -> lenses.isBuzzing && !then.isBuzzing }.map { Cue.RAZZ to 0 }
}

/** What the table's timer is heard to tick with, and every so many milliseconds, if it ticks, as `ticking` in `heard.js` has it. One wound up by hand sounds like clockwork, and a light that jumps as it ticks clicks. */
internal val TableView.ticking: Pair<Cue, Int>? get() = ticks?.let { every ->
    val pieces = piles.flatMap { it.pieces }

    when {
        pieces.any { it is Panel && it.make == PanelMake.DIAL } -> Cue.CLOCKWORK
        pieces.any { it is SlideBoard } -> Cue.PROP_HIT
        else -> Cue.TICK
    } to every
}

/** What is heard of what has become of the pieces, but for what [seat] heard as it made it. The browser's page works out the same in `heard.js`. */
internal fun moves(was: TableView, shown: TableView, seat: Seat? = null): List<Cue> {
    val (before, now) = comparable(was, shown)
    val travels = travels(before, now)
    val dice = rolled(before, now).size

    return PieceKind.entries.mapNotNull { kind -> kind.heard(dice)?.takeIf { hasMoved(kind, before, now) } } + listOfNotNull(
        Cue.CHIPS_MOVED.takeIf { before.stakes != now.stakes || paid(before, now).isNotEmpty() },
        Cue.COIN_MOVED.takeIf { gains(before, now).isNotEmpty() },
        Cue.HANDFUL_TAKEN.takeIf { isHandful(before, now) },
        Cue.PIECE_TAKEN.takeIf { travels.any { (to, from) -> isTaken(before, from, now, to) } },
        Cue.PIECE_TURNED.takeIf { isTurned(before, now, travels.keys) },
        Cue.PIECE_DROPPED.takeIf { isDropped(now, travels.keys) },
        // They vanish at once, unlike what else a court does
        Cue.MARBLES_PICKED_UP.takeIf { wholes<Ring>(before, now).any { (then, ring) -> ring.marbles.count { it.seat == null } < then.marbles.count { it.seat == null } } },
        Cue.TILE_MOVED.takeIf { wholes<Tiling>(before, now).any { (then, tiling) -> tiling.laid.size > then.laid.size } },
        wholes<SpringTray>(before, now).firstNotNullOfOrNull { (then, tray) -> tray.heard(then) },
    ) + wholes<Yard>(before, now).flatMap { (then, yard) -> yard.heard(then, seat) } + wholes<Hoops>(before, now).mapNotNull { (then, hoops) -> hoops.snapped(then, seat) }
}

/** Each [T] that a pile is drawn as a whole of, as it was [before] and is [now]. */
private inline fun <reified T : Piece> wholes(before: TableView, now: TableView) =
    listOf(before, now).map { view -> view.piles.mapNotNull { it.pieces.firstOrNull() as? T } }.let { (was, are) -> was.zip(are) }

/** What is [heard] of each [T] as it glides from how it was [before] to how it is [now]. */
private inline fun <reified T : Piece> glided(before: TableView, now: TableView, heard: T.(T) -> List<Pair<Heard, Int>>) =
    wholes<T>(before, now).flatMap { (then, it) -> it.heard(then) }

/** What is heard of a court as it glides, as `ringHeard` in `heard.js` has it: a shot or a lag as it sets off, with the next view, and marbles that hit [HALFWAY]. */
private fun Ring.heard(then: Ring): List<Pair<Cue, Int>> = listOfNotNull(
    (Cue.MARBLE_ROLLED to GLIDE_MILLIS).takeIf { marbles.count { it.shot != null } > then.marbles.count { it.shot != null } },
    (Cue.GLASS_CLICKED to HALFWAY).takeIf { strikes > then.strikes },
    (Cue.BORDER_KNOCKED to HALFWAY).takeIf { knocks > then.knocks },
)

/**
 * What is heard of a barrel of monkeys as it glides, as `monkeysHeard` in `heard.js` has it: the barrel once it is tipped all the way, which pours them
 * out, and a hook that catches or a monkey that lands [HALFWAY], but for those the barrel is heard to pour.
 */
internal fun Monkeys.heard(then: Monkeys): List<Pair<Cue, Int>> = listOfNotNull(
    (Cue.MONKEYS_POURED to 0).takeIf { tip == Monkeys.TIPPED && then.tip < Monkeys.TIPPED },
    (Cue.HOOK_CAUGHT to HALFWAY).takeIf { catches > then.catches },
    (Cue.MONKEY_LANDED to HALFWAY).takeIf { landings > then.landings && tip == 0 },
)

/** What is heard of an alley as it glides, as `alleyHeard` in `heard.js` has it: pucks that hit each other or a wall, and one that drops into the pit, each [HALFWAY], but not the rubber cushions. */
private fun Alley.heard(then: Alley): List<Pair<Cue, Int>> = listOfNotNull(
    Cue.BORDER_KNOCKED.takeIf { clacks > then.clacks },
    Cue.WALL_HIT.takeIf { knocks > then.knocks },
    Cue.DROP.takeIf { drops > then.drops },
).map { it to HALFWAY }

/**
 * What is heard of a board as it glides, as `mazeHeard` in `heard.js` has it: its ball as it sets off rolling or drops into a hole, which is drawn at once, and as it
 * hits a wall [HALFWAY], but for one that is lost in its fall.
 */
private fun Maze.heard(then: Maze): List<Pair<Cue, Int>> {
    val isDropped = hole != null && then.hole == null

    return listOfNotNull(
        (Cue.ROLLING to 0).takeIf { hole == null && round == then.round && maxOf(abs(x - then.x), abs(y - then.y)) > ROLLED },
        (Cue.HOLE_DROP to 0).takeIf { isDropped },
        (Cue.WALL_HIT to HALFWAY).takeIf { !isDropped && knocks > then.knocks },
    )
}

/** What is heard of a pond as it glides, as `pondHeard` in `heard.js` has it: a head as it sets off, and marbles that are eaten or hit each other [HALFWAY]. */
private fun Pond.heard(then: Pond): List<Pair<Cue, Int>> = listOfNotNull(
    (Cue.HEAD_SENT to 0).takeIf { then.heads.zip(heads).any { (old, new) -> new.isUp && !old.isUp } },
    (Cue.DROP to HALFWAY).takeIf { eaten > then.eaten },
    (Cue.MARBLES_MET to HALFWAY).takeIf { strikes > then.strikes },
)

/**
 * What is heard of a frame of ice as it glides, as `iceHeard` in `heard.js` has it: a mallet as it lands, and each block as it comes down on the table, when
 * the frame says it did, the big one with its figure apart. Those are new whenever more have landed, be it at the same moment of the next tick.
 */
private fun IceTray.heard(then: IceTray): List<Pair<Cue, Int>> = listOfNotNull((Cue.ICE_STRUCK to IceTray.SWING).takeIf { strikes > then.strikes }) +
    if (landed > then.landed) listOfNotNull(crash?.let { Cue.FIGURE_FELL to it }) + hits.map { Cue.ICE_LANDED to it } else emptyList()

/**
 * How fast the fastest puck of an alley is seen to roll as [was] comes to be shown as [shown], as a part of how fast one pushed at medium speed
 * sets off, or 0 where none is heard rolling, as `rolling` in `heard.js` has it.
 */
internal fun rolling(was: TableView, shown: TableView): Double {
    val (before, now) = comparable(was, shown)
    val farthest = wholes<Alley>(before, now).flatMap { (then, alley) -> alley.pucks.zip(then.pucks) { at, from -> hypot((at.x - from.x).toDouble(), (at.y - from.y).toDouble()) } }.maxOrNull() ?: 0.0

    return if (farthest > ROLLED) farthest / ROLLS_AS_RECORDED else 0.0
}

/**
 * What is heard of a toy with hoops as it glides, as `hoopsHeard` in `heard.js` has it: each knock on a rim, spread over the glide, since a ball
 * may rattle there, and a ball that hits the cage, lands on a court or knocks into a tray [HALFWAY].
 */
private fun Hoops.heard(then: Hoops): List<Pair<Cue, Int>> {
    val knocks = hits.rim - then.hits.rim

    return (0 until knocks).map { Cue.RIM_HIT to GLIDE_MILLIS * (2 * it + 1) / (2 * knocks) } + listOfNotNull(
        Cue.CAGE_HIT.takeIf { hits.cage > then.hits.cage },
        Cue.BALL_BOUNCED.takeIf { hits.court > then.hits.court },
        Cue.TRAY_KNOCKED.takeIf { hits.tray > then.hits.tray },
    ).map { it to HALFWAY }
}

/**
 * What is heard of a tower of blocks from how it was [then], as `towerHeard` in `heard.js` has it: blocks that are tapped and do not give, at once, or that
 * come down on others, as they are seen to at the end of the glide, each as loud as that was. How wood slides and how it all falls is heard with the board.
 * No block glides to where a fall begins, so what comes with that is heard at once.
 */
internal fun BlockTower.heard(then: BlockTower): List<Pair<Heard, Int>> {
    fun more(count: BlockTower.() -> Int) = (count() - if (turn == then.turn) then.count() else 0).coerceAtMost(100)

    return listOf(Softly(Cue.BLOCK_STUCK, more { stuck }) to 0, Softly(Cue.BLOCK_KNOCKED, more { knocked }) to if (stage == BlockTower.Stage.FELL) 0 else GLIDE_MILLIS).filter { (heard) -> heard.percent > 0 }
}

/** A lever that has snapped up, as `hoopsSnapped` in `heard.js` has it, but for [seat]'s own, which is heard as it is pulled. */
private fun Hoops.snapped(then: Hoops, seat: Seat?): Cue? = Cue.LEVER_SNAPPED.takeIf { snaps.indices.any { end -> end != seat?.index && snaps[end] > then.snaps.getOrElse(end) { 0 } } }

/**
 * Whether a ball is heard rolling down a chute, or out from one to its tray, as [was] comes to be shown as [shown], but not while the table stands
 * still, as it is shown again while paused or waiting on a line, as `chuteRolling` in `heard.js` has it.
 */
internal fun chuteRolling(was: TableView, shown: TableView): Boolean {
    val (before, now) = comparable(was, shown)

    return wholes<Hoops>(before, now).any { (then, hoops) -> hoops.isRolling && hoops != then }
}

/** The bar's jump, or a disc lifted out that was held tight or was loose. */
private fun SpringTray.heard(then: SpringTray): Cue? {
    val gone = then.discs.indices.filter { then.discs[it] != null && discs.getOrNull(it) == null }

    return when {
        then.bar - bar >= SpringTray.TICK -> Cue.BAR_JUMPED
        then.held in gone -> Cue.HELD_ONE_TAKEN
        gone.isNotEmpty() -> Cue.LOOSE_ONE_TAKEN
        else -> null
    }
}

/** A racer pressed a step along, its head flipped over at an end, or a ball landed in a side yard. [seat]'s own racer is heard as it is pressed. */
private fun Yard.heard(then: Yard, seat: Seat?): List<Cue> {
    val racers = then.racers.zip(racers).filterIndexed { at, _ -> at != seat?.index }

    return listOfNotNull(
        Cue.PRESS.takeIf { racers.any { (old, new) -> new.presses > old.presses } },
        Cue.FLIP.takeIf { racers.any { (old, new) -> new.isComingBack != old.isComingBack } },
        Cue.PIECE_DROPPED.takeIf { then.balls.zip(balls).any { (old, new) -> new.isHome && !old.isHome } },
    )
}

private fun hasMoved(kind: PieceKind, before: TableView, now: TableView): Boolean {
    // What glows makes no sound, nor does what only one seat sees, how a piece would lie if played there, a space that is listed only to be in reach or a pen passed on, and chips make their own
    val (were, are) = listOf(before, now).map { view -> view.copy(piles = view.piles.filter { it.kind == kind && it.pieces.isNotEmpty() && (kind != PieceKind.INK || it.place is PilePlace.Cell) }.map { it.copy(glow = emptyMap(), chips = emptyList(), theirs = emptyList(), secret = emptyList(), paid = 0, turned = emptyMap()) }) }

    return if (kind.isRolled) rolled(before, now).any { are.pile(it.pile) != null } else were.solid != are.solid && !isHeardOtherwise(were, are)
}

/** Without what is only to be looked past, as a stone that is yet to be placed, or is heard as it is drawn on. */
private val TableView.solid get() = piles.map { pile -> pile.copy(pieces = pile.pieces.filterIndexed { position, _ -> position !in pile.faded }, faded = emptySet()) }.filter { it.pieces.isNotEmpty() && it.kind != PieceKind.PAD }

/** How often each prop has been set going. */
private val TableView.goings get() = piles.filter { it.kind == PieceKind.PROP }.associate { it.id to it.rolls }

private val TableView.stakes get() = piles.filter { it.chips.isNotEmpty() || it.theirs.isNotEmpty() }.associate { it.id to (it.chips to it.theirs) }

/** What is heard as a piece comes to another pile, or so many [dice] are rolled. */
private fun PieceKind.heard(dice: Int): Cue? = when (this) {
    PieceKind.CARD, PieceKind.WIDE_CARD, PieceKind.DEED, PieceKind.HEADSHOT, PieceKind.PHRASE, PieceKind.SLIP, PieceKind.STRIP, PieceKind.WORD_CARD, PieceKind.PICTURE_CARD, PieceKind.BADGE -> Cue.CARD_MOVED
    PieceKind.CHECKER, PieceKind.MARK, PieceKind.CHESSMAN, PieceKind.BLOCK, PieceKind.PEG, PieceKind.SOLDIER, PieceKind.TOKEN, PieceKind.CAR -> Cue.CHECKER_MOVED
    PieceKind.FLAP, PieceKind.PORTRAIT, PieceKind.TRAY -> Cue.FLAP_MOVED
    PieceKind.DOMINO, PieceKind.NUMBER_TILE, PieceKind.MAHJONG_TILE, PieceKind.LETTER_TILE, PieceKind.IVORY_TILE, PieceKind.TRIOMINO, PieceKind.PANEL, PieceKind.SECTION -> Cue.TILE_MOVED
    PieceKind.BAG, PieceKind.POUCH -> Cue.BAG_USED
    PieceKind.COIN, PieceKind.SPOON -> Cue.COIN_MOVED
    PieceKind.GEM -> Cue.GEM_MOVED
    PieceKind.PIN, PieceKind.MODEL -> Cue.PIN_MOVED
    PieceKind.PAPER, PieceKind.PAD, PieceKind.INK -> Cue.PEN_USED
    PieceKind.STONE -> Cue.STONE_MOVED
    PieceKind.MARBLE, PieceKind.OPAQUE_MARBLE -> Cue.MARBLE_MOVED
    PieceKind.CHIP, PieceKind.CASINO_CHIP -> Cue.CHIPS_MOVED
    PieceKind.DIE -> if (dice <= A_FEW) Cue.DIE_ROLLED else Cue.DICE_ROLLED
    PieceKind.PIG -> Cue.PIGS_ROLLED
    PieceKind.LETTER_DIE -> Cue.TRAY_SHAKEN
    PieceKind.SPINNER, PieceKind.MAT -> Cue.WHEEL_SPUN
    PieceKind.POND, PieceKind.TUBE, PieceKind.SPRING_TRAY, PieceKind.DISC, PieceKind.DESK, PieceKind.YARD, PieceKind.RING, PieceKind.MAZE, PieceKind.ALLEY, PieceKind.ICE_TRAY, PieceKind.MONKEYS, PieceKind.BLOCK_TOWER, PieceKind.LENSES, PieceKind.HOOPS, PieceKind.TILING, PieceKind.FORM, PieceKind.KEY, PieceKind.PROP, PieceKind.WHEEL -> null
}

private val Sound.cue: Cue get() = when (this) {
    Sound.KNOCK -> Cue.KNOCK
    Sound.BUST -> Cue.BUST
    Sound.BLAST -> Cue.BLAST
    Sound.CHEER -> Cue.CHEER
    Sound.NIGHTFALL -> Cue.NIGHTFALL
    Sound.DAWN -> Cue.DAWN
    Sound.TIME_UP -> Cue.TIME_UP
    Sound.BUZZER -> Cue.BUZZER
    Sound.CLICK -> Cue.CLICK
    Sound.TWANG -> Cue.TWANG
    Sound.PULL -> Cue.PULL
    Sound.DROP -> Cue.DROP
    Sound.POUR -> Cue.POUR
    Sound.FLICK -> Cue.FLICK
    Sound.SLIDE -> Cue.SLIDE
    Sound.LAND -> Cue.LAND
    Sound.SHOT -> Cue.SHOT
}

private fun isHeardOtherwise(before: TableView, now: TableView): Boolean {
    val came = travels(before, now).keys

    return isDropped(now, came) || isHandful(before, now) || came.isEmpty() && isTurned(before, now, came)
}

/** Only of a disc, which has two sides to turn. Anything else that is seen to change was put there or uncovered, and is heard at once. */
private fun isTurned(before: TableView, now: TableView, came: Set<PiecePlace>) = turnedOver(before, now, came).keys.any { place -> now.piles.any { it.id == place.pile && it.kind == PieceKind.CHECKER } }

private fun isHandful(before: TableView, now: TableView) = before.piles.any { pile -> pile.isHollow && pile.pieces.size > 1 + (now.piles.firstOrNull { it.id == pile.id }?.pieces?.size ?: 0) }

private fun isDropped(now: TableView, came: Set<PiecePlace>) = came.any { now.isUpright(it.pile) }

/**
 * Whether the table waits on [seat] alone, or while another still in the game, as far as its piles tell, is not waited on.
 * Where every seat is, as to turn a card each, nobody is kept waiting. Nor is it while the game [goes on without][goesOnWithout] it.
 */
private fun Snapshot.isTurnOf(seat: Seat): Boolean = seat in toAct && !goesOnWithout(seat) && (toAct.size == 1 || view.seatsWithPieces.any { it !in toAct })

/** Whether the game soon goes on by itself unless [seat] speaks up, as while it may respond to what someone does. Nobody's turn comes with that, nor is anyone's over. */
private fun Snapshot.goesOnWithout(seat: Seat): Boolean = view.silence.isNotEmpty() && (toAct.isEmpty() || timer != null && (seat !in toAct || moves.all { it in raced }))

/** Whether the table has come to wait on [seat], and no longer does on another, where no piles tell of any. */
private fun Snapshot.hasPassedTo(seat: Seat, before: Snapshot): Boolean = !goesOnWithout(seat) && view.seatsWithPieces.isEmpty() && seat in toAct - before.toAct && (before.toAct - toAct).isNotEmpty()

private val TableView.seatsWithPieces: List<Seat> get() = solid.mapNotNull { it.id.seat }

/** Gives a player the cues of the games played on this phone, as their [settings] have it. */
class TableCues(private val settings: () -> CueSettings) {
    // Kept between one follow and the next, since a line that is back or a screen that is rebuilt goes on with the same game
    private var last: Pair<SeatLink, Snapshot>? = null
    private var lastTurn: Pair<SeatLink, Snapshot>? = null

    /** Follows the latest game of [games], each the links to its seats played here and empty between games, and gives its [cues], with those of its timer. What goes its own way is heard from when it is seen to set off, which is waited for with [setsOff]. */
    suspend fun follow(games: Flow<List<SeatLink>>, cues: Cues, setsOff: suspend () -> Unit = {}) = games.distinctUntilChanged().collectLatest { links ->
        // Any of several seats will do: what the others do shows in its view too. Nobody's turn is told on a phone they share, nor to one that watches
        links.firstOrNull()?.let { follow(it, links.drop(1), cues, own = it.seat.takeIf { links.size == 1 }, setsOff) } ?: cues.callOff()
    }

    /** Gives what only this phone's player hears with [cues], as a touch that plays nothing. */
    fun hear(heard: Heard, cues: Cues) = cues.give(heard)

    /** Keeps [heard] heard with [cues], round and round, at so much [part] of as loud as recorded and so many times as quick as [pace] says, until that part is 0. */
    fun keep(heard: Heard, part: Float, pace: Float, cues: Cues) = cues.keep(heard, loudness(heard, part), pace)

    /** Has [cues] stand by through each game of [games], if they are to be heard. */
    suspend fun standBy(games: Flow<List<SeatLink>>, cues: Cues) = games.map { it.isNotEmpty() && settings().sound }.distinctUntilChanged().collectLatest { heard ->
        if (heard) {
            cues.standBy()
        }
    }

    private suspend fun follow(link: SeatLink, others: List<SeatLink>, cues: Cues, own: Seat?, setsOff: suspend () -> Unit) = coroutineScope {
        // The call was taken down with the line, and a turn already told of is not told again
        if (own != null && lastShown(link)?.isTurnOf(own) == true) {
            cues.call()
        }

        // What the last two snapshots of each other seat played here offered it: its link may be a snapshot ahead of this one, or behind
        val elsewhere = others.map { other -> other.snapshots.runningFold(emptyList<Move>() to emptyList<Move>()) { (_, before), now -> before to now.moves }.stateIn(this) }

        launch {
            var rolled = TimeSource.Monotonic.markNow() - ROLLS
            var offeredElsewhere = emptyList<Move>()
            val keeping = mutableMapOf<PileId, Keeping>()
            coroutineContext.job.invokeOnCompletion { keeping.values.forEach { it.stop() } }

            link.snapshots.collect { now ->
                val before = lastShown(link)
                last = link to now

                if (link.seat !in now.toAct) {
                    cues.callOff()
                }
                cues(before, now, own, lastTurn?.takeIf { it.first === link }?.second).forEach { cues.give(it) }
                if (own == null || !now.goesOnWithout(own)) {
                    lastTurn = link to now
                }

                fun hear(beats: List<Pair<Heard, Int>>, isStillSo: () -> Boolean = { true }) = beats.forEach { (heard, after) ->
                    launch {
                        withTimeoutOrNull(TOO_LATE) { setsOff() } ?: return@launch
                        delay(after.milliseconds)
                        if (!isStillSo()) return@launch
                        if (heard == Cue.ROLLING) {
                            if (rolled.elapsedNow() < ROLLS) return@launch
                            rolled = TimeSource.Monotonic.markNow()
                        }
                        cues.give(heard)
                    }
                }

                before?.let { was ->
                    // It may have been set going again by then, as where word of several things came at once
                    going(was.view, now.view).forEach { (pile, prop) ->
                        hear(prop.beats) { lastShown(link)?.view?.goings?.get(pile) == now.view.goings[pile] }
                        prop.keeps.takeIf { it.isNotEmpty() }?.let { keeping.getOrPut(pile) { Keeping(cues) }.start(it, this, setsOff) }
                    }
                    hear(later(was.view, now.view, was.moves + offeredElsewhere))
                }
                offeredElsewhere = elsewhere.flatMap { it.value.toList().flatten() }
            }
        }

        launch {
            link.drawings.map { drawings -> drawings.values.sumOf { it.lines.size } }.runningReduce { before, now -> now.also { if (it > before) cues.give(Cue.PEN_USED) } }.collect()
        }

        // Not on a phone everyone plays around, where it is always someone's turn
        if (own != null) {
            launch { remind(link, own, cues) }
        }

        launch { tick(link, cues) }
        launch {
            keepGoing(link, cues, setsOff, Cue.PUCK_ROLLING) { was, shown -> rolling(was, shown).let { fast -> min(fast, 1.0).toFloat() to sqrt(fast).coerceIn(SLOWEST_PACE, FASTEST_PACE).toFloat() } }
        }
        // As loud and as quick as recorded all the way, as on the toy
        launch { keepGoing(link, cues, setsOff, Cue.CHUTE_ROLLING) { was, shown -> (if (chuteRolling(was, shown)) 1f else 0f) to 1f } }
    }

    private suspend fun tick(link: SeatLink, cues: Cues) = link.snapshots.map { it.view.ticking }.distinctUntilChanged().collectLatest { ticking ->
        val (cue, every) = ticking ?: return@collectLatest

        while (true) {
            cues.give(cue)
            delay(every.milliseconds)
        }
    }

    /**
     * Keeps [heard] going as each view shows it, from when the board is seen to glide there until the next, or for want of one: at so much of as
     * loud as recorded, and so many times as quick, as [kept] has it of how one view came to be shown as the next. Silent, it is stopped.
     */
    private suspend fun keepGoing(link: SeatLink, cues: Cues, setsOff: suspend () -> Unit, heard: Cue, kept: (TableView, TableView) -> Pair<Float, Float>) {
        var before = lastShown(link)

        try {
            link.snapshots.map { now -> (before?.let { kept(it.view, now.view) } ?: (0f to 1f)).also { before = now } }
                .dropWhile { it.first == 0f }
                .distinctUntilChanged { was, now -> was.first == 0f && now.first == 0f }
                .collectLatest { (part, going) ->
                    setsOff()
                    cues.keep(heard, loudness(heard, part), going)
                    if (part > 0) {
                        delay(STILL)
                        cues.keep(heard, 0f, going)
                    }
                }
        } finally {
            cues.keep(heard, 0f, 1f)
        }
    }

    private fun lastShown(link: SeatLink): Snapshot? = last?.takeIf { it.first === link }?.second

    /** What one prop keeps going, from when it is seen to set off: anything it kept before stops, unless it starts that again at once, which goes on. */
    private inner class Keeping(private val cues: Cues) {
        private var going: Job? = null
        private val on = mutableSetOf<Heard>()

        fun start(kept: List<Kept>, scope: CoroutineScope, setsOff: suspend () -> Unit) {
            going?.cancel()
            (on - kept.filter { it.from == 0 }.map { it.heard }.toSet()).forEach { keep(it, 0f) }
            going = scope.launch {
                if (withTimeoutOrNull(TOO_LATE) { setsOff() } == null) {
                    // Too late to go with what it is the sound of, so that nothing is left going on and on
                    on.toList().forEach { keep(it, 0f) }
                    return@launch
                }
                for ((heard, from, until) in kept) {
                    launch {
                        delay(from.milliseconds)
                        keep(heard, 1f)
                        delay((until - from).milliseconds)
                        for (step in FADES - 1 downTo 0) {
                            delay(FADING / FADES)
                            keep(heard, step.toFloat() / FADES)
                        }
                    }
                }
            }
        }

        fun stop() {
            going?.cancel()
            on.toList().forEach { keep(it, 0f) }
        }

        private fun keep(heard: Heard, part: Float) {
            cues.keep(heard, loudness(heard, part), 1f)
            if (part > 0) on += heard else on -= heard
        }
    }

    private suspend fun remind(link: SeatLink, seat: Seat, cues: Cues) {
        // The wait starts again when the seat is offered moves afresh or a prop does more, which its player watches, and not whenever another seat moves. One that plays alone has its turn all along, also while it can only watch
        val waitedOnSince = link.snapshots.map { now -> (now.offeredSince to now.view.goings).takeIf { now.isTurnOf(seat) && now.moves.isNotEmpty() && now.hold == null } }.distinctUntilChanged()
        // As it does whenever what the seat holds moves, which is its player at play
        val held = link.snapshots.map { now -> now.moves.filterIsInstance<Move.Hold>().map { now.view.pile(it.pile)?.pieces } }.distinctUntilChanged()

        waitedOnSince.collectLatest { since ->
            val interval = settings().reminder

            if (since != null && interval != null) {
                cues.stayAwake {
                    held.collectLatest {
                        while (true) {
                            delay(interval)
                            cues.give(Cue.YOUR_TURN, isReminder = true)
                        }
                    }
                }
            }
        }
    }

    /** How loud [heard] is kept, at so much [part] of as loud as recorded, as the player's settings have it. */
    private fun loudness(heard: Heard, part: Float = 1f) = if (settings().isHeard(heard)) part * settings().soundVolume else 0f

    private fun Cues.give(heard: Heard, isReminder: Boolean = false) {
        if (settings().isHeard(heard)) {
            sound(heard, settings().soundVolume)
        }
        // Play makes a sound too often to be felt each time
        if (settings().vibration && heard is Cue && !heard.isSoundOfPlay) {
            vibrate(heard, evenInSight = isReminder)
        }
        if (heard == Cue.YOUR_TURN) {
            call()
        }
    }
}
