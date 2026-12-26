package com.sqftware.gamenight.games.monopoly

import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.DeedGroup
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Property
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.named
import kotlin.math.min
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

internal const val HOTEL = 5
internal const val BAIL = 50

/** How far a turn has come. */
@Serializable
sealed interface Phase {
    @Serializable
    data object Starting : Phase

    @Serializable
    data object Rolled : Phase

    /** [isNearest] where a card sent them to the nearest of a kind, which costs more. */
    @Serializable
    data class Moved(val isNearest: Boolean = false) : Phase

    /** The card is still on top of [pile]. */
    @Serializable
    data class Drawn(val pile: DrawPile) : Phase

    @Serializable
    data class Buying(val property: Property) : Phase

    @Serializable
    data object Ending : Phase
}

/** [jailed] is how often it has failed to roll doubles in jail, or null out of it. */
@Serializable
data class Player(val cash: Int = 1500, val spot: Int = 0, val jailed: Int? = null)

/**
 * A property that has an [owner]. [houses] is [HOTEL] for a hotel, however many houses came before it. Its owner [hasPaidInterest] on a mortgage
 * it came with, which does not cost that again if they pay it off by the end of their turn.
 */
@Serializable
data class Holding(val owner: Seat, val houses: Int = 0, val isMortgaged: Boolean = false, val hasPaidInterest: Boolean = false)

/** What [from] has yet to pay, to the bank or the pot where [to] is nobody, or as rent [on] a property. */
@Serializable
data class Debt(val from: Seat, val to: Seat?, val amount: Int, val on: Property? = null)

/** [bidders] are those still in, from the one to bid next, with whoever made the [high] bid last. */
@Serializable
data class Auction(val property: Property, val bidders: List<Seat>, val high: Int = 0) {
    val by: Seat? get() = bidders.lastOrNull()?.takeIf { high > 0 }
}

/** What a seat does with what it owns, in the middle of its turn or of paying a debt. */
@Serializable
sealed interface Desk {
    @Serializable
    data class Managing(val picked: Property? = null) : Desk

    /** At whom to trade with. */
    @Serializable
    data object Pointing : Desk

    /** All of [properties] and [pardons] change hands, and [cash] goes to [with], or comes from them where it is less than nothing. */
    @Serializable
    data class Trading(
        val with: Seat,
        val properties: Set<Property> = emptySet(),
        val pardons: Set<DrawPile> = emptySet(),
        val cash: Int = 0,
        val isOffered: Boolean = false,
    ) : Desk
}

@Serializable
data class MonopolyState(
    val rules: Rules,
    val players: List<Player>,
    /** From the top. */
    val piles: Map<DrawPile, List<MonopolyCard>>,
    /** Feeds each roll and moves on with every use. */
    val seed: Long,
    val turn: Seat,
    val holdings: Map<Property, Holding> = emptyMap(),
    /** Who holds the card of each pile that lets them out of jail. */
    val pardons: Map<DrawPile, Seat> = emptyMap(),
    val phase: Phase = Phase.Starting,
    val dice: List<Int> = List(2) { Die.faces.first },
    val rolls: Int = 0,
    /** How many of them in a row this turn. */
    val doubles: Int = 0,
    val debts: List<Debt> = emptyList(),
    val auction: Auction? = null,
    val toAuction: List<Property> = emptyList(),
    val desk: Desk? = null,
    val pot: Int = 0,
    val contenders: Contenders = Contenders(players.size),
    /** Whose token went last. */
    val lastMoved: Seat? = null,
    val notice: Notice? = null,
) {
    @Transient
    val stillIn: Set<Seat> = contenders.stillIn

    val outcome: Outcome? get() =
        if (rules[Monopoly.shortGame] && contenders.out.isNotEmpty()) contenders.placed { worth(it) } else contenders.outcome

    /** Whoever has a debt to pay, else a bid to make, else the turn. */
    val mover get() = debts.firstOrNull()?.from ?: auction?.bidders?.first() ?: turn

    /** Who is to act now. */
    val actor get() = (desk as? Desk.Trading)?.takeIf { it.isOffered }?.with ?: mover

    /** Whether whoever is to act can only do what raises money. */
    val isOwing get() = debts.isNotEmpty()

    val isDouble get() = dice.distinct().size == 1

    /** How many houses a street has before its hotel. */
    val mostHouses get() = if (rules[Monopoly.shortGame]) 3 else 4

    /** How many times a seat can try to roll out of jail. */
    val mostTries get() = if (rules[Monopoly.shortGame]) 1 else 3

    val housesLeft get() = 32 - holdings.values.sumOf { if (it.houses < HOTEL) it.houses else 0 }
    val hotelsLeft get() = 12 - holdings.values.count { it.houses == HOTEL }

    fun player(seat: Seat) = players[seat.index]

    fun cash(seat: Seat) = player(seat).cash

    fun ownedBy(seat: Seat) = Property.entries.filter { holdings[it]?.owner == seat }

    fun houses(property: Property) = holdings[property]?.houses ?: 0

    /** How many times [property] has been built on. */
    fun builds(property: Property) = min(houses(property), mostHouses + 1)

    fun hasBuildings(group: DeedGroup) = group.properties.any { houses(it) > 0 }

    /** What can be traded: not a property while there are buildings on any of its color. */
    fun tradable(seat: Seat) = ownedBy(seat).filterNot { hasBuildings(it.group) }

    /** Whom [debt] is paid, and how much. */
    fun payment(debt: Debt) = "${debt.to?.named ?: if (rules[Monopoly.parkingPot]) "Free Parking" else "the bank"} ${debt.amount.dollars}"

    fun pardonsOf(seat: Seat) = pardons.filterValues { it == seat }.keys

    /** What all that [seat] has is worth, to see who is richest. */
    fun worth(seat: Seat) = cash(seat) + ownedBy(seat).sumOf { (if (isMortgaged(it)) it.mortgage else it.price) + builds(it) * it.group.house }

    /** The most that [seat] could come up with by itself. */
    fun raisable(seat: Seat) = cash(seat) + ownedBy(seat).sumOf { (if (isMortgaged(it)) 0 else it.mortgage) + builds(it) * it.group.house / 2 }

    fun isMortgaged(property: Property) = holdings[property]?.isMortgaged == true

    /** What landing on [property] costs, once it has an owner. */
    fun rent(property: Property): Int {
        val owner = holdings.getValue(property).owner
        val owned = property.group.properties.count { holdings[it]?.owner == owner }
        val ownsAll = owned == property.group.properties.size

        return when (property.group) {
            DeedGroup.RAILROAD -> 25 shl owned - 1
            DeedGroup.UTILITY -> dice.sum() * if (ownsAll) 10 else 4
            else -> property.rents[houses(property)] * if (ownsAll && houses(property) == 0) 2 else 1
        }
    }

    fun canBuild(property: Property): Boolean {
        val all = property.group.properties
        val houses = houses(property)

        return property.isStreet && !isOwing && cash(mover) >= property.group.house &&
            all.all { holdings[it]?.owner == mover && !isMortgaged(it) && houses(it) >= houses } &&
            (if (houses == mostHouses) hotelsLeft > 0 else houses < HOTEL && housesLeft > 0)
    }

    /** Whether any is to be sold there next. A hotel is, even where there are too few houses left to put in its place. */
    fun canSell(property: Property) = houses(property) > 0 && property.group.properties.all { houses(it) <= houses(property) }

    /** Whether the hotel on [property] can only be sold with every building of its color. */
    fun isStuck(property: Property) = houses(property) == HOTEL && housesLeft < mostHouses

    fun canMortgage(property: Property) = !isMortgaged(property) && !hasBuildings(property.group)

    fun canLift(property: Property) = isMortgaged(property) && !isOwing && cash(mover) >= costToLift(property)

    fun costToLift(property: Property) = property.mortgage + if (holdings[property]?.hasPaidInterest == true) 0 else property.interest
}

/** What the bank is paid to lift its mortgage, or by whoever is given it with one, rounded up. */
val Property.interest get() = (mortgage + 9) / 10
