package com.sqftware.gamenight.games.mexicantrain

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.dominoPile
import com.sqftware.gamenight.table.dots
import com.sqftware.gamenight.table.drawsFrom
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.goingOut
import com.sqftware.gamenight.table.hands
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.theLessTheBetter
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import com.sqftware.gamenight.table.tryAny
import com.sqftware.gamenight.table.views
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** The highest half of a tile, and so the number of the double the first round starts from. */
internal const val HIGHEST = 12

/** How many tiles a chicken foot takes on its double. */
private const val TOES = 3

@Serializable
data class MexicanTrainState(
    val hands: Map<Seat, List<Domino>>,
    val boneyard: List<Domino>,
    /** The double that every train starts from. */
    val engine: Domino,
    /** Each seat's, and the one that is everyone's, with the tile nearest the engine first. The three that go on from a chicken foot are trains of their own. */
    val trains: Map<PileId, List<Domino>>,
    /** Who has started this round. */
    val starter: Seat,
    /** Null once the round is over. */
    val turn: Seat?,
    val scores: Scores,
    val rules: Rules,
    /** Feeds the next deal. */
    val seed: Long,
    /** The seats on whose trains anyone may play. */
    val open: Set<Seat> = emptySet(),
    /** The trains that end in a double which has to be covered, the first of them before anything else is played. */
    val uncovered: List<PileId> = emptyList(),
    /** Whether the seat in turn has another tile to play for a double, on any train it may, before one has to be covered. */
    val playsAgain: Boolean = false,
    /** Whether the seat in turn has drawn. */
    val drew: Boolean = false,
    /** What the last move was, or how the round ended. */
    val notice: Notice? = null,
) {
    val round: Int get() = HIGHEST + 1 - engine.first
}

object MexicanTrain : Game<MexicanTrainState> {
    val roundsOption = RuleOption.Pick("train.rounds", "Rounds", choices = listOf(3, 5, 9, HIGHEST + 1), default = 5)
    val doublesOption = RuleOption.Switch("train.doubles", "Doubles have to be covered", default = true)
    val anywhereOption = RuleOption.Switch("train.anywhere", "Play anywhere after your double", default = false, onlyWith = { it[doublesOption] })
    val footOption = RuleOption.Switch("train.foot", "Chicken foot", default = false, onlyWith = { it[doublesOption] })

    override val name = "Mexican Train"
    override val overview = "Everyone builds a line of dominoes out from the hub in the middle. When you can't play, yours opens up to the others, and anyone can add to the Mexican Train."
    override val traits = Traits(Length.MEDIUM, Difficulty.MODERATE)
    override val serializer = MexicanTrainState.serializer()
    override val wire = 268
    override val category = GameCategory.TILES
    override val inPlay get() = recorded
    override val players = 2..8
    override val options = listOf(roundsOption, doublesOption, anywhereOption, footOption, showMoves)
    override val hasHands = true
    override val deals = true

    override fun howToPlay(rules: Rules): List<Lesson> = lessons(rules)

    internal val pass = Move.Say("Pass")

    /** Puts a marker on one's train. */
    internal fun opening(seat: Seat) = Move.Say("Open your train", listOf(train(seat)))

    val engine = PileId("engine")
    val boneyard = PileId("boneyard")
    val mexicanTrain = PileId("train")

    fun train(seat: Seat) = PileId("train", seat)

    fun hand(seat: Seat) = PileId("hand", seat)

    /** Whether a double takes a chicken foot. */
    internal val Rules.hasFeet: Boolean get() = this[doublesOption] && this[footOption]

    /** The trains that go on from a chicken foot at the end of [train], one from each of its toes. */
    internal fun toesOf(train: PileId): List<PileId> = (1..TOES).map { train.copy(name = "${train.name}$it") }

    /** The train whose chicken foot this one goes on from, if it does. */
    internal val PileId.foot: PileId? get() = if (name.last().isDigit()) copy(name = name.dropLast(1)) else null

    override fun start(players: Int, rules: Rules, seed: Long): MexicanTrainState {
        val random = Random(seed)
        val starter = seats(players).random(random)

        return deal(Domino(HIGHEST, HIGHEST), List(players) { emptyList() }, starter = starter, rules = rules, seed = random.nextLong()).dealtAgain()
    }

    /** A round from tiles as given, for [start] and for tests that need to know every one. */
    internal fun deal(engine: Domino, hands: List<List<Domino>>, boneyard: List<Domino> = emptyList(), starter: Seat = Seat(0), rules: Rules = Rules.DEFAULT, seed: Long = 0): MexicanTrainState {
        val everyone = seats(hands.size)

        return MexicanTrainState(
            everyone.associateWith { hands[it.index] },
            boneyard,
            engine,
            (everyone.map(::train) + mexicanTrain).associateWith { emptyList() },
            starter,
            turn = starter,
            scores = everyone.associate { setOf(it) to 0 },
            rules,
            seed,
        )
    }

    override fun choices(state: MexicanTrainState, seat: Seat): List<Choice<MexicanTrainState>> = when (state.turn) {
        null -> listOf(nextHand.together { state.nextRound() })
        seat -> state.plays(seat).ifEmpty { listOf(state.givingUp(seat)) }
        else -> emptyList()
    }

    override fun tries(state: MexicanTrainState, seat: Seat): List<Try> {
        if (seat != state.turn) return emptyList()

        val held = state.hands.getValue(seat)
        val allowed = state.allowed(seat)
        fun refusal(train: PileId) = when {
            train in allowed -> "That doesn't match"
            state.toCover == null -> "That train isn't open"
            state.rules.hasFeet -> "The chicken foot has to be finished first"
            else -> "The double has to be covered first"
        }

        return state.ends.map { train -> tryAny(hand(seat), held.size, train, word = held.goingOut ?: "Play") { refusal(train) } } + Try(state.givingUp(seat).move) { "You have a tile that fits" }
    }

    /** A tile for its own train: one that fits it where moves are shown, and any where they are not, so as not to tell. */
    override fun premoves(state: MexicanTrainState, seat: Seat): List<Premove> {
        val held = state.hands.getValue(seat)
        val own = state.told(state.ends.filter { it.seat == seat })

        return if (state.turn == null || seat == state.turn) emptyList() else held.flatMapIndexed { position, tile ->
            own.filter { !state.rules[showMoves] || tile.from(state.end(it)) != null }.map { Premove(state.playing(seat, position, it)) }
        }
    }

    override fun outcome(state: MexicanTrainState): Outcome? =
        if (state.turn == null && state.round >= state.rules[roundsOption]) state.scores.outcome(lowestWins = true) else null

    override fun meritOf(score: String) = theLessTheBetter(score)

    override val stats: Stats<MexicanTrainState> = Stats(
        count("Went out") { seat -> isRoundOver && after.hands.getValue(seat).isEmpty() },
        mostScored("Worst round", MexicanTrainState::scores),
        drawsFrom(boneyard, "Tiles drawn"),
        count("Trains opened") { seat -> moveOf(seat) == opening(seat) },
        count("On others' trains") { seat -> playedOn(seat)?.seat.let { it != null && it != seat } },
        count("Doubles played") { seat -> playedOn(seat)?.let { after.trains.getValue(it).last().isDouble } },
        rounds = Rounds("round", points = MexicanTrainState::scores) { isRoundOver },
    )

    private val Change<MexicanTrainState>.isRoundOver get() = starts { it.turn == null }

    /** The train that [seat] has just played on, if it has. */
    private fun Change<MexicanTrainState>.playedOn(seat: Seat): PileId? = (moveOf(seat) as? Move.Play)?.to

    // A tile is turned to match where it goes, which the table does not say
    override fun showsAtOnce(move: Move, view: TableView) = false

    override fun view(state: MexicanTrainState, seat: Seat): TableView {
        val isOver = state.turn == null
        val trains = state.laid.map { id ->
            val label = if (id.foot != null) "Branch" else if (id == mexicanTrain) name else "Train"

            dominoPile(id, label, PileLayout.CHAIN, state.trains[id].orEmpty(), id.foot?.let(PilePlace::Branch) ?: PilePlace.AtSeat).copy(chips = if (id.foot == null && id.seat in state.open) marker else emptyList())
        }
        val middle = listOf(dominoPile(engine, "Engine", PileLayout.STACK, listOf(state.engine)), dominoPile(boneyard, "Boneyard", PileLayout.STACK, state.boneyard.map { null }))
        val round = Fact("Round", "${state.round} of ${state.rules[roundsOption]}")
        val uncovered = state.toCover?.let { Fact("Cover the", "${state.trains.getValue(it).last()}") }
        val open = state.open.map { Fact("Open", seats = setOf(it)) }

        return TableView(state.hands.views(PieceKind.DOMINO, seat, isOver) + trains + middle, outcome(state)?.lastWord() ?: state.notice, listOfNotNull(round, uncovered) + state.scores.facts() + if (isOver) state.hands.facts() else open)
    }

    /** What lies on a train that is open. */
    internal val marker = listOf(5)

    private val MexicanTrainState.everyone get() = seats(hands.size)

    /** Every train, with the toes that no tile is on yet of each chicken foot still to be finished. */
    private val MexicanTrainState.laid: List<PileId> get() = (trains.keys + uncovered.flatMap { bare(it) }).sortedBy { it.name }

    /** The trains but for those that end in a chicken foot, from which others go on. */
    private val MexicanTrainState.ends: List<PileId> get() = laid.toSet().let { all -> all.filter { train -> toesOf(train).none { it in all } } }

    /** The half that a tile has to match to go on [train], which for a toe with none yet is its double's. */
    private fun MexicanTrainState.end(train: PileId): Int = (trains[train]?.lastOrNull() ?: train.foot?.let { trains.getValue(it).last() } ?: engine).second

    private fun MexicanTrainState.nextRound() = copy(engine = Domino(engine.first - 1, engine.first - 1), starter = everyone.inTurnAfter(starter).first()).dealtAgain()

    private fun MexicanTrainState.dealtAgain(): MexicanTrainState {
        val random = Random(seed)
        val each = when (everyone.size) {
            in 2..4 -> 15
            in 5..6 -> 12
            else -> 10
        }
        val tiles = (Domino.set(HIGHEST) - engine).shuffled(random)

        return deal(engine, tiles.hands(everyone.size, each), tiles.drop(everyone.size * each), starter, rules, random.nextLong()).copy(scores = scores, notice = Notice(if (round == 1) "goes first, picked at random" else "is next to go first", starter))
    }

    private fun MexicanTrainState.plays(seat: Seat): List<Choice<MexicanTrainState>> {
        val held = hands.getValue(seat)
        val allowed = told(allowed(seat))

        return held.flatMapIndexed { position, tile ->
            allowed.mapNotNull { train ->
                tile.from(end(train))?.let { turned -> playing(seat, position, train).then { played(seat, position, train, turned) } }
            }
        }
    }

    private fun MexicanTrainState.playing(seat: Seat, position: Int, train: PileId) = Move.Play(hand(seat), listOf(position), train, word = hands.getValue(seat).goingOut ?: "Play")

    /** The train that the next tile has to go on, for a double to be covered. */
    private val MexicanTrainState.toCover: PileId? get() = if (playsAgain) null else uncovered.firstOrNull()

    /** Where a tile can still go to cover the double that [train] ends in, or ended in. */
    private fun MexicanTrainState.bare(train: PileId): List<PileId> = if (rules.hasFeet) toesOf(train) - trains.keys else listOf(train).filter { trains.getValue(it).last().isDouble }

    /** The trains that [seat] may play on. */
    private fun MexicanTrainState.allowed(seat: Seat): List<PileId> = toCover?.let { bare(it) } ?: ends.filter { it.seat == null || it.seat == seat || it.seat in open }

    /** The bare toes of a foot all come to the same, so where moves are shown, the first of them stands for the rest. */
    private fun MexicanTrainState.told(ends: List<PileId>) = ends.distinctBy { train -> train.foot.takeIf { rules[showMoves] && train !in trains } ?: train }

    private fun MexicanTrainState.played(seat: Seat, position: Int, train: PileId, tile: Domino): MexicanTrainState {
        val kept = hands.getValue(seat).filterIndexed { at, _ -> at != position }
        val played = copy(
            hands = hands + (seat to kept),
            trains = trains + (train to trains[train].orEmpty() + tile),
            open = if (train.seat == seat) open - seat else open,
            playsAgain = tile.isDouble && rules[doublesOption] && rules[anywhereOption],
            drew = false,
        ).run { copy(uncovered = (uncovered + listOf(train).filter { tile.isDouble }).filter { bare(it).isNotEmpty() && canCover(it) }) }

        return when {
            kept.isEmpty() -> played.over(Notice("goes out", seat))
            played.playsAgain -> played.copy(notice = Notice("plays $tile and goes again", seat))
            train in played.uncovered -> played.copy(notice = Notice(if (rules.hasFeet) "plays $tile for a chicken foot" else "plays $tile and has to cover it", seat))
            else -> played.passedOn(Notice("plays $tile", seat))
        }
    }

    /** Whether the double at the end of [train] has to be covered, which it cannot once every tile of its number is laid. */
    private fun MexicanTrainState.canCover(train: PileId) = rules[doublesOption] && (hands.values.flatten() + boneyard).any { it.from(end(train)) != null }

    private fun MexicanTrainState.drawing(seat: Seat): Choice<MexicanTrainState> = Move.Flip(MexicanTrain.boneyard, hand(seat), "Draw a tile").then {
        copy(hands = hands + (seat to hands.getValue(seat) + boneyard.last()), boneyard = boneyard.dropLast(1), drew = true, notice = Notice("draws a tile", seat)).unlessBlocked()
    }

    /** Whether what has to be covered is a chicken foot with a toe already, for which nobody opens their train. */
    private val MexicanTrainState.isFootBegun get() = toCover?.let(::toesOf).orEmpty().any { it in trains }

    private fun MexicanTrainState.givingUp(seat: Seat): Choice<MexicanTrainState> =
        if (!drew && boneyard.isNotEmpty()) drawing(seat) else if (seat in open || isFootBegun) pass.then { passedOn(Notice("passes", seat)) } else opening(seat).then { copy(open = open + seat).passedOn(Notice("opens their train", seat)) }

    /** To the seat after the one in turn, which has done what [notice] says. */
    private fun MexicanTrainState.passedOn(notice: Notice) = copy(turn = everyone.inTurnAfter(checkNotNull(turn)).first(), playsAgain = false, drew = false, notice = notice).unlessBlocked()

    /** The round goes on while any tile fits any train: whoever cannot play opens theirs, so in the end it can be played on. */
    private fun MexicanTrainState.unlessBlocked(): MexicanTrainState {
        val numbers = ends.map { end(it) }

        return if (boneyard.isNotEmpty() || hands.values.flatten().any { tile -> numbers.any { tile.from(it) != null } }) this else over(Notice("Nobody can play, so the round is over"))
    }

    private fun MexicanTrainState.over(notice: Notice) = copy(turn = null, notice = notice, scores = scores.adding { side -> hands.getValue(side.single()).dots })
}
