package com.sqftware.gamenight.games.ringer

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Quaternion
import com.sqftware.gamenight.table.Ring
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.toldAsSpin
import com.sqftware.gamenight.table.with
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

internal const val TARGETS = 13

/** Between the middles of two marbles in the rack, in meters. */
private const val SPACED = 0.0762

/** Where along the pitch line each shooter waits to lag, clear of the rack, in meters east of its middle. */
private val PITCH = listOf(-0.3, 0.3, -0.6, 0.6, -0.9, 0.9)

enum class Step {
    /** Seats shoot toward the lag line, each when it likes, and none rolls until all have. */
    LAG,
    ROLL,

    /** All has stopped, for everyone to see what came of it. */
    SEEN,
    AIM,
}

data class RingerState(
    /** The targets, then each seat's shooter, or null where it was picked up. */
    val marbles: List<Marble?>,
    val isKilling: Boolean,
    val step: Step = Step.LAG,
    /** How each seat has lagged, once it has. */
    val lagged: List<Move.Shoot?>,
    /** Who shoots in what order, once the lag has said. */
    val order: List<Seat> = emptyList(),
    val turn: Seat? = null,
    /** Where each seat last shot from, until what it set rolling has stopped and been seen. */
    val shots: List<Ring.Shot?>,
    /** What each seat has won, which is marbles but for points that the kill rule gives. */
    val scores: List<Int>,
    /** How many were knocked out before the shot that is rolling. */
    val inTurn: Int = 0,
    /** Whether the last shot knocked out or hit anything. */
    val scored: Boolean = false,
    /** Those whose shooters were knocked out, which puts them out of the game. */
    val out: Set<Seat> = emptySet(),
    /** In the lag, the seats whose shooters touched the rack or the border, and in a turn, those whose shooters the shooter hit. */
    val touched: Set<Seat> = emptySet(),
    val strikes: Int = 0,
    val knocks: Int = 0,
    val said: Notice? = null,
) {
    val players: Int get() = scores.size

    fun shooter(seat: Seat): Marble? = marbles[TARGETS + seat.index]

    /** The marbles, with [shooter] as the shooter of [seat]. */
    fun withShooter(seat: Seat, shooter: Marble?): List<Marble?> = marbles.mapIndexed { index, marble -> if (index == TARGETS + seat.index) shooter else marble }

    private val targets get() = marbles.take(TARGETS).filterNotNull()

    /** The targets knocked out this turn, which lie where they stopped until it ends. */
    val lyingOut: Int get() = targets.count { it.isOut }

    val left: Int get() = targets.size - lyingOut

    fun score(seat: Seat): Int = scores[seat.index] + if (seat == turn) lyingOut else 0

    /** Whether the next shot is from anywhere on the line, as it is where the shooter whose turn it is was picked up. */
    val isFromLine: Boolean get() = turn?.let(::shooter) == null

    val isDecided: Boolean get() = when {
        left == 0 -> true
        isKilling -> players - out.size <= 1
        else -> seats(players).map(::score).sortedDescending().let { (first, second) -> first > second + left }
    }

    /** Whether the shooter shoots again once its shot has been seen. */
    val goesOn: Boolean get() = scored && turn?.let(::shooter)?.isIn == true && !isDecided
}

/** A marble that is no one's is out once its middle is on the line, and a shooter is out only past it. */
private val Marble.isOut get() = at.length >= Ring.RING
private val Marble.isIn get() = at.length <= Ring.RING

/** Ringer, the marbles of the National Marbles Tournament: shoot marbles out of a ring, and shoot again from where your shooter stops. */
object Ringer : Game<RingerState> {
    val killing = RuleOption.Switch("ringer.kill", "Shooters stay in the ring", default = false)

    override val name = "Ringer"
    override val players = 2..6
    override val options = listOf(killing)
    override val category = GameCategory.MARBLES
    override val inPlay = MidGame(14, deal = 3)
    override val hasHands = false
    override val wire = 152

    internal val ring = PileId("ring")
    internal val fromThere = Move.Shoot(ring)
    internal val fromLine = Move.Shoot(ring, from = 0)

    override fun howToPlay(rules: Rules) = paragraphs(
        "Knock the most marbles out of the ring. $TARGETS lie in an X in the middle, and everyone has a shooter of their own.",
        "First everyone lags: flick your shooter across the ring toward the far line. Whoever stops nearest the line, on either side of it, shoots first, " +
            "then the next nearest. A shooter that touches a marble or the border shoots last. Then everyone picks theirs up.",
        "To shoot, drag your shooter anywhere around the ring's line, drag the court to aim, and flick the shooter away from you. It goes the way you flick it, and the faster the flick, the harder the shot.",
        "Knock a marble out of the ring and you shoot again, from where your shooter stopped. A miss ends your turn, and so does a shooter that rolls " +
            "out of the ring. You pick up the marbles you knocked out as your turn ends.",
        if (rules[killing]) {
            "Shooters stay in the ring: after a miss your shooter stays where it stopped, and your next turn starts from there. Hit someone's shooter for a point, " +
                "or knock it out of the ring to take all their marbles and put them out of the game. The game ends when the last marble is out, or one player is left."
        } else {
            "The game ends once nobody can catch whoever has the most, which with two players is the first to 7."
        },
    )

    override fun start(players: Int, rules: Rules, seed: Long): RingerState {
        val rack = listOf(Vector.NONE) + listOf(1 to 1, 1 to -1, -1 to -1, -1 to 1).flatMap { (x, y) -> (1..3).map { Vector(x * 1.0, y * 1.0) * (it * SPACED / sqrt(2.0)) } }

        return RingerState(
            marbles = rack.mapIndexed { number, at -> Marble(Ring.TARGET, at, isHeld = true, turned = Quaternion.strewn(number)) } + pitched(players),
            isKilling = rules[killing],
            lagged = List(players) { null },
            shots = List(players) { null },
            scores = List(players) { 0 },
        )
    }

    private fun pitched(players: Int) = PITCH.take(players).sorted().map { Marble(Ring.SHOOTER, Vector(it, -Ring.RING - Ring.SHOOTER)) }

    override fun choices(state: RingerState, seat: Seat): List<Choice<RingerState>> = when {
        state.step == Step.LAG && state.lagged[seat.index] == null -> listOf(fromThere.then { state.lagging(seat, it) })
        state.step == Step.AIM && seat == state.turn -> listOf((if (state.isFromLine) fromLine else fromThere).then { state.shooting(seat, it) })
        else -> emptyList()
    }

    private fun RingerState.lagging(seat: Seat, shot: Move.Shoot): RingerState {
        val now = copy(lagged = lagged.with(seat, shot), said = Notice("lags", seat, Sound.SHOT, isPassing = true))

        return if (null in now.lagged) now else now.rolling(seats(players).associateWith { now.lagged[it.index]!! })
    }

    private fun RingerState.shooting(seat: Seat, shot: Move.Shoot): RingerState {
        val placed = shot.from?.let { withShooter(seat, Marble(Ring.SHOOTER, Ring.onLine(it))) } ?: marbles

        return copy(marbles = placed, inTurn = lyingOut, said = Notice("shoots", seat, Sound.SHOT, isPassing = true)).rolling(mapOf(seat to shot))
    }

    private fun RingerState.rolling(shots: Map<Seat, Move.Shoot>): RingerState {
        fun Marble.shot(toward: Int) = Ring.Shot(fine(at.x), fine(at.y), toward)

        return shots.entries.fold(this) { state, (seat, shot) -> state.copy(marbles = state.withShooter(seat, state.shooter(seat)!!.copy(speed = shot.way * sent(shot.fast)))) }.copy(
            step = Step.ROLL,
            shots = seats(players).map { seat -> shots[seat]?.let { shooter(seat)!!.shot(it.toward) } },
            touched = emptySet(),
        )
    }

    override fun waitingOn(state: RingerState, able: Set<Seat>) = if (able.isEmpty() && outcome(state) == null) setOfNotNull(state.turn) else able

    override fun onward(state: RingerState) = when (state.step) {
        Step.ROLL -> state.rolledOn()
        Step.SEEN -> state.followed()
        else -> null
    }

    override fun pause(state: RingerState): Duration = if (state.step == Step.ROLL) TICK.seconds else 1.5.seconds

    private fun RingerState.rolledOn(): RingerState {
        val roll = marbles.rolled()
        val now = copy(marbles = roll.marbles, strikes = strikes + roll.strikes, knocks = knocks + roll.knocks, touched = touched + touchedIn(roll))

        return if (roll.marbles.any { it?.isRolling == true }) now else (if (turn == null) now.lagSeen() else now.shotSeen(turn)).copy(step = Step.SEEN)
    }

    private fun seatOf(marble: Int) = if (marble < TARGETS) null else Seat(marble - TARGETS)

    /** In the lag, the shooters that met the rack or the border, and in a turn, the sitting shooters that the shooter hit. */
    private fun RingerState.touchedIn(roll: Roll): Set<Seat> = if (turn == null) {
        (roll.met.filter { (one, _) -> one < TARGETS }.map { it.second } + roll.bordered).mapNotNullTo(mutableSetOf(), ::seatOf)
    } else {
        val own = TARGETS + turn.index
        roll.met.filter { own in it.toList() }.flatMap { it.toList() }.mapNotNullTo(mutableSetOf(), ::seatOf) - turn
    }

    private fun RingerState.lagSeen(): RingerState {
        val nearest = (seats(players) - touched).sortedBy { abs(shooter(it)!!.at.y - Ring.RING) }
        val order = nearest + touched.sortedBy { it.index }

        return copy(
            order = order,
            said = if (nearest.isEmpty()) Notice("Everyone touched the rack or the border, so all lag again") else Notice("is nearest the line and shoots first", order.first()),
        )
    }

    private fun RingerState.shotSeen(seat: Seat): RingerState {
        val knocked = lyingOut - inTurn
        val killed = seats(players).filter { it != seat && shooter(it)?.isIn == false }
        val hit = touched - killed.toSet()
        val taken = killed.sumOf { scores[it.index] }
        val won = scores.mapIndexed { index, score -> if (Seat(index) in killed) 0 else score }.with(seat, scores[seat.index] + taken + hit.size)
        val now = copy(
            marbles = marbles.mapIndexed { index, marble -> marble.takeUnless { seatOf(index) in killed } },
            scores = won,
            out = out + killed,
            scored = knocked > 0 || hit.isNotEmpty() || killed.isNotEmpty(),
        )
        val told = listOfNotNull(
            when {
                knocked == 1 -> "knocks out a marble"
                knocked > 1 -> "knocks out $knocked"
                else -> null
            },
            killed.takeIf { it.isNotEmpty() }?.let { "knocks out ${it.named}'s shooter" + if (taken > 0) " for ${marbles(taken)}" else "" },
            hit.takeIf { it.isNotEmpty() }?.let { "hits ${it.named}'s shooter for ${if (it.size == 1) "a point" else "${it.size} points"}" },
        ).joinToString(" and ")
        val next = when {
            !now.scored -> "misses"
            now.goesOn -> "$told and shoots again"
            now.shooter(seat)?.isIn == false -> "$told, but the shooter rolled out"
            else -> told
        }

        return now.copy(said = Notice(next, seat))
    }

    private fun RingerState.followed(): RingerState {
        val seen = copy(step = Step.AIM, shots = shots.map { null }, touched = emptySet())

        return when {
            // What it knocked out lies where it stopped, and is not knocked back in
            turn != null -> if (goesOn) seen.copy(marbles = marbles.mapIndexed { index, marble -> if (index < TARGETS && marble?.isOut == true) marble.copy(isHeld = true) else marble }) else seen.turnEnded(turn)
            order.size == touched.size -> seen.copy(step = Step.LAG, marbles = marbles.take(TARGETS) + pitched(players), lagged = lagged.map { null }, order = emptyList())
            else -> seen.copy(marbles = marbles.take(TARGETS).map { it?.copy(isHeld = false) } + List(players) { null }, lagged = lagged.map { null }, turn = order.first())
        }
    }

    private fun RingerState.turnEnded(seat: Seat): RingerState {
        val picked = lyingOut
        val keeps = isKilling && shooter(seat)?.isIn == true
        val next = order.filter { it !in out }.let { playing -> playing[(playing.indexOf(seat) + 1) % playing.size] }
        val marbles = marbles.mapIndexed { index, marble -> if (seatOf(index) == seat && !keeps || index < TARGETS && marble?.isOut == true) null else marble }

        val now = copy(
            marbles = marbles,
            scores = scores.with(seat, scores[seat.index] + picked),
            turn = next,
            scored = false,
            said = if (picked == 0) said else Notice("picks up ${marbles(picked)}", seat),
        )

        // Or a game that ends with marbles in the ring would not say why
        return if (!isKilling && now.left > 0 && now.isDecided) now.copy(said = Notice("Nobody can catch ${seats(players).maxBy(now::score).named}")) else now
    }

    // Whoever is out places below everyone left, whatever they had
    override fun outcome(state: RingerState): Outcome? = if (state.step == Step.AIM && state.isDecided) placedByHighest(state.players) { if (it in state.out) -1 else state.score(it) } else null

    override val stats: Stats<RingerState> = Stats(
        sum("Marbles knocked out") { seat -> picked(seat) },
        most("Most in one turn") { seat -> picked(seat) },
        count("Misses") { seat -> before.turn == seat && before.step == Step.ROLL && after.step == Step.SEEN && !after.scored },
    )

    /** How many marbles [seat] picks up as its turn ends, if it does. */
    private fun Change<RingerState>.picked(seat: Seat): Int? = if (before.turn == seat && before.step == Step.SEEN && !before.goesOn) before.lyingOut else null

    override fun view(state: RingerState, seat: Seat): TableView {
        val marbles = state.marbles.mapIndexedNotNull { index, marble ->
            marble?.run { Ring.Marble(fine(at.x), fine(at.y), seatOf(index), seatOf(index)?.let { state.shots[it.index] }, number = index, isRolling, turned.told, spins.toldAsSpin) }
        }
        val label = "${marbles(state.left)} in the ring"

        return TableView(
            listOf(PileView(ring, label, PileLayout.STACK, listOf(Ring(marbles, state.turn, state.strikes, state.knocks)), kind = PieceKind.RING)),
            state.said,
            seats(state.players).map { Fact(if (state.isKilling) "Points" else "Marbles", if (it in state.out) "Out" else "${state.score(it)}", setOf(it)) },
            ask = when {
                state.step == Step.LAG && state.lagged[seat.index] == null -> "Lag: drag the court to aim · flick to the far line"
                state.step != Step.AIM || seat != state.turn -> ""
                state.isFromLine -> "Slide your shooter · drag the court · flick to shoot"
                else -> "Drag the court to aim · flick to shoot"
            },
            // Nobody shoots by mistake
            holdsTaps = false,
        )
    }
}

private fun fine(meters: Double) = (meters * Ring.FINE).roundToInt()

private fun marbles(count: Int) = if (count == 1) "1 marble" else "$count marbles"
