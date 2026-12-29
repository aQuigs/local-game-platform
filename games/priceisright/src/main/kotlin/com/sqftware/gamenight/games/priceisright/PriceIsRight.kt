package com.sqftware.gamenight.games.priceisright

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.Measure
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Stocked
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Takings
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.fewest
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** The show so far, and all that it is yet to bring. */
@Serializable
data class PriceState(
    /** Feeds the Big Wheel. */
    val seed: Long,
    val act: Act,
    /** What is to be bid on, one a round. */
    val prizes: List<Product>,
    val games: List<PricingGame>,
    val showcases: List<List<Product>>,
    /** In dollars, before this [act]. */
    val won: List<Int>,
    val played: List<PricingGame> = emptyList(),
    val isDone: Boolean = false,
) {
    val players: List<Seat> get() = seats(won.size)

    val total: List<Int> get() = if (isDone) won else won.mapIndexed { seat, sum -> sum + (act.winnings[Seat(seat)] ?: 0) }
}

/** The Price Is Right, as on US television since 1972: bids, pricing games, the Big Wheel and the Showcase. The most winnings win. */
object PriceIsRight : Stocked<PriceState> {
    override val name = "The Price Is Right"
    override val overview = "Come on down! Guess what things cost, play the pricing games, spin the Big Wheel and bid on the Showcase."
    override val traits = Traits(Length.MEDIUM, Difficulty.EASY)
    override val serializer = PriceState.serializer()
    override val players = 2..MOST_SEATED
    override val usualMost = 8
    override val options = emptyList<RuleOption<*>>()
    override val category = GameCategory.SHOWS
    override val inPlay get() = recorded
    override val wire = 69
    override val hasHands = false
    override val isPassedAround = true

    /** How many rounds there are at least, for every pricing game to be seen. */
    private const val ROUNDS = 5

    /** How often each player comes on stage. */
    private fun turns(players: Int) = (ROUNDS + players - 1) / players

    override fun howToPlay(rules: Rules) = howToPlay

    override fun start(players: Int, rules: Rules, seed: Long, had: List<String>): PriceState {
        val random = Random(seed)
        val store = Store(random, had)
        val rounds = players * turns(players)
        val prizes = store.take(Kind.PRIZE, rounds)

        fun games(): List<PricingGame> = listOf(
            Plinko(store.take(Kind.SMALL, 4, under = 100).map { Misprint.of(it, random) }, random.nextLong()),
            CliffHangers(store.take(Kind.SMALL, 3, under = 61), store.take(Kind.TRIP)),
            HiLo(store.take(Kind.GROCERY, 2 * HiLo.HIGH, HiLo::isFair), store.take(Kind.PRIZE)),
        ).shuffled(random)

        val own = random.nextLong()

        return PriceState(
            seed = own,
            act = ContestantsRow(prizes.first(), seats(players).inLine(seats(players).toSet(), from = seats(players).random(random), own), seats(players).toSet(), Notice("Everybody, come on down!", sound = Sound.CHEER)),
            prizes = prizes.drop(1),
            games = generateSequence { games() }.flatten().take(rounds).toList(),
            showcases = List(2) { listOf(Kind.PRIZE, Kind.TRIP, Kind.CAR).map(store::take) },
            won = List(players) { 0 },
        )
    }

    override fun drew(dealt: PriceState) =
        ((listOf((dealt.act as ContestantsRow).prize) + dealt.prizes) + dealt.games.flatMap { it.products } + dealt.showcases.flatten()).map { it.name }

    override fun choices(state: PriceState, seat: Seat): List<Choice<PriceState>> =
        if (seat != state.act.turn) emptyList() else state.act.choices().map { choice -> choice.move.then { made: Move -> state.copy(act = choice.effect(made)) } }

    /** The spin that starts a turn at the Big Wheel, even in a spin-off. */
    override fun premoves(state: PriceState, seat: Seat): List<Premove> =
        if (state.act is BigWheel && seat in state.act.inLine.drop(1)) listOf(Premove(BigWheel.spin)) else emptyList()

    override fun onward(state: PriceState): PriceState? =
        if (state.act.turn != null || state.isDone) null else state.act.onward()?.let { state.copy(act = it) } ?: state.next()

    override fun pause(state: PriceState) = state.act.pause

    private fun PriceState.next(): PriceState {
        val now = copy(won = total)

        return when (act) {
            is ContestantsRow -> {
                val had = played.filter { it.contestant == act.next }.map { it::class }
                val game = games.firstOrNull { it::class !in had } ?: games.first()

                game.playedBy(act.next).let { now.copy(act = it, games = games - game, played = played + it) }
            }
            is PricingGame -> {
                val due = players.filter { seat -> played.count { it.contestant == seat } < turns(players.size) }

                if (due.isEmpty()) {
                    now.copy(act = BigWheel(seed, players.sortedBy { now.won[it.index] }))
                } else {
                    now.copy(act = ContestantsRow(prizes.first(), players.inLine(due.toSet(), from = act.contestant, seed), due.toSet(), Notice("Here's the next prize to bid on…")), prizes = prizes.drop(1))
                }
            }
            is BigWheel -> now.copy(act = Showcases(act.finalists, showcases))
            is Showcases -> now.copy(isDone = true)
        }
    }

    /** Who bids: everyone, or of more than it is meant for four at a time, as on the show, where whoever goes on stage makes room for the next, who bids first. */
    private fun List<Seat>.inLine(due: Set<Seat>, from: Seat, seed: Long) =
        if (size <= usualMost) startingWith(from) else shuffled(Random(seed)).sortedBy { it !in due }.take(ContestantsRow.ABREAST).reversed()

    private fun List<Seat>.startingWith(seat: Seat) = drop(seat.index) + take(seat.index)

    override fun outcome(state: PriceState): Outcome? = if (state.isDone) placedByHighest(state.won.size) { state.won[it.index] } else null

    override fun takings(state: PriceState) = Takings(state.won)

    override val stats: Stats<PriceState> = Stats(
        count("Bids won") { seat -> priced?.winnings?.containsKey(seat) == true },
        count("Bids too high") { seat -> this.seat == seat && (after.act as? ContestantsRow)?.run { bids[seat]?.let { it > prize.dollars } } == true },
        fewest("Closest bid", Measure.DOLLARS) { seat -> priced?.run { bids[seat]?.let { abs(it - prize.dollars) } } },
        sum("Won on stage", Measure.DOLLARS) { seat -> (before.act as? PricingGame)?.takeIf { isActOver }?.winnings?.get(seat) },
        most("Big Wheel cents") { seat -> (after.act as? BigWheel)?.results?.get(seat)?.max() },
        rounds = Rounds("act", label = "Winnings after each act", measure = Measure.DOLLARS, points = { state -> state.players.associate { setOf(it) to state.total[it.index] } }) { isActOver && before.act !is ContestantsRow },
    )

    private val Change<PriceState>.isActOver get() = before.act::class != after.act::class || starts { it.isDone }

    /** The bids, as the price of what they were for is told. */
    private val Change<PriceState>.priced get() = (after.act as? ContestantsRow)?.takeIf { starts { (it.act as? ContestantsRow)?.stage == ContestantsRow.Stage.PRICED } }

    override fun view(state: PriceState, seat: Seat): TableView = with(state) {
        val part = when (act) {
            is BigWheel -> Fact("The Big Wheel")
            is Showcases -> Fact("The Showcase")
            else -> Fact("Round", "${played.size + if (act is ContestantsRow) 1 else 0} of ${players.size * turns(players.size)}")
        }

        TableView(
            act.set(),
            outcome(this)?.lastWord() ?: act.notice,
            total.mapIndexed { index, sum -> Fact(sum.dollars, seats = setOf(Seat(index))) } + part,
            board = PrintedBoard.STUDIO,
            ask = if (seat == act.turn) act.ask else "",
            hasKeyboard = seat == act.turn && act.choices().any { it.move is Move.Write },
            signs = DIGITS,
        )
    }
}
