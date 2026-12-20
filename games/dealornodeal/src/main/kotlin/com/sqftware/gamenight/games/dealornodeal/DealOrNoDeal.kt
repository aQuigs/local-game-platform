package com.sqftware.gamenight.games.dealornodeal

import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Measure
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Takings
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

/** What the contestant on stage has come to. */
enum class Phase {
    /** They are coming on, to an empty stage, or the cases of the one before would seem to become theirs. */
    ENTERING,

    /** Of a case to keep. */
    PICKING,
    OPENING,

    /** The banker is on the phone. */
    CALLING,

    /** The friend who is the banker types an offer of their own. */
    NAMING,
    OFFERED,

    /** They took the offer, unless their finger slipped. */
    DEALING,

    /** Of their own case for the only other one left, or not. */
    TRADING,

    /** They are done, and their case is about to open, and then stands open until the next contestant comes on. */
    SETTLED,
    OPENED,

    /** The game is over, and its winner has been told. */
    DONE,
}

/** A contestant's own cases, and how far they have come with them. Every sum is in cents. */
data class Stage(
    /** What is in each case, by its number less one. */
    val cases: List<Int>,
    /** The number of the one they keep. */
    val own: Int? = null,
    /** The numbers of those opened, in turn. */
    val opened: List<Int> = emptyList(),
    val offers: List<Int> = emptyList(),
    /** What they won, once they are done, and whether that is the last offer. */
    val won: Int? = null,
    val isDeal: Boolean = false,
) {
    val closed: List<Int> get() = cases.indices.map { it + 1 } - opened.toSet() - setOfNotNull(own)

    /** How many cases there are to open until the banker calls. */
    val left: Int get() = CALLS.first { it > opened.size } - opened.size

    fun sum(case: Int) = cases[case - 1]
}

data class DealState(
    /** Feeds what the banker offers, and moves on with each call. */
    val seed: Long,
    val turn: Seat,
    val hasBanker: Boolean,
    /** Of each seat. */
    val stages: List<Stage>,
    val phase: Phase = Phase.PICKING,
    /** Whether the banker has just typed an offer that they can't make. */
    val isRefused: Boolean = false,
    val notice: Notice,
) {
    val stage: Stage get() = stages[turn.index]

    private val inTurn get() = seats(stages.size).inTurnAfter(turn)

    /** Who comes on stage next, if anyone is not done. */
    val next: Seat? get() = inTurn.find { stages[it.index].won == null }

    /** The seat that is the banker for this turn, if one is. */
    val banker: Seat? get() = inTurn.first().takeIf { hasBanker }

    /** Each ends with an offer. */
    val round: Int get() = stage.offers.size + if (phase < Phase.OFFERED) 1 else 0
}

/** How many cases are open each time that the banker calls. */
internal val CALLS = listOf(6, 11, 15, 18, 20, 21, 22, 23, 24)

/** Deal or No Deal, as it was on US television from 2005, but that all are contestants: each plays until the banker calls, then the next is on. The most money won wins. */
object DealOrNoDeal : Game<DealState> {
    val bankerOption = RuleOption.Switch("dealOrNoDeal.banker", "A friend is the banker", default = false)

    override val name = "Deal or No Deal"
    override val players = 1..6
    override val options = listOf(bankerOption)
    override val category = GameCategory.SHOWS
    override val inPlay = MidGame(50, deal = 2)
    override val wire = 62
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
    internal val dealForSure = Move.Say("Yes, deal", color = CardColor.RED)
    internal val comeOn = Move.Say("Take the stage")
    internal val other = Move.Say("Other")
    internal val neverMind = Move.Say("Never mind")

    /** In whole dollars, up to as much as any case can hold. */
    internal val ownOffers = 1..1_000_000
    internal val ownOffer = Move.Write("Offer", least = 1, most = "${ownOffers.last}".length, signs = "1234567890", letters = false)

    internal fun case(number: Int) = PileId("case$number")
    internal val podium = PileId("podium")

    internal fun pick(number: Int) = Move.Take(case(number), podium)
    internal fun open(number: Int) = Move.Flip(case(number), case(number))
    internal fun keep(stage: Stage) = Move.Say("Keep case ${stage.own}")
    internal fun trade(stage: Stage) = Move.Say("Trade for case ${stage.closed.single()}")

    override fun howToPlay(rules: Rules) = paragraphs(
        "Everyone is a contestant, with ${sums.size} cases of their own. You take turns on stage, a round at a time, and whoever wins the most money wins the game. You can also play alone.",
        "Each of your cases has a different sum in it, from a penny to a million dollars. Pick one to keep. Nobody knows what's in it.",
        "Then open 6 of the others, one at a time. Every sum you find is one that isn't in your case, so it goes dark on the board.",
        if (rules[bankerOption]) {
            "The player after you is the banker, unless you play alone, and calls with an offer to buy your case. They pick from three sums or type their own. Bankers want to win too, so they'll try to get it cheap."
        } else {
            "Then the banker calls with an offer to buy your case. The more money is left on the board, and the longer you've played, the better the offers."
        },
        "Deal, and the money is yours and you're done. No deal, and you play on when it's your turn again. You open 5 cases then, and after that 4, 3, 2, and then 1 at a time, with a new offer after each round.",
        "If you turn down the last offer, only your case and one other are left. Keep yours or trade, and you win what's inside.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): DealState {
        val random = Random(seed)
        val first = seats(players).random(random)

        return DealState(random.nextLong(), first, hasBanker = rules[bankerOption] && players > 1, List(players) { Stage(sums.shuffled(random)) }, notice = Notice("")).onStage(first)
    }

    override fun choices(state: DealState, seat: Seat): List<Choice<DealState>> = with(state) {
        when (phase) {
            Phase.PICKING if seat == turn -> stage.closed.map { number -> pick(number).then { having(stage.copy(own = number)).copy(phase = Phase.OPENING, notice = Notice("keeps case $number. Now open ${stage.left}.", turn)) } }
            Phase.OPENING if seat == turn -> stage.closed.map { number -> open(number).then { opening(number) } }
            Phase.CALLING if seat == banker -> friendly.map { stage.offer(it) }.distinct().map { sum -> Move.Say(sum.money).then { offered(sum) } } + other.then { copy(phase = Phase.NAMING, isRefused = false) }
            Phase.NAMING if seat == banker -> listOf(
                ownOffer.then { typed -> typed.text.toInt().let { if (it in ownOffers) offered(it * 100) else copy(isRefused = true) } },
                neverMind.then { copy(phase = Phase.CALLING) },
            )
            Phase.OFFERED if seat == turn -> listOf(
                deal.then { copy(phase = Phase.DEALING) },
                noDeal.then { turnedDown() },
            )
            Phase.DEALING if seat == turn -> listOf(
                dealForSure.then { stage.offers.last().let { sum -> settling(stage.copy(won = sum, isDeal = true), "deals for ${sum.money}! Open case ${stage.own}!") } },
                neverMind.then { copy(phase = Phase.OFFERED) },
            )
            Phase.TRADING if seat == turn -> listOf(
                keep(stage).then { settling(stage, "keeps case ${stage.own}. Open it!") },
                trade(stage).then { stage.closed.single().let { other -> settling(stage.copy(own = other), "trades for case $other. Open it!") } },
            )
            Phase.OPENED if seat == next -> listOf(comeOn.then { onStage(seat) })
            else -> emptyList()
        }
    }

    override fun onward(state: DealState): DealState? = with(state) {
        when (phase) {
            Phase.ENTERING -> entered()
            Phase.CALLING if !hasBanker -> Random(seed).let { random -> copy(seed = random.nextLong()).offered(stage.offer(shares[stage.offers.size] + random.nextInt(-4, 5))) }
            Phase.SETTLED -> opened()
            Phase.OPENED if next == null -> copy(phase = Phase.DONE, notice = if (stages.size > 1) ending(this).lastWord() else notice)
            else -> null
        }
    }

    override fun pause(state: DealState) = when (state.phase) {
        Phase.ENTERING -> 1.seconds
        Phase.OPENED -> 5.seconds
        else -> 3.seconds
    }

    override fun outcome(state: DealState) = ending(state).takeIf { state.phase == Phase.DONE }

    override fun takings(state: DealState) = Takings(state.stages.map { (it.won ?: 0).inDollars })

    override val stats: Stats<DealState> = Stats(
        most("Best offer", Measure.DOLLARS) { seat -> after.stages[seat.index].offers.maxOrNull()?.inDollars },
        count("Offers refused") { seat -> moveOf(seat) == noDeal },
        count("Big cases opened") { seat -> after.stages[seat.index].run { opened != before.stages[seat.index].opened && sum(opened.last()) >= BIG } },
        atTheEnd("In their case", Measure.DOLLARS) { seat -> stages[seat.index].run { own?.let(::sum) ?: 0 }.inDollars },
        rounds = Rounds("offer", label = "The banker's last offer", measure = Measure.DOLLARS, points = { state -> seats(state.stages.size).associate { setOf(it) to (state.stages[it.index].offers.lastOrNull() ?: 0).inDollars } }) {
            after.turn == before.turn && after.stage.offers != before.stage.offers
        },
    )

    private val Int.inDollars get() = this / 100

    private fun ending(state: DealState): Outcome = placedByHighest(state.stages.size) { state.stages[it.index].won ?: 0 }

    override fun view(state: DealState, seat: Seat): TableView = state.view(isBanker = seat == state.banker)

    private fun DealState.having(stage: Stage) = copy(stages = stages.with(turn, stage))

    /** Has [up] go on from where they were, after what was [said]. */
    private fun DealState.onStage(up: Seat, said: String = ""): DealState {
        val toDo = with(stages[up.index]) { if (own == null) "Pick a case to keep." else "Now open $left." }
        val now = copy(turn = up, phase = Phase.ENTERING, notice = Notice("$said${up.named} is on stage. $toDo"))

        return if (up == turn) now.entered() else now
    }

    private fun DealState.entered() = copy(phase = if (stage.own == null) Phase.PICKING else Phase.OPENING)

    private fun DealState.opening(number: Int): DealState {
        val isCalling = stage.left == 1
        val found = "Case $number has ${stage.sum(number).money}."

        return having(stage.copy(opened = stage.opened + number)).copy(
            phase = if (isCalling) Phase.CALLING else Phase.OPENING,
            notice = Notice(if (isCalling) "$found Ring, ring…" else found, sound = Sound.BUST.takeIf { stage.sum(number) == sums.last() }),
        )
    }

    /** So many [percent] of what a case holds on average, in as round a number as a banker would say. */
    private fun Stage.offer(percent: Int): Int {
        val fair = (closed + own!!).map { sum(it).toLong() }.average() * percent / 100
        val round = listOf(1_000_000, 100_000, 10_000, 100).firstOrNull { fair >= it * 10 } ?: 100

        return (fair / round).toInt().coerceAtLeast(1) * round
    }

    private fun DealState.offered(sum: Int) = having(stage.copy(offers = stage.offers + sum)).copy(phase = Phase.OFFERED, notice = Notice("The banker offers ${sum.money}."))

    /** After the last offer there is only the trade left, and it is made at once. */
    private fun DealState.turnedDown() = when (stage.opened.size) {
        CALLS.last() -> copy(phase = Phase.TRADING, notice = Notice("says no deal. Two cases are left.", turn))
        else -> onStage(checkNotNull(next), "No deal! ")
    }

    private fun DealState.settling(stage: Stage, said: String) = having(stage).copy(phase = Phase.SETTLED, notice = Notice(said, turn, cheer(stage.won)))

    private fun DealState.opened(): DealState {
        val kept = stage.sum(checkNotNull(stage.own))
        val won = stage.won ?: kept

        return having(stage.copy(won = won)).copy(phase = Phase.OPENED, notice = Notice("Case ${stage.own} has ${kept.money}. ${turn.named} wins ${won.money}.", sound = cheer(won).takeUnless { stage.isDeal }))
    }

    private fun cheer(won: Int?) = Sound.CHEER.takeIf { won != null && won >= BIG }

    /** As much as is cheered for: $100,000. */
    private const val BIG = 10_000_000
}
