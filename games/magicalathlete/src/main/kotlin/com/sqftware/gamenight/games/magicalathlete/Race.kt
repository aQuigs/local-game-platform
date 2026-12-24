package com.sqftware.gamenight.games.magicalathlete

import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat

/** One of [seat]'s racers in a race, called by its place [id] among all of them, which are clockwise around the table. */
data class Runner(
    val id: Int,
    val seat: Seat,
    val racer: Racer,
    /** Whose power it has, which is another's for one that took it before the race. */
    val held: Racer = racer,
    val space: Int = START,
    val isTripped: Boolean = false,
    /** 1 or 2, once it has crossed the finish line in that place. */
    val place: Int? = null,
    /** How many were eliminated before it, once it is too. */
    val out: Int? = null,
    /** Which of the racers tied for the lead a Copycat has picked. */
    val copies: Int? = null,
    /** Who it says will win. */
    val predicted: Int? = null,
    val hasRun: Boolean = false,
) {
    val isRacing get() = place == null && out == null

    override fun toString() = racer.title
}

/** What a race goes through before anyone moves, and then each turn. Each stage starts once all that the one before set off is over. */
enum class Stage { READY, CHOOSING, BEFORE, ROLLING, ROLLED, MOVING, ENDING, ENDED }

/** How a roll is used: to move so many spaces, by a power of its racer's own where it has a [word] for that, and whether it trips from it. */
data class Use(val steps: Int, val word: String? = null, val trips: Boolean = false)

/** The turn of the racer [up]. */
data class Turn(
    val up: Int,
    val stage: Stage,
    /** Where it was as this started, and whether it was alone in the lead there. */
    val from: Int = START,
    val ledAlone: Boolean = false,
    /** The powers that have done what they do before a main move, and how many others were on its space right after its own had. */
    val used: Set<Racer> = emptySet(),
    val crowd: Int = 0,
    /** What it said it would roll, what it rolled, how often each racer's power had it roll again, and what it does with it, or null once it has no main move. */
    val guess: Int? = null,
    val face: Int? = null,
    val rerolled: Map<Int, Int> = emptyMap(),
    val use: Use? = null,
    val sum: String = "",
)

/** One racer's roll against another's, with what each has [rolled]. */
data class Duel(val by: Int, val against: Int, val rolled: Map<Int, Int> = emptyMap())

data class Race(
    val track: Track,
    val runners: List<Runner>,
    /** How many points each seat has in bronze, and had before. */
    val bronze: List<Int>,
    val hadBronze: List<Int> = bronze,
    /** The racers left in the deck, those of them that Egg has drawn, and those that have won a race before. */
    val deck: List<Racer> = emptyList(),
    val drawn: List<Racer> = emptyList(),
    val champions: List<Racer> = emptyList(),
    val seed: Long,
    val rolls: Int = 0,
    val turn: Turn,
    /** Which of a player's racers have had their turn, while the others have yet to. */
    val gone: Set<Int> = emptySet(),
    /** Who goes next, in place of whoever would. */
    val next: Deed.GoesNext? = null,
    /** What is yet to happen, in order, and what a player is yet to be asked once the main move is over. */
    val queue: List<Deed> = emptyList(),
    val later: List<Deed> = emptyList(),
    val duel: Duel? = null,
    /** Every place taken, in order, by whose it is. A Mastermind may have both. */
    val places: List<Int> = emptyList(),
    /** What has just happened, by whose power, and the spaces that each racer came by, from the one it left to the one it is on. */
    val said: Notice? = null,
    val cause: Int? = null,
    val walked: Map<Int, List<Int>> = emptyMap(),
    /** What has happened since the last roll, each with how everyone stood, which tells a loop. */
    val trail: Set<Pair<List<Pair<Int, Boolean>>, Deed>> = emptySet(),
) {
    val racing get() = runners.filter { it.isRacing }
    val mover get() = runners[turn.up]
    val isOver get() = places.size == 2 || racing.isEmpty()

    /** All those still racing in the order that they act: whoever's turn it is, any other of the same player's, and on clockwise. */
    internal val inOrder get() = racing.sortedWith(compareBy({ it.id != turn.up }, { (it.seat.index - mover.seat.index).mod(bronze.size) }, { it.id }))

    internal val leaders get() = racing.filter { runner -> runner.space == racing.maxOf { it.space } }
    internal val last get() = racing.filter { runner -> runner.space == racing.minOf { it.space } }

    internal fun othersOn(space: Int, but: Runner) = racing.filter { it.space == space && it.id != but.id }

    internal fun with(id: Int, change: Runner.() -> Runner) = copy(runners = runners.map { if (it.id == id) it.change() else it })

    /** The racers in the lead that a Copycat may have the power of, which is nobody once it leads alone. */
    internal fun toCopy(runner: Runner) = leaders.filter { it.id != runner.id }

    /** Whose power [runner] has now, which for a Copycat changes with the lead. */
    fun heldBy(runner: Runner): Racer = if (runner.held != Racer.COPYCAT) runner.held else toCopy(runner).let { leaders -> leaders.singleOrNull() ?: leaders.find { it.id == runner.copies } }?.held ?: Racer.COPYCAT

    internal fun powerOf(runner: Runner): Power = heldBy(runner).power

    /** Those racing with a power that [has] something, such as one that has everyone finish exactly. */
    internal fun whose(has: Power.() -> Boolean) = racing.filter { powerOf(it).has() }
}
