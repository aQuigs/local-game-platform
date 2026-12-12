package com.sqftware.gamenight.games.dealornodeal

import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

/** What a contestant's turn has come to. */
enum class Phase {
    /** Of a case to keep. */
    PICKING,
    OPENING,

    /** The banker is on the phone. */
    CALLING,
    OFFERED,

    /** Of their own case for the only other one left, or not. */
    TRADING,

    /** It is over, and their case stands open until the next contestant comes on. */
    OPENED,

    /** The game is over, and its winner has been told. */
    DONE,
}

/** Every sum is in cents. */
data class DealState(
    /** Feeds the cases of each turn and what the banker offers. */
    val seed: Long,
    val turn: Seat,
    val hasBanker: Boolean,
    /** What is in each case, by its number less one. */
    val cases: List<Int>,
    val won: List<Int?>,
    val phase: Phase = Phase.PICKING,
    /** The number of the contestant's own case. */
    val own: Int? = null,
    /** The numbers of those opened, in turn. */
    val opened: List<Int> = emptyList(),
    val offers: List<Int> = emptyList(),
    val notice: Notice,
) {
    val closed: List<Int> get() = cases.indices.map { it + 1 } - opened.toSet() - setOfNotNull(own)

    val next: Seat get() = Seat((turn.index + 1) % won.size)

    /** The seat that is the banker for this turn, if one is. */
    val banker: Seat? get() = next.takeIf { hasBanker }

    /** Each ends with an offer. */
    val round: Int get() = offers.size + if (phase < Phase.OFFERED) 1 else 0

    /** How many cases there are to open until the banker calls. */
    val left: Int get() = CALLS.first { it > opened.size } - opened.size

    fun sum(case: Int) = cases[case - 1]
}

/** How many cases are open each time that the banker calls. */
private val CALLS = listOf(6, 11, 15, 18, 20, 21, 22, 23, 24)

/** Deal or No Deal, as it was on US television from 2005: each seat in turn is the contestant, and the most money won wins. */
object DealOrNoDeal : Game<DealState> {
    val bankerOption = RuleOption.Switch("dealOrNoDeal.banker", "A friend is the banker", default = false)

    override val name = "Deal or No Deal"
    override val players = 2..6
    override val options = listOf(bankerOption)
    override val medium = PieceKind.PANEL
    override val wire = 61
    override val hasHands = false
    override val isPassedAround = true

    /** In dollars, but for the first of them. */
    internal val sums = listOf(1) + listOf(
        1, 5, 10, 25, 50, 75, 100, 200, 300, 400, 500, 750,
        1_000, 5_000, 10_000, 25_000, 50_000, 75_000, 100_000, 200_000, 300_000, 400_000, 500_000, 750_000, 1_000_000,
    ).map { it * 100 }

    /** What share the app offers at each of those of what a case holds on average, in percent, and what a friend may. */
    private val shares = listOf(12, 22, 33, 45, 57, 68, 78, 88, 97)
    private val friendly = listOf(35, 65, 95)

    internal val deal = Move.Say("Deal", color = CardColor.RED)
    internal val noDeal = Move.Say("No deal")
    internal val comeOn = Move.Say("Take the stage")

    internal fun case(number: Int) = PileId("case$number")
    internal val podium = PileId("podium")

    internal fun pick(number: Int) = Move.Take(case(number), podium)
    internal fun open(number: Int) = Move.Flip(case(number), case(number))
    internal fun keep(state: DealState) = Move.Say("Keep case ${state.own}")
    internal fun trade(state: DealState) = Move.Say("Trade for case ${state.closed.single()}")

    override fun howToPlay(rules: Rules) = listOf(
        "Everyone gets a turn as the contestant, and whoever wins the most money wins the game.",
        "There are ${sums.size} cases, each with a different sum in it, from a penny to a million dollars. On your turn, pick one to keep. Nobody knows what's in it.",
        "Then open 6 of the others, one at a time. Every sum you find is one that isn't in your case, so it goes dark on the board.",
        if (rules[bankerOption]) {
            "The player after you is the banker, who calls with an offer to buy your case. Bankers want to win too, so they'll try to get it cheap."
        } else {
            "Then the banker calls with an offer to buy your case. The more money is left on the board, and the longer you've played, the better the offers."
        },
        "Deal, and the money is yours and your turn is over. No deal, and you open more: 5, then 4, 3, 2, and then 1 at a time, with a new offer after each round.",
        "If you turn down the last offer, only your case and one other are left. Keep yours or trade, and you win what's inside.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): DealState {
        val first = seats(players).random(Random(seed))

        return contestant(seed, first, rules[bankerOption], List(players) { null })
    }

    private fun contestant(seed: Long, seat: Seat, hasBanker: Boolean, won: List<Int?>): DealState {
        val random = Random(seed)

        return DealState(random.nextLong(), seat, hasBanker, sums.shuffled(random), won, notice = Notice("is on stage. Pick a case to keep.", seat))
    }

    override fun choices(state: DealState, seat: Seat): List<Choice<DealState>> = with(state) {
        when (phase) {
            Phase.PICKING if seat == turn -> closed.map { number -> pick(number).then { copy(own = number, phase = Phase.OPENING, notice = Notice("keeps case $number. Now open ${left}.", turn)) } }
            Phase.OPENING if seat == turn -> closed.map { number -> open(number).then { opening(number) } }
            Phase.CALLING if seat == banker -> friendly.map { offer(it) }.distinct().map { sum -> Move.Say(sum.money).then { offered(sum) } }
            Phase.OFFERED if seat == turn -> listOf(
                deal.then { ending(offers.last(), "deals for ${offers.last().money}. Case $own has ${sum(own!!).money}.") },
                noDeal.then { turnedDown() },
            )
            Phase.TRADING if seat == turn -> listOf(
                keep(state).then { ending(sum(own!!), "keeps case $own, and wins ${sum(own).money}.") },
                trade(state).then { copy(own = closed.single()).run { ending(sum(own!!), "trades for case $own, and wins ${sum(own).money}.") } },
            )
            Phase.OPENED if seat == next -> listOf(comeOn.then { contestant(seed, next, hasBanker, won) })
            else -> emptyList()
        }
    }

    override fun onward(state: DealState): DealState? = with(state) {
        when (phase) {
            Phase.CALLING if !hasBanker -> offered(offer(shares[offers.size] + Random(seed + offers.size).nextInt(-4, 5)))
            Phase.OPENED if null !in won -> copy(phase = Phase.DONE, notice = checkNotNull(ending(this)).lastWord())
            else -> null
        }
    }

    override fun pause(state: DealState) = if (state.phase == Phase.OPENED) 5.seconds else 3.seconds

    override fun outcome(state: DealState) = ending(state).takeIf { state.phase == Phase.DONE }

    private fun ending(state: DealState): Outcome? = state.won.takeIf { null !in it }?.let { won -> placedByHighest(won.size) { won[it.index] ?: 0 } }

    override fun view(state: DealState, seat: Seat): TableView = state.view(isBanker = seat == state.banker)

    private fun DealState.opening(number: Int): DealState {
        val isCalling = left == 1
        val found = "Case $number has ${sum(number).money}."

        return copy(
            opened = opened + number,
            phase = if (isCalling) Phase.CALLING else Phase.OPENING,
            notice = Notice(if (isCalling) "$found Ring, ring…" else found, sound = Sound.BUST.takeIf { sum(number) == sums.last() }),
        )
    }

    /** So many [percent] of what a case holds on average, in as round a number as a banker would say. */
    private fun DealState.offer(percent: Int): Int {
        val fair = (closed + own!!).map { sum(it).toLong() }.average() * percent / 100
        val round = listOf(1_000_000, 100_000, 10_000, 100).firstOrNull { fair >= it * 10 } ?: 100

        return (fair / round).toInt().coerceAtLeast(1) * round
    }

    private fun DealState.offered(sum: Int) = copy(phase = Phase.OFFERED, offers = offers + sum, notice = Notice("The banker offers ${sum.money}."))

    private fun DealState.turnedDown(): DealState {
        val isLast = opened.size == CALLS.last()

        return copy(phase = if (isLast) Phase.TRADING else Phase.OPENING, notice = Notice(if (isLast) "says no deal. Two cases are left." else "says no deal. Now open ${left}.", turn))
    }

    private fun DealState.ending(sum: Int, said: String) =
        copy(phase = Phase.OPENED, won = won.mapIndexed { seat, had -> if (seat == turn.index) sum else had }, notice = Notice(said, turn, Sound.CHEER.takeIf { sum >= BIG }))

    /** As much as is cheered for: $100,000. */
    private const val BIG = 10_000_000
}
