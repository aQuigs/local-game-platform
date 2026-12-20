package com.sqftware.gamenight.games.life

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Measure
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** The Game of Life, as it was in 1991: drive from college or a first job to retirement, and end up the richest. */
object Life : Game<LifeState> {
    val callingOut = RuleOption.Switch("life.officer", "Police Officer calls out speeders", default = true)
    val takingTiles = RuleOption.Switch("life.tiles", "Take LIFE tiles from others", default = true)

    /** How many tiles are at Millionaire Estates. */
    private const val PRIZE = 4

    override val name = "Life"
    override val wire = 55
    override val players = 2..6
    override val options = listOf(callingOut, takingTiles)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(90)
    override val hasHands = false
    override val isPassedAround = true

    override fun howToPlay(rules: Rules) = paragraphs(
        "Drive from your first job to retirement, and have the most money at the end. Everyone starts with $10,000.",
        "Start a career at once, with a career and a salary drawn at random. Or go to college first: it costs $40,000 in loans, but you then pick from three of each, and some careers take a degree.",
        "On your turn, spin the wheel, drive that far and do what the space says. Collect your salary whenever you land on a green Pay Day or pass it. You can skip what a blue space offers. Everyone stops at a red one, and then spins again.",
        "Many spaces have the sign of a career. Land on one, and you pay whoever has that career, or the bank if nobody does.",
        if (rules[callingOut]) "Spinning a 10 is speeding. The Police Officer collects $5,000 for it, but only by calling it out before the next spin." else "Spinning a 10 is speeding, and costs you $5,000 if there is a Police Officer.",
        "Before you spin, you can buy insurance, which covers what happens to your car or home, or a stock for $50,000. That pays you $10,000 whenever anyone spins its number.",
        "If you run short, the bank lends you $20,000 at a time. Each loan costs $25,000 to pay off, at the latest when you retire.",
        "Spaces marked LIFE earn you a LIFE tile, worth $50,000 to $250,000. Nobody knows how much until the end. ${if (rules[takingTiles]) "Once they run out, you take one from another player." else "Once they run out, you get nothing."}",
        "Retire to Countryside Acres for one more tile${if (rules[takingTiles]) ", where nobody can take yours" else ""}. Or go to Millionaire Estates, where the one with the most cash wins four. When everyone has retired, whoever has the most in cash and tiles wins.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): LifeState {
        val random = Random(seed)
        val tiles = Tile.entries.shuffled(random)

        return LifeState(rules, List(players) { Player() }, tiles.drop(PRIZE), tiles.take(PRIZE), turn = seats(players).random(random), todo = opening, seed = random.nextLong())
    }

    override fun choices(state: LifeState, seat: Seat): List<Choice<LifeState>> = state.choices(seat)

    /** The spin that starts the next turn of a seat on the road. */
    override fun premoves(state: LifeState, seat: Seat): List<Premove> =
        if (seat == state.turn || state.isRetired(seat) || state.player(seat).spot == null) emptyList() else listOf(Premove(Say.spin))

    override fun onward(state: LifeState): LifeState? = state.step()

    /** A card or a space takes a while to read, and the wheel to come to rest, but a car goes quickly from one space to the next. */
    override fun pause(state: LifeState) = when (state.task) {
        Task.Spun -> 1800.milliseconds
        is Task.Drive -> 300.milliseconds
        Task.Land, is Task.ShowJob -> 2.seconds
        is Task.Reveal -> 3.seconds
        else -> 1.seconds
    }

    override fun waitingOn(state: LifeState, able: Set<Seat>) = if (onward(state) == null) able intersect setOf(state.turn) else setOf(state.turn)

    override fun view(state: LifeState, seat: Seat): TableView = state.seenBy(seat)

    override fun outcome(state: LifeState): Outcome? = state.outcome

    override val stats: Stats<LifeState> = Stats(
        atTheEnd("LIFE tiles") { seat -> player(seat).tiles.size },
        atTheEnd("Children") { seat -> player(seat).children },
        sum("Loans taken") { seat -> (after.player(seat).loans - before.player(seat).loans).coerceAtLeast(0) },
        count("Stock payouts") { seat -> before.task == Task.Spun && before.player(seat).stocks.any { it.number == before.spun } },
        count("Turns lost") { seat -> starts { it.player(seat).losesTurn } },
        rounds = Rounds("turn", label = "Cash after each turn", measure = Measure.DOLLARS, points = { state -> state.seats.associate { setOf(it) to state.player(it).cash } }) { starts { it.task != null } },
    )
}
