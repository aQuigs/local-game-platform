package com.sqftware.gamenight.games.life

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Rider
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import kotlinx.serialization.Serializable

/** What is left to do in a turn, one after another. */
@Serializable
sealed interface Task {
    /** One that waits for its player. The others happen by themselves. */
    @Serializable
    sealed interface Asked : Task

    /** For the driver, and then for whoever marries them. */
    @Serializable
    data object PickPeg : Asked

    @Serializable
    data object PickPath : Asked

    /** Before one that is the [first] of a turn, there are things that may be seen to. */
    @Serializable
    data class Spin(val first: Boolean = false) : Asked

    @Serializable
    data object Shop : Asked

    /** For a [ware] that the mover can't pay for, before the task at which they picked it. */
    @Serializable
    data class Borrow(val ware: Ware) : Asked

    @Serializable
    data object SpinPension : Asked

    /** Which way to go on, where the road forks, with so many spaces [left]. */
    @Serializable
    data class Turn(val left: Int) : Asked

    @Serializable
    data object Enroll : Asked

    @Serializable
    data object TradeSalary : Asked

    @Serializable
    data class PickJob(val drawn: List<Job>, val mayKeep: Boolean) : Asked

    @Serializable
    data object InsureHome : Asked

    @Serializable
    data object PickStock : Asked

    @Serializable
    data object ReturnStock : Asked

    /** From somebody else. */
    @Serializable
    data object TakeTile : Asked

    @Serializable
    data object PickEstate : Asked

    /** The wheel comes to rest. */
    @Serializable
    data object Spun : Task

    /** So many more spaces. */
    @Serializable
    data class Drive(val left: Int) : Task

    @Serializable
    data object Land : Task

    /** Draws [count] cards of a [deck]. A single one is its player's at once, and of several they pick one, or keep their own if they [mayKeep]. */
    @Serializable
    data class DrawJob(val deck: Deck, val count: Int = 1, val mayKeep: Boolean = false) : Task

    /** The card that was drawn, for all to see. */
    @Serializable
    data class ShowJob(val job: Job) : Task

    @Serializable
    data object DrawHome : Task

    @Serializable
    data object DrawTile : Task

    @Serializable
    data object DrawPension : Task

    /** To whoever is the richest at Millionaire Estates. */
    @Serializable
    data object Award : Task

    /** Everyone's tiles, from [seat]'s on. */
    @Serializable
    data class Reveal(val seat: Seat) : Task
}

/** A first turn. */
internal val opening: List<Task> = listOf(Task.PickPeg, Task.PickPath)

enum class Estate(val title: String) {
    COUNTRYSIDE("Countryside Acres"),
    MILLIONAIRE("Millionaire Estates"),
}

/** [spot] is null until its car is on the board, and once it is at an [estate]. [riders] are the driver, then whoever they married, then their children. */
@Serializable
data class Player(
    val cash: Int = 10_000,
    val loans: Int = 0,
    val spot: Int? = null,
    val estate: Estate? = null,
    val riders: List<Rider> = emptyList(),
    val hasDegree: Boolean = false,
    val career: Career? = null,
    val salary: Salary? = null,
    val home: Home? = null,
    val policies: Set<Policy> = emptySet(),
    val stocks: Set<Stock> = emptySet(),
    val tiles: List<Tile> = emptyList(),
    val losesTurn: Boolean = false,
) {
    val children: Int get() = (riders.size - 2).coerceAtLeast(0)

    /** How far from retiring. */
    val left: Int get() = if (estate != null) 0 else spot?.let(Road::left) ?: Int.MAX_VALUE
}

@Serializable
data class LifeState(
    val rules: Rules,
    val players: List<Player>,
    /** Face down, from the top. */
    val tiles: List<Tile>,
    /** Those at Millionaire Estates. */
    val prize: List<Tile>,
    /** Feeds each spin and draw, and moves on with every use. */
    val seed: Long,
    val turn: Seat,
    val todo: List<Task>,
    val spun: Int = 1,
    val spins: Int = 0,
    /** Who has just spun a 10, until they are caught or someone else spins. */
    val speeder: Seat? = null,
    /** Whose tiles have been turned over. */
    val revealed: Set<Seat> = emptySet(),
    /** Whose car went last. */
    val lastMoved: Seat? = null,
    val notice: Notice? = null,
) {
    val seats: List<Seat> get() = seats(players.size)

    val task: Task? get() = todo.firstOrNull()

    val mover: Player get() = player(turn)

    val outcome: Outcome? get() = if (revealed.size < players.size) null else placedByHighest(players.size, score = ::worth)

    fun player(seat: Seat) = players[seat.index]

    fun isRetired(seat: Seat) = player(seat).estate != null

    /** Once it retires, the cards a seat lives by are out of play. */
    fun holder(career: Career): Seat? = seats.firstOrNull { player(it).career == career && !isRetired(it) }

    /** Who can call out the [speeder]. */
    val officer: Seat? get() = holder(Career.POLICE_OFFICER).takeIf { speeder != null && it != speeder }

    fun worth(seat: Seat) = player(seat).run { cash + tiles.sumOf { it.worth } }

    /** What the mover could draw from [deck]: none that anyone has, nor a career that takes a degree they have not. */
    fun jobsLeft(deck: Deck): List<Job> = when (deck) {
        Deck.CAREER -> Career.entries.filter { job -> (mover.hasDegree || !job.needsDegree) && players.none { it.career == job } }
        else -> Salary.entries.filter { job -> players.none { it.salary == job } }
    }

    val homesLeft: List<Home> get() = Home.entries.filter { home -> players.none { it.home == home } }

    val stocksLeft: List<Stock> get() = Stock.entries - players.flatMap { it.stocks }.toSet()

    /** Whom the mover could trade salaries with. */
    val traders: List<Seat> get() = seats.filter { it != turn && player(it).salary != null && !isRetired(it) }

    /** Whom the mover could take a LIFE tile from. */
    val givers: List<Seat> get() = seats.filter { it != turn && player(it).run { tiles.isNotEmpty() && estate != Estate.COUNTRYSIDE } }

    val isLeading: Boolean get() = players.all { it.left >= mover.left }

    val uninsured: List<Policy> get() = listOfNotNull(Policy.CAR, Policy.HOME.takeIf { mover.home != null }) - mover.policies

    fun cost(ware: Ware): Int = when (ware) {
        is Stock -> STOCK
        Policy.CAR -> 10_000
        Policy.HOME -> checkNotNull(mover.home).insurance
    }

    /** Whether a car that stopped on [spot] would have to go on to the next space. Where every car stops there is room for all. */
    fun isTaken(spot: Int) = Road.spaces[spot].effect !is Effect.Stop && seats.any { it != turn && player(it).spot == spot }
}
