package com.sqftware.gamenight.games.horseracing

import com.sqftware.gamenight.exact.exp
import com.sqftware.gamenight.exact.ln
import com.sqftware.gamenight.exact.sin
import com.sqftware.gamenight.table.HorseRace
import com.sqftware.gamenight.table.HorseRace.Companion.GATE
import com.sqftware.gamenight.table.HorseRace.Companion.LOOKS
import com.sqftware.gamenight.table.HorseRace.Companion.MARKS
import com.sqftware.gamenight.table.HorseRace.Companion.NECK
import com.sqftware.gamenight.table.HorseRace.Companion.SLOWS
import com.sqftware.gamenight.table.HorseRace.Companion.WIRE
import com.sqftware.gamenight.table.HorseRace.Companion.margin
import com.sqftware.gamenight.table.HorseRace.RaceCall
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.random.Random

/** The horses of this field as race [number], yet to be run. */
internal fun Field.atTheGate(number: Int) = HorseRace(number, title, horses)

/** That race once it has been run. */
internal fun Field.run(number: Int, random: Random): HorseRace {
    // Those that come in ahead by this are each as likely to as their weights have it
    val form = weights.map { ln(it.toDouble()) - ln(-ln(1 - random.nextDouble())) }
    val order = horses.indices.sortedByDescending(form::get)
    val behind = order.zipWithNext().runningFold(0.0) { sum, (ahead, next) -> sum + LEAST + MOST * (1 - exp((form[next] - form[ahead]) / EVEN)) }
    val run = atTheGate(number).copy(ways = horses.indices.map { way(behind[order.indexOf(it)], random) })

    return run.copy(calls = run.called())
}

/** How far each horse comes in behind the one ahead of it, in lengths, at the least and more the better that one is, and how much better halves about half of the rest. */
private const val LEAST = 0.04
private const val MOST = 1.2
private const val EVEN = 1.3

/** How far behind the pace each kind of horse likes to run at first, in lengths: a front runner, two in between and a closer. */
private val styles = listOf(0.0, 1.0, 2.1, 3.4)

/** Moves that a horse makes on the others and gives back, so [often] on the way and so [far] each, in lengths. */
private class Moves(val often: ClosedFloatingPointRange<Double>, val far: Double)

/** Few enough for each to build up over seconds, as a horse can't change its pace all the time. */
private val moves = listOf(Moves(0.7..1.6, 1.3), Moves(2.0..3.2, 0.4))

/** The way of a horse that comes in so far [behind]: at first as it likes to run, then more and more as it is to come in, with [moves] of its own all along. */
private fun way(behind: Double, random: Random): List<Int> {
    val style = styles.random(random) + 0.8 * random.nextDouble()
    val own = moves.map { Triple(random.within(it.often), random.nextDouble(), it.far * random.within(0.6..1.4)) }

    return List(MARKS) { mark ->
        val done = mark / (MARKS - 1.0)
        val moved = own.sumOf { (often, from, far) -> far * sin(2 * PI * (often * done + from)) }
        val home = eased((done - 0.5) / 0.5)
        // It gives them back only in the last tenth, so that few can tell who wins before that
        val loose = eased(done / 0.12) * minOf(1.0, (1 - done) / 0.1)

        (100 * ((1 - home) * style * eased(done / 0.3) + home * behind + loose * moved)).roundToInt()
    }
}

private fun Random.within(range: ClosedFloatingPointRange<Double>) = nextDouble(range.start, range.endInclusive)

private fun eased(done: Double) = done.coerceIn(0.0, 1.0).let { it * it * (3 - 2 * it) }

/** How often something is said while they run, in milliseconds, at the most and at the least. */
private const val SOONEST = 2_300
private const val LATEST = 3_000

/** How long before it slows down they come to the last of the way. */
private const val STRETCH = 5_000

/** How far ahead one is to be said to lead, in lengths. */
private const val LEADS = 0.15f

/** For how long it has to stay there, in milliseconds, or the words would still be up once another has gone by. */
private const val STAYS = 1_500

/** What the caller has to say of it, who can't tell a close finish either. */
private fun HorseRace.called(): List<RaceCall> = buildList {
    fun at(millis: Int) = lengths(millis.toFloat()).let { lengths -> horses.indices.sortedByDescending(lengths::get).let { order -> order to lengths[order[0]] - lengths[order[1]] } }

    add(RaceCall(0, "The horses are at the gate"))
    add(RaceCall(GATE, "And they're off!"))

    var leader: Int? = null
    for (millis in GATE + 2_600..SLOWS - STRETCH - SOONEST step 100) {
        val since = millis - last().at
        if (since < SOONEST) continue

        val (order, ahead) = at(millis)
        val (first, second) = order.map(horses::get)
        val words = when {
            order[0] != leader && ahead > LEADS && at(millis + STAYS).first[0] == order[0] -> (if (leader == null) "$first goes to the front" else "$first takes the lead!").also { leader = order[0] }
            since <= LATEST -> continue
            ahead > 1 -> "$first leads by ${said(ahead)}"
            else -> "$second is right there"
        }
        add(RaceCall(millis, words))
    }

    add(RaceCall(SLOWS - STRETCH, "Down the stretch they come!"))
    val (order, ahead) = at(SLOWS - 2_300)
    val (first, second) = order.map(horses::get)
    add(RaceCall(SLOWS - 2_300, if (ahead < 0.5f) "$first and $second, neck and neck!" else "$first in front, here comes $second!"))
    add(RaceCall(SLOWS + 200, "To the wire..."))

    val (winner, next) = this@called.order
    val won = (ways[next].last() - ways[winner].last()) / 100f
    if (isPhoto) add(RaceCall(WIRE, "Photo finish!"))
    add(RaceCall(WIRE + if (isPhoto) LOOKS else 150, "${horses[winner]} ${if (won < NECK) "by a ${said(won)}" else "wins"}!"))
}

/** How far apart two horses are in so many [lengths], as a caller says it all. */
private fun said(lengths: Float) = margin(lengths) + if (lengths < NECK) "" else if (lengths < 1.125f) " length" else " lengths"
