package com.sqftware.gamenight.games.monopoly

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Measure
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Property
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

/** Monopoly: buy property, charge the others rent for landing on it, and be the last who isn't bankrupt. */
object Monopoly : Game<MonopolyState> {
    val auctions = RuleOption.Switch("monopoly.auctions", "Auctions", default = true)
    val parkingPot = RuleOption.Switch("monopoly.pot", "Free Parking pays out", default = false)
    val shortGame = RuleOption.Switch("monopoly.short", "Short game", default = false)

    override val name = "Monopoly"
    override val wire = 58
    override val players = 2..8
    override val options = listOf(auctions, parkingPot, shortGame)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(250)
    override val hasHands = false
    // Who builds or trades sees a chooser in place of the board, which a watcher would see them close by the board catching up
    override val isWatched = false
    override val isPassedAround = true

    override fun howToPlay(rules: Rules) = paragraphs(
        if (rules[shortGame]) "Buy property and charge rent for it. Everyone starts with $1,500 and two properties. When the first player goes bankrupt, whoever is richest wins." else "Buy property, charge rent for it, and drive everyone else bankrupt. Everyone starts with $1,500, and the last one left wins.",
        "On your turn, roll the dice and move. You collect $200 when you land on GO or pass it. After doubles you go again, but three in a row send you to jail.",
        "Land on a property nobody owns, and you can buy it. ${if (rules[auctions]) "If you don't, it goes to whoever bids the most for it, which can still be you." else "If you don't, it stays with the bank."} Land on someone else's, and you pay them rent.",
        "Own every property of a color, which usually takes a trade, and its rent doubles. You can then tap your deeds to build houses there, as evenly as you can: ${if (rules[shortGame]) "three" else "four"} on each, then a hotel. The bank has 32 houses and 12 hotels, and buys them back at half price.",
        "If you need money, mortgage a property that has no buildings on its color. Nobody pays rent for it until you pay that back, with 10% on top. You can trade properties too, and pay 10% for a mortgaged one you're given, but not again if you pay it off by the end of your turn.",
        "To get out of jail, roll doubles, use a card or pay $50. After ${if (rules[shortGame]) "one try" else "three tries"} you have to pay.",
        if (rules[parkingPot]) "Taxes, fines and fees go in a pot, and whoever lands on Free Parking collects it." else "Nothing happens on Free Parking.",
        "If you can't pay what you owe, you're out, and all you have goes to whoever you owe.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): MonopolyState {
        val random = Random(seed)
        val deeds = if (rules[shortGame]) Property.entries.shuffled(random).take(2 * players) else emptyList()

        return MonopolyState(
            rules,
            List(players) { Player() },
            DrawPile.entries.associateWith { it.cards.shuffled(random) },
            turn = seats(players).random(random),
            seed = random.nextLong(),
            holdings = deeds.withIndex().associate { (index, property) -> property to Holding(Seat(index % players)) },
        )
    }

    override fun choices(state: MonopolyState, seat: Seat): List<Choice<MonopolyState>> = if (seat == state.actor) state.choices() else state.withdrawing(seat)

    /** The roll that starts its next turn, but not out of jail, where paying or a card could get it out instead. */
    override fun premoves(state: MonopolyState, seat: Seat): List<Premove> =
        if (seat == state.turn || seat == state.actor || seat !in state.stillIn || state.player(seat).jailed != null) emptyList() else listOf(Premove(Move.Roll(Piles.dice)))

    override fun onward(state: MonopolyState): MonopolyState? = state.step()

    /** A card takes a while to read. */
    override fun pause(state: MonopolyState) = if (state.phase is Phase.Drawn) 4.seconds else 1.seconds

    override fun waitingOn(state: MonopolyState, able: Set<Seat>) = if (onward(state) == null) able intersect setOf(state.actor) else setOf(state.turn)

    override fun view(state: MonopolyState, seat: Seat): TableView = state.seenBy(seat)

    override fun outcome(state: MonopolyState): Outcome? = state.outcome

    override val stats: Stats<MonopolyState> = Stats(
        sum("Rent collected", Measure.DOLLARS) { seat -> rent?.takeIf { it.to == seat }?.amount },
        most("Highest rent", Measure.DOLLARS) { seat -> rent?.takeIf { it.to == seat }?.amount },
        sum("Rent paid", Measure.DOLLARS) { seat -> rent?.takeIf { it.from == seat }?.amount },
        count("Times in jail") { seat -> starts { it.player(seat).jailed != null } },
        count("Buildings put up") { seat -> this.seat == seat && Property.entries.sumOf { after.builds(it) - before.builds(it) } > 0 },
        count("Trades made") { seat -> move == Say.accept && (this.seat == seat || before.mover == seat) },
        rounds = Rounds("turn", label = "Worth after each turn", measure = Measure.DOLLARS, points = { state -> state.contenders.seats.associate { setOf(it) to state.worth(it) } }) {
            after.turn != before.turn || starts { it.outcome != null }
        },
    )

    /** What has just been paid of a rent: all of it, as its property is landed on or once the money has been raised, or nothing. */
    private val Change<MonopolyState>.rent: Debt?
        get() {
            val owed = before.debts.firstOrNull()?.takeIf { it.on != null && it !in after.debts && move != Say.bankrupt }
            val landedOn = (Board.spaces[before.player(before.turn).spot] as? Space.Lot)?.property?.takeIf { before.phase is Phase.Moved }
            val owner = owed?.to ?: before.holdings[landedOn]?.owner?.takeIf { it != before.turn } ?: return null

            return Debt(before.turn, owner, after.cash(owner) - before.cash(owner)).takeIf { it.amount > 0 }
        }
}
