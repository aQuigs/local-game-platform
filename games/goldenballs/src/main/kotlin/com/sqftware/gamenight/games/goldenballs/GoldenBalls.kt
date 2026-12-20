package com.sqftware.gamenight.games.goldenballs

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Measure
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.ORDINALS
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Takings
import com.sqftware.gamenight.table.Total
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.drawn
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

/** What the table waits for. */
enum class Phase {
    /** For everyone still in to open the front balls of their own. */
    OPENING,
    VOTING,

    /** For the votes to be read out one by one. */
    READING,

    /** For those who tied twice to have a ball each, and then for those to be seen open. */
    DRAWING,
    DRAWN,

    /** For everyone to see who lied, with every ball open, and then for whoever is out to bin theirs. */
    BARED,
    BINNING,

    /** For the balls on the table to be binned and won by turns. */
    TABLE,

    /** For the last two to split or steal, and then for what they chose to be seen. */
    CHOOSING,
    OPENED,
    DONE,
}

/** What is in a killer, where any other ball has a sum in dollars. */
internal const val KILLER = 0

data class GoldenState(
    /** Feeds the machine, and the order that votes are read in. */
    val seed: Long,
    val players: Int,
    /** The sums that are yet to come from the bank. */
    val bank: List<Int>,
    /** The balls of everyone still in, with their front row first. */
    val hands: Map<Seat, List<Int>> = emptyMap(),
    /** From the first to go. */
    val out: List<Seat> = emptyList(),
    val phase: Phase = Phase.OPENING,
    /** The front balls that stand open. */
    val opened: Set<PileId> = emptySet(),
    val votes: Map<Seat, Seat> = emptyMap(),
    /** How many of those have been read. */
    val read: Int = 0,
    /** Those to vote between, once there has been a tie. */
    val tied: Set<Seat> = emptySet(),
    val loser: Seat? = null,
    /** The balls that the last two play with. */
    val table: List<Int> = emptyList(),
    /** Where those lay that are gone from it, in turn: one binned, one won, and so on. */
    val taken: List<Int> = emptyList(),
    val turn: Seat = Seat(0),
    /** Who steals, of those who have chosen. */
    val steals: Map<Seat, Boolean> = emptyMap(),
    val notice: Notice? = null,
) {
    val left: List<Seat> get() = seats(players) - out.toSet()

    /** How many balls each has this round, which makes the last two rounds those of the show for any number of players, and how many of them go in front. */
    val each: Int get() = 8 - left.size
    val front: Int get() = each / 2

    /** The votes that have been read. */
    val heard: List<Seat> get() = votes.values.shuffled(Random(seed)).take(read)

    val remaining: List<Int> get() = table.filterIndexed { index, _ -> index !in taken }
    val isBinning: Boolean get() = taken.size % 2 == 0
    val won: List<Int> get() = taken.filterIndexed { turn, _ -> turn % 2 == 1 }.map(table::get)
    val total: Int get() = won.fold(0) { total, ball -> if (ball == KILLER) total / 10 else total + ball }

    /** Which of the two balls of [seat] says steal. */
    fun stealsAt(seat: Seat): Int = Random(seed).run { List(players) { nextInt(2) } }[seat.index]
}

/** Golden Balls, as it was on British television from 2007, in dollars: players lie about their balls and vote each other out until two are left, who split what they win or steal it. */
object GoldenBalls : Game<GoldenState> {
    override val name = "Golden Balls"
    override val players = 3..6
    override val options = emptyList<RuleOption<*>>()
    override val category = GameCategory.SHOWS
    override val inPlay = MidGame(25)
    override val wire = 68
    override val hasHands = true
    override val takesTurns = false

    /** A hundred, most of them small. */
    internal val bank = (10..95 step 5) + (100..950 step 50) + (1_000..2_900 step 100) + (3_000..9_500 step 500) + (10_000..20_000 step 500) +
        listOf(25_000, 30_000, 35_000, 40_000, 45_000, 50_000, 60_000, 65_000, 75_000)

    /** How many there are from the start, where one more comes with every round. */
    private const val KILLERS = 4

    /** How many balls the last two play with, and how many of those they win. */
    private const val LAST = 11
    private const val WON = 5

    /** As much as is cheered for. */
    private const val BIG = 10_000

    internal val bin = Move.Say("Bin my balls")
    internal val dish = PileId("dish")

    internal fun ball(seat: Seat, index: Int) = PileId("ball$index", seat)
    internal fun choice(seat: Seat, index: Int) = PileId("choice$index", seat)
    internal fun plate(seat: Seat) = PileId("plate", seat)
    internal fun onTable(index: Int) = PileId("table$index")
    internal fun stand(index: Int) = PileId("won$index")

    internal fun open(seat: Seat, index: Int) = ball(seat, index).let { Move.Flip(it, it, word = "Open") }
    internal fun GoldenState.choose(seat: Seat, isStealing: Boolean) =
        Move.Play(choice(seat, if (isStealing) stealsAt(seat) else 1 - stealsAt(seat)), listOf(0), plate(seat), word = if (isStealing) "Steal" else "Split")

    override fun howToPlay(rules: Rules) = paragraphs(
        "Every gold ball has a sum of money in it, or it's a killer. Try to still be in at the end, when the last two play for the money.",
        "Everyone gets the same number of balls. Open your front row for all to see. Only you can peek at your back row.",
        "Now say what's in your back row. You can lie! Money is a reason to keep you, and killers are a reason to get rid of you. Then tap whoever you want out. You can change your vote until everyone has voted.",
        "The votes are read out, but not whose they were. Whoever has the most is out. If it's a tie, vote again between those who tied. If they tie again, they each draw a ball, and whoever has the killer is out.",
        "All the balls are opened, so you'll see who lied. Whoever is out bins theirs. The rest go back in the machine with some new ones and one more killer, and everyone left gets new balls.",
        "Once two are left, $LAST closed balls go on the table. Take turns: pick one to bin, and then one to win. Money adds to the total, but a killer divides it by 10. You stop once $WON are won.",
        "Then you each choose in secret: split or steal. If you both split, you get half each, and you both win the game. If only one steals, they get it all and win. If you both steal, nobody gets anything and nobody wins. So talk it over first. Can you trust each other?",
    )

    override fun start(players: Int, rules: Rules, seed: Long): GoldenState {
        val random = Random(seed)

        return GoldenState(random.nextLong(), players, bank.shuffled(random)).mixed(List(KILLERS - 1) { KILLER })
    }

    override fun choices(state: GoldenState, seat: Seat): List<Choice<GoldenState>> = with(state) {
        when (phase) {
            Phase.OPENING if seat in left -> (0 until front).filter { ball(seat, it) !in opened }.map { index -> open(seat, index).then { opening(ball(seat, index)) } }
            Phase.VOTING if seat in left -> (tied.ifEmpty { left } - seat).map { Move.Point(it).then { (at) -> voting(seat, at) } }
            Phase.BINNING if seat == loser -> listOf(bin.then { binned(seat) })
            Phase.TABLE if seat == turn -> (table.indices - taken.toSet()).map { index -> Move.Take(onTable(index), if (isBinning) dish else stand(won.size)).then { taking(index) } }
            Phase.CHOOSING if seat in left - steals.keys -> listOf(false, true).map { isStealing -> choose(seat, isStealing).then { choosing(seat, isStealing) } }
            else -> emptyList()
        }
    }

    /** Not those who could only change their vote. */
    override fun waitingOn(state: GoldenState, able: Set<Seat>) = if (state.phase == Phase.VOTING) able - state.votes.keys else able

    override fun onward(state: GoldenState): GoldenState? = with(state) {
        when (phase) {
            Phase.READING if read < votes.size -> copy(read = read + 1).run { copy(notice = Notice("The ${ORDINALS.getOrNull(read - 1).takeIf { read < votes.size } ?: "last"} vote is for ${heard.last().named}", sound = Sound.KNOCK)) }
            Phase.READING -> counted()
            Phase.DRAWING -> copy(phase = Phase.DRAWN, notice = Notice("has the killer!", loser, Sound.BUST))
            Phase.DRAWN -> losing(checkNotNull(loser))
            Phase.BARED -> copy(phase = Phase.BINNING)
            Phase.TABLE if won.size == WON -> lastBinned()
            Phase.CHOOSING if steals.size == left.size -> settled()
            Phase.OPENED -> copy(phase = Phase.DONE)
            else -> null
        }
    }

    override fun pause(state: GoldenState) = when (state.phase) {
        Phase.READING -> 2.seconds
        Phase.BARED, Phase.OPENED -> 5.seconds
        else -> 3.seconds
    }

    /** For whoever is out to bin their balls, since they may have put their phone down. */
    override fun timer(state: GoldenState) = 20.seconds.takeIf { state.phase == Phase.BINNING }

    override fun showsTimer(state: GoldenState) = false

    override fun timeUp(state: GoldenState) = state.binned(checkNotNull(state.loser))

    /** Two who steal leave it without a winner. */
    override fun outcome(state: GoldenState): Outcome? = with(state) {
        val (stealing, splitting) = left.partition { steals[it] == true }

        when {
            phase != Phase.DONE -> null
            splitting.isEmpty() -> drawn(players)
            else -> Contenders(players, out.map(::setOf)).placed { if (it in stealing) 1 else 0 }
        }
    }

    override fun takings(state: GoldenState) = Takings(seats(state.players).map { state.takenHome(it) })

    override val stats: Stats<GoldenState> = Stats(
        sum("Votes against") { seat -> if (starts { it.phase == Phase.READING }) after.votes.values.count { it == seat } else 0 },
        sum("Killers held") { seat -> if (before.phase == Phase.OPENING && after.phase == Phase.VOTING) after.hands[seat].orEmpty().count { it == KILLER } else 0 },
        most("Best balls", Measure.DOLLARS) { seat -> after.hands[seat]?.sum() },
        count("Killers picked") { seat -> !before.isBinning && took(seat) == KILLER },
        sum("Money binned", Measure.DOLLARS) { seat -> if (before.isBinning) took(seat) ?: 0 else 0 },
        atTheEnd("Took home", Measure.DOLLARS) { seat -> takenHome(seat) },
        totals = listOf(Total("tied vote") { if (starts { it.tied.isNotEmpty() } || starts { it.phase == Phase.DRAWING }) 1 else 0 }),
    )

    /** The ball that [seat] takes from the table with this, if it does. */
    private fun Change<GoldenState>.took(seat: Seat): Int? = if (this.seat == seat && before.phase == Phase.TABLE) after.table[after.taken.last()] else null

    private fun GoldenState.takenHome(seat: Seat): Int {
        val stealing = steals.filterValues { it }.keys

        return if (stealing.isEmpty() && seat in left) total / 2 else if (stealing == setOf(seat)) total else 0
    }

    // A ball is opened as it is taken or played
    override fun showsAtOnce(move: Move, view: TableView) = false

    override fun view(state: GoldenState, seat: Seat): TableView = state.view(seat)

    private fun saying(ball: Int) = if (ball == KILLER) "a killer" else ball.dollars

    /** With the balls that were [kept] and some new ones dealt to everyone left, or on the table for the last two. */
    private fun GoldenState.mixed(kept: List<Int>): GoldenState {
        val random = Random(seed)
        val isLast = left.size == 2
        val cash = bank.take((if (isLast) LAST else left.size * each) - kept.size - 1)
        val balls = (kept + cash + KILLER).shuffled(random)
        val next = GoldenState(random.nextLong(), players, bank.drop(cash.size), out = out)

        if (isLast) {
            val first = left.maxBy { hands.getValue(it).sum() }

            return next.copy(phase = Phase.TABLE, table = balls, turn = first, notice = Notice("brought the most, and starts", first))
        }

        return next.copy(hands = left.zip(balls.chunked(each)).toMap(), notice = Notice(if (out.isEmpty()) "Here come the balls!" else "The balls are mixed, with one more killer"))
    }

    private fun GoldenState.opening(ball: PileId): GoldenState {
        val next = copy(opened = opened + ball)

        return if (next.opened.size < left.size * front) next else next.copy(phase = Phase.VOTING, notice = Notice("Say what's in your back row. Or lie!"))
    }

    private fun GoldenState.voting(seat: Seat, at: Seat): GoldenState {
        val next = copy(votes = votes + (seat to at))

        return if (next.votes.size < left.size) next else next.copy(phase = Phase.READING, notice = Notice("The votes are in…"))
    }

    private fun GoldenState.counted(): GoldenState {
        val most = left.groupBy { seat -> heard.count { it == seat } }.maxBy { it.key }.value.toSet()
        val names = most.joinToString(" and ") { it.named }

        return when {
            most.size == 1 -> losing(most.single())
            // In an order of their own, or those who heard the first votes could tell whose the next are
            tied.isEmpty() -> copy(seed = Random(seed).nextLong(), phase = Phase.VOTING, votes = emptyMap(), read = 0, tied = most, notice = Notice("It's a tie between $names. Vote again!"))
            else -> copy(phase = Phase.DRAWING, tied = most, loser = most.random(Random(seed)), notice = Notice("Tied again! One of these is a killer…"))
        }
    }

    private fun GoldenState.losing(seat: Seat) = copy(phase = Phase.BARED, loser = seat, notice = Notice("is out! Now see who lied.", seat))

    private fun GoldenState.binned(seat: Seat) = copy(out = out + seat).mixed((hands - seat).values.flatten())

    private fun GoldenState.taking(index: Int): GoldenState {
        val next = copy(taken = taken + index, turn = if (isBinning) turn else left.first { it != turn })
        val ball = table[index]

        return next.copy(
            notice = when {
                isBinning -> Notice("bins ${saying(ball)}", turn)
                ball == KILLER && total > 0 -> Notice("wins a killer! Down to ${next.total.dollars}.", turn, Sound.BUST)
                else -> Notice("wins ${saying(ball)}", turn, Sound.CHEER.takeIf { ball >= BIG })
            },
        )
    }

    private fun GoldenState.lastBinned() =
        copy(phase = Phase.CHOOSING, taken = taken + (table.indices - taken.toSet()), notice = Notice("The last ball was ${saying(remaining.single())}. Talk it over!"))

    private fun GoldenState.choosing(seat: Seat, isStealing: Boolean): GoldenState {
        val next = copy(steals = steals + (seat to isStealing))

        return if (next.steals.size < left.size) next else next.copy(notice = Notice("You've both chosen…"))
    }

    private fun GoldenState.settled() = copy(
        phase = Phase.OPENED,
        notice = when (steals.values.count { it }) {
            0 -> Notice("You both split! That's ${(total / 2).dollars} each.", sound = Sound.CHEER)
            1 -> Notice("steals it all! That's ${total.dollars}.", steals.keys.first(steals::getValue), Sound.BUST)
            else -> Notice("You both steal, so nobody gets anything!", sound = Sound.BUST)
        },
    )
}
