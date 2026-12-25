package com.sqftware.gamenight.games.shadowtheater

import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** A challenge that everyone plays at once, and that cuts a string of whoever is on stage and fails it. */
sealed interface Act {
    val title: String

    /** What there is to do, in one line. */
    val ask: String

    /** How long each thing is shown that comes before anyone can act, the [title] first. */
    val shown: List<Duration>

    /** How long there is to act. */
    val time: Duration

    /** What the Stage Manager has to say of it. */
    val moment: Moment

    /** What one is told who was right, or wrong. */
    val passed: String
    val failed: String

    companion object {
        /** So [many], with none again until each has come, nor twice running. */
        fun dealt(many: Int, random: Random): List<Act> {
            val kinds = listOf<(Random) -> Act>(LooseEnds::dealt, LearnYourLines::dealt, { OnCue }, QuickChange::dealt)
            val first = kinds.shuffled(random)
            val again = (first.dropLast(1).shuffled(random) + first.last())

            return (first + again).take(many).map { it(random) }
        }
    }
}

/** Ropes of the picture numbered [tangle], of which the one numbered [slipping] from the left holds the sandbag. */
data class LooseEnds(val tangle: Int, val slipping: Int) : Act {
    override val title get() = "Loose Ends"
    override val ask get() = "Grab the rope that holds the sandbag"
    override val shown get() = listOf(TITLE)
    override val time get() = 9.seconds
    override val moment get() = Moment.LOOSE_ENDS
    override val passed get() = "You caught the sandbag"
    override val failed get() = "Wrong rope"

    companion object {
        const val ROPES = 4

        /** Which rope holds the sandbag in each picture, as `tools/shadowtheater.html` drew them. */
        val SLIPPING = listOf(2, 0, 3, 1, 1, 3, 0, 2, 3, 2, 1, 0)

        fun dealt(random: Random) = SLIPPING.indices.random(random).let { LooseEnds(it, SLIPPING[it]) }
    }
}

/** The first [PROPS] of the props, which light up one at a time, in the [order] of their places. */
data class LearnYourLines(val order: List<Int>) : Act {
    override val title get() = "Learn Your Lines"
    override val ask get() = "Tap the props in the order they lit up"
    override val shown get() = listOf(TITLE) + order.map { 900.milliseconds }
    override val time get() = 14.seconds
    override val moment get() = Moment.LEARN_YOUR_LINES
    override val passed get() = "Word perfect"
    override val failed get() = "That's not in the script"

    companion object {
        const val PROPS = 6
        const val LINES = 5

        fun dealt(random: Random) = LearnYourLines((0 until PROPS).shuffled(random).take(LINES))
    }
}

/** The lamp goes out, for everyone to step into the light once [CUE] has gone by, with nothing to tell the time. */
data object OnCue : Act {
    val CUE = 7.seconds
    val CLOSE = 1.seconds

    override val title get() = "On Cue"
    override val ask get() = "Step into the light after exactly ${CUE.inWholeSeconds} seconds"
    override val shown get() = listOf(TITLE)
    override val time get() = CUE + 5.seconds
    override val moment get() = Moment.ON_CUE
    override val passed get() = "Right on cue"
    override val failed get() = "Off cue"

    fun isOnCue(took: Duration) = (took - CUE).absoluteValue <= CLOSE
}

/** A set of [props], of which the one at [changed] is another, [into], once the lights are back on. */
data class QuickChange(val props: List<Int>, val changed: Int, val into: Int) : Act {
    override val title get() = "Quick Change"
    override val ask get() = "Tap what changed while the lights were out"
    override val shown get() = listOf(TITLE, 5.seconds, 1.seconds)
    override val time get() = 9.seconds
    override val moment get() = Moment.QUICK_CHANGE
    override val passed get() = "Nothing gets past you"
    override val failed get() = "That one never moved"

    /** What stands there now that the lights are back on. */
    val after: List<Int> get() = props.mapIndexed { at, prop -> if (at == changed) into else prop }

    companion object {
        const val PLACES = 9

        /** How many props there are pictures of. */
        const val PROPS = 16

        fun dealt(random: Random): QuickChange = (0 until PROPS).shuffled(random).let { QuickChange(it.take(PLACES), (0 until PLACES).random(random), it[PLACES]) }
    }
}

private val TITLE = 4.seconds
