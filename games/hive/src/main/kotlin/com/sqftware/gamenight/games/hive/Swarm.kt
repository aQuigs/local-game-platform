package com.sqftware.gamenight.games.hive

import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.reached
import kotlinx.serialization.Serializable

/** How many of each kind a player has. Those of an expansion come last, one each. */
enum class Bug(val word: String, val each: Int = 1) {
    QUEEN("queen bee"),
    SPIDER("spider", each = 2),
    BEETLE("beetle", each = 2),
    GRASSHOPPER("grasshopper", each = 3),
    ANT("ant", each = 3),
    MOSQUITO("mosquito"),
    LADYBUG("ladybug"),
    PILLBUG("pillbug"),
}

@Serializable
data class Tile(val bug: Bug, val owner: Seat)

/** Every tile in play, those of each stack from the bottom up, and how they may move, but for whose turn it is and what rests. */
@Serializable
data class Swarm(val stacks: Map<Hex, List<Tile>> = emptyMap()) {
    /** The empty places beside it. */
    val edge: Set<Hex> get() = stacks.keys.flatMapTo(mutableSetOf()) { it.beside } - stacks.keys

    /** The same wherever on the table it lies, for one that has moved along as a whole to count as the same position. */
    val moored: Swarm get() = stacks.keys.minWithOrNull(compareBy({ it.down }, { it.right }))?.let { first -> Swarm(stacks.mapKeys { (hex, _) -> hex - first }) } ?: this

    private val isOne get() = stacks.isEmpty() || stacks.keys.first().region { it in stacks }.size == stacks.size

    fun top(hex: Hex): Tile? = stacks[hex]?.last()

    fun with(tile: Tile, at: Hex) = Swarm(stacks + (at to stacks[at].orEmpty() + tile))

    fun moved(from: Hex, to: Hex) = lifted(from).with(checkNotNull(top(from)), to)

    /** Where [seat]'s queen bee is, whatever lies on it. */
    fun queenOf(seat: Seat): Hex? = stacks.entries.firstOrNull { (_, stack) -> Tile(Bug.QUEEN, seat) in stack }?.key

    /** How many sides of [seat]'s queen bee are taken. */
    fun around(seat: Seat): Int = queenOf(seat)?.beside.orEmpty().count { it in stacks }

    /** Where [seat] may place a tile: beside its own color alone, which for a stack is that of its top, but anywhere with its first. */
    fun spots(seat: Seat): Set<Hex> = when {
        stacks.isEmpty() -> setOf(Hex(0, 0))
        stacks.values.none { stack -> stack.any { it.owner == seat } } -> edge
        else -> edge.filterTo(mutableSetOf()) { spot -> spot.beside.mapNotNull(::top).all { it.owner == seat } }
    }

    /** Where each tile can go that [seat] may move, its own or by the power of its pillbug. What [rests] neither moves nor uses its power. */
    fun moves(seat: Seat, rests: Hex?): Map<Hex, Set<Hex>> {
        val able = stacks.keys.filter { it != rests && top(it)?.owner == seat }
        val all = able.map { it to walks(it) } + able.filter(::isPillbug).flatMap { by -> by.beside.filter { it != rests && height(it) == 1 }.map { it to carried(it, by) } }

        return all.groupBy({ it.first }, { it.second }).mapValues { (_, ways) -> ways.flatten().toSet() }.filterValues { it.isNotEmpty() }
    }

    private fun height(hex: Hex) = stacks[hex]?.size ?: 0

    private fun lifted(from: Hex) = stacks.getValue(from).dropLast(1).let { left -> Swarm(if (left.isEmpty()) stacks - from else stacks + (from to left)) }

    /** What the tile on top at [hex] can do as: a mosquito as all that it touches, or up on others as a beetle. */
    private fun kinds(hex: Hex): Set<Bug> {
        val bug = checkNotNull(top(hex)).bug

        return if (bug != Bug.MOSQUITO) setOf(bug) else if (height(hex) > 1) setOf(Bug.BEETLE) else hex.beside.mapNotNull { top(it)?.bug }.toSet() - Bug.MOSQUITO
    }

    private fun isPillbug(hex: Hex) = height(hex) == 1 && Bug.PILLBUG in kinds(hex)

    /** Where the tile on top at [from] can go by itself. */
    private fun walks(from: Hex): Set<Hex> {
        val rest = lifted(from)

        return if (rest.isOne) kinds(from).flatMapTo(mutableSetOf()) { rest.ways(it, from) } else emptySet()
    }

    /** Where the tile at [from] can be put down by the pillbug beside it, [by], after it has been up on that. */
    private fun carried(from: Hex, by: Hex): Set<Hex> = lifted(from).run { if (isOne && isClear(from, by)) down(by) - from else emptySet() }

    /** Where a [bug] can go that has just been lifted off here, at [from]. */
    private fun ways(bug: Bug, from: Hex): Set<Hex> = when (bug) {
        Bug.QUEEN, Bug.PILLBUG -> down(from)
        Bug.BEETLE -> down(from) + up(from)
        Bug.GRASSHOPPER -> Hex.ways.filter { from + it in stacks }.mapTo(mutableSetOf()) { way -> from.line(way).first { it !in stacks } }
        Bug.SPIDER -> crawled(listOf(from), steps = 3)
        Bug.ANT -> from.reached { down(it).toList() } - from
        Bug.LADYBUG -> up(from).flatMap(::up).flatMapTo(mutableSetOf(), ::down) - from
        Bug.MOSQUITO -> emptySet()
    }

    /** The empty places next to [hex] that a tile there gets to, off a stack or along the ground. */
    private fun down(hex: Hex) = hex.beside.filterTo(mutableSetOf()) { it !in stacks && isClear(hex, it) }

    /** The tiles next to [hex] that it gets on top of. */
    private fun up(hex: Hex) = hex.beside.filterTo(mutableSetOf()) { it in stacks && isClear(hex, it) }

    /** The ends of all ways that go on from [path] for so many [steps], never back to where they have been. */
    private fun crawled(path: List<Hex>, steps: Int): Set<Hex> =
        if (steps == 0) setOf(path.last()) else down(path.last()).filter { it !in path }.flatMapTo(mutableSetOf()) { crawled(path + it, steps - 1) }

    /**
     * Whether a tile gets from one place to the next, as high up as the higher of the two is. The two places beside both may not be higher than that, or it
     * can't pass between them, and along the ground it has to touch one of them all the way.
     */
    private fun isClear(from: Hex, to: Hex): Boolean {
        val level = maxOf(height(from), height(to))
        val sides = from.beside.filter { it in to.beside }.map(::height)

        return sides.min() <= level && (level > 0 || sides.max() > 0)
    }
}
