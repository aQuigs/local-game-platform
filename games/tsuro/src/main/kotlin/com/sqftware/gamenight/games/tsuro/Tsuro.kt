package com.sqftware.gamenight.games.tsuro

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.serialization.Serializable

@Serializable
data class TsuroState(
    val rules: Rules,
    /** Feeds the next shuffle. */
    val seed: Long,
    val turn: Seat,
    /** The tiles that each seat holds, by their numbers. */
    val hands: List<List<Int>>,
    val pile: List<Int>,
    val laid: Map<Square, Tile> = emptyMap(),
    /** Where each stone stands that is on the board. */
    val stones: Map<Seat, Spot> = emptyMap(),
    /** Out are those whose stones have left it. */
    val contenders: Contenders = Contenders(hands.size),
    /** Who has the dragon tile, while anyone does. */
    val dragon: Seat? = null,
    val phase: Phase = Phase.Setting,
    val said: Notice? = null,
) {
    internal val seats: List<Seat> get() = contenders.seats

    /** The square in front of the stone of whoever's turn it is. */
    internal val facing: Square get() = stones.getValue(turn).square

    /** From [first] on around the table, the next one still in it who holds fewer tiles than they may. */
    internal fun lacking(first: Seat): Seat? = (listOf(first) + stones.keys.inTurnAfter(first)).firstOrNull { it in stones && hands[it.index].size < Tsuro.HELD }
}

@Serializable
sealed interface Phase {
    /** Everyone has yet to set their stone on a mark, in turn. */
    @Serializable
    data object Setting : Phase

    @Serializable
    data object Laying : Phase

    /** A tile has just been laid, which is seen to lie before any stone sets off. */
    @Serializable
    data object Laid : Phase

    /** The stones that touch the last tile go their ways. */
    @Serializable
    data class Walking(val walks: Map<Seat, Walk>) : Phase {
        /** Those who leave the board by it. */
        val left: Set<Seat> get() = walks.filterValues { it.ending != Ending.OPEN }.keys
    }

    /** Whoever sent others off may swap tiles for some of [theirs]. */
    @Serializable
    data class Swapping(val theirs: List<Int>) : Phase

    /** Tiles of those who are out are back in the pile, and everyone is yet to draw. */
    @Serializable
    data object Returned : Phase

    @Serializable
    data object Over : Phase
}

/** Tsuro: stones follow the paths of the tiles laid before them, and the last one on the board wins. */
object Tsuro : Game<TsuroState> {
    val bonus = RuleOption.Switch("tsuro.bonus", "Elimination bonus", default = false)
    val leaving = RuleOption.Switch("tsuro.leaving", "Go off the board by choice", default = false)

    override val name = "Tsuro"
    override val overview = "Lay a tile to carry your stone along its path, and others' stones along theirs. Whoever stays on the board longest wins."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = TsuroState.serializer()
    override val players = 2..8
    override val options = listOf(bonus, leaving, showMoves)
    override val category = GameCategory.BOARD
    override val isNiche = true
    override val inPlay = MidGame(14, deal = 48, seats = 4)
    override val hasHands = true
    override val wire = 273

    internal const val HELD = 3

    /** The dragon tile is only for so many players. */
    internal const val DRAGONS_FROM = 3

    internal val done = Move.Say("Done")

    internal val pile = PileId("pile")
    internal val dragon = PileId("dragon")

    /** The tiles of those just sent off, for whoever did that to swap for. */
    internal val theirs = PileId("theirs")

    internal fun hand(seat: Seat) = PileId("hand", seat)

    /** Where a stone lies until it is set on the board. */
    internal fun stone(seat: Seat) = PileId("stone", seat)

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long): TsuroState {
        val random = Random(seed)
        val tiles = (0 until Tile.COUNT).shuffled(random)
        val first = seats(players).random(random)

        return TsuroState(rules, random.nextLong(), first, tiles.take(players * HELD).chunked(HELD), tiles.drop(players * HELD), said = Notice("goes first", first))
    }

    override fun choices(state: TsuroState, seat: Seat): List<Choice<TsuroState>> = with(state) {
        if (seat != turn) return emptyList()

        when (phase) {
            Phase.Setting -> (MARKS - stones.values.toSet()).map { mark -> Move.Play(stone(seat), listOf(0), mark.id).then { set(mark) } }
            Phase.Laying -> allowed(seat).map { (position, tile) -> laying(position, tile).then { lay(position, tile) } }
            is Phase.Swapping -> hands[seat.index].indices.flatMap { mine ->
                phase.theirs.indices.map { other -> Move.Swap(hand(seat), mine, theirs, other).then { swapped(mine, other, phase) } }
            } + done.then { returned(phase.theirs) }
            Phase.Laid, is Phase.Walking, Phase.Returned, Phase.Over -> emptyList()
        }
    }

    override fun tries(state: TsuroState, seat: Seat): List<Try> =
        if (state.phase != Phase.Laying || seat != state.turn) emptyList() else state.ways(seat).map { (position, tile) -> Try(state.laying(position, tile)) { "That takes you off the board" } }

    private fun TsuroState.laying(position: Int, tile: Tile) = Move.Play(hand(turn), listOf(position), facing.pile, word = "Lay it", turn = tile.degrees)

    /** Each tile that [seat] holds, with its position there, each way that it can be turned. */
    private fun TsuroState.ways(seat: Seat): List<Pair<Int, Tile>> = hands[seat.index].flatMapIndexed { position, number -> (0..3).map { position to Tile(number, it) } }

    /** Those of them that it may lay: any whose path doesn't take it to the edge, or with none, or where it may leave by choice, all of them. */
    private fun TsuroState.allowed(seat: Seat): List<Pair<Int, Tile>> = ways(seat).let { ways -> ways.filter { (_, tile) -> rules[leaving] || walks(tile).getValue(seat).spots.last().isOnBoard }.ifEmpty { ways } }

    /** The ways of all stones that touch [tile], once whoever's turn it is lays it. */
    private fun TsuroState.walks(tile: Tile): Map<Seat, Walk> {
        val board = laid + (facing to tile)

        return stones.filterValues { it.square == facing }.let { touching -> touching.mapValues { (_, spot) -> board.walk(spot, touching.values - spot) } }
    }

    private fun TsuroState.set(mark: Spot): TsuroState {
        val now = copy(stones = stones + (turn to mark), turn = seats.inTurnAfter(turn).first(), said = null)

        return if (now.stones.size == hands.size) now.copy(phase = Phase.Laying) else now
    }

    internal fun TsuroState.lay(position: Int, tile: Tile): TsuroState = copy(
        hands = hands.with(turn, hands[turn.index].filterIndexed { at, _ -> at != position }),
        laid = laid + (facing to tile),
        phase = Phase.Laid,
        said = null,
    )

    private fun TsuroState.settingOff(): TsuroState {
        val walking = Phase.Walking(walks(laid.getValue(facing)))

        return copy(
            stones = stones.mapValues { (seat, spot) -> walking.walks[seat]?.spots?.last() ?: spot } - walking.left,
            contenders = contenders.without(walking.left),
            phase = walking,
        )
    }

    override fun onward(state: TsuroState): TsuroState? = with(state) {
        when (phase) {
            Phase.Laid -> settingOff()
            is Phase.Walking -> walked(phase)
            Phase.Returned -> drawn()
            else -> null
        }
    }

    /** Each stone is seen all the way, and then for a moment where it came to. */
    override fun pause(state: TsuroState): Duration = when (val phase = state.phase) {
        Phase.Laid -> 250.milliseconds
        is Phase.Walking -> phase.walks.values.maxOf { it.takes } + if (phase.left.isEmpty()) 150.milliseconds else 500.milliseconds
        else -> 900.milliseconds
    }

    /** Those who left the board give up their tiles, and the dragon with them. */
    private fun TsuroState.walked(walking: Phase.Walking): TsuroState {
        val left = walking.left
        if (left.isEmpty()) return drawn()

        val given = left.flatMap { hands[it.index] }
        val now = copy(hands = hands.mapIndexed { index, hand -> if (Seat(index) in left) emptyList() else hand }, said = farewell(walking))
        val next = if (dragon in left) now.copy(dragon = now.lacking(checkNotNull(dragon))) else now

        return when {
            next.isOver -> next.copy(pile = pile + given, phase = Phase.Over)
            rules[bonus] && hands.size >= DRAGONS_FROM && turn in stones && given.isNotEmpty() && hands[turn.index].isNotEmpty() -> next.copy(phase = Phase.Swapping(given))
            else -> next.returned(given)
        }
    }

    private fun farewell(walking: Phase.Walking): Notice {
        val left = walking.left
        val how = if (left.all { walking.walks.getValue(it).ending == Ending.MET }) "run into each other" else if (left.size == 1) "goes off the board" else "go off the board"

        return if (left.size == 1) Notice(how, left.single(), Sound.BUST) else Notice("${left.named} $how", sound = Sound.BUST)
    }

    private fun TsuroState.swapped(mine: Int, other: Int, phase: Phase.Swapping): TsuroState {
        val hand = hands[turn.index]

        return copy(hands = hands.with(turn, hand.with(mine, phase.theirs[other])), phase = Phase.Swapping(phase.theirs.with(other, hand[mine])))
    }

    private fun TsuroState.returned(tiles: List<Int>): TsuroState = Random(seed).let { copy(pile = (pile + tiles).shuffled(it), seed = it.nextLong(), phase = Phase.Returned) }

    /** Everyone with fewer than three draws in turn, one tile at a time, the holder of the dragon first, and it is the next one's turn. */
    private fun TsuroState.drawn(): TsuroState {
        var now = this
        var next = lacking(dragon ?: turn)

        while (next != null && now.pile.isNotEmpty()) {
            now = now.copy(hands = now.hands.with(next, now.hands[next.index] + now.pile.first()), pile = now.pile.drop(1), dragon = now.dragon.takeIf { it != next })
            next = now.lacking(now.stones.keys.inTurnAfter(next).first())
        }

        val taker = next?.takeIf { now.dragon == null && hands.size >= DRAGONS_FROM }

        return if (now.isOver) now.copy(phase = Phase.Over)
        else now.copy(turn = stones.keys.inTurnAfter(turn).first(), dragon = taker ?: now.dragon, phase = Phase.Laying, said = taker?.let { Notice("takes the dragon tile", it) } ?: said)
    }

    /** Whether nobody else is left, or there is no tile left to lay. */
    private val TsuroState.isOver get() = stones.size < 2 || laid.size == Tile.COUNT

    /** Whoever stays longest is ahead, and those who go together, or are still there at the end, share a place. */
    override fun outcome(state: TsuroState): Outcome? = if (state.phase == Phase.Over) state.contenders.placed { 0 } else null

    override val stats: Stats<TsuroState> = Stats(
        count("Tiles laid") { seat -> before.phase == Phase.Laying && moveOf(seat) != null },
        sum("Tiles crossed") { seat -> crossed(seat) },
        most("Longest walk") { seat -> crossed(seat).takeIf { it > 0 } },
        sum("Others sent off") { seat -> if (before.turn == seat) ((after.contenders.out - before.contenders.out).flatten() - seat).size else 0 },
    )

    /** How many tiles this took the stone of [seat] across. */
    private fun Change<TsuroState>.crossed(seat: Seat) = if (before.phase == Phase.Laid) (after.phase as Phase.Walking).walks[seat]?.crossed ?: 0 else 0

    override fun view(state: TsuroState, seat: Seat): TableView = state.seenBy(seat)
}
