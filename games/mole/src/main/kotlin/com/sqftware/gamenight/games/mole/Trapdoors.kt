package com.sqftware.gamenight.games.mole

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** How many doors of each player's are traps, with one more door for each to open. */
private const val TRAPS = 2

/** Numbered doors, of which each player knows the [traps] of their own. They are [opened] one each, by [turns], and one is [tried] before it opens. */
@Serializable
internal data class Trapdoors(val turns: List<Seat>, val traps: Map<Seat, List<Int>>, val opened: List<Int> = emptyList(), val tried: Int? = null) : Challenge {
    @Transient
    private val doors = 1..turns.size * (TRAPS + 1)
    private val turn get() = turns.getOrNull(opened.size)
    @Transient
    private val mistake = mistakeAmong(turns.size)
    private val mistakes get() = opened.count(::isTrap)

    @Transient
    override val title = "Trapdoors"
    @Transient
    override val brief = "Everyone has $TRAPS traps among these doors, and only their own journal says which. Tell the others yours, out loud! Then everyone opens one door in turn. Listen well: each trap that opens costs ${mistake.dollars}. The Mole may hide a trap, name a wrong door, or open a trap."

    override val cost get() = costOf(mistakes, mistake)
    override val isOver get() = turn == null
    override val ask get() = turn?.let { "Tell everyone your traps. Then ${it.named} opens a door that should be safe" } ?: tally(mistakes, "trap", "opened")

    override val notice get() = when {
        tried != null -> Notice("tries door $tried…", turn)
        opened.isEmpty() -> null
        isTrap(opened.last()) -> Notice("opened a trap!", turns[opened.lastIndex], Sound.BUST)
        else -> Notice("is safe", turns[opened.lastIndex])
    }

    private fun isTrap(door: Int) = traps.values.any { door in it }

    private fun id(door: Int) = PileId("door$door")

    override fun choices(seat: Seat): List<Choice<Challenge>> = if (seat != turn) emptyList() else (doors - opened.toSet()).map { door -> Move.Flip(id(door), id(door)).then { copy(tried = door) } }

    override fun onward() = tried?.let { copy(opened = opened + it, tried = null) }

    /** Longer for the first, before whom everyone tells their traps. */
    override val timer get() = (if (opened.isEmpty()) 30 + 6 * turns.size else 45).seconds.takeIf { tried == null }

    /** Any door, for whoever is slow, since it would be safer to open none. */
    override fun timeUp(random: Random) = copy(tried = (doors - opened.toSet()).random(random))

    override fun secret(seat: Seat) = "Your traps: ${traps.getValue(seat).joinToString(" and ")}"

    override fun piles(seat: Seat?) = laid(doors.count(), across = maxOf(turns.size.coerceAtMost(6), turns.size / 2)) { index, place ->
        val door = index + 1
        val by = opened.indexOf(door)
        val make = if (by < 0) PanelMake.TRAPDOOR else if (isTrap(door)) PanelMake.RED_SCREEN else PanelMake.GREEN_SCREEN

        Panel(make, "$door", turns.getOrNull(by)?.named.orEmpty()).at(place, id(door), if (make == PanelMake.RED_SCREEN) "Trap" else "Door", isFaded = door == tried)
    }

    override fun questions(left: List<Seat>): List<Question> {
        val half = doors.last / 2
        val early = turns.size / 2

        fun doorOf(seat: Seat) = opened[turns.indexOf(seat)]

        return listOf(
            Question.yesOrNo("Did the Mole open a trap?", left) { isTrap(doorOf(it)) },
            Question("Which door did the Mole open?", listOf("1 to $half", "${half + 1} to ${doors.last}"), left.associateWith { if (doorOf(it) <= half) 0 else 1 }),
            Question.yesOrNo("Did the Mole open a door with an even number?", left) { doorOf(it) % 2 == 0 },
            Question.yesOrNo("Was the Mole one of the first $early to open a door?", left) { turns.indexOf(it) < early },
        )
    }

    companion object {
        operator fun invoke(seats: List<Seat>, random: Random): Trapdoors {
            val traps = (1..seats.size * (TRAPS + 1)).shuffled(random).chunked(TRAPS) { it.sorted() }

            return Trapdoors(seats.shuffled(random), seats.zip(traps).toMap())
        }
    }
}
