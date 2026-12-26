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
import com.sqftware.gamenight.table.ChainReaction
import com.sqftware.gamenight.table.Clack
import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.Desk
import com.sqftware.gamenight.table.Hoops
import com.sqftware.gamenight.table.HorseRace
import com.sqftware.gamenight.table.HorseRace.Companion.GATE
import com.sqftware.gamenight.table.HorseRace.Companion.SLOWS
import com.sqftware.gamenight.table.HorseRace.Companion.WIRE
import com.sqftware.gamenight.table.IceTray
import com.sqftware.gamenight.table.Lane
import com.sqftware.gamenight.table.Lenses
import com.sqftware.gamenight.table.Maze
import com.sqftware.gamenight.table.MoneyReels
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
import com.sqftware.gamenight.table.PocketBoard
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.PopDie
import com.sqftware.gamenight.table.PrizeWheel
import com.sqftware.gamenight.table.Prop
import com.sqftware.gamenight.table.Quilting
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
import com.sqftware.gamenight.table.TissueHoop
import com.sqftware.gamenight.table.Tower
import com.sqftware.gamenight.table.Tube
import com.sqftware.gamenight.table.Tweezers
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
import com.sqftware.gamenight.ui.table.isWhole
import com.sqftware.gamenight.ui.table.paid
import com.sqftware.gamenight.ui.table.rolled
import com.sqftware.gamenight.ui.table.travels
import com.sqftware.gamenight.ui.table.turnedOver
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.runningReduce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** How far anything goes from one view to the next, in tenths of a millimeter, for it to be heard rolling or sliding, as in `heard.js`. */
private const val ROLLED = 10

/**
 * How far each goes from one view to the next to be heard as loud and as quick as it was recorded, in tenths of a millimeter, as in `heard.js`: a puck
 * pushed at medium speed as it sets off, a marble shot so, a folded sheet flicked softly, a steel ball that has rolled a
 * hand's width down a board, a weight pushed at medium speed down a shuffleboard table as it sets off, a disc so down a court, and a ring struck so.
 */
private const val PUSHED = 1_320.0
private const val SHOT = 950.0
private const val FLICKED = 500.0
private const val TILTED = 125.0
private const val SLID = 1_110.0
private const val CUED = 2_110.0
private const val SENT = 2_500.0

/** How many degrees a crank turned once a second goes from one view to the next, which is heard as loud and as quick as recorded, as in `heard.js`. */
private const val CRANKED = 36.0

/** Halfway through the glide from one view to the next, which is as near as a view tells when in its tick something hit something, as in `heard.js`. */
private const val HALFWAY = GLIDE_MILLIS / 2

/** How long a cue may wait for its board to be seen to set off, after which it would come late, as all held up with it would, out of sight where nothing is drawn. */
private val TOO_LATE = 500.milliseconds

/** In how many steps what is kept going fades away once it is over, as in the page's `roll.js`. */
private const val FADES = 12

/** How long a roll goes on for want of another view, as when the line to the host is lost, as in the page's `sound.js`. */
private val STILL = 200.milliseconds

/** How much slower and quicker than recorded a puck may be heard, which is as far as Android plays one either way. */
private const val SLOWEST_PACE = 0.5
private const val FASTEST_PACE = 2.0

/** How quick something that rolls or slides is heard at the slowest, of as recorded, and how much quicker as it comes to go as fast as recorded, as in `heard.js`. */
private const val SLOWEST = 0.85
private const val QUICKER = 0.35

/** How quick something that rolls or slides is heard as it goes so much of as fast as it is heard as recorded: near the pitch of its recording, as its owner picked it. */
internal fun rubbed(part: Double) = SLOWEST + QUICKER * part

/**
 * How loud and how quick [heard] is as what goes so [fast], as a part of how fast it is heard as loud and as quick as recorded, as `heardAt` in `heard.js` has
 * it: louder as it goes faster, up to that, and a little quicker. Pucks and a ball in a chute go from half as quick to twice.
 */
private fun heardAt(heard: Cue, fast: Double): Pair<Double, Double> {
    val part = min(fast, 1.0)

    return when (heard) {
        Cue.PUCK_ROLLING, Cue.CHUTE_ROLLING -> part to sqrt(fast).coerceIn(SLOWEST_PACE, FASTEST_PACE)
        else -> part to rubbed(part)
    }
}

/**
 * What a player should know of, now that they are shown [now] and were last shown [before], if anything yet. It may be that it is
 * [seat]'s turn, which a phone everyone plays around tells nobody, and which it was already where it was [at the last turn][turn].
 */
fun cues(before: Snapshot?, now: Snapshot, seat: Seat?, turn: Snapshot? = before): List<Cue> = (before?.let { moves(it.view, now.view, seat) }.orEmpty() + listOfNotNull(
    now.view.notice?.takeIf { before != null && it != before.view.notice }?.sound?.cue,
    when {
        now.outcome != null -> Cue.GAME_OVER.takeIf { before != null && before.outcome == null }
        seat != null && !now.isReplay && (now.isTurnOf(seat) && turn?.isTurnOf(seat) != true || before != null && now.hasPassedTo(seat, before)) -> Cue.YOUR_TURN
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
    is MoneyReels -> heard
    is HorseRace -> if (millis == 0) emptyList() else listOf(Cue.BUGLE_BLOWN to 0, Cue.GATE_OPENED to GATE) + (GATE until SLOWS - LAST_GALLOP step GALLOPS).map { Cue.HORSES_GALLOPED to it } + listOf(Cue.HORSES_SLOWED to SLOWS, Cue.CROWD_ROARED to WIRE - SWELLS)
    else -> hits.map { Cue.PROP_HIT to it }
}

/** What a prop keeps going as it sets off, as `keptOf` in `heard.js` has it. */
internal val Prop.keeps: List<Kept> get() = when (this) {
    is SlotScreen -> kept
    is MoneyReels -> kept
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
 * of lenses as they start to buzz. But nothing of the piece on top of a pile that a seat here was [offered] to hold, whose own screen moves it and is
 * heard as it does.
 */
internal fun later(was: TableView, shown: TableView, offered: List<Move> = emptyList(), seat: Seat? = null): List<Pair<Heard, Int>> {
    val (before, now) = comparable(was, shown).without(offered)
    val (were, are) = listOf(before, now).map { view -> view.piles.flatMap { it.pieces }.filterIsInstance<Tube>() }
    val goOn = paid(before, now).isNotEmpty()
    val gliding = glided(before, now, Alley::heard) + glided(before, now, Ring::heard) + mazes(before, now, seat) + glided(before, now, Pond::heard) + glided(before, now, Monkeys::heard) + glided(before, now, IceTray::heard) + glided(before, now, Hoops::heard) + glided(before, now, BlockTower::heard) + glided(before, now, SlotScreen::set) + glided(before, now, MoneyReels::set) + glided(before, now, Lane::heard) + glided(before, now, TissueHoop::heard) + glided(before, now, Tweezers::heard) + glided(before, now, PoolTable::heard) + glided(before, now, PocketBoard::heard)

    return (are - were.toSet()).flatMap { it.hits }.map { Cue.MARBLE_STRUCK to it } + listOfNotNull((Cue.CHIPS_MOVED to GOES_ON).takeIf { goOn }, (Cue.PIECE_TURNED to ADDED_MILLIS).takeIf { addings(before, now).isNotEmpty() }) + gliding.distinct() +
        wholes<Lenses>(before, now).filter { (then, lenses) -> lenses.isBuzzing && !then.isBuzzing }.map { Cue.RAZZ to 0 } +
        wholes<Contraption>(before, now).flatMap { (then, trap) -> trap.handled(then) } + sprung(was, shown)
}

/** Both without what lies on top of any pile that a seat here was [offered] to hold. */
private fun Pair<TableView, TableView>.without(offered: List<Move>): Pair<TableView, TableView> {
    val held = offered.filterIsInstance<Move.Hold>().map { it.pile }
    fun TableView.others() = copy(piles = piles.map { if (it.id in held) it.copy(pieces = it.pieces.drop(1)) else it })

    return first.others() to second.others()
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
    ) + wholes<Yard>(before, now).flatMap { (then, yard) -> yard.heard(then, seat) } + wholes<Hoops>(before, now).mapNotNull { (then, hoops) -> hoops.snapped(then, seat) } +
        wholes<Quilting>(before, now).flatMap { (then, quilting) -> quilting.heard(then) } + wholes<Contraption>(before, now).flatMap { (then, trap) -> trap.heard(then) }
}

/** What is heard of a trap as someone else handles it, as `trapHandled` in `heard.js` has it: a loose piece put in place. */
private fun Contraption.handled(then: Contraption): List<Pair<Cue, Int>> = listOfNotNull((Cue.PART_SET to 0).takeIf { held == null && then.held in lies })

/** What is heard of a trap as it goes off, or as a piece falls off it, from when it is seen to, as `trapSprung` in `heard.js` has it. Whoever did not see it by itself before sees only how it ended. */
private fun sprung(before: TableView, now: TableView): List<Pair<Heard, Int>> {
    if (before.piles.none { it.kind == PieceKind.CONTRAPTION && it.isWhole }) return emptyList()
    val (were, are) = listOf(before, now).map { view -> view.piles.flatMap { it.pieces }.filterIsInstance<ChainReaction>() }
    val slips = wholes<Contraption>(before, now).mapNotNull { (then, trap) -> trap.slip.takeIf { trap.falls > then.falls } }

    return (are - were.toSet() + slips).flatMap { it.heard }.map { (clack, at, loud) -> Softly(clack.cue, loud) to at }
}

private val Clack.cue get() = when (this) {
    Clack.SNAP -> Cue.SIGN_SNAPPED
    Clack.KICK -> Cue.BUCKET_KICKED
    Clack.TIP -> Cue.BUCKET_TIPPED
    Clack.STEP -> Cue.STAIR_KNOCKED
    Clack.TUB -> Cue.BATHTUB_HIT
    Clack.BOARD -> Cue.BOARD_SLAPPED
    Clack.DIVE -> Cue.DIVER_LANDED
    Clack.TOOTH -> Cue.TOOTH_CAUGHT
    Clack.CAGE -> Cue.CAGE_LANDED
    Clack.FALL -> Cue.PART_FELL
}

/** What is heard of a trap, as `trapHeard` in `heard.js` has it: the cage, as it slides down its post once it is let go of. */
private fun Contraption.heard(then: Contraption): List<Cue> = listOfNotNull(Cue.PART_FELL.takeIf { falls > then.falls && slip == null })

/** Each [T] that a pile is drawn as a whole of, or holds, as it was [before] and is [now]. */
private inline fun <reified T : Piece> wholes(before: TableView, now: TableView) =
    listOf(before, now).map { view -> view.piles.mapNotNull { pile -> pile.pieces.firstNotNullOfOrNull { it as? T } } }.let { (was, are) -> was.zip(are) }

/** What is heard of two quilts, as `quiltingHeard` in `heard.js` has it: a patch sewn on, a time token that goes, or buttons that come in. */
private fun Quilting.heard(then: Quilting): List<Cue> = then.quilts.zip(quilts).let { quilts ->
    listOfNotNull(
        Cue.TILE_MOVED.takeIf { quilts.any { (was, quilt) -> quilt.laid.size > was.laid.size } },
        Cue.CHECKER_MOVED.takeIf { quilts.any { (was, quilt) -> quilt.at > was.at } },
        Cue.CHIPS_MOVED.takeIf { quilts.any { (was, quilt) -> quilt.buttons > was.buttons } },
    )
}

/** What is [heard] of each [T] as it glides from how it was [before] to how it is [now]. */
private inline fun <reified T : Piece> glided(before: TableView, now: TableView, heard: T.(T) -> List<Pair<Heard, Int>>) =
    wholes<T>(before, now).flatMap { (then, it) -> it.heard(then) }

/** What of [cues] is heard [HALFWAY], as `counted` in `heard.js` has it: each whose count is more than it was [then]. */
private fun <T> T.counted(then: T, vararg cues: Pair<(T) -> Int, Cue>): List<Pair<Cue, Int>> = cues.filter { (count) -> count(this) > count(then) }.map { (_, cue) -> cue to HALFWAY }

private fun Ring.heard(then: Ring) = counted(then, Ring::strikes to Cue.GLASS_CLICKED, Ring::knocks to Cue.BORDER_KNOCKED)

/** But not the rubber cushions. */
private fun Alley.heard(then: Alley) = counted(then, Alley::clacks to Cue.BORDER_KNOCKED, Alley::knocks to Cue.WALL_HIT, Alley::drops to Cue.DROP)

/**
 * What is heard of a barrel of monkeys as it glides, as `monkeysHeard` in `heard.js` has it: the barrel once it is tipped all the way, which pours them
 * out, and a hook that catches or a monkey that lands, but for those the barrel is heard to pour.
 */
internal fun Monkeys.heard(then: Monkeys): List<Pair<Cue, Int>> =
    listOfNotNull((Cue.MONKEYS_POURED to 0).takeIf { tip == Monkeys.TIPPED && then.tip < Monkeys.TIPPED }) +
        counted(then, Monkeys::catches to Cue.HOOK_CAUGHT) + if (tip == 0) counted(then, Monkeys::landings to Cue.MONKEY_LANDED) else emptyList()

/** How many percent as loud what happens on another seat's board is heard as its own player hears it: from across the table, as in `heard.js`. */
private const val OTHER_BOARD = 20

/** Each board as it was [before] and is [now], and how many percent as loud [seat] hears it: [another seat's][OTHER_BOARD] from across the table, as `boards` in `heard.js`. */
private fun boards(before: TableView, now: TableView, seat: Seat?): List<Triple<Maze, Maze, Int>> = now.piles.mapNotNull { pile ->
    val maze = pile.pieces.firstOrNull() as? Maze ?: return@mapNotNull null
    val then = before.pile(pile.id)?.pieces?.firstOrNull() as? Maze ?: return@mapNotNull null

    Triple(then, maze, if (seat == null || pile.id.seat == null || pile.id.seat == seat) 100 else OTHER_BOARD)
}

/** What [seat] hears of boards as they glide. */
private fun mazes(before: TableView, now: TableView, seat: Seat?): List<Pair<Heard, Int>> =
    boards(before, now, seat).flatMap { (then, maze, loud) -> maze.heard(then).map { (cue, after) -> (if (loud < 100) Softly(cue, loud) else cue) to after } }

/** What disks on a bed are heard as, as `LANES` in `heard.js` has it: sliding, as loud and as quick as recorded where one goes [slid] so far from one view to the next, as two meet, and as one falls beside it. */
private enum class Sliding(val heard: Cue, val slid: Double, val met: Cue, val fell: Cue) {
    WEIGHTS(Cue.WEIGHT_SLIDING, SLID, Cue.WEIGHTS_MET, Cue.WEIGHT_FELL),
    DISCS(Cue.DISC_SLIDING, CUED, Cue.DISCS_MET, Cue.DISC_FELL),
}

private val Lane.Bed.sliding get() = when (this) {
    Lane.Bed.TABLE -> Sliding.WEIGHTS
    Lane.Bed.COURT -> Sliding.DISCS
}

private fun Lane.heard(then: Lane) = counted(then, Lane::strikes to bed.sliding.met, Lane::falls to bed.sliding.fell)

/** Its ball as it drops into a hole, which is drawn at once, or as it hits a wall, but for one that is lost in its fall. */
private fun Maze.heard(then: Maze) = if (hole != null && then.hole == null) listOf(Cue.HOLE_DROP to 0) else counted(then, Maze::knocks to Cue.WALL_HIT)

/** A head as it sets off, and marbles that are eaten or hit each other. */
private fun Pond.heard(then: Pond): List<Pair<Cue, Int>> =
    listOfNotNull((Cue.HEAD_SENT to 0).takeIf { then.heads.zip(heads).any { (old, new) -> new.isUp && !old.isUp } }) + counted(then, Pond::eaten to Cue.DROP, Pond::strikes to Cue.MARBLES_MET)

/**
 * What is heard of a frame of ice as it glides, as `iceHeard` in `heard.js` has it: a mallet as it lands, and each block as it comes down on the table, when
 * the frame says it did, the big one with its figure apart. Those are new whenever more have landed, be it at the same moment of the next tick.
 */
private fun IceTray.heard(then: IceTray): List<Pair<Cue, Int>> = listOfNotNull((Cue.ICE_STRUCK to IceTray.SWING).takeIf { strikes > then.strikes }) +
    if (landed > then.landed) listOfNotNull(crash?.let { Cue.FIGURE_FELL to it }) + hits.map { Cue.ICE_LANDED to it } else emptyList()

/** How loud a marble knocks on another on a tissue at most, in percent of how loud they knock in a pond: the tissue takes up most of it. */
private const val ON_TISSUE = 20

/**
 * What is heard of a tissue in a hoop that has gone on a tick, or had a marble set down, as `tissueHeard` in `heard.js` has it: each knock of a marble on
 * another, as one set down does on those it touches, each crackle of a tear and each marble landing on the base, as loud as that was, when it was in the tick.
 */
private fun TissueHoop.heard(then: TissueHoop): List<Pair<Heard, Int>> = if (tick == then.tick && marbles.size == then.marbles.size && tissues == then.tissues) emptyList() else
    knocks.map { Softly(Cue.MARBLES_MET, maxOf(1, ON_TISSUE * it.loud / 100)) to it.at } + rips.map { Cue.TISSUE_TORE to it } + clatter.map { Softly(Cue.MARBLE_LANDED, it.loud) to it.at }

/** Tweezers that have gripped a marble, as `tweezersHeard` in `heard.js` has it. A marble set down on the tissue is heard only as it knocks others there. */
private fun Tweezers.heard(then: Tweezers): List<Pair<Heard, Int>> = listOfNotNull((Cue.TWEEZERS_GRIPPED to 0).takeIf { grips > then.grips })

/** The cue as it strikes and all that the balls of a pool table hit in a tick, each when it was and as loud, but never how they roll, which nobody hears on cloth, as `poolHeard` in `heard.js` has it. */
private fun PoolTable.heard(then: PoolTable): List<Pair<Heard, Int>> = if (tick == then.tick) emptyList() else hits.map { Softly(it.on.heard, it.loud) to it.after }

private val PoolTable.On.heard get() = when (this) {
    PoolTable.On.CUE -> Cue.CUE_STRUCK
    PoolTable.On.RACK -> Cue.RACK_SCATTERED
    PoolTable.On.BALL -> Cue.BALLS_CLICKED
    PoolTable.On.CUSHION -> Cue.CUSHION_HIT
    PoolTable.On.POCKET -> Cue.BALL_POCKETED
}

/** What its rings met on their way since [then], each as it did. */
private fun PocketBoard.heard(then: PocketBoard): List<Pair<Heard, Int>> = if (tick == then.tick) emptyList() else hits.map { Softly(it.on.heard, it.loud) to it.after }

private val PocketBoard.On.heard get() = when (this) {
    PocketBoard.On.CUE -> Cue.RING_STRUCK
    PocketBoard.On.RING -> Cue.RINGS_MET
    PocketBoard.On.RIM -> Cue.RIM_KNOCKED
    PocketBoard.On.POCKET -> Cue.RING_POCKETED
}

/**
 * How loud and how quick what rolls or slides on a board is heard as [was] comes to be shown as [shown], by what it is heard as, as `rolling` in `heard.js` has
 * it: as [fast as it is seen to go][heardAt], and a ball on a board that is not [seat]'s from across the table. A ball in a chute is as loud and as quick as
 * recorded all the way, as on the toy. A crank that a seat here was [offered] to turn is heard as it does.
 */
internal fun rolling(was: TableView, shown: TableView, seat: Seat? = null, offered: List<Move> = emptyList()): Map<Cue, Pair<Double, Double>> {
    val (before, now) = comparable(was, shown).without(offered)
    val fastest = listOfNotNull(
        fastest<Alley>(before, now, Cue.PUCK_ROLLING) { then -> gone(then) / PUSHED },
        fastest<Ring>(before, now, Cue.MARBLE_ROLLING) { then -> gone(then) / SHOT },
        fastest<TissueHoop>(before, now, Cue.MARBLE_ROLLING) { then -> gone(then) / SHOT },
        fastest<Desk>(before, now, Cue.PAPER_SLIDING) { then -> gone(then) / FLICKED },
        wholes<Lane>(before, now).map { (then, lane) -> lane.bed.sliding.run { heard to lane.gone(then) / slid } }.maxByOrNull { (_, fast) -> fast },
        fastest<PocketBoard>(before, now, Cue.RING_SLIDING) { then -> gone(then) / SENT },
        fastest<Hoops>(before, now, Cue.CHUTE_ROLLING) { then -> if (isRolling && this != then) 1.0 else 0.0 },
        fastest<Contraption>(before, now, Cue.CRANK_TURNING) { then -> (turned - then.turned).coerceAtLeast(0) / CRANKED },
    ).associate { (heard, fast) -> heard to heardAt(heard, fast) }
    // Shown again as they were, as someone tilts one between two ticks, boards say nothing of their balls
    val tilted = if (wholes<Maze>(before, now).all { (then, it) -> then == it }) emptyList() else boards(before, now, seat).map { (then, maze, loud) -> heardAt(Cue.ROLLING, maze.gone(then) / TILTED).let { (volume, pace) -> volume * loud / 100 to pace } }

    return fastest + listOfNotNull(tilted.maxByOrNull { (volume) -> volume }?.let { Cue.ROLLING to it })
}

/** How [fast] the fastest goes on any [T], by what it is [heard] as, or null without one. */
private inline fun <reified T : Piece> fastest(before: TableView, now: TableView, heard: Cue, fast: T.(T) -> Double): Pair<Cue, Double>? =
    wholes<T>(before, now).maxOfOrNull { (then, it) -> it.fast(then) }?.let { heard to it }

/** How far the fastest puck has gone from how they were [then], or 0 where it is not heard to. */
private fun Alley.gone(then: Alley): Double = farthest(pucks.zip(then.pucks) { at, from -> at.x - from.x to at.y - from.y })

/** How far the fastest marble has gone that was rolling [then]. One that was not may have been set down for its shot. */
private fun Ring.gone(then: Ring): Double {
    val were = then.marbles.filter { it.isRolling }.associateBy { it.number }

    return farthest(marbles.mapNotNull { at -> were[at.number]?.let { at.x - it.x to at.y - it.y } })
}

/** How far the fastest marble has rolled on the base, but for one that has only now come down on it. */
private fun TissueHoop.gone(then: TissueHoop): Double {
    val were = then.marbles.filter { it.z < ON_BASE }.associateBy { it.number }

    return farthest(marbles.filter { it.z < ON_BASE }.mapNotNull { at -> were[at.number]?.let { at.x - it.x to at.y - it.y } })
}

/** How high a marble is at most on the base, on top of the igloo's wall too, in hundredths of a centimeter as a tissue hoop tells it: far under the tissue. */
private const val ON_BASE = 500

/** How far the ball has gone, but for one that has fallen, or was set at the start. */
private fun Maze.gone(then: Maze): Double = if (hole == null && round == then.round) farthest(listOf(x - then.x to y - then.y)) else 0.0

/** How far the ball has slid, but for one in the air, or laid down for whoever's turn it now is. */
private fun Desk.gone(then: Desk): Double = if (near == then.near && ball.isFlat && then.ball.isFlat) farthest(listOf(ball.x - then.ball.x to ball.y - then.ball.y)) else 0.0

/** How far the fastest disk has slid, but for one that falls, and none while one is to be slid: that one is set out, held and let go, and the rest are racked. */
private fun Lane.gone(then: Lane): Double =
    if (next == null && then.next == null) farthest(disks.zip(then.disks).filter { (at, from) -> at.z == 0 && from.z == 0 }.map { (at, from) -> at.x - from.x to at.y - from.y }) else 0.0

/** How far the fastest ring has slid, but for one that falls, or that has been put back. */
private fun PocketBoard.gone(then: PocketBoard): Double {
    val were = then.rings.filter { !it.isSunk }.associateBy { it.number }

    return if (tick == then.tick) 0.0 else farthest(rings.filter { !it.isSunk }.mapNotNull { at -> were[at.number]?.let { at.x - it.x to at.y - it.y } })
}

private fun farthest(gone: List<Pair<Int, Int>>): Double = gone.maxOfOrNull { (x, y) -> hypot(x.toDouble(), y.toDouble()) }?.takeIf { it > ROLLED } ?: 0.0

/**
 * What is heard of a toy with hoops as it glides, as `hoopsHeard` in `heard.js` has it: each knock on a rim, spread over the glide, since a ball
 * may rattle there, and a ball that hits the cage, lands on a court or knocks into a tray.
 */
private fun Hoops.heard(then: Hoops): List<Pair<Cue, Int>> {
    val knocks = hits.rim - then.hits.rim

    return (0 until knocks).map { Cue.RIM_HIT to GLIDE_MILLIS * (2 * it + 1) / (2 * knocks) } +
        hits.counted(then.hits, Hoops.Hits::cage to Cue.CAGE_HIT, Hoops.Hits::court to Cue.BALL_BOUNCED, Hoops.Hits::tray to Cue.TRAY_KNOCKED)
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
    val (were, are) = listOf(before, now).map { view -> view.copy(piles = view.piles.filter { it.kind == kind && it.pieces.isNotEmpty() && (kind != PieceKind.INK || it.place is PilePlace.Cell) }.map { it.copy(glow = emptyMap(), tags = emptyMap(), chips = emptyList(), theirs = emptyList(), secret = emptyList(), paid = 0, turned = emptyMap()) }) }

    // Nor does a part as it comes up, or as it is part of what it was put on
    if (kind == PieceKind.PART) return are.piles.any { part -> were.piles.any { it.pieces == part.pieces && it.id != part.id } }

    return if (kind.isRolled) rolled(before, now).any { are.pile(it.pile) != null } else were.solid != are.solid && !isHeardOtherwise(were, are)
}

/** Without what is only to be looked past, as a stone that is yet to be placed, is heard as it is drawn on, or counts without a sound. */
private val TableView.solid get() = piles.map { pile -> pile.copy(pieces = pile.pieces.filterIndexed { position, piece -> position !in pile.faded && (piece as? Panel)?.make != PanelMake.STOPWATCH }, faded = emptySet()) }.filter { it.pieces.isNotEmpty() && it.kind != PieceKind.PAD }

/** How often each prop has been set going. */
private val TableView.goings get() = piles.filter { it.kind == PieceKind.PROP }.associate { it.id to it.rolls }

private val TableView.stakes get() = piles.filter { it.chips.isNotEmpty() || it.theirs.isNotEmpty() }.associate { it.id to (it.chips to it.theirs) }

internal val Sound.cue: Cue get() = when (this) {
    Sound.KNOCK -> Cue.KNOCK
    Sound.BUST -> Cue.BUST
    Sound.JEER -> Cue.JEER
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
 * Where every seat is, as to turn a card each, nobody is kept waiting. Nor is it while the game [goes on without][goesOnWithout] it. The page's `heard.js` has the same.
 */
internal fun Snapshot.isTurnOf(seat: Seat): Boolean = seat in toAct && !goesOnWithout(seat) && (toAct.size == 1 || view.seatsWithPieces.any { it !in toAct })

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

        val moving = Moving(this, cues)

        launch {
            var offeredElsewhere = emptyList<Move>()
            val keeping = mutableMapOf<PileId, Keeping>()
            coroutineContext.job.invokeOnCompletion { keeping.values.forEach { it.stop() } }

            link.onTable.collect { now ->
                // A last move that is played again starts afresh, with nothing left to hear of what was shown
                val before = lastShown(link)?.takeIf { it.replays == now.replays }
                if (before == null) {
                    keeping.values.forEach { it.stop() }
                }
                last = link to now

                if (link.seat !in now.toAct) {
                    cues.callOff()
                }
                cues(before, now, own, lastTurn?.takeIf { it.first === link }?.second).forEach { cues.give(it) }
                if (!now.isReplay && (own == null || !now.goesOnWithout(own))) {
                    lastTurn = link to now
                }

                fun hearLater(after: Int, isStillSo: () -> Boolean = { true }, hear: () -> Unit) = launch {
                    withTimeoutOrNull(TOO_LATE) { setsOff() } ?: return@launch
                    delay(after.milliseconds)
                    if (lastShown(link)?.replays == now.replays && isStillSo()) hear()
                }

                before?.let { was ->
                    // A prop may have been set going again by then, where word of several things came at once, or another beside it, as a machine of someone else's
                    going(was.view, now.view).forEach { (pile, prop) ->
                        fun isStillSo() = lastShown(link)?.view?.goings?.get(pile) == now.view.goings[pile]

                        prop.beats.forEach { (heard, after) -> hearLater(after, ::isStillSo) { cues.give(heard) } }
                        keeping.getOrPut(pile) { Keeping(cues) }.start(prop.keeps, this, setsOff)
                    }
                    later(was.view, now.view, was.moves + offeredElsewhere, own).forEach { (heard, after) -> hearLater(after) { cues.give(heard) } }
                    rolling(was.view, now.view, own, was.moves + offeredElsewhere).forEach { (heard, sound) -> hearLater(after = 0) { moving.keep(heard, sound.first, sound.second) } }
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

        launch { link.snapshots.map { it.view.sounds }.distinctUntilChanged().collect(cues::ready) }
        launch { tick(link, cues) }
        launch { moving.stopWhenOver() }
    }

    private suspend fun tick(link: SeatLink, cues: Cues) = link.snapshots.map { it.view.ticking }.distinctUntilChanged().collectLatest { ticking ->
        val (cue, every) = ticking ?: return@collectLatest

        while (true) {
            cues.give(cue)
            delay(every.milliseconds)
        }
    }

    private fun lastShown(link: SeatLink): Snapshot? = last?.takeIf { it.first === link }?.second

    /** What one prop keeps going, from when it is seen to set off: anything it kept before stops, unless it starts that again at once, which goes on. What would be over before it starts is not heard. */
    private inner class Keeping(private val cues: Cues) {
        private var going: Job? = null
        private val on = mutableSetOf<Heard>()

        fun start(all: List<Kept>, scope: CoroutineScope, setsOff: suspend () -> Unit) {
            val kept = all.filter { it.until > it.from }
            going?.cancel()
            (on - kept.filter { it.from == 0 }.map { it.heard }.toSet()).forEach { keep(it, 0f) }
            going = scope.launch {
                if (withTimeoutOrNull(TOO_LATE) { setsOff() } == null) {
                    // Too late to go with what it is the sound of, so that nothing is left going on and on
                    on.toList().forEach { keep(it, 0f) }
                    return@launch
                }
                for ((heard, from, until, fades) in kept) {
                    launch {
                        delay(from.milliseconds)
                        keep(heard, 1f)
                        delay((until - from).milliseconds)
                        for (step in FADES - 1 downTo 0) {
                            delay(fades.milliseconds / FADES)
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
        // As it does whenever what the seat holds moves or it draws more, which is its player at play
        val held = link.snapshots.combine(link.drawings) { now, drawn -> now.moves.filterIsInstance<Move.Hold>().map { now.view.pile(it.pile)?.pieces } to now.view.draws?.let { drawn[it]?.sizeBy(seat.index) } }.distinctUntilChanged()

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

    /** Keeps what moves heard as it was last said to be, until it stops, or for want of more, as `keptGoing` in `sound.js` does. */
    private inner class Moving(private val scope: CoroutineScope, private val cues: Cues) {
        private val stilling = mutableMapOf<Cue, Job>()

        /** Keeps [heard] heard as loud as [volume] and [pace] times as quick, for [STILL] for want of more. */
        fun keep(heard: Cue, volume: Double, pace: Double) {
            val was = stilling.remove(heard)
            if (was == null && volume == 0.0) return

            was?.cancel()
            keep(heard, volume.toFloat(), pace.toFloat(), cues)
            if (volume > 0) {
                stilling[heard] = scope.launch {
                    delay(STILL)
                    keep(heard, 0.0, pace)
                }
            }
        }

        suspend fun stopWhenOver(): Nothing = try {
            awaitCancellation()
        } finally {
            stilling.keys.toList().forEach { keep(it, 0.0, 1.0) }
        }
    }
}
