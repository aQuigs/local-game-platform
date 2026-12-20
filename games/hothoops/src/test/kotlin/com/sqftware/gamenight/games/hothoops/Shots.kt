package com.sqftware.gamenight.games.hothoops

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.settled
import kotlin.random.Random

/** Where a shot ends up: through the hoop, back in its shooter's tray, over on the other side without a basket, or off the toy. */
internal enum class Landing { BASKET, BACK, OVER, OFF }

/** Once the count is over. */
internal fun go(players: Int = 2, seed: Long = 1): HoopsState = HotHoops.settled(HotHoops.start(players, Rules.DEFAULT, seed))

/** Ticked on while anything moves, at most so many times. */
internal fun HoopsState.ticked(most: Int): HoopsState = generateSequence(this) { state -> state.takeIf { HotHoops.timer(it) != null }?.let(HotHoops::timeUp) }.take(most + 1).last()

/** The pull, in thousandths of all the way, that scores most. */
internal const val BEST = 775

/**
 * Where a shot by the first seat of a game dealt with [seed] ends up, pulled [far] and turned [turn] tenths of a degree, and in how many ticks
 * it is in a tray from when it met the hoop, as timed on film: from dropping through the rim, or else from first being heard to hit something,
 * if it was.
 */
internal fun landing(far: Int, turn: Int = 0, seed: Long = 1): Pair<Landing, Int?> {
    val before = go(seed = seed)
    val ball = before.balls.indexOfFirst { it.lying == Lying.Cup(0) }
    var state = HotHoops.play(before, Seat(0), Move.Pull(HotHoops.board, turn, far))
    var through: Int? = null
    var heard: Int? = null
    var wentOff = false

    for (ticks in 1..600) {
        val next = HotHoops.timeUp(state)
        if (heard == null && next.hits.rim + next.hits.cage > state.hits.rim + state.hits.cage) heard = ticks
        state = next
        when (state.balls[ball].lying) {
            is Lying.Chute -> through = through ?: ticks
            is Lying.Out -> wentOff = true
            is Lying.Tray, is Lying.Carried, is Lying.Cup -> {
                val way = if (through != null) Landing.BASKET else if (wentOff) Landing.OFF else if (state.balls[ball].side == 0) Landing.BACK else Landing.OVER
                return way to (through ?: heard)?.let { ticks - it }
            }
            Lying.Loose -> Unit
        }
    }
    error("A shot of $far turned $turn never came to rest")
}

/** Of [shots] shots each pulled [far], with turns drawn within [turns], what share ends up each way. */
internal fun shares(far: Int, shots: Int = 200, turns: Int = 0): Map<Landing, Double> {
    val random = Random(far.toLong())
    val landings = (1..shots).map { landing(far, if (turns == 0) 0 else random.nextInt(-turns, turns + 1), seed = it.toLong()).first }

    return Landing.entries.associateWith { way -> landings.count { it == way }.toDouble() / shots }
}

/**
 * A player who pulls [best] give or take [unsteady] thousandths, aims straight give or take [aside] tenths of a degree, and pulls so many
 * ticks after a ball is put on their lever, give or take, the steadier the player the more alike each pull.
 */
internal class Shooter(val best: Int, val unsteady: Int, val aside: Int, val slow: Int) {
    fun pull(random: Random) = Move.Pull(HotHoops.board, (random.nextGaussian() * aside).toInt(), (best + random.nextGaussian() * unsteady).toInt().coerceIn(1, Move.Pull.ALL))
}

private fun Random.nextGaussian(): Double = generateSequence { nextDouble(-1.0, 1.0) to nextDouble(-1.0, 1.0) }
    .map { (a, b) -> Triple(a, b, a * a + b * b) }
    .first { (_, _, s) -> s > 0 && s < 1 }
    .let { (a, _, s) -> a * kotlin.math.sqrt(-2 * kotlin.math.ln(s) / s) }

/** A whole game between [shooters], from the deal, with how many ticks it took, each state of it [seen] as it comes. */
internal fun played(shooters: List<Shooter>, seed: Long, seen: (HoopsState) -> Unit = {}): HoopsState {
    val random = Random(seed)
    var state = go(shooters.size, seed)
    // How many ticks each has had a ball on their lever
    val waited = IntArray(shooters.size)

    repeat(20_000) {
        for ((at, shooter) in shooters.withIndex()) {
            if (HotHoops.legalMoves(state, Seat(at)).isEmpty() || !state.hasLoaded(at)) {
                waited[at] = 0
            } else if (++waited[at] > shooter.slow) {
                state = HotHoops.play(state, Seat(at), shooter.pull(random))
                waited[at] = 0
            }
        }
        seen(state)
        if (HotHoops.outcome(state) != null) return state
        state = HotHoops.timeUp(state)
    }
    error("Still going after 20,000 ticks")
}
