package com.sqftware.gamenight.games.abalone

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Orb
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Resigning
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Talk
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.partners
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.teamsAcross
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** A broadside move, made a marble at a time: the marbles that have gone the same [way] so far, [from] where they were. */
@Serializable
data class SideStep(val way: Hex, val from: List<Hex>)

@Serializable
data class AbaloneState(
    /** The seat that has the black marbles, and goes first. */
    val black: Seat,
    val marbles: Map<Hex, Seat>,
    val turn: Seat = black,
    /** Whose marbles lie in the gutter along each side, from its first place on. */
    val gutters: List<List<Seat>> = List(SIDES) { emptyList() },
    /** While another marble may yet follow those of a side step. */
    val stepping: SideStep? = null,
    /** Each hole that a marble moved into by the last move. Not one it left, whose glow on the empty hole would look like a piece of gold. */
    val moved: Set<Hex> = emptySet(),
    val talk: Talk = Talk(),
    /** Whoever has won, partners together, or both of two seats if it is a draw. */
    val winners: Set<Seat> = emptySet(),
    val said: Notice? = Notice("goes first", black),
    val players: Int = 2,
) {
    val teams: List<Set<Seat>> get() = if (players == 4) partners else seats(players).map(::setOf)

    /** [seat] and its partner, if it has one. */
    fun team(seat: Seat): Set<Seat> = teams.first { seat in it }

    fun color(seat: Seat): Dye = colors.getValue(players)[nth(seat)]

    /** How many sixths of a turn bring [seat]'s side of the board to the near one. */
    fun turned(seat: Seat): Int = nth(seat) * SIDES / players

    fun marblesOf(seat: Seat) = marbles.filterValues { it == seat }.keys

    /** How many marbles [seat]'s team has pushed off. With three players, whose marble it was does not tell who did, but where it lies does. */
    fun pushedOff(seat: Seat): Int = if (players == 3) kept(seat).sumOf { gutters[it].size } else gutters.sumOf { gutter -> gutter.count { it !in team(seat) } }

    /** The gutters where [seat] keeps what it pushes off, with three players: in front of it, and then the next, which is in front of nobody. */
    fun kept(seat: Seat): List<Int> = List(2) { (NEAR_SIDE - turned(seat) + it) % SIDES }

    private fun nth(seat: Seat) = (seat.index - black.index).mod(players)
}

/** The colors of so many players, in turn, as the game's own rules picture them. */
private val colors = mapOf(2 to listOf(Dye.BLACK, Dye.WHITE), 3 to listOf(Dye.BLACK, Dye.ORANGE, Dye.BLUE), 4 to listOf(Dye.BLACK, Dye.ORANGE, Dye.WHITE, Dye.PURPLE))

internal fun play(from: Hex, to: Hex) = Move.Play(from.pile, listOf(0), to.pile)

/** A move of a marble one [way]: it and those of its team ahead of it, [ours], push the line of others ahead of those, [theirs]. It is named by the hole [to]. */
private class Shove(val way: Hex, val ours: List<Hex>, val theirs: List<Hex>) {
    val to = ours.last() + way
    val move get() = play(ours.first(), to)
}

/** Where the marbles of two players start, row by row from the far side as black sees it: 1 for black, 2 for white. */
internal enum class Start(val word: String, val told: String, val rows: String) {
    STANDARD("Standard", "in rows on your own side", "22222 222222 ..222.. ........ ......... ........ ..111.. 111111 11111"),
    BELGIAN("Belgian daisy", "in two groups of seven, in corners across from each other", "22.11 222111 .22.11. ........ ......... ........ .11.22. 111222 11.22"),
    GERMAN("German daisy", "in two groups of seven, one row in from the corners", "..... 22..11 222.111 .22..11. ......... .11..22. 111.222 11..22 ....."),
}

/** Where those of more players do, by the order they play in, clockwise. */
private val startOf = mapOf(
    3 to "22.33 22..33 22...33 22....33 22.....33 2......3 ....... 111111 11111",
    4 to "3333. .333.4 ..33.44 .....444 222...444 222..... 22.11.. 2.111. .1111",
)

/** Abalone: seats push each other's marbles off a hexagonal board, in lines of up to three. With four, those across from each other are partners. */
object Abalone : Game<AbaloneState> {
    val startOption = RuleOption.Pick("abalone.start", "Start", Start.entries.indices.toList(), default = 0, words = Start.entries.associate { it.ordinal to it.word }, most = Start.entries.drop(1).associate { it.ordinal to 2 })

    override val name = "Abalone"
    override val overview = "Armies of marbles shove each other around a six-sided board. Push in lines of up to three, and be the first to knock six over the edge."
    override val traits = Traits(Length.MEDIUM, Difficulty.MODERATE)
    override val serializer = AbaloneState.serializer()
    override val wire = 115
    override val players = 2..4
    override val options = listOf(startOption)
    override val category = GameCategory.BOARD
    override val inPlay get() = recorded
    override val hasHands = false

    internal const val TO_WIN = 6
    private const val MOST = 3

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long): AbaloneState {
        val black = seats(players).random(Random(seed))
        val rows = startOf[players] ?: Start.entries[rules[startOption]].rows

        val marbles = holes.zip(rows.filter { it != ' ' }.toList()).mapNotNull { (hex, nth) -> nth.digitToIntOrNull()?.let { hex to black.after(players, steps = it - 1) } }.toMap()

        return AbaloneState(black, marbles, players = players)
    }

    override fun teams(players: Int, rules: Rules) = if (players == 4) teamsAcross(2, each = 2) else null

    override fun choices(state: AbaloneState, seat: Seat): List<Choice<AbaloneState>> {
        val stepping = state.stepping
        val talk = if (state.players > 2) emptyList() else state.talk.choices(seat, state.turn, said = { talk, how -> state.copy(talk = talk, said = how) }, agreed = { state.copy(winners = seats(2).toSet(), said = Notice("It's a draw")) })
        if (seat != state.turn || state.talk.isOffered) return talk
        if (stepping != null) return state.followers(stepping).map { from -> play(from, from + stepping.way).then { state.following(stepping, from) } } + stepping.done.then { state.passed() }

        return state.legal.map { shove -> shove.move.then { state.shoved(shove) } } + talk
    }

    /** Not where a partner's marble moves along, since the row would seem to be all of one color. */
    override fun showsAtOnce(move: Move, view: TableView): Boolean {
        if (move !is Move.Play || view.partners.isEmpty()) return true

        val (from, to) = listOf(move.from, move.to).map(holeOf::getValue)
        val along = (holes - to).filter { (it - from).distance + (to - it).distance == (to - from).distance }

        return along.all { view.pile(it.pile)?.pieces == view.pile(from.pile)?.pieces }
    }

    /** The first to push off enough wins, and with three, the others are placed by how near they came. */
    override fun outcome(state: AbaloneState): Outcome? = with(state) {
        if (players == 3 && winners.isNotEmpty()) placedByHighest(players) { if (it in winners) Int.MAX_VALUE else pushedOff(it) } else teams.wonBy(winners)
    }

    override val resigning = Resigning<AbaloneState>(room = { it.stepping == null && !it.talk.isOffered }) { state, by -> state.copy(winners = state.team(by)) }

    override val stats: Stats<AbaloneState> = Stats(
        count("Pushes") { seat -> this.seat == seat && before.team(seat).let { team -> before.marbles.filterValues { it !in team } != after.marbles.filterValues { it !in team } } },
        atTheEnd("Marbles pushed off") { seat -> pushedOff(seat) },
    )

    override fun view(state: AbaloneState, seat: Seat): TableView {
        val turned = state.turned(seat)
        val isDraw = state.winners.size == state.players

        fun marble(id: PileId, place: PilePlace.Cell, whose: Seat?, glow: Glow?) =
            PileView(id, "", PileLayout.STACK, listOfNotNull(whose?.let { Orb(state.color(it)) }), place, kind = PieceKind.OPAQUE_MARBLE, glow = listOfNotNull(glow).associateBy { 0 })

        val board = holes.map { hex ->
            val whose = state.marbles[hex]
            marble(hex.pile, hex.turned(turned).cell, whose, if (state.winners.isEmpty()) Glow.MOVED.takeIf { hex in state.moved } else Glow.WON.takeIf { !isDraw && whose in state.winners })
        }
        val off = state.gutters.flatMapIndexed { side, lying -> lying.mapIndexed { place, whose -> marble(PileId("gutter $side $place"), gutterCells[(side + turned) % SIDES][place], whose, null) } }
        val ask = if (state.stepping == null) "Choose a marble, then where it goes" else "Another, or Done"

        return TableView(board + off, state.said, state.facts, partners = state.team(seat) - seat, ask = ask, board = PrintedBoard.ABALONE)
    }

    private val AbaloneState.facts get() = teams.flatMap { team ->
        listOf(Fact(capitalized(team.map { color(it).word }.listed()), seats = team), Fact("Pushed off", "${pushedOff(team.first())} of $TO_WIN", team))
    }

    private val SideStep.done get() = Move.Say("Done", at = listOf((from.last() + way).pile))

    /** Each marble of [turn]'s each way, but off the board. It is at the back, so that nobody moves only their partner's. */
    private fun AbaloneState.shoves(): List<Shove> = team(turn).let { team ->
        marblesOf(turn).flatMap { from ->
            Hex.ways.map { way ->
                val ours = listOf(from) + from.line(way).takeWhile { marbles[it] in team }
                Shove(way, ours, ours.last().line(way).takeWhile { it in marbles && marbles[it] !in team }.toList())
            }
        }.filter { it.to.isOnBoard }
    }

    private val AbaloneState.legal get() = shoves().filter { isLegal(it) }

    /** It takes more marbles than theirs to push, at most three, and none of its team's behind those. */
    private fun AbaloneState.isLegal(shove: Shove) = with(shove) { ours.size <= MOST && theirs.size < ours.size && (theirs.isEmpty() || marbles[theirs.last() + way] !in team(turn)) }

    private fun AbaloneState.shoved(shove: Shove): AbaloneState {
        val moving = shove.ours + shove.theirs
        val (going, staying) = moving.map { it + shove.way }.partition { it.isOnBoard }
        val after = copy(
            marbles = marbles - moving.toSet() + going.associateWith { marbles.getValue(it - shove.way) },
            moved = going.toSet(),
            said = null,
        )
        val off = staying.singleOrNull() ?: return if (shove.ours.size == 1) after.stepped(SideStep(shove.way, shove.ours)) else after.passed()
        val whose = marbles.getValue(moving.last())
        val side = (if (players == 3) kept(turn) else sidesNear(off)).first { gutters[it].size < PLACES }

        return after.copy(gutters = gutters.mapIndexed { at, gutter -> if (at == side) gutter + whose else gutter }).passed(Notice("pushes off ${if (color(whose) == Dye.ORANGE) "an" else "a"} ${color(whose).word} marble", turn, Sound.DROP))
    }

    private fun AbaloneState.following(stepping: SideStep, from: Hex) =
        (from + stepping.way).let { to -> copy(marbles = marbles - from + (to to marbles.getValue(from)), moved = moved + to) }.stepped(stepping.copy(from = stepping.from + from))

    /** Its turn goes on while another marble beside those can follow them. */
    private fun AbaloneState.stepped(stepping: SideStep) = if (stepping.from.size < MOST && followers(stepping).isNotEmpty()) copy(stepping = stepping) else passed()

    /** The marbles of [turn]'s team beside those of [stepping], in a row with them and not along their way, that can go the same way. */
    private fun AbaloneState.followers(stepping: SideStep): List<Hex> {
        val (way, from) = stepping
        val beside = if (from.size == 1) from[0].beside - setOf(from[0] + way, from[0] - way) else (from[1] - from[0]).let { listOf(from[0] - it, from.last() + it) }

        return beside.filter { marbles[it] in team(turn) && (it + way).let { to -> to.isOnBoard && to !in marbles } }
    }

    private fun AbaloneState.passed(said: Notice? = this.said): AbaloneState {
        val next = copy(turn = turn.after(players), stepping = null, talk = Talk(), said = said)

        return when {
            pushedOff(turn) >= TO_WIN -> next.copy(winners = team(turn), said = Notice(if (players == 4) "and partner win" else "wins", turn, Sound.CHEER))
            next.legal.isNotEmpty() -> next
            players == 2 -> next.copy(winners = setOf(turn), said = Notice("wins, since ${color(next.turn).word} can't move", turn))
            // Never for long, since whoever has just moved can move back
            else -> next.passed(said ?: Notice("can't move", next.turn))
        }
    }
}
