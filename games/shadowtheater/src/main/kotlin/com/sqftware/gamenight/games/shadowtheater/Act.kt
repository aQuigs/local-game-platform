package com.sqftware.gamenight.games.shadowtheater

import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** A challenge that everyone plays at once, and that cuts a string of whoever is on stage and fails it. */
@Serializable
sealed class Act(
    val title: String,
    /** What there is to do, in one line. */
    val ask: String,
    /** How long there is to act. */
    val time: Duration,
    /** What the Stage Manager has to say of it. */
    val moment: Moment,
    /** What one is told who was right, or wrong. */
    val passed: String,
    val failed: String,
) {
    /** How long each thing is shown that comes before anyone can act, the [title] first. */
    open val shown: List<Duration> get() = listOf(TITLE)

    /** Whether nothing may tell how long it has gone on, nor who is done. */
    open val isTimeless: Boolean get() = false

    companion object {
        /** So [many], with none again until each has come, nor twice running. */
        fun dealt(many: Int, random: Random): List<Act> {
            val kinds = listOf<(Random) -> Act>(LooseEnds::dealt, LearnYourLines::dealt, { OnCue }, QuickChange::dealt)
            val first = kinds.shuffled(random)
            val again = first.dropLast(1).shuffled(random) + first.last()

            return (first + again).take(many).map { it(random) }
        }
    }
}

/** Ropes of the picture numbered [tangle]. */
@Serializable
data class LooseEnds(val tangle: Int) : Act("Loose Ends", "Grab the rope that holds the sandbag", 9.seconds, Moment.LOOSE_ENDS, "You caught the sandbag", "Wrong rope") {
    /** Which of them, from the left, holds the sandbag. */
    val slipping: Int get() = SLIPPING[tangle]

    companion object {
        const val ROPES = 4

        /** That of each picture, as `tools/shadowtheater.html` drew them. */
        private val SLIPPING = listOf(2, 0, 3, 1, 1, 3, 0, 2, 3, 2, 1, 0)

        fun dealt(random: Random) = LooseEnds(SLIPPING.indices.random(random))
    }
}

/** The first [PROPS] of the props, which light up one at a time, in the [order] of their places. */
@Serializable
data class LearnYourLines(val order: List<Int>) : Act("Learn Your Lines", "Tap the props in the order they lit up", 14.seconds, Moment.LEARN_YOUR_LINES, "Word perfect", "That's not in the script") {
    override val shown get() = super.shown + order.map { 900.milliseconds }

    companion object {
        const val PROPS = 6
        const val LINES = 5

        fun dealt(random: Random) = LearnYourLines((0 until PROPS).shuffled(random).take(LINES))
    }
}

/** The lamp goes out, for everyone to step into the light once [CUE] has gone by. */
@Serializable
data object OnCue : Act("On Cue", "Step into the light after exactly ${CUE.inWholeSeconds} seconds", CUE + 5.seconds, Moment.ON_CUE, "Right on cue", "Off cue") {
    override val isTimeless get() = true

    fun isOnCue(took: Duration) = (took - CUE).absoluteValue <= CLOSE
}

/** A set of [props], of which the one at [changed] is another, [into], once the lights are back on. */
@Serializable
data class QuickChange(val props: List<Int>, val changed: Int, val into: Int) :
    Act("Quick Change", "Tap what changed while the lights were out", 9.seconds, Moment.QUICK_CHANGE, "Nothing gets past you", "That one never moved") {
    override val shown get() = super.shown + listOf(5.seconds, 1.seconds)

    /** What stands there now that the lights are back on. */
    val after: List<Int> get() = props.with(changed, into)

    companion object {
        const val PLACES = 9

        /** How many props there are pictures of. */
        const val PROPS = 16

        fun dealt(random: Random): QuickChange = (0 until PROPS).shuffled(random).let { QuickChange(it.take(PLACES), (0 until PLACES).random(random), it[PLACES]) }
    }
}

/** When to step into the light, and how near that is near enough. */
internal val CUE = 7.seconds
internal val CLOSE = 1.seconds

private val TITLE = 4.seconds
