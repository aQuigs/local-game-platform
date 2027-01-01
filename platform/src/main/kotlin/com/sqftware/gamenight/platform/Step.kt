package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Seat
import kotlin.time.Duration
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What takes a match from one state to the next, which from the same state is always the same one. */
@Serializable
internal sealed interface Step {
    /** Null where [match] does not come to this. */
    fun from(match: Match<*>): Match<*>?

    /** As [Match.play]. */
    @Serializable
    @SerialName("made")
    data class Made(val seat: Seat, val move: Move, val seen: Int, val took: Duration? = null) : Step {
        override fun from(match: Match<*>) = match.play(seat, move, seen, took)

        override fun toString() = "$seat $move"
    }

    @Serializable
    @SerialName("onward")
    data object Onward : Step {
        override fun from(match: Match<*>) = match.onward

        override fun toString() = "By itself"
    }

    /** As [Match.resumed]. */
    @Serializable
    @SerialName("resumed")
    data object Resumed : Step {
        override fun from(match: Match<*>) = match.resumed()

        override fun toString() = "Resumed"
    }

    @Serializable
    @SerialName("timeUp")
    data object TimeUp : Step {
        override fun from(match: Match<*>) = match.timeUp()

        override fun toString() = "Time up"
    }

    /** As [Match.timeUpFor]. */
    @Serializable
    @SerialName("timeUpFor")
    data class TimeUpFor(val seat: Seat) : Step {
        override fun from(match: Match<*>) = match.timeUpFor(seat)

        override fun toString() = "Time up for $seat"
    }
}

/** As [Step.from], whatever [match] was when it was made. */
internal fun Step.onto(match: Match<*>): Match<*>? = (if (this is Step.Made) copy(seen = match.version) else this).from(match)
