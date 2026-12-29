package com.sqftware.gamenight.games.craps

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.DieShape
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.GamblingGame
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Limits
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.MidGame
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
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stakes
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.buyIn
import com.sqftware.gamenight.table.cashOut
import com.sqftware.gamenight.table.clearBets
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.gained
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.rack
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.thenPlayed
import kotlin.random.Random
import kotlinx.serialization.Serializable

@Serializable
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
    /** How often the dice have been thrown in this game, and since they last passed. */
    val throws: Int = 0,
    val throwsInTurn: Int = 0,
    /** Whether the dice were thrown and are yet to come to anything. */
    val isRolling: Boolean = false,
    val isOver: Boolean = false,
)

/** As they lie on the table. */
internal val Throw.dice get() = listOf(first, second).map { OddDie(DieShape.LARGE, Dye.RED, "$it") }

/** Craps: one seat throws the dice, and every seat bets on them against the house. The chips are play money, and whoever has the most once all have cashed out wins. */
object Craps : GamblingGame<CrapsState> {
    internal val limits = Limits("craps")

    /** In times the bet they go with. */
    internal val oddsOption = RuleOption.Pick("craps.odds", "Highest odds", choices = listOf(2, BY_POINT, 10), default = BY_POINT, words = mapOf(2 to "2x", BY_POINT to "3-4-5x", 10 to "10x"))

    internal val hornOption = RuleOption.Switch("craps.horn", "Horn, World, and C and E bets", default = true)
    internal val allOption = RuleOption.Switch("craps.all", "All Small, All Tall and Make 'Em All", default = false)
    internal val bigOption = RuleOption.Switch("craps.big", "Big 6 and Big 8", default = false)
    internal val fieldOption = RuleOption.Switch("craps.field", "The Field pays triple on 12", default = false)

    override val name = "Craps"
    override val overview = "The loud table in the casino. Someone rolls two dice again and again, and everyone bets on what comes up before a 7 does."
    override val traits = Traits(Length.SHORT, Difficulty.MODERATE)
    override val serializer = CrapsState.serializer()
    override val players = 1..MOST_SEATED
    override val usualMost = 8
    override val options = limits.options + listOf(oddsOption, hornOption, allOption, bigOption, fieldOption)
    override val category = GameCategory.GAMBLING
    override val inPlay get() = recorded
    override val glimpse = MidGame(13, deal = 1, seats = 1)
    override val hasHands = false
    override val takesTurns = false
    // The first to mark the numbers that came up
    override val wire = 214

    /** Three times on 4 and 10, four on 5 and 9, and five on 6 and 8, which all win as much. */
    internal const val BY_POINT = 345

    internal val noBet = Move.Say("No bet")
    internal val roll = Move.Roll(Felt.dice)

    override fun howToPlay(rules: Rules) = lessons(rules)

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

        return CrapsState(random.nextLong(), rules, limits.stakes(players, rules), shooter, Throw(3, 4), Notice("shoots first", shooter))
    }

    override fun choices(state: CrapsState, seat: Seat): List<Choice<CrapsState>> = with(state) {
        if (seat in stakes.left) return listOf(buyIn.then { copy(stakes = stakes.back(seat)) })

        val spots = Felt.spots(rules)
        val open = spots.mapNotNull { spot -> spot.bets.firstOrNull { room(seat, it) > 0 }?.let { spot.pile to it } }.toMap()
        val bets = stakes.betting(seat, open.keys.toList())?.thenPlayed { made -> putting(seat, open.getValue(made.to), stakes.staked(made)) }
        val back = spots.mapNotNull { spot -> spot.shows.firstOrNull { stakes.on(seat, it) > 0 && mayTakeBack(it) }?.let { bet -> Move.Take(spot.pile, rack).then { takingBack(seat, bet) } } }
        val backable = backable(seat)

        listOfNotNull(
            bets,
            cashOut.then { copy(stakes = stakes.leaving(seat), said = Notice("cashes out", seat)).run { if (seat == shooter) passed() else this } }.takeIf { stakes.mayLeave(seat) },
            clearBets.then { backable.fold(this) { state, bet -> state.takingBack(seat, bet) } }.takeIf { backable.isNotEmpty() },
            noBet.then { copy(idle = idle + seat) }.takeIf { seat in awaited && seat != shooter },
            roll.then { rolled() }.takeIf { seat == shooter && awaited.isEmpty() },
        ) + back
    }

    override fun waitingOn(state: CrapsState, able: Set<Seat>) = if (state.isRolling) setOf(state.shooter) else state.awaited.ifEmpty { setOf(state.shooter) } intersect able

    /** What a throw comes to, which nobody is to be told before the dice are still. */
    override fun onward(state: CrapsState): CrapsState? = if (state.isRolling) state.settled() else null

    override fun outcome(state: CrapsState): Outcome? = if (state.isOver) state.stakes.scores.outcome() else null

    override fun leastToPlay(rules: Rules) = rules[limits.smallestBetOption]

    override fun boughtInto(state: CrapsState, has: List<Int>) = state.copy(stakes = state.stakes.within(has))

    override fun takings(state: CrapsState) = state.stakes.takings

    override val stats: Stats<CrapsState> = Stats(
        count("Points made") { seat -> seat == settledFor && before.point == after.dice.total },
        most("Most throws in a turn") { seat -> if (seat == settledFor) before.throwsInTurn else null },
        mostScored("Biggest win on a throw") { it.stakes.scores },
        most("Biggest loss on a throw") { seat -> (-gained(seat) { it.stakes.scores }).takeIf { it > 0 } },
        rounds = Rounds("throw", label = "Bankroll after each throw", points = { it.stakes.scores }) { settledFor != null },
    )

    /** Who threw what this settles, if it settles a throw. */
    private val Change<CrapsState>.settledFor: Seat? get() = before.shooter.takeIf { before.isRolling }

    // A chip goes on the first bet of its spot that can take it, which may lie elsewhere
    override fun showsAtOnce(move: Move, view: TableView) = move !is Move.Arrange

    override fun view(state: CrapsState, seat: Seat): TableView = with(state) {
        val places = Felt.spots(rules).map { stakes.spot(seat, it.pile, it.label, Felt.cellOf(it, point), it.shows) }
        val puck = if (point == null) Token(TokenSheet.PUCK.picture(1), "OFF") else Token(TokenSheet.PUCK.picture(0), "ON")

        TableView(
            places + (if (rules[allOption]) Felt.tracker(since) else emptyList()) + listOf(
                PileView(Felt.puck, "Puck", PileLayout.STACK, listOf(puck), Felt.puckCell(point), kind = PieceKind.TOKEN),
                PileView(Felt.dice, "Dice", PileLayout.SPREAD, dice.dice, Felt.diceCell, kind = PieceKind.DIE, rolls = dice.dice.map { throws }),
                stakes.rackAt(Felt.rackCell),
            ),
            outcome(state)?.lastWord(with = "${stakes.chips.getValue(seat).grouped} chips") ?: said,
            facts(),
            board = PrintedBoard.CRAPS,
            ask = when {
                seat !in awaited -> ""
                !stakes.canBet(seat) -> "Take a bet back to bet on the Pass Line or Don't Pass"
                seat == shooter -> "Bet on the Pass Line or Don't Pass, then roll"
                else -> "Place your bets"
            },
        )
    }

    private fun CrapsState.facts(): List<Fact> = buildList {
        add(if (point == null) Fact("Come-out roll") else Fact("Point", "$point"))
        addAll(stakes.facts)
        if (!isOver) add(Fact("Shooter", seats = setOf(shooter)))
    }

    private fun CrapsState.hasLine(seat: Seat) = listOf(Bet.pass, Bet.dontPass).any { stakes.on(seat, it) > 0 }

    /** Those who are yet to bet before the dice are thrown on a come-out. */
    private val CrapsState.awaited: Set<Seat> get() = if (point != null || isRolling || isOver) emptySet() else stakes.playing.filterTo(mutableSetOf()) { seat ->
        if (seat == shooter) !hasLine(seat) else seat !in idle && stakes.on(seat).isEmpty()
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
            stakes = stakes.closed(),
            said = Notice("is rolling", shooter),
        )
    }

    private fun CrapsState.settled(): CrapsState {
        val all = if (dice.total == SEVEN) emptySet() else since + dice.total
        val after = stakes.settle { _, bet, amount -> bet.settled(amount, bet.after(dice, point, all)) }
        val isSevenOut = point != null && dice.total == SEVEN
        val next = if (point == null) dice.total.takeIf { it in POINTS } else point.takeIf { it != dice.total && !isSevenOut }
        val paid = copy(stakes = after, point = next, since = all, isRolling = false, said = dice.called(point))

        return if (isSevenOut || next == null && !paid.canShoot(shooter)) paid.passed() else paid
    }

    /** With a line bet, or something to make one with, be it only another bet to take back. */
    private fun CrapsState.canShoot(seat: Seat) = stakes.canBet(seat) || backable(seat).isNotEmpty()

    private fun CrapsState.backable(seat: Seat) = stakes.on(seat).keys.filter { mayTakeBack(it) }

    /** The dice go to the next seat with something to bet. Where there is none, every bet that is still up goes back, which may be enough for one. */
    private fun CrapsState.passed(): CrapsState {
        val passed = copy(idle = emptySet(), throwsInTurn = 0, stakes = if (stakes.playing.any { canShoot(it) }) stakes else stakes.allBack())
        val next = passed.stakes.playing.inTurnAfter(shooter).firstOrNull { passed.canShoot(it) } ?: return passed.copy(isOver = true)

        return passed.copy(shooter = next, said = said.copy(text = "${said.text}. ${next.named} shoots next").takeIf { next != shooter } ?: said)
    }
}
