package com.sqftware.gamenight.games.craps

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.DieShape
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stakes
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Takings
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.Total
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.betting
import com.sqftware.gamenight.table.buyIn
import com.sqftware.gamenight.table.cashOut
import com.sqftware.gamenight.table.chips
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.gained
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.rack
import com.sqftware.gamenight.table.rackAt
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.staked
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.thenPlayed
import kotlin.random.Random

data class CrapsState(
    /** Feeds each throw and moves on with every use, so a replay throws the same. */
    val seed: Long,
    val rules: Rules,
    val stakes: Stakes<Bet>,
    val shooter: Seat,
    val dice: Throw,
    val said: Notice,
    /** The number to make before a seven, or null on a come-out. */
    val point: Int? = null,
    /** Each number that came up since the last seven. */
    val since: Set<Int> = emptySet(),
    /** Those who let the shooter go on without a bet of theirs, until the dice pass. */
    val idle: Set<Seat> = emptySet(),
    /** What each seat won by the last throw, or lost if less than nothing. */
    val won: Map<Seat, Int> = emptyMap(),
    /** How often the dice have been thrown in this game, and since they last passed. */
    val throws: Int = 0,
    val throwsInTurn: Int = 0,
    /** Whether the dice were thrown and are yet to come to anything. */
    val isRolling: Boolean = false,
    val isOver: Boolean = false,
)

/** Craps: one seat throws the dice, and every seat bets on them against the house. The chips are play money, and whoever has the most once all have cashed out wins. */
object Craps : Game<CrapsState> {
    internal val chipsOption = RuleOption.Pick("craps.chips", "Chips to start with", choices = listOf(200, 500, 1000), default = 200)

    /** In times the bet they go with. */
    internal val oddsOption = RuleOption.Pick("craps.odds", "Highest odds", choices = listOf(2, BY_POINT, 10), default = BY_POINT, words = mapOf(2 to "2x", BY_POINT to "3-4-5x", 10 to "10x"))

    internal val hornOption = RuleOption.Switch("craps.horn", "Horn, World, and C and E bets", default = true)
    internal val allOption = RuleOption.Switch("craps.all", "All Small, All Tall and Make 'Em All", default = false)
    internal val bigOption = RuleOption.Switch("craps.big", "Big 6 and Big 8", default = false)
    internal val fieldOption = RuleOption.Switch("craps.field", "The Field pays triple on 12", default = false)

    override val name = "Craps"
    override val players = 1..8
    override val options = listOf(chipsOption, oddsOption, hornOption, allOption, bigOption, fieldOption)
    override val category = GameCategory.GAMBLING
    override val hasHands = false
    override val takesTurns = false
    // The first with print that not every house has
    override val wire = 90

    /** Three times on 4 and 10, four on 5 and 9, and five on 6 and 8, which all win as much. */
    private const val BY_POINT = 345

    internal val noBet = Move.Say("No bet")
    internal val roll = Move.Roll(Felt.dice)

    override fun howToPlay(rules: Rules): List<String> = listOfNotNull(
        "Have the most chips at the end. Everyone starts with ${rules[chipsOption]} and bets against the house, not each other, so you can also play alone.",
        "There is no last roll. Once no bet of yours is on the table, you can cash out with what you have, and buy back in while others still play. The game ends when everyone has cashed out.",
        "Tap a chip, then tap where to bet it. It stays picked, so tap again to bet more. To take a bet back, tap your chip to put it down, then tap the bet.",
        "The puck is OFF: this is a come-out roll. The shooter bets on the Pass Line or Don't Pass, and throws. On a 7 or 11 the Pass Line wins. On a 2, 3 or 12 it loses. Any other number is the point, and the puck goes ON it.",
        "Then the shooter throws until the point comes up again, and the Pass Line wins, or a 7 does, and it loses. That is a seven-out, and the dice pass to the next player.",
        "Don't Pass is the other way around, but a 12 on the come-out roll wins nothing. Come and Don't Come are the same two bets, made while the puck is ON: the next roll is their come-out, and they move to a point of their own.",
        "Once a bet has a point, tap it again to put odds on it, which pay what they are truly worth. " +
            "With the shooter, their limit is ${rules[oddsOption].let { if (it == BY_POINT) "3 times your bet on 4 and 10, 4 times on 5 and 9, and 5 times on 6 and 8" else "$it times your bet" }}. Against, it is what wins as much as that. A Come bet is on its number by then. A Pass Line or Come bet with a point has to stay, but its odds can come back.",
        "Tap a number to place a bet on it. It wins each time that number comes up before a 7, but not on a come-out roll. Bets of 5 on 4, 5, 9 and 10 and of 6 on 6 and 8 pay in full, as winnings are rounded down.",
        "The Field wins or loses on the next roll: 3, 4, 9, 10 and 11 pay 1:1, 2 pays 2:1 and 12 pays ${Bet.field(rules[fieldOption]).pays[12]}. Any Craps is on 2, 3 or 12 coming next, and the bets in the box are on the dice they show coming next, but for the white pairs. Those, the hardways, win if their number comes up as a pair before it does any other way or a 7 does.",
        ("The Horn splits your bet between 2, 3, 11 and 12 on the next roll, the World between those and a 7, and C and E between any craps and 11. Each pays what one part wins less what the others lose, so on a 7 the World only keeps your bet. " +
            "To be paid in full, bet 4 at a time on the Horn, 5 on the World and 2 on C and E.").takeIf { rules[hornOption] },
        "All Small wins if 2, 3, 4, 5 and 6 all come up before a 7, All Tall if 8, 9, 10, 11 and 12 do, and Make 'Em All if all ten do. Bet on them before the first roll of the game, or the first after a 7. Then they have to stay.".takeIf { rules[allOption] },
        "Big 6 and Big 8 win when their number comes up before a 7, on a come-out roll too. They pay less than a bet placed on the same number.".takeIf { rules[bigOption] },
        "A bet that wins stays where it is, for you to take back or leave, and only what it won goes to your chips. So the Pass Line stays for the next come-out roll. Odds, and Come bets that moved to a number, come back with what they won.",
    )

    override fun worths(rules: Rules): List<Worth> {
        fun byPoint(name: String, pays: (Int) -> Pays) = POINTS.take(POINTS.size / 2).map { "$name $it or ${2 * SEVEN - it}" to "${pays(it)}" }

        val worths = listOf("Pass Line, Come, and the Don'ts" to "1:1") +
            byPoint("Odds on", ::trueOdds) +
            byPoint("Odds against") { trueOdds(it).against } +
            byPoint("Place") { Bet.Place(it).pays } +
            listOf("Field" to "1:1") +
            (if (rules[fieldOption]) listOf("Field on 2" to "2:1", "Field on 12" to "3:1") else listOf("Field on 2 or 12" to "2:1")) +
            listOf(
                "Hard 4 or 10" to "${Bet.Hard(4).pays}",
                "Hard 6 or 8" to "${Bet.Hard(6).pays}",
                "Any Craps" to "7:1",
                "Any Seven" to "4:1",
                "3 or 11" to "15:1",
                "2 or 12" to "30:1",
            ) +
            (if (rules[hornOption]) splits else emptyList()) +
            (if (rules[allOption]) listOf("All Small or All Tall" to "${Bet.small.pays}", "Make 'Em All" to "${Bet.all.pays}") else emptyList()) +
            (if (rules[bigOption]) listOf("Big 6 or Big 8" to "1:1") else emptyList())

        return worths.map { (name, worth) -> Worth(name, worth, PieceKind.CASINO_CHIP, pieces = emptyList()) }
    }

    private val splits = listOf(
        "Horn on 2 or 12" to "${Bet.horn.pays[12]}",
        "Horn on 3 or 11" to "${Bet.horn.pays[11]}",
        "World on 2 or 12" to "${Bet.world.pays[12]}",
        "World on 3 or 11" to "${Bet.world.pays[11]}",
        "C and E on 2, 3 or 12" to "${Bet.crapsEleven.pays[12]}",
        "C and E on 11" to "${Bet.crapsEleven.pays[11]}",
    )

    override fun start(players: Int, rules: Rules, seed: Long): CrapsState {
        val random = Random(seed)
        val everyone = seats(players)
        val shooter = everyone.random(random)

        return CrapsState(random.nextLong(), rules, Stakes(everyone.associateWith { rules[chipsOption] }), shooter, Throw(3, 4), Notice("shoots first", shooter))
    }

    override fun choices(state: CrapsState, seat: Seat): List<Choice<CrapsState>> = with(state) {
        if (seat in stakes.left) return listOf(buyIn.then { copy(stakes = stakes.back(seat)) })

        val spots = Felt.spots(rules)
        val open = spots.mapNotNull { spot -> spot.bets.firstOrNull { room(seat, it) > 0 }?.let { spot.pile to it } }.toMap()
        val bets = betting(stakes.chips.getValue(seat), open.keys.toList())?.thenPlayed { made -> putting(seat, open.getValue(made.to), made.staked) }
        val back = spots.mapNotNull { spot -> spot.shows.firstOrNull { stakes.on(seat, it) > 0 && mayTakeBack(it) }?.let { bet -> Move.Take(spot.pile, rack).then { takingBack(seat, bet) } } }

        listOfNotNull(
            bets,
            cashOut.then { copy(stakes = stakes.leaving(seat), said = Notice("cashes out", seat)).run { if (seat == shooter) passed() else this } }.takeIf { stakes.mayLeave(seat) },
            noBet.then { copy(idle = idle + seat) }.takeIf { seat in awaited && seat != shooter },
            roll.then { rolled() }.takeIf { seat == shooter && awaited.isEmpty() },
        ) + back
    }

    override fun waitingOn(state: CrapsState, able: Set<Seat>) = if (state.isRolling) setOf(state.shooter) else state.awaited.ifEmpty { setOf(state.shooter) } intersect able

    /** What a throw comes to, which nobody is to be told before the dice are still. */
    override fun onward(state: CrapsState): CrapsState? = if (state.isRolling) state.settled() else null

    override fun outcome(state: CrapsState): Outcome? = if (state.isOver) state.worths.outcome() else null

    override fun takings(state: CrapsState) = Takings(state.stakes.run { chips.keys.sortedBy { it.index }.map(::worth) }, startedWith = state.rules[chipsOption])

    override val stats: Stats<CrapsState> = Stats(
        count("Points made") { seat -> seat == settledFor && before.point == after.dice.total },
        most("Most throws in a turn") { seat -> if (seat == settledFor) before.throwsInTurn else null },
        mostScored("Biggest win on a throw") { it.worths },
        most("Biggest loss on a throw") { seat -> (-gained(seat) { it.worths }).takeIf { it > 0 } },
        rounds = Rounds("shooter", label = "Chips after each shooter", points = { it.worths }) { before.throwsInTurn > 0 && after.throwsInTurn == 0 },
        totals = listOf(Total("throw") { added { it.throws } }),
    )

    private val CrapsState.worths: Scores get() = stakes.chips.keys.associate { setOf(it) to stakes.worth(it) }

    /** Who threw what this settles, if it settles a throw. */
    private val Change<CrapsState>.settledFor: Seat? get() = before.shooter.takeIf { before.isRolling }

    override fun view(state: CrapsState, seat: Seat): TableView = with(state) {
        val (own, others) = stakes.on(seat) to stakes.besides(seat)
        val places = Felt.spots(rules).map { spot ->
            fun of(bets: Map<Bet, Int>) = chips(spot.shows.sumOf { bets[it] ?: 0 })

            PileView(spot.pile, spot.label, PileLayout.STACK, emptyList(), Felt.cellOf(spot, point), chips = of(own), kind = PieceKind.CASINO_CHIP, theirs = of(others))
        }
        val thrown = listOf(dice.first, dice.second).map { OddDie(DieShape.LARGE, Dye.RED, "$it") }
        val puck = if (point == null) Token(TokenSheet.PUCK.picture(1), "OFF") else Token(TokenSheet.PUCK.picture(0), "ON")

        TableView(
            places + listOf(
                PileView(Felt.puck, "Puck", PileLayout.STACK, listOf(puck), Felt.puckCell(point), kind = PieceKind.TOKEN),
                PileView(Felt.dice, "Dice", PileLayout.SPREAD, thrown, Felt.diceCell, kind = PieceKind.DIE, rolls = thrown.map { throws }),
                rackAt(Felt.rackCell),
            ),
            outcome(state)?.lastWord(with = "${stakes.chips.getValue(seat)} chips") ?: said,
            facts(),
            board = PrintedBoard.CRAPS,
            ask = when {
                seat !in awaited -> ""
                stakes.chips.getValue(seat) == 0 -> "Take a bet back to bet on the Pass Line or Don't Pass"
                seat == shooter -> "Bet on the Pass Line or Don't Pass, then roll"
                else -> "Place your bets"
            },
        )
    }

    private fun CrapsState.facts(): List<Fact> = buildList {
        add(if (point == null) Fact("Come-out roll") else Fact("Point", "$point"))
        if (rules[allOption] && since.isNotEmpty()) add(Fact("Rolled", since.sorted().joinToString(" ")))

        for (seat in stakes.chips.keys) {
            val whose = setOf(seat)
            val up = stakes.on(seat).values.sum()
            val gain = won[seat] ?: 0

            add(Fact("Chips", "${stakes.chips.getValue(seat)}", whose))
            if (up > 0) add(Fact("Bet", "$up", whose))
            if (gain != 0) add(if (gain > 0) Fact("Won", "$gain", whose) else Fact("Lost", "${-gain}", whose))
            if (seat == shooter && !isOver) add(Fact("Shooter", seats = whose))
            if (seat in stakes.left) add(Fact("Cashed out", seats = whose))
        }
    }

    private fun CrapsState.hasLine(seat: Seat) = listOf(Bet.pass, Bet.dontPass).any { stakes.on(seat, it) > 0 }

    /** Those who are yet to bet before the dice are thrown on a come-out. */
    private val CrapsState.awaited: Set<Seat> get() = if (point != null || isRolling || isOver) emptySet() else (stakes.chips.keys - stakes.left).filterTo(mutableSetOf()) { seat ->
        if (seat == shooter) !hasLine(seat) else seat !in idle && stakes.on(seat).isEmpty() && stakes.chips.getValue(seat) > 0
    }

    /** How much more [seat] may put on [bet], besides what it can afford. */
    private fun CrapsState.room(seat: Seat, bet: Bet): Int = when (bet) {
        is Bet.Line -> if (point == null) Int.MAX_VALUE else 0
        is Bet.Come -> if (point == null) 0 else Int.MAX_VALUE
        is Bet.Odds -> (bet.number ?: point)?.let { highestOdds(stakes.on(seat, bet.flat), it, bet.isDont) - stakes.on(seat, bet) } ?: 0
        is Bet.ComeOn -> 0
        is Bet.Every -> if (since.isEmpty()) Int.MAX_VALUE else 0
        else -> Int.MAX_VALUE
    }

    /** Against the shooter, as much as wins what the most with the shooter comes to. */
    private fun CrapsState.highestOdds(flat: Int, point: Int, isDont: Boolean): Int {
        // Three, four or five times, for each to win six times the bet
        val times = rules[oddsOption].let { if (it == BY_POINT) trueOdds(point).against.on(6) else it }

        return (flat * times).let { if (isDont) trueOdds(point).on(it) else it }
    }

    private fun CrapsState.putting(seat: Seat, bet: Bet, amount: Int) = copy(stakes = stakes.put(seat, bet, minOf(amount, room(seat, bet))), idle = idle - seat)

    /** A bet with the shooter that has a point is there to stay, as is one on numbers of which some may have come up. */
    private fun CrapsState.mayTakeBack(bet: Bet): Boolean = when (bet) {
        Bet.pass -> point == null
        is Bet.ComeOn -> bet.isDont
        is Bet.Every -> since.isEmpty()
        else -> true
    }

    /** Odds are nothing without the bet they go with. */
    private fun CrapsState.takingBack(seat: Seat, bet: Bet) = copy(stakes = stakes.takeBack(seat, bet).run { if (bet == Bet.dontPass) takeBack(seat, Bet.Odds(isDont = true)) else this })

    private fun CrapsState.rolled(): CrapsState {
        val random = Random(seed)

        return copy(
            seed = random.nextLong(),
            dice = Throw(Die.faces.random(random), Die.faces.random(random)),
            throws = throws + 1,
            throwsInTurn = throwsInTurn + 1,
            isRolling = true,
            won = emptyMap(),
            said = Notice("is rolling", shooter),
        )
    }

    private fun CrapsState.settled(): CrapsState {
        val all = if (dice.total == SEVEN) emptySet() else since + dice.total
        val after = stakes.settle { _, bet, amount -> bet.settled(amount, bet.after(dice, point, all)) }
        val isSevenOut = point != null && dice.total == SEVEN
        val next = if (point == null) dice.total.takeIf { it in POINTS } else point.takeIf { it != dice.total && !isSevenOut }
        val paid = copy(stakes = after, point = next, since = all, isRolling = false, won = stakes.chips.keys.associateWith { after.worth(it) - stakes.worth(it) }, said = dice.called(point))

        return if (isSevenOut || next == null && !paid.canShoot(shooter)) paid.passed() else paid
    }

    /** With a line bet, or something to make one with, be it only another bet to take back. */
    private fun CrapsState.canShoot(seat: Seat) = stakes.chips.getValue(seat) > 0 || stakes.on(seat).keys.any { mayTakeBack(it) }

    /** The dice go to the next seat with something to bet. Once there is none, every bet that is still up goes back. */
    private fun CrapsState.passed(): CrapsState {
        val next = (stakes.chips.keys - stakes.left).inTurnAfter(shooter).firstOrNull { canShoot(it) }
        val passed = copy(idle = emptySet(), throwsInTurn = 0)

        return if (next == null) passed.copy(stakes = stakes.allBack(), isOver = true) else passed.copy(shooter = next, said = said.copy(text = "${said.text}. ${next.named} shoots next").takeIf { next != shooter } ?: said)
    }
}
