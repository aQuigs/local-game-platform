package com.sqftware.gamenight.games.mole

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import kotlin.random.Random
import kotlin.time.Duration
import kotlinx.serialization.Serializable

/** What a challenge can put in the pot. */
internal const val WORTH = 20_000

/** How much of that goes to the Mole for a mistake. It is less where more players make more of them, so that the Mole wins about two games in five at any size: from 12 on, the mistakes of all of them together come to as much. */
internal fun mistakeAmong(players: Int) = if (players < 12) (9_200 - 550 * players).coerceAtMost(5_000) else 31_200 / players / 50 * 50

/** What so many [mistakes] give it, at [each]. */
internal fun costOf(mistakes: Int, each: Int) = (mistakes * each).coerceAtMost(WORTH)

/**
 * A challenge, as it stands. It is told who plays and never who the Mole is, so nothing that it shows, offers, says or waits for can tell:
 * the Mole has only what everyone has, and plays it badly.
 */
@Serializable
sealed interface Challenge {
    val title: String

    /** What to do, for someone who has never done it, and how the Mole may ruin it: were that in the Mole's journal, only the Mole would look in theirs. */
    val brief: String

    /** What to do now, in a line, or once it [isOver] what came of it. */
    val ask: String
    val notice: Notice? get() = null

    /** How much of the [WORTH] of one goes to the Mole. */
    val cost: Int
    val isOver: Boolean

    /** Who is safe from the next quiz. */
    val safe: Seat? get() = null

    fun choices(seat: Seat): List<Choice<Challenge>>

    /** As those of a game. Every challenge has a timer, so that nobody who is slow or gone can hold it up. */
    fun onward(): Challenge? = null
    val timer: Duration?
    val showsTimer: Boolean get() = true
    fun timeUp(random: Random): Challenge

    /** What only [seat] knows of it, or null where nobody has anything to know. */
    fun secret(seat: Seat): String? = null

    /** What [seat] has to type with. */
    fun keys(seat: Seat): String = ""

    /** What [seat], or whoever watches without one, sees of it, from [TOP] down. */
    fun piles(seat: Seat?): List<PileView>

    /** What a quiz may ask of the Mole's part in it, with the answer that is right of each of those [left]. Four wherever there is so much to ask, as a quiz may have no others. */
    fun questions(left: List<Seat>): List<Question>
}

/** Each challenge there is, as it starts for everyone at the table, of whom some are still [left] in the game. */
enum class Kind(val start: (seats: List<Seat>, left: List<Seat>, random: Random) -> Challenge) {
    TRAPDOORS({ seats, _, random -> Trapdoors(seats, random) }),
    BAD_LINE({ seats, _, random -> BadLine(seats, random) }),
    IN_ORDER({ seats, _, random -> InOrder(seats, random) }),
    THE_OFFER({ _, left, _ -> TheOffer(left) }),
}

/** [count] of what is called [thing], and what became of them, as a sentence starts with it. */
internal fun tally(count: Int, thing: String, became: String) = "${if (count == 0) "No" else "$count"} $thing${if (count == 1) " was" else "s were"} $became"
