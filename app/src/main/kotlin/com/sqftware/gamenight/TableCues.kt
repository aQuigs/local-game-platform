package com.sqftware.gamenight

import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.CueSettings
import com.sqftware.gamenight.platform.Cues
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.Softly
import com.sqftware.gamenight.platform.cue
import com.sqftware.gamenight.platform.heard
import com.sqftware.gamenight.platform.sounds
import com.sqftware.gamenight.table.Desk
import com.sqftware.gamenight.table.Lane
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PocketBoard
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.Ring
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.backToYours
import com.sqftware.gamenight.ui.table.ADDED_MILLIS
import com.sqftware.gamenight.ui.table.GLIDE_MILLIS
import com.sqftware.gamenight.ui.table.addings
import com.sqftware.gamenight.ui.table.comparable
import com.sqftware.gamenight.ui.table.isHollow
import com.sqftware.gamenight.ui.table.isTaken
import com.sqftware.gamenight.ui.table.isUpright
import com.sqftware.gamenight.ui.table.rolled
import com.sqftware.gamenight.ui.table.travels
import com.sqftware.gamenight.ui.table.turnedOver
import kotlin.math.hypot
import kotlin.math.min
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** How far anything goes from one view to the next, in tenths of a millimeter, for it to be heard rolling or sliding, as in `heard.js`. */
private const val ROLLED = 10

/**
 * How far each goes from one view to the next to be heard as loud and as quick as it was recorded, in tenths of a millimeter, as in `heard.js`: a marble shot
 * at medium speed as it sets off, a folded sheet flicked softly, a weight pushed at medium speed down a shuffleboard table as it sets off, a disc so down a
 * court, and a ring struck so.
 */
private const val SHOT = 950.0
private const val FLICKED = 500.0
private const val SLID = 1_110.0
private const val CUED = 2_110.0
private const val SENT = 2_500.0

/** Halfway through the glide from one view to the next, which is as near as a view tells when in its tick something hit something, as in `heard.js`. */
private const val HALFWAY = GLIDE_MILLIS / 2

/** How long a cue may wait for its board to be seen to set off, after which it would come late, as all held up with it would, out of sight where nothing is drawn. */
private val TOO_LATE = 500.milliseconds

/** How long a roll goes on for want of another view, as when the line to the host is lost, as in the page's `sound.js`. */
private val STILL = 200.milliseconds

/** How quick something that rolls or slides is heard at the slowest, of as recorded, and how much quicker as it comes to go as fast as recorded, as in `heard.js`. */
private const val SLOWEST = 0.85
private const val QUICKER = 0.35

/** How quick something that rolls or slides is heard as it goes so much of as fast as it is heard as recorded: near the pitch of its recording, as its owner picked it. */
internal fun rubbed(part: Double) = SLOWEST + QUICKER * part

/**
 * How loud and how quick what rolls or slides is heard as it goes so [fast], as a part of how fast it is heard as loud and as quick as recorded, as `heardAt` in `heard.js`
 * has it: louder as it goes faster, up to that, and a little quicker.
 */
private fun heardAt(fast: Double): Pair<Double, Double> = min(fast, 1.0).let { it to rubbed(it) }

/**
 * What a player should know of, now that they are shown [now] and were last shown [before], if anything yet. It may be that it is
 * [seat]'s turn, which a phone everyone plays around tells nobody, and which it was already where it was [at the last turn][turn].
 */
fun cues(before: Snapshot?, now: Snapshot, seat: Seat?, turn: Snapshot? = before): List<Cue> = (before?.let { moves(it.view, now.view) }.orEmpty() + listOfNotNull(
    now.view.notice?.takeIf { before != null && it != before.view.notice }?.sound?.cue,
    when {
        now.outcome != null -> Cue.GAME_OVER.takeIf { before != null && before.outcome == null }
        seat != null && !now.isReplay && (now.isTurnOf(seat) && turn?.isTurnOf(seat) != true || before != null && now.hasPassedTo(seat, before)) -> Cue.YOUR_TURN
        else -> null
    },
)).distinct()

/**
 * What is heard, as `later` in `heard.js` has it, of a die as what is added to it turns it, and of what a
 * board that glides from one view to the next is seen to do as it glides. But nothing of the piece on top of a pile that a seat here was [offered] to hold, whose
 * own screen moves it and is heard as it does.
 */
internal fun later(was: TableView, shown: TableView, offered: List<Move> = emptyList()): List<Pair<Heard, Int>> {
    val (before, now) = comparable(was, shown).without(offered)
    val gliding = glided(before, now, Ring::heard) + glided(before, now, Lane::heard) + glided(before, now, PoolTable::heard) + glided(before, now, PocketBoard::heard)

    return listOfNotNull((Cue.PIECE_TURNED to ADDED_MILLIS).takeIf { addings(before, now).isNotEmpty() }) + gliding.distinct()
}

/** Both without what lies on top of any pile that a seat here was [offered] to hold. */
private fun Pair<TableView, TableView>.without(offered: List<Move>): Pair<TableView, TableView> {
    val held = offered.filterIsInstance<Move.Hold>().map { it.pile }
    fun TableView.others() = copy(piles = piles.map { if (it.id in held) it.copy(pieces = it.pieces.drop(1)) else it })

    return first.others() to second.others()
}

/** What the table's timer is heard to tick with, and every so many milliseconds, if it ticks, as `ticking` in `heard.js` has it. */
internal val TableView.ticking: Pair<Cue, Int>? get() = ticks?.let { Cue.TICK to it }

/** What is heard of what has become of the pieces. The browser's page works out the same in `heard.js`. */
internal fun moves(was: TableView, shown: TableView): List<Cue> {
    val (before, now) = comparable(was, shown)
    val travels = travels(before, now)
    val dice = rolled(before, now).size

    return PieceKind.entries.mapNotNull { kind -> kind.heard(dice)?.takeIf { hasMoved(kind, before, now) } } + listOfNotNull(
        Cue.CHIPS_MOVED.takeIf { before.marks != now.marks },
        Cue.HANDFUL_TAKEN.takeIf { isHandful(before, now) },
        Cue.PIECE_TAKEN.takeIf { travels.any { (to, from) -> isTaken(before, from, now, to) } },
        Cue.PIECE_TURNED.takeIf { isTurned(before, now, travels.keys) },
        Cue.PIECE_DROPPED.takeIf { isDropped(now, travels.keys) },
        // They vanish at once, unlike what else a court does
        Cue.MARBLES_PICKED_UP.takeIf { wholes<Ring>(before, now).any { (then, ring) -> ring.marbles.count { it.seat == null } < then.marbles.count { it.seat == null } } },
    )
}

/** Each [T] that a pile is drawn as a whole of, or holds, as it was [before] and is [now]. */
private inline fun <reified T : Piece> wholes(before: TableView, now: TableView) =
    listOf(before, now).map { view -> view.piles.mapNotNull { pile -> pile.pieces.firstNotNullOfOrNull { it as? T } } }.let { (was, are) -> was.zip(are) }

/** What is [heard] of each [T] as it glides from how it was [before] to how it is [now]. */
private inline fun <reified T : Piece> glided(before: TableView, now: TableView, heard: T.(T) -> List<Pair<Heard, Int>>) =
    wholes<T>(before, now).flatMap { (then, it) -> it.heard(then) }

/** What of [cues] is heard [HALFWAY], as `counted` in `heard.js` has it: each whose count is more than it was [then]. */
private fun <T> T.counted(then: T, vararg cues: Pair<(T) -> Int, Cue>): List<Pair<Cue, Int>> = cues.filter { (count) -> count(this) > count(then) }.map { (_, cue) -> cue to HALFWAY }

private fun Ring.heard(then: Ring) = counted(then, Ring::strikes to Cue.GLASS_CLICKED, Ring::knocks to Cue.BORDER_KNOCKED)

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
 * it: as [fast as it is seen to go][heardAt].
 */
internal fun rolling(was: TableView, shown: TableView, offered: List<Move> = emptyList()): Map<Cue, Pair<Double, Double>> {
    val (before, now) = comparable(was, shown).without(offered)

    return listOfNotNull(
        fastest<Ring>(before, now, Cue.MARBLE_ROLLING) { then -> gone(then) / SHOT },
        fastest<Desk>(before, now, Cue.PAPER_SLIDING) { then -> gone(then) / FLICKED },
        wholes<Lane>(before, now).map { (then, lane) -> lane.bed.sliding.run { heard to lane.gone(then) / slid } }.maxByOrNull { (_, fast) -> fast },
        fastest<PocketBoard>(before, now, Cue.RING_SLIDING) { then -> gone(then) / SENT },
    ).associate { (heard, fast) -> heard to heardAt(fast) }
}

/** How [fast] the fastest goes on any [T], by what it is [heard] as, or null without one. */
private inline fun <reified T : Piece> fastest(before: TableView, now: TableView, heard: Cue, fast: T.(T) -> Double): Pair<Cue, Double>? =
    wholes<T>(before, now).maxOfOrNull { (then, it) -> it.fast(then) }?.let { heard to it }

/** How far the fastest marble has gone that was rolling [then]. One that was not may have been set down for its shot. */
private fun Ring.gone(then: Ring): Double {
    val were = then.marbles.filter { it.isRolling }.associateBy { it.number }

    return farthest(marbles.mapNotNull { at -> were[at.number]?.let { at.x - it.x to at.y - it.y } })
}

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

private fun hasMoved(kind: PieceKind, before: TableView, now: TableView): Boolean {
    // What glows makes no sound, nor does what only one seat sees, how a piece would lie if played there, a space that is listed only to be in reach or a pen passed on, and chips make their own
    val (were, are) = listOf(before, now).map { view -> view.copy(piles = view.piles.filter { it.kind == kind && it.pieces.isNotEmpty() && (kind != PieceKind.INK || it.place is PilePlace.Cell) }.map { it.copy(glow = emptyMap(), tags = emptyMap(), chips = emptyList(), secret = emptyList(), turned = emptyMap()) }) }

    return if (kind.isRolled) rolled(before, now).any { are.pile(it.pile) != null } else were.solid != are.solid && !isHeardOtherwise(were, are)
}

/** Without what is only to be looked past, as a stone that is yet to be placed or is heard as it is drawn on. */
private val TableView.solid get() = piles.map { pile -> pile.copy(pieces = pile.pieces.filterIndexed { position, piece -> position !in pile.faded }, faded = emptySet()) }.filter { it.pieces.isNotEmpty() && it.kind != PieceKind.PAD }

private val TableView.marks get() = piles.filter { it.chips.isNotEmpty() }.associate { it.id to it.chips }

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
 * Where every seat is, as to turn a card each, nobody is kept waiting. Nor is it while the game [goes on without][goesOnWithout] it, and the cards of another that it looks at tell nothing of that. The page's `heard.js` has the same.
 */
internal fun Snapshot.isTurnOf(seat: Seat): Boolean = seat in toAct && !goesOnWithout(seat) && (toAct.size == 1 || backToYours !in moves && view.seatsWithPieces.any { it !in toAct })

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
            cues.call(isLoud = false)
        }

        // What the last two snapshots of each other seat played here offered it: its link may be a snapshot ahead of this one, or behind
        val elsewhere = others.map { other -> other.snapshots.runningFold(emptyList<Move>() to emptyList<Move>()) { (_, before), now -> before to now.moves }.stateIn(this) }

        val moving = Moving(this, cues)

        launch {
            var offeredElsewhere = emptyList<Move>()
            link.onTable.collect { now ->
                // A last move that is played again starts afresh, with nothing left to hear of what was shown
                val before = lastShown(link)?.takeIf { it.replays == now.replays }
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
                    later(was.view, now.view, was.moves + offeredElsewhere).forEach { (heard, after) -> hearLater(after) { cues.give(heard) } }
                    rolling(was.view, now.view, was.moves + offeredElsewhere).forEach { (heard, sound) -> hearLater(after = 0) { moving.keep(heard, sound.first, sound.second) } }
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

    private suspend fun remind(link: SeatLink, seat: Seat, cues: Cues) {
        // The wait starts again when the seat is offered moves afresh, and not whenever another seat moves. One that plays alone has its turn all along, also while it can only watch
        val waitedOnSince = link.snapshots.map { now -> now.offeredSince.takeIf { now.isTurnOf(seat) && now.moves.isNotEmpty() && now.hold == null } }.distinctUntilChanged()
        // As it does whenever what the seat holds moves or it draws more, which is its player at play
        val held = link.snapshots.combine(link.drawings) { now, drawn -> now.moves.filterIsInstance<Move.Hold>().map { now.view.pile(it.pile)?.pieces } to now.view.draws?.let { drawn[it]?.size } }.distinctUntilChanged()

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
        val isHeard = settings().isHeard(heard)
        // Play makes a sound too often to be felt each time
        val isFelt = settings().vibration && heard is Cue && !heard.isSoundOfPlay

        if (isHeard) sound(heard, settings().soundVolume)
        if (isFelt) vibrate(heard, evenInSight = isReminder)
        if (heard == Cue.YOUR_TURN) call(isLoud = isHeard || isFelt)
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
