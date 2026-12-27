package com.sqftware.gamenight.games.rummikub

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.NumberTile
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tiebreaker
import com.sqftware.gamenight.table.TileColor
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import com.sqftware.gamenight.table.tryAny
import com.sqftware.gamenight.table.views
import com.sqftware.gamenight.table.without
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** What a turn is played with: the tiles of its seat, and the sets on the table. */
@Serializable
data class Laying(val held: List<NumberTile>, val sets: Map<PileId, List<NumberTile>>)

@Serializable
data class RummikubState(
    val hands: Map<Seat, List<NumberTile>>,
    val pool: List<NumberTile>,
    /** In the order they lie on the table. In the middle of a turn, any may be no set yet, or empty. */
    val sets: Map<PileId, List<NumberTile>>,
    /** The seats that draw for the first turn, until it is settled, and what each has drawn. */
    val drawing: Set<Seat> = emptySet(),
    val drawn: Map<Seat, NumberTile> = emptyMap(),
    /** Who has that turn, until everyone has drawn their tiles. */
    val first: Seat? = null,
    /** Null before the first turn, and once the hand is over. */
    val turn: Seat?,
    /** As the turn began. */
    val began: Laying,
    /** The sets as each seat left them after its last turn. */
    val left: Map<Seat, Map<PileId, List<NumberTile>>> = emptyMap(),
    /** The seats that have laid their first sets. */
    val opened: Set<Seat>,
    /** How many seats in a row have neither played nor had a tile to draw. */
    val passes: Int = 0,
    val notice: Notice? = null,
    val handsPlayed: Int = 0,
    /** How many of those each seat has won. */
    val won: Scores,
    val scores: Scores,
    val rules: Rules,
    /** Feeds the next shuffle. */
    val seed: Long,
)

/** Rummikub: be rid of every tile, in sets on the table that anyone may take apart and put together anew. */
object Rummikub : Game<RummikubState> {
    val handsOption = RuleOption.Pick("rummikub.hands", "Hands in a game", choices = listOf(1, 2, 3, 4), default = 1)

    override val name = "Rummikub"
    override val overview = "Rummy with numbered tiles. Lay runs and groups on the table, and take apart everyone's sets to fit your last few in."
    override val traits = Traits(Length.MEDIUM, Difficulty.MODERATE)
    override val serializer = RummikubState.serializer()
    override val wire = 60
    override val players = 2..6
    override val options = listOf(handsOption, showMoves)
    override val category = GameCategory.TILES
    override val inPlay = MidGame(90)
    override val hasHands = true
    override val deals = true

    private const val DEALT = 14
    internal const val TO_OPEN = 30
    internal const val JOKER_POINTS = 30

    override fun howToPlay(rules: Rules) = lessons(rules)

    internal val done = Move.Say("Done")
    internal val goOut = Move.Say("Rummikub!")
    internal val startOver = Move.Say("Start over")
    internal val pass = Move.Say("Pass")
    internal const val NEW_SET = "New set"

    val pool = PileId("pool")

    fun hand(seat: Seat) = PileId("hand", seat)

    fun drawn(seat: Seat) = PileId("drawn", seat)

    fun set(number: Int) = PileId("set$number")

    /** Every tile twice and two jokers, or for more than four [players], every tile three times and four jokers. */
    fun tiles(players: Int): List<NumberTile> {
        val isBigger = players > 4
        val numbered = TileColor.entries.flatMap { color -> NumberTile.numbers.flatMap { number -> List(if (isBigger) 3 else 2) { NumberTile(color, number) } } }
        val jokers = listOf(NumberTile(TileColor.BLACK), NumberTile(TileColor.RED))

        return numbered + if (isBigger) jokers + jokers else jokers
    }

    override fun start(players: Int, rules: Rules, seed: Long): RummikubState = deal(List(players) { emptyList() }, rules = rules, seed = seed).drawingForTurn()

    /** A hand from tiles as given, for [start] and for tests that need to know every one. */
    internal fun deal(
        hands: List<List<NumberTile>>,
        pool: List<NumberTile> = emptyList(),
        sets: List<List<NumberTile>> = emptyList(),
        opened: Set<Seat> = emptySet(),
        rules: Rules = Rules.DEFAULT,
        seed: Long = 0,
    ): RummikubState {
        val everyone = seats(hands.size)
        val none = everyone.associate { setOf(it) to 0 }
        val laid = sets.withIndex().associate { (index, tiles) -> set(index + 1) to tiles }

        return RummikubState(everyone.associateWith { hands[it.index] }, pool, laid, turn = everyone.first(), began = Laying(hands.first(), laid), opened = opened, won = none, scores = none, rules = rules, seed = seed)
    }

    override fun choices(state: RummikubState, seat: Seat): List<Choice<RummikubState>> = when {
        state.drawing.isNotEmpty() -> if (seat in state.drawing - state.drawn.keys) listOf(Move.Flip(pool, drawn(seat), "Draw a tile").then { state.drawingFor(seat) }) else emptyList()
        state.first != null -> if (state.hands.getValue(seat).isEmpty()) listOf(Move.Flip(pool, hand(seat), "Draw $DEALT tiles").then { state.dealt(seat, state.first) }) else emptyList()
        state.turn == null -> listOf(nextHand.together { state.drawingForTurn() })
        seat == state.turn -> state.plays(seat) + state.endings(seat)
        else -> emptyList()
    }

    /** Only adding to a set, using one too soon and ending the turn can go wrong. All else that is legal is so whatever its player holds. */
    override fun tries(state: RummikubState, seat: Seat): List<Try> {
        if (seat != state.turn) return emptyList()

        val standing = state.standing
        val reached = state.reached(seat)
        val locked = standing.keys - reached.keys

        val moving = (standing + (hand(seat) to state.hands.getValue(seat))).filterValues { it.isNotEmpty() }.flatMap { (from, tiles) ->
            val adding = (standing.keys - from).map { to -> tryAny(from, tiles.size, to, most = tiles.size, always = true) { if (from in locked || to in locked) state.whyLocked else "That can't be part of that set" } }
            val splitting = if (from in locked) listOf(tryAny(from, tiles.size, state.spare, most = tiles.size - 1, word = NEW_SET, always = true) { state.whyLocked }) else emptyList()

            adding + splitting
        }
        val ending = if (state.isUntouched) null else state.ending(seat)
        val others = choices(state, seat).map { it.move }.filterNot { it is Move.Play && it.to in reached || it == ending }

        return moving + others.map { Try(it, always = it !is Move.Say) } + listOfNotNull(ending?.let { Try(it) { state.unready.orEmpty() } })
    }

    override fun onward(state: RummikubState): RummikubState? = if (state.drawing.isNotEmpty() && state.drawn.keys.containsAll(state.drawing)) state.drawnForTurn() else null

    override fun pause(state: RummikubState) = 2.seconds

    override fun outcome(state: RummikubState): Outcome? = when {
        state.handsPlayed < state.rules[handsOption] -> null
        state.rules[handsOption] == 1 -> state.scores.outcome()
        else -> placedByHighest(state.scores.size, Tiebreaker("more points") { state.scores.getValue(setOf(it)) }) { state.won.getValue(setOf(it)) }
    }

    override val stats: Stats<RummikubState> = Stats(
        count("Tiles drawn") { seat -> this.seat == seat && before.turn == seat && move is Move.Flip },
        sum("Tiles played") { seat -> played(seat)?.size },
        most("Most at once") { seat -> played(seat)?.size },
        sum("Jokers played") { seat -> played(seat)?.count { it.isJoker } },
        sum("Points left over") { seat -> if (isHandOver) after.hands.getValue(seat).points else 0 },
        rounds = Rounds("hand", points = RummikubState::scores) { isHandOver },
    )

    private val Change<RummikubState>.isHandOver get() = after.handsPlayed > before.handsPlayed

    /** The tiles of its own that [seat] has just left on the table for good, if it has. */
    private fun Change<RummikubState>.played(seat: Seat): List<NumberTile>? = if (this.seat == seat && (move == done || move == goOut)) before.laid else null

    override fun view(state: RummikubState, seat: Seat): TableView {
        fun pile(id: PileId, label: String, layout: PileLayout, tiles: List<NumberTile?>, glow: Map<Int, Glow> = emptyMap()) = PileView(id, label, layout, tiles, kind = PieceKind.NUMBER_TILE, glow = glow)

        val isOver = state.turn == null && state.drawing.isEmpty() && state.first == null
        val atSeats = if (state.drawing.isNotEmpty()) {
            state.everyone.map { pile(drawn(it), "", PileLayout.STACK, listOfNotNull(state.drawn[it])) }
        } else {
            // What its player has laid leaves room to be taken back
            (if (isOver) state.hands.mapValues { it.value.inOrder() } else state.hands).views(PieceKind.NUMBER_TILE, seat, isOver).map { it.copy(label = "Rack", gaps = if (seat == state.turn && it.id == hand(seat)) (it.pieces.size until state.began.held.size).toSet() else emptySet()) }
        }
        val before = if (seat == state.turn && state.laid.isNotEmpty()) state.began.sets else state.left[seat].orEmpty()
        val fresh = state.sets.values.flatten().without(before.values.flatten())
        val ask = if (seat == state.turn) state.ask else ""

        return TableView(
            atSeats + pile(pool, "Pool", PileLayout.STACK, state.pool.map { null }) + state.shown.map { (id, tiles) -> pile(id, "Set", PileLayout.JOINED, tiles, tiles.glow(fresh - before[id].orEmpty().toSet())) },
            // Beside its buttons, a seat that has begun its turn has little room
            if (ask.isEmpty() || state.isUntouched) state.notice else Notice(ask),
            if (state.rules[handsOption] > 1) state.won.facts("Won") + state.scores.facts() else if (isOver) state.scores.facts() else emptyList(),
            ask = if (state.isUntouched) ask else "",
        )
    }

    private val RummikubState.everyone get() = seats(hands.size)

    /** What the seat in turn has played so far. */
    private val RummikubState.laid get() = if (turn == null) emptyList() else began.held.without(hands.getValue(turn))

    private val RummikubState.standing get() = sets.filterValues { it.isNotEmpty() }

    /** Where the next set goes. */
    private val RummikubState.spare get() = sets.keys.firstOrNull { sets.getValue(it).isEmpty() } ?: generateSequence(1) { it + 1 }.map(::set).first { it !in sets }

    /** The sets there are, and where the next goes. */
    private val RummikubState.shown get() = if (turn == null) sets else spare.let { next -> (sets + (next to emptyList())).filter { (id, tiles) -> tiles.isNotEmpty() || id == next } }

    /** Whether nothing has been moved this turn, or all of it has been put back. */
    private val RummikubState.isUntouched get() = standing == began.sets

    private val RummikubState.isUnfinished get() = sets.values.any { it.isUnfinished }

    private val List<NumberTile>.isUnfinished get() = isNotEmpty() && asSet() == null

    /** What the first sets of the seat in turn are worth so far. */
    private val RummikubState.opening get() = (sets - began.sets.keys).values.sumOf { it.asSet()?.worth ?: 0 }

    private val RummikubState.isOpen get() = turn in opened || opening >= TO_OPEN

    /** What the seat in turn is told to do, until it could be done. */
    private val RummikubState.ask: String get() = when {
        isUntouched -> "${if (turn in opened) "Play" else "Lay $TO_OPEN"} or ${if (pool.isEmpty()) "pass" else "draw"}"
        !isUnfinished && !isOpen -> "$opening of $TO_OPEN points"
        else -> unready.orEmpty()
    }

    /** Why the turn can't end as the sets are now, if it can't. */
    private val RummikubState.unready: String? get() = when {
        isUnfinished -> "The pink tiles aren't a set yet"
        !isOpen -> "Your first sets need $TO_OPEN points. You have $opening"
        laid.isEmpty() -> "Play a tile of your own"
        else -> null
    }

    /** Why the sets that were on the table are not yet for the seat in turn to use. */
    private val RummikubState.whyLocked get() = if (isOpen) "You can use these from your next turn" else "First lay $TO_OPEN points of your own. You have $opening"

    private fun List<NumberTile>.glow(fresh: List<NumberTile>): Map<Int, Glow> =
        if (isUnfinished) indices.associateWith { Glow.THREATENED } else indices.filter { this[it] in fresh }.associateWith { Glow.MOVED }

    /** All the tiles are mixed, for everyone to draw one. */
    private fun RummikubState.drawingForTurn(): RummikubState {
        val random = Random(seed)

        return copy(
            hands = hands.mapValues { emptyList() },
            pool = tiles(hands.size).shuffled(random),
            sets = emptyMap(),
            drawing = everyone.toSet(),
            turn = null,
            left = emptyMap(),
            opened = emptySet(),
            passes = 0,
            notice = Notice("Draw a tile. The highest goes first"),
            seed = random.nextLong(),
        )
    }

    private fun RummikubState.drawingFor(seat: Seat) = copy(drawn = drawn + (seat to pool.last()), pool = pool.dropLast(1))

    private fun RummikubState.drawnForTurn(): RummikubState {
        val highest = drawing.groupBy { drawn.getValue(it).number ?: 0 }.maxBy { it.key }.value
        val first = highest.singleOrNull() ?: return copy(pool = highest.map(drawn::getValue) + pool, drawing = highest.toSet(), drawn = drawn - highest.toSet(), notice = Notice("It's a tie. Draw again"))

        val random = Random(seed)

        return copy(pool = tiles(hands.size).shuffled(random), drawing = emptySet(), drawn = emptyMap(), first = first, notice = Notice("drew the highest and goes first", first), seed = random.nextLong())
    }

    private fun RummikubState.dealt(seat: Seat, first: Seat): RummikubState {
        val dealt = copy(hands = hands + (seat to pool.takeLast(DEALT)), pool = pool.dropLast(DEALT))

        return if (dealt.hands.values.any { it.isEmpty() }) dealt else dealt.copy(first = null).turnTo(first)
    }

    /** The sets that [seat] may use. Until it has laid its first, it has only those. */
    private fun RummikubState.reached(seat: Seat) = if (seat in opened) standing else standing - began.sets.keys

    /** Tiles go from the rack or a set to another set or a new one, and those just laid back to the rack. */
    private fun RummikubState.plays(seat: Seat): List<Choice<RummikubState>> {
        val rack = hand(seat)
        val reached = reached(seat)
        val piles = reached + (rack to hands.getValue(seat))
        val next = spare
        val played = laid.groupingBy { it }.eachCount()

        fun laying(from: PileId, positions: List<Int>, to: PileId, most: Int = positions.size, word: String? = null) =
            if (most == 0) null else Move.Play(from, positions, to, most, word).then { made -> moved(seat, from, made.positions, to) }

        return piles.flatMap { (from, tiles) ->
            val all = tiles.indices.toList()
            // All of a set, moved, would be as it was
            val apart = laying(from, all, next, if (from == rack) tiles.size else tiles.size - 1, NEW_SET)
            val joined = (reached - from).map { (to, there) -> laying(from, all.filter { (there + tiles[it]).couldBeSet() }, to) }
            val back = if (from == rack) null else laying(from, all.groupBy(tiles::get).flatMap { (tile, at) -> at.take(played[tile] ?: 0) }.sorted(), rack)

            (joined + apart + back).filterNotNull()
        }
    }

    private fun RummikubState.moved(seat: Seat, from: PileId, positions: List<Int>, to: PileId): RummikubState {
        val rack = hand(seat)
        val piles = sets + (rack to hands.getValue(seat))
        val (taken, left) = piles.getValue(from).withIndex().partition { it.index in positions }
        val moved = piles + mapOf(from to left.map { it.value }, to to piles[to].orEmpty() + taken.map { it.value })

        return copy(hands = hands + (seat to moved.getValue(rack)), sets = (moved - rack).mapValues { (_, set) -> set.asSet()?.tiles ?: set.inOrder() }, notice = null)
    }

    private fun RummikubState.endings(seat: Seat): List<Choice<RummikubState>> {
        if (isUntouched) return listOf(if (pool.isEmpty()) pass.then { passed(seat) } else Move.Flip(Rummikub.pool, hand(seat), "Draw a tile").then { drawing(seat) })

        // Last what ends the turn, as whoever plays at random goes by
        return listOfNotNull(startOver.then { copy(hands = hands + (seat to began.held), sets = began.sets) }, ending(seat).then { played(seat) }.takeIf { unready == null })
    }

    private fun RummikubState.ending(seat: Seat) = if (hands.getValue(seat).isEmpty()) goOut else done

    private fun RummikubState.drawing(seat: Seat) =
        copy(hands = hands + (seat to hands.getValue(seat) + pool.last()), pool = pool.dropLast(1), notice = Notice("draws a tile", seat)).turnPassed(seat)

    private fun RummikubState.passed(seat: Seat): RummikubState {
        val passed = copy(passes = passes + 1, notice = Notice("passes", seat))
        val lowest = everyone.groupBy { hands.getValue(it).points }.minBy { it.key }.value

        return if (passed.passes < everyone.size) passed.turnPassed(seat) else passed.wonBy(lowest, Notice("Nobody can play. The lowest rack wins"))
    }

    private fun RummikubState.played(seat: Seat): RummikubState {
        val told = if (laid.size == 1) "plays the ${laid.single()}" else "plays ${laid.size} tiles"
        val played = copy(opened = opened + seat, passes = 0, notice = Notice(told, seat))

        return if (hands.getValue(seat).isEmpty()) played.wonBy(listOf(seat), Notice("goes out: Rummikub!", seat, Sound.CHEER)) else played.turnPassed(seat)
    }

    private val List<NumberTile>.points get() = sumOf { it.number ?: JOKER_POINTS }

    /** The others lose what they hold more than [winners], who share it. */
    private fun RummikubState.wonBy(winners: List<Seat>, notice: Notice): RummikubState {
        val lost = hands.mapValues { (_, held) -> held.points - hands.getValue(winners.first()).points }

        return copy(
            turn = null,
            sets = standing,
            notice = notice,
            handsPlayed = handsPlayed + 1,
            won = won.adding { if (it.single() in winners) 1 else 0 },
            scores = scores.adding { if (it.single() in winners) lost.values.sum() / winners.size else -lost.getValue(it.single()) },
        )
    }

    private fun RummikubState.turnPassed(seat: Seat) = copy(left = left + (seat to standing)).turnTo(everyone.inTurnAfter(seat).first())

    private fun RummikubState.turnTo(seat: Seat) = copy(turn = seat, sets = standing, began = Laying(hands.getValue(seat), standing))
}
