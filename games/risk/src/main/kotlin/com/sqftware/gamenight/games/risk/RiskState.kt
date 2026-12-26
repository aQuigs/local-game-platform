package com.sqftware.gamenight.games.risk

import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import kotlin.math.max
import kotlinx.serialization.Serializable

/** With so many cards, a turn starts with a trade. With more, so does what is left of one that won them. */
internal const val FULL_HAND = 5

/** The most dice for an attack. One more army than that has to stay behind. */
internal const val MOST_DICE = 3

/** How many of the armies last dealt are lit, for each to be seen landing. */
internal const val LIT = 3

/** One with no [owner] fills the board where two play. */
@Serializable
data class Army(val owner: Seat?, val count: Int = 1)

/** One with no [territory] is wild. */
@Serializable
data class RiskCard(val territory: Territory? = null)

/** The armies that a seat has [left] to place, and where it has [placed] the ones before. */
@Serializable
data class Reserve(val left: Int = 0, val placed: List<Territory> = emptyList())

/** The way that armies attack or move. */
@Serializable
data class Route(val from: Territory, val to: Territory)

/** How far a turn has come. */
@Serializable
sealed interface Phase {
    /** Territories are claimed in turn while any is left, and then everyone places armies at once. */
    @Serializable
    data class Setup(val first: Seat) : Phase

    /** Not at the [isStart] of a turn where it is for cards just won from a player. */
    @Serializable
    data class Placing(val isStart: Boolean) : Phase

    /** [route] is the last attack, if it can go on. */
    @Serializable
    data class Attacking(val route: Route? = null) : Phase

    /** The losses are yet to be taken off, once there is a defense. [blitz] is how many rolls in a row this makes, or 0 where only one was asked for. [killed] and [lost] are of those before it. */
    @Serializable
    data class Rolled(val route: Route, val blitz: Int = 0, val killed: Int = 0, val lost: Int = 0) : Phase

    /** At [least] so many have to be where [route] leads. If it is for [fortifying], the turn then ends, unless all are taken back. */
    @Serializable
    data class Moving(val route: Route, val least: Int, val fortifying: Fortifying? = null) : Phase

    /** [route] is the attack to go back to. */
    @Serializable
    data class Fortifying(val route: Route? = null) : Phase
}

@Serializable
data class RiskState(
    val rules: Rules,
    val armies: Map<Territory, Army>,
    val reserves: List<Reserve>,
    /** From the top. */
    val deck: List<RiskCard>,
    val turn: Seat,
    /** Feeds all that is random, and moves on with every use. */
    val seed: Long,
    val phase: Phase = Phase.Setup(turn),
    val hands: List<List<RiskCard>> = reserves.map { emptyList() },
    /** The last three are the last set. */
    val traded: List<RiskCard> = emptyList(),
    val sets: Int = 0,
    /** The highest first, as in [defense]. None while the [dice] lie ready. */
    val attack: List<Int> = emptyList(),
    val defense: List<Int> = emptyList(),
    val rolls: Int = 0,
    /** The most that the turn's next attack rolls, which its player may lower. */
    val dice: Int = MOST_DICE,
    /** Whether the turn has earned a card. */
    val hasTaken: Boolean = false,
    val contenders: Contenders = Contenders(reserves.size),
    val notice: Notice? = Notice("goes first", turn),
    /** The territories dealt out at the start, in the order their armies go down one at a time, until a moment after the last. */
    val deal: List<Pair<Territory, Army>> = emptyList(),
) {
    val unclaimed get() = Territory.entries - armies.keys

    /** The territories that armies can leave. */
    val armed get() = ownedBy(turn).filter { count(it) > 1 }

    val canAttack get() = phase is Phase.Attacking && armed.any { from -> borders(from).any { owner(it) != turn } }

    /** Whoever picks how many dice to defend with, where that makes a difference. */
    val defender get() = (phase as? Phase.Rolled)?.route?.to?.takeIf { rules[Risk.defense] && attack.size > 1 && count(it) > 1 }?.let(::owner)

    /** Whose move it is, once all armies are placed. */
    val mover get() = if (phase is Phase.Rolled) defender.takeIf { defense.isEmpty() } else turn

    /** The roll that all the dice are down for. */
    val battle get() = (phase as? Phase.Rolled)?.takeIf { defense.isNotEmpty() }

    /** Whether armies can't be placed before a trade. */
    val mustTrade get() = hand(turn).size >= FULL_HAND

    /** Whether the attack won each pair of dice. */
    val wins get() = attack.zip(defense) { ours, theirs -> ours > theirs }

    /** Where 30 territories win, the others place by how many they hold. */
    val outcome get() = if (rules[Risk.thirty] && ownedBy(turn).size >= 30) contenders.placed { ownedBy(it).size } else contenders.outcome

    /** What the next set is worth where they rise. */
    val nextSet get() = if (sets < 5) 4 + 2 * sets else 5 * sets - 10

    fun owner(territory: Territory) = armies[territory]?.owner

    fun borders(territory: Territory) = if (territory in misprinted && rules[Risk.fortieth]) territory.neighbors - misprinted else territory.neighbors

    fun count(territory: Territory) = armies[territory]?.count ?: 0

    fun ownedBy(seat: Seat) = Territory.entries.filter { owner(it) == seat }

    fun hand(seat: Seat) = hands[seat.index]

    fun reserve(seat: Seat) = reserves[seat.index]

    /** What [seat] gets at the start of its turn. */
    fun income(seat: Seat): Int {
        val owned = ownedBy(seat)

        return max(3, owned.size / 3) + Continent.entries.filter { owned.containsAll(it.territories) }.sumOf { it.bonus }
    }

    fun worth(set: List<RiskCard>): Int {
        val arms = set.arms

        return if (rules[Risk.rising]) nextSet else if (arms.size > 1 && arms.distinct().size == 1) 4 + 2 * arms.first().ordinal else 10
    }

    /** Where armies on [from] can move to. */
    fun reach(from: Territory): Set<Territory> {
        val owned = ownedBy(turn).toSet()
        val steps = generateSequence(setOf(from)) { seen -> (seen + seen.flatMap(::borders) intersect owned).takeIf { it.size > seen.size } }

        return steps.take(if (rules[Risk.anywhere]) owned.size else 2).last() - from
    }
}

/** Whether these three are alike, all different, or any two with a wild one. */
internal val List<RiskCard>.isSet get() = arms.size < 3 || arms.distinct().size != 2

private val List<RiskCard>.arms get() = mapNotNull { it.territory?.arm }
