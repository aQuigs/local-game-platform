package com.sqftware.gamenight.games.hive

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Repeats
import com.sqftware.gamenight.table.Resigning
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Talk
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import kotlinx.serialization.Serializable

@Serializable
data class HiveState(
    /** The seat that has the white tiles, and goes first. */
    val white: Seat,
    val rules: Rules,
    val swarm: Swarm = Swarm(),
    /** How many turns are over, those passed too. */
    val turns: Int = 0,
    /** Where the last tile went, which [rests] for a turn if it was moved there and not placed. */
    val last: Hex? = null,
    val rests: Boolean = false,
    val span: Span = Span.around(swarm),
    val seen: Repeats<Pair<Swarm, Seat>> = Repeats(),
    val talk: Talk = Talk(),
    /** Both seats, if it is a draw. */
    val winners: Set<Seat> = emptySet(),
    val said: Notice? = Notice("goes first", white),
) {
    val turn: Seat get() = if (turns % 2 == 0) white else white.other

    /** The kinds of tiles in this game. */
    val bugs: List<Bug> get() = Bug.entries.filter { bug -> Hive.expansions[bug]?.let { rules[it] } ?: true }

    fun left(seat: Seat, bug: Bug): Int = bug.each - swarm.stacks.values.sumOf { stack -> stack.count { it == Tile(bug, seat) } }

    /** Those that whoever's [turn] it is may place now. */
    val placeable: List<Bug> get() {
        val left = bugs.filter { left(turn, it) > 0 }

        return when {
            Bug.QUEEN !in left -> left
            turns / 2 >= Hive.QUEEN_BY - 1 -> listOf(Bug.QUEEN)
            turns < 2 && !rules[Hive.queenFirst] -> left - Bug.QUEEN
            else -> left
        }
    }

    val moves: Map<Hex, Set<Hex>> get() = if (swarm.queenOf(turn) == null) emptyMap() else swarm.moves(turn, last.takeIf { rests })

    val isStuck: Boolean get() = (placeable.isEmpty() || swarm.spots(turn).isEmpty()) && moves.isEmpty()
}

/** Hive: two seats lay and move tiles of insects, each its own way, to surround the other's queen bee. */
object Hive : Game<HiveState> {
    private val queen = Bug.QUEEN.word

    val expansions: Map<Bug, RuleOption.Switch> = mapOf(
        Bug.MOSQUITO to RuleOption.Switch("hive.mosquito", "Mosquito", default = false),
        Bug.LADYBUG to RuleOption.Switch("hive.ladybug", "Ladybug", default = false),
        Bug.PILLBUG to RuleOption.Switch("hive.pillbug", "Pillbug", default = false),
    )
    val queenFirst = RuleOption.Switch("hive.queen", "Queen bee on the first turn", default = false)

    override val name = "Hive"
    override val overview = "Chess with bugs and no board. Each kind of insect crawls, climbs or jumps its own way around the hive you both build, until one queen bee is surrounded."
    override val traits = Traits(Length.MEDIUM, Difficulty.MODERATE)
    override val serializer = HiveState.serializer()
    override val wire = 282
    override val players = 2..2
    override val options = expansions.values + queenFirst
    override val category = GameCategory.BOARD
    override val isNiche = true
    override val inPlay = recorded
    override val hasHands = false

    /** The turn by which a queen bee has to be placed. */
    internal const val QUEEN_BY = 4
    internal const val SIDES = 6

    fun reserve(seat: Seat) = PileId("reserve", seat)

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long) = HiveState(seats(players).random(Random(seed)), rules)

    override fun choices(state: HiveState, seat: Seat): List<Choice<HiveState>> {
        val talk = state.talk.choices(seat, state.turn, said = { talk, how -> state.copy(talk = talk, said = how) }, agreed = { state.drawn("It's a draw") })
        if (seat != state.turn || state.talk.isOffered) return talk

        val spots = state.swarm.spots(seat)
        val placed = state.placeable.flatMap { bug -> spots.map { place(state, bug, it).then { _ -> state.placed(bug, it) } } }
        val moved = state.moves.flatMap { (from, ways) -> ways.map { move(state.swarm, from, it).then { _ -> state.moved(from, it) } } }

        return placed + moved + talk
    }

    internal fun place(state: HiveState, bug: Bug, at: Hex) = Move.Play(reserve(state.turn), listOf(state.bugs.indexOf(bug)), at.pile)

    internal fun move(swarm: Swarm, from: Hex, to: Hex) = Move.Play(from.pile, listOf(swarm.stacks.getValue(from).lastIndex), to.pile)

    override fun outcome(state: HiveState): Outcome? = wonBy(state.winners)

    override val resigning = Resigning<HiveState>(room = { !it.talk.isOffered }) { state, by -> state.copy(winners = setOf(by)) }

    override val stats: Stats<HiveState> = Stats(
        count("Tiles placed") { seat -> (moveOf(seat) as? Move.Play)?.from == reserve(seat) },
        count("Tiles moved") { seat -> (moveOf(seat) as? Move.Play)?.let { it.from != reserve(seat) } },
        atTheEnd("Sides of the $queen taken") { seat -> swarm.around(seat) },
    )

    override fun view(state: HiveState, seat: Seat): TableView = state.view(seat)

    private fun HiveState.placed(bug: Bug, at: Hex) = after(swarm.with(Tile(bug, turn), at), at, isMoved = false)

    private fun HiveState.moved(from: Hex, to: Hex) = after(swarm.moved(from, to), to, isMoved = true)

    private fun HiveState.after(next: Swarm, at: Hex, isMoved: Boolean): HiveState {
        val after = passedOn().copy(swarm = next, last = at, rests = isMoved, span = span.showing(next), seen = seen.and(next.moored to turn, isFresh = !isMoved), said = null)
        val lost = seats(2).filter { next.around(it) == SIDES }

        return when {
            lost.size == 2 -> after.drawn("It's a draw, with both queen bees surrounded")
            lost.size == 1 -> lost.single().let { after.copy(winners = setOf(it.other), said = Notice("wins, with ${it.named}'s $queen surrounded", it.other, Sound.CHEER)) }
            after.seen.isDraw -> after.drawn(Repeats.DRAW)
            !after.isStuck -> after
            else -> after.passing()
        }
    }

    /** Nobody chooses to pass, so whoever can do nothing is passed over. */
    private fun HiveState.passing(): HiveState {
        val next = passedOn().copy(rests = false, said = Notice("can't place or move anything", turn))

        return if (next.isStuck) next.drawn("It's a draw, since nobody can place or move anything") else next
    }

    private fun HiveState.passedOn() = copy(turns = turns + 1, talk = Talk())

    private fun HiveState.drawn(how: String) = copy(winners = seats(2).toSet(), said = Notice(how))
}
