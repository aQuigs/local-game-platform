package com.sqftware.gamenight.games.horseracing

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.GamblingGame
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.HorseRace
import com.sqftware.gamenight.table.HorseRace.Companion.LANES
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Limits
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Settled
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stakes
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Stocked
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.Total
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.drawn
import com.sqftware.gamenight.table.gained
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.stock
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.thenPlayed
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** Where a race stands: bets are taken, it is run, and then everyone sees what came of it. */
enum class Stage { BETTING, RUNNING, SETTLED }

@Serializable
data class HorseRacingState(
    /** Feeds each race and moves on with every use, so a replay runs the same. */
    val seed: Long,
    val rules: Rules,
    /** Everything that is ever called on to run, and what it runs in, in turn. */
    val horses: List<String>,
    val titles: List<String>,
    val stakes: Stakes<Bet>,
    /** What each seat has picked to come in first, second and so on, with null for what it is yet to pick. */
    val picks: Map<Seat, List<Int?>>,
    val field: Field,
    val race: Int = 1,
    val stage: Stage = Stage.BETTING,
    /** The last race that was run, or that is. */
    val last: HorseRace? = null,
    /** The horses each seat bet on in that, also once other horses have taken their places: its screen would run a race that changed all over again. */
    val backed: Map<Seat, Set<Int>> = emptyMap(),
) {
    val isOver: Boolean get() = stage != Stage.RUNNING && stakes.playing.isEmpty()

    /** What [seat] can bet on now: any horse, and as many of its picks as each other bet takes. */
    fun spots(seat: Seat): Map<PileId, Bet> = Board.straight + Kind.exotic.mapNotNull { kind -> bet(kind, seat)?.let { Board.spot(kind) to it } }

    /** What a bet of this [kind] is on for [seat], if it has picked enough. */
    fun bet(kind: Kind, seat: Seat): Bet? = picks.getValue(seat).take(kind.picks).filterNotNull().takeIf { it.size == kind.picks }?.let { Bet(kind, it) }
}

/**
 * Horse racing, as a machine in a casino has it: every seat bets on eight horses that never were, and then they run. The chips are play money, and whoever has the
 * most once all have cashed out wins.
 */
object HorseRacing : Stocked<HorseRacingState>, GamblingGame<HorseRacingState> {
    internal val limits = Limits("horseracing", smallest = listOf(5, 25, 100, 1_000, 5_000))

    override val name = "Horse Racing"
    override val overview = "Study the odds, back a horse to win, place or show, and cheer it down the stretch."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = HorseRacingState.serializer()
    override val players = 1..MOST_SEATED
    override val usualMost = 8
    override val options = limits.options
    override val category = GameCategory.GAMBLING
    override val inPlay get() = recorded
    override val glimpse = MidGame(1, seats = 1)
    // Each seat's own picks
    override val hasHands = true
    override val takesTurns = false
    override val wire = 219

    /** How many a player picks. */
    internal val picked = Kind.entries.maxOf { it.picks }

    /** For how many races a device remembers what ran in a game, which seldom lasts longer. */
    private const val REMEMBERED = 10

    /** What a bet pays to one at least, to be cheered for. */
    private const val LONG_SHOT = 5

    internal val startRace = Move.Say("Race")

    private val names by lazy { stock("horseracing/horses.txt") }
    private val races by lazy { stock("horseracing/races.txt") }

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun worths(rules: Rules): List<Worth> = Kind.entries.map { Worth(it.label, it.told, PieceKind.CASINO_CHIP, pieces = emptyList()) }

    override fun start(players: Int, rules: Rules, seed: Long, had: List<String>): HorseRacingState {
        val random = Random(seed)
        val horses = names.drawn(names.size, random, had) { it }
        val titles = races.drawn(races.size, random, had) { it }
        val none = seats(players).associateWith { List(picked) { null } }

        return HorseRacingState(random.nextLong(), rules, horses, titles, limits.stakes(players, rules), none, Field.drawn(titles.first(), horses.take(LANES), random))
    }

    override fun drew(dealt: HorseRacingState) = dealt.horses.take(REMEMBERED * LANES) + dealt.titles.take(REMEMBERED)

    override fun choices(state: HorseRacingState, seat: Seat): List<Choice<HorseRacingState>> = with(state) {
        stakes.round(seat, spots(seat), startRace) { copy(stakes = it).runOnceReady() } + if (seat in stakes.playing) picking(seat) else emptyList()
    }

    /** To have a horse as the next pick, or to take one back. */
    private fun HorseRacingState.picking(seat: Seat): List<Choice<HorseRacingState>> {
        val own = picks.getValue(seat)
        val free = own.indexOf(null)
        val left = field.horses.indices.filter { it !in own }.associateBy { Board.number(it, seat) }
        val next = Move.Arrange(left.keys.map { PiecePlace(it, 0) }, listOf(Board.pick(free, seat))).takeIf { free >= 0 }

        return listOfNotNull(next?.thenPlayed { made -> withPick(seat, free, left.getValue(made.from)) }) +
            own.withIndex().mapNotNull { (at, horse) -> horse?.let { Move.Play(Board.pick(at, seat), listOf(0), Board.number(it, seat)).then { unpicking(seat, at) } } }
    }

    private fun HorseRacingState.withPick(seat: Seat, at: Int, horse: Int?) = copy(picks = picks + (seat to picks.getValue(seat).toMutableList().also { it[at] = horse }))

    /** No bet stays on a pick that is no more, and whoever loses one so is waited on again, for the race not to be run before they bet anew. */
    private fun HorseRacingState.unpicking(seat: Seat, at: Int): HorseRacingState {
        val gone = Kind.exotic.filter { it.picks > at }.mapNotNull { bet(it, seat) }.filter { stakes.on(seat, it) > 0 }
        val left = gone.fold(stakes) { left, bet -> left.takeBack(seat, bet) }

        return copy(stakes = if (gone.isEmpty()) left else left.copy(ready = left.ready - seat)).withPick(seat, at, horse = null)
    }

    override fun waitingOn(state: HorseRacingState, able: Set<Seat>) = state.stakes.waitedOn(state.stage != Stage.BETTING, able)

    override fun onward(state: HorseRacingState): HorseRacingState? = when {
        state.isOver -> null
        state.stage == Stage.RUNNING -> state.settled()
        state.stage == Stage.SETTLED -> state.next()
        else -> null
    }

    override fun pause(state: HorseRacingState) = if (state.stage == Stage.RUNNING) HorseRace.MILLIS.milliseconds else 5.seconds

    // It has been seen, at least in part, and nobody could do anything while it was run once more
    override fun resumed(state: HorseRacingState) = if (state.stage == Stage.RUNNING) state.settled() else state

    override fun outcome(state: HorseRacingState): Outcome? = if (state.isOver) state.stakes.scores.outcome() else null

    override fun leastToPlay(rules: Rules) = rules[limits.smallestBetOption]

    override fun boughtInto(state: HorseRacingState, has: List<Int>) = state.copy(stakes = state.stakes.within(has))

    override fun takings(state: HorseRacingState) = state.stakes.takings

    override val stats: Stats<HorseRacingState> = Stats(
        count("Races won") { seat -> won(seat)?.let { it > 0 } },
        count("Winners picked") { seat -> isSettled && before.stakes.on(seat, Bet(Kind.WIN, after.order.take(1))) > 0 },
        mostScored("Biggest win") { it.stakes.scores },
        most("Biggest loss") { seat -> (-gained(seat) { it.stakes.scores }).takeIf { it > 0 } },
        rounds = Rounds("race", label = "Bankroll after each race", points = { it.stakes.scores }) { isSettled },
        totals = listOf(
            Total("photo finish", "photo finishes") { if (isSettled && after.last?.isPhoto == true) 1 else 0 },
            Total("win for the favorite", "wins for the favorite") { if (isSettled && after.field.run { weights[after.order.first()] == weights.max() }) 1 else 0 },
        ),
    )

    private val Change<HorseRacingState>.isSettled get() = before.stage == Stage.RUNNING

    /** What [seat] won, or lost, by the race that this settles, if it bet on it. */
    private fun Change<HorseRacingState>.won(seat: Seat): Int? = if (isSettled && before.stakes.on(seat).isNotEmpty()) after.stakes.gained(seat) else null

    override fun view(state: HorseRacingState, seat: Seat): TableView = with(state) {
        val screen = PileView(
            Board.screen, "Screen", PileLayout.STACK, listOf(last?.copy(backed = backed[seat].orEmpty()) ?: field.atTheGate(race)), Board.screenCell,
            kind = PieceKind.PROP, rolls = listOf(racesRun),
        )

        TableView(
            field.horses.indices.flatMap { row(it, seat) } + picks.getValue(seat).mapIndexed { at, horse -> pick(at, horse, seat) } + Kind.exotic.flatMap { exotic(it, seat) } + stakes.rackAt(Board.rackCell) + screen,
            outcome(state)?.lastWord(with = "${stakes.chips.getValue(seat).grouped} chips") ?: called(seat),
            listOf(Fact("Race", "${if (isOver) racesRun else race}")) + stakes.facts,
            board = PrintedBoard.HORSE_RACING,
            ask = if (stage == Stage.BETTING && seat in stakes.awaited) "Place your bets" else "",
        )
    }

    /** Its number, unless that is picked, its name and the three bets on it alone. */
    private fun HorseRacingState.row(horse: Int, seat: Seat): List<PileView> {
        val name = field.horses[horse]
        val bets = Kind.straight.flatMap { kind ->
            val bet = Bet(kind, listOf(horse))
            val odds = field.odds(bet)

            listOf(
                Panel(PanelMake.ODDS, "$odds").at(Board.oddsCell(kind, horse), Board.odds(kind, horse)),
                stakes.spot(seat, Board.spot(kind, horse), "$name to ${kind.label.lowercase()}, $odds", Board.spotCell(kind, horse), listOf(bet)).glowing(won(bet)),
            )
        }

        return bets + Panel(PanelMake.ENTRY, name).at(Board.nameCell(horse), Board.name(horse)) +
            PileView(Board.number(horse, seat), name, PileLayout.STACK, listOfNotNull(cloth(horse).takeIf { horse !in picks.getValue(seat) }), Board.numberCell(horse), kind = PieceKind.TOKEN, playsAtTouch = true)
    }

    private fun HorseRacingState.pick(at: Int, horse: Int?, seat: Seat): PileView {
        val isRight = horse != null && horse == order.getOrNull(at)

        return PileView(Board.pick(at, seat), "Pick ${at + 1}", PileLayout.STACK, listOfNotNull(horse?.let(::cloth)), Board.pickCell(at), kind = PieceKind.TOKEN, playsAtTouch = true).glowing(isRight)
    }

    /** With the odds of what [seat] would bet on there, once it has picked that. */
    private fun HorseRacingState.exotic(kind: Kind, seat: Seat): List<PileView> {
        val bet = bet(kind, seat)
        // The others' are on picks of their own
        val shows = (stakes.bets.values + stakes.before.values).flatMap { it.keys }.filter { it.kind == kind }.distinct()

        return listOf(
            Panel(PanelMake.ODDS, bet?.let { "${field.odds(it)}" }.orEmpty()).at(Board.oddsCell(kind), Board.odds(kind, seat)),
            stakes.spot(seat, Board.spot(kind), kind.label, Board.spotCell(kind), shows).glowing(bet != null && won(bet)),
        )
    }

    private fun PileView.glowing(isWon: Boolean) = if (isWon) copy(glow = mapOf(0 to Glow.WON)) else this

    internal fun cloth(horse: Int) = Token(TokenSheet.SADDLECLOTHS.picture(horse), "${horse + 1}")

    /** With a cheer for [seat] if it gained by a bet at long odds. */
    private fun HorseRacingState.called(seat: Seat): Notice = when (stage) {
        Stage.BETTING -> Notice(field.title)
        Stage.RUNNING -> Notice("No more bets")
        Stage.SETTLED -> Notice("${field.horses[order.first()]} wins", sound = Sound.CHEER.takeIf { stakes.hasGainedBy(seat) { field.odds(it).ratio >= LONG_SHOT } })
    }

    /** How many races have set off. */
    private val HorseRacingState.racesRun get() = last?.number ?: 0

    /** How the horses of this field came in, once they have, and that is known. */
    private val HorseRacingState.order: List<Int> get() = if (stage == Stage.SETTLED) last?.order.orEmpty() else emptyList()

    private fun HorseRacingState.won(bet: Bet) = order.isNotEmpty() && bet.wins(order)

    private fun HorseRacingState.runOnceReady(): HorseRacingState =
        if (stakes.awaited.isNotEmpty() || isOver) this else Random(seed).let { random ->
            val backed = stakes.bets.mapValues { (_, up) -> up.keys.flatMapTo(mutableSetOf()) { it.horses } }

            copy(last = field.run(race, random), backed = backed, seed = random.nextLong(), stage = Stage.RUNNING, stakes = stakes.closed())
        }

    /** A bet that wins comes back with what it won, since the horses it is on won't run again. */
    private fun HorseRacingState.settled(): HorseRacingState {
        val run = copy(stage = Stage.SETTLED)

        return run.copy(stakes = stakes.settle { _, bet, amount -> Settled(emptyMap(), if (run.won(bet)) amount + field.odds(bet).won(amount) else 0) })
    }

    /** With other horses to bet on, which nobody has yet, or picked. */
    private fun HorseRacingState.next(): HorseRacingState {
        val random = Random(seed)
        val ran = race * LANES

        return copy(
            seed = random.nextLong(),
            field = Field.drawn(titles[race % titles.size], List(LANES) { horses[(ran + it) % horses.size] }, random),
            picks = picks.mapValues { (_, own) -> own.map { null } },
            race = race + 1,
            stage = Stage.BETTING,
            stakes = stakes.copy(before = emptyMap(), last = stakes.last?.copy(paid = emptyMap())),
        )
    }
}
