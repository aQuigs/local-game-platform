package com.sqftware.gamenight.table

import kotlin.random.Random
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Part of a board, or of the set of a game show, in which something moves by itself, once each time that its pile is rolled, and then stays where it came to.
 * As a [Panel], it takes up all of its place. Where it goes is settled before it starts, for every screen to show the same.
 */
@Serializable
sealed interface Prop : Piece {
    /** How long that takes. The page works out the same in `props.js`. */
    val millis: Int

    /** When what moves hits something or takes a step, in milliseconds from its start. The page has the same in `heard.js`. */
    val hits: List<Int>

    /** Whether it has come out of its place, over whatever is around that. */
    val isOut: Boolean get() = false

    /** Whether it counts up what its player wins itself, so that the table says so only by their name. The page has the same in `props.js`. */
    val countsWins: Boolean get() = false
}

/**
 * A board that stands upright, with [ROWS] of pegs and [SLOTS] under them, and a chip that falls through it, if any. Its [path] is how many
 * half slots it is from the first: where it is let go, and then after each peg that it hits.
 */
@Serializable
@SerialName("chipDrop")
data class ChipDrop(val path: List<Int> = emptyList()) : Prop {
    init {
        require(path.isEmpty() || path.size == ROWS && path.all { it in HALVES } && path.zipWithNext().all { (from, to) -> to - from in setOf(-1, 1) }) { "No chip falls along $path" }
    }

    override val millis get() = if (path.isEmpty()) 0 else (ROWS + 1) * HIT
    override val hits get() = if (path.isEmpty()) emptyList() else List(path.lastIndex) { (it + 1) * HIT } + (path.lastIndex * HIT + LANDING)

    companion object {
        const val SLOTS = 9

        /** Their first is fallen past, as a chip is let go over a slot and those are over the gaps. */
        const val ROWS = 13
        val HALVES = 0..(SLOTS - 1) * 2

        /** From one peg to the next. Into a slot it takes twice that. */
        const val HIT = 300

        /** From the last peg to the bottom of its slot, where it then bounces once. */
        const val LANDING = 360
    }
}

/** A slope with so many [STEPS] up to a cliff, and a climber who goes [from] one of them up [to] another, or if that is past the last, over the edge. */
@Serializable
@SerialName("climb")
data class Climb(val from: Int = 0, val to: Int = from) : Prop {
    init {
        require(from in 0..to && to <= STEPS + 1) { "Nobody climbs from $from to $to" }
    }

    override val millis get() = (to - from) * STEP + if (to > STEPS) FALL else 0
    override val hits get() = List(to - from) { it * STEP }

    companion object {
        const val STEPS = 25
        const val STEP = 220
        const val FALL = 1_200
    }
}

/** A man in his bed, with an alarm clock beside it whose button can be pressed. */
@Serializable
@SerialName("sleeper")
data class Sleeper(val rest: Rest) : Prop {
    override val millis get() = rest.millis
    override val hits get() = emptyList<Int>()
    override val isOut get() = rest == Rest.AWAKE

    /** What he does for so many [millis], and is left at. */
    enum class Rest(val millis: Int) {
        /** Lies back down. */
        ASLEEP(300),

        /** Sleeps on, though the button is pressed. */
        STIRRED(260),

        /** Springs up, well out of his place. */
        AWAKE(900),
    }
}

/**
 * The part of a roulette wheel that turns, so many pockets around from its 0 to the one that [stop]s at the left, and a ball that runs the
 * other way until it drops into that, as its [strikes] have it. It is marked [pocket].
 */
@Serializable
@SerialName("roulette")
data class RouletteWheel(val stop: Int = 0, val pocket: String = "0", val hasDoubleZero: Boolean = true, val strikes: List<Strike> = STRIKES) : Prop {
    val pockets: Int get() = if (hasDoubleZero) 38 else 37

    init {
        require(stop in 0 until pockets) { "No wheel stops at $stop" }
        require(strikes.isNotEmpty() && strikes.zipWithNext().all { (from, to) -> from.at < to.at }) { "No ball lands as $strikes" }
    }

    override val millis get() = MILLIS
    override val hits get() = strikes.map { it.at }

    /** All of it is seen while it spins. */
    override val isOut get() = true

    /**
     * The ball meeting the pockets or a fret's edge, so many milliseconds after it was let go, so many hundredths of a pocket [before] the
     * middle of its own, or less than none past it. It then flies to the next, at the most so many hundredths of a pocket [high], or rolls.
     */
    @Serializable
    data class Strike(val at: Int, val before: Int, val high: Int = 0)

    companion object {
        const val MILLIS = 5_100

        /** How fast the ball comes down onto the pockets, in pockets a second along them. */
        const val LANDING = 50

        /** How high a flight rises at least, in hundredths of a pocket, for the strike at its end to be heard as a hop's, not a rattle's. */
        const val HOP = 40

        /** How the ball lands from a host that sends no [strikes]. */
        val STRIKES = listOf(Strike(3_500, 0))

        /** A ball let go at random, as [RouletteBall] has it bounce, and let go again if it would not lie still in time. */
        fun thrown(random: Random) = generateSequence { RouletteBall(random) }.first { it.isStill }.strikes
    }
}

/**
 * A die in a clear bubble, which pops when that is pressed. It comes to lie with its [face] up, so far right of the middle and down from it,
 * in hundredths of how wide the bubble is, at that [turn] of the [WAYS] it is pictured.
 */
@Serializable
@SerialName("popDie")
data class PopDie(val face: Int, val x: Int, val y: Int, val turn: Int) : Prop {
    init {
        require(face in Die.faces && x in OFF && y in OFF && turn in 0 until WAYS) { "No die lies in its bubble with $face up at $x, $y, turned $turn" }
    }

    override val millis get() = 700
    override val hits get() = listOf(0)

    companion object {
        const val WAYS = 4

        private val OFF = -15..15

        fun popped(random: Random) = PopDie(Die.faces.random(random), OFF.random(random), OFF.random(random), random.nextInt(WAYS))
    }
}
