package com.sqftware.gamenight.games.abalone

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MidGame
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
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Talk
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random

/** A broadside move, made a marble at a time: the marbles that have gone the same [way] so far, [from] where they were. */
data class SideStep(val way: Hex, val from: List<Hex>)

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
    /** Both seats, if it is a draw. */
    val winners: Set<Seat> = emptySet(),
    val said: Notice? = Notice("goes first", black),
) {
    fun color(seat: Seat) = if (seat == black) Dye.BLACK else Dye.WHITE

    fun marblesOf(seat: Seat) = marbles.filterValues { it == seat }.keys

    /** How many of the other's marbles [seat] has pushed off. */
    fun pushedOff(seat: Seat) = gutters.sumOf { gutter -> gutter.count { it != seat } }
}

internal fun play(from: Hex, to: Hex) = Move.Play(from.pile, listOf(0), to.pile)

/** A move of a marble one [way]: it and those of its own ahead of it, [ours], push the line of the other's ahead of those, [theirs]. It is named by the hole [to]. */
private class Shove(val way: Hex, val ours: List<Hex>, val theirs: List<Hex>) {
    val to = ours.last() + way
    val move get() = play(ours.first(), to)
}

/** Where the marbles start, row by row from the far side as the black marbles' seat sees it. */
private enum class Start(val word: String, val told: String, val rows: String) {
    STANDARD("Standard", "in rows on your own side", "WWWWW WWWWWW ..WWW.. ........ ......... ........ ..BBB.. BBBBBB BBBBB"),
    BELGIAN("Belgian daisy", "in two groups of seven, in corners across from each other", "WW.BB WWWBBB .WW.BB. ........ ......... ........ .BB.WW. BBBWWW BB.WW"),
    GERMAN("German daisy", "in two groups of seven, one row in from the corners", "..... WW..BB WWW.BBB .WW..BB. ......... .BB..WW. BBB.WWW BB..WW ....."),
}

/** Abalone: two seats push each other's marbles off a hexagonal board, in lines of up to three. */
object Abalone : Game<AbaloneState> {
    val startOption = RuleOption.Pick("abalone.start", "Start", Start.entries.indices.toList(), default = 0, words = Start.entries.associate { it.ordinal to it.word })

    override val name = "Abalone"
    override val wire = 115
    override val players = 2..2
    override val options = listOf(startOption, showMoves)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(25, deal = 2)
    override val hasHands = false

    private const val TO_WIN = 6
    private const val MOST = 3

    override fun howToPlay(rules: Rules): List<Lesson> = paragraphs(
        "Push six of the other player's marbles off the board.",
        "You each start with 14 marbles ${Start.entries[rules[startOption]].told}.",
        "Black goes first. On your turn, move one, two or three of your marbles in a row one hole, all the same way: along the row, or sideways.",
        "Along the row, tap the marble at the back and then the hole the line moves into, or drag it there. To move only the front two of three, start from the middle one.",
        "Sideways, move one marble and then each other one beside it in the row, the same way, and tap Done.",
        "A line moving along its row pushes a shorter line of theirs: two against one, or three against one or two. There has to be an empty hole behind theirs, or the edge, where the last one goes off. Tap your back marble and then their first.",
        "Sideways moves never push, and you can't move your own marble off the board.",
        "On your turn you can offer a draw or resign.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): AbaloneState {
        val black = seats(players).random(Random(seed))
        val signs = Start.entries[rules[startOption]].rows.filter { it != ' ' }.toList()
        val whose = mapOf('B' to black, 'W' to black.other)

        return AbaloneState(black, holes.zip(signs).mapNotNull { (hex, sign) -> whose[sign]?.let { hex to it } }.toMap())
    }

    override fun choices(state: AbaloneState, seat: Seat): List<Choice<AbaloneState>> {
        val stepping = state.stepping
        val talk = state.talk.choices(seat, state.turn, said = { state.saying(it) }, ended = { winners, how -> state.copy(talk = Talk(), winners = winners, said = how) })
        if (seat != state.turn || state.talk.asked != null) return talk
        if (stepping != null) return state.followers(stepping).map { from -> play(from, from + stepping.way).then { state.following(stepping, from) } } + stepping.done.then { state.passed() }

        return state.legal.map { shove -> shove.move.then { state.shoved(shove) } } + talk
    }

    /** Every marble of [seat]'s each way, or while a side step goes on, each that has not moved to any empty hole beside it. */
    override fun tries(state: AbaloneState, seat: Seat): List<Try> {
        if (seat != state.turn || state.talk.asked != null) return emptyList()

        val stepping = state.stepping ?: return state.shoves().map { shove -> Try(shove.move) { state.refusal(shove).orEmpty() } }
        // Not those that have moved, which a tap on says Done
        val unmoved = state.ours - stepping.from.map { it + stepping.way }.toSet()

        return unmoved.flatMap { from -> from.beside.filter { it.isOnBoard && it !in state.marbles }.map { Try(play(from, it)) { "Only a marble in a row with it can follow it, the same way" } } }
    }

    override fun outcome(state: AbaloneState): Outcome? = wonBy(state.winners)

    override val stats: Stats<AbaloneState> = Stats(
        count("Pushes") { seat -> this.seat == seat && before.marbles.filterValues { it != seat } != after.marbles.filterValues { it != seat } },
        atTheEnd("Marbles pushed off") { seat -> pushedOff(seat) },
    )

    override fun view(state: AbaloneState, seat: Seat): TableView {
        val isTurned = seat != state.black
        val winner = state.winners.singleOrNull()

        fun marble(id: PileId, place: PilePlace.Cell, whose: Seat?, glow: Glow?) =
            PileView(id, "", PileLayout.STACK, listOfNotNull(whose?.let { Orb(state.color(it)) }), if (isTurned) place.turnedAround() else place, kind = PieceKind.OPAQUE_MARBLE, glow = listOfNotNull(glow).associateBy { 0 })

        val board = holes.map { hex ->
            val whose = state.marbles[hex]
            marble(hex.pile, hex.cell, whose, if (state.winners.isEmpty()) Glow.MOVED.takeIf { hex in state.moved } else Glow.WON.takeIf { winner != null && whose == winner })
        }
        val off = state.gutters.flatMapIndexed { side, lying -> lying.mapIndexed { place, whose -> marble(PileId("gutter $side $place"), gutterCells[side][place], whose, null) } }
        val facts = seats(2).map { Fact("${state.color(it).title} pushed off", "${state.pushedOff(it)} of $TO_WIN", setOf(it)) }
        val ask = if (state.stepping == null) "Choose a marble, then where it goes" else "Another, or Done"

        return TableView(board + off, state.talk.question(seat, state.turn) ?: state.said, facts, ask = ask, board = PrintedBoard.ABALONE)
    }

    private val SideStep.done get() = Move.Say("Done", at = listOf((from.last() + way).pile))

    private val AbaloneState.ours get() = marblesOf(turn)

    /** Each marble of [turn]'s each way, but off the board. */
    private fun AbaloneState.shoves(): List<Shove> = ours.flatMap { from ->
        Hex.ways.map { way ->
            val ours = listOf(from) + from.line(way).takeWhile { marbles[it] == turn }
            Shove(way, ours, ours.last().line(way).takeWhile { marbles[it] == turn.other }.toList())
        }
    }.filter { it.to.isOnBoard }

    private val AbaloneState.legal get() = shoves().filter { refusal(it) == null }

    private fun AbaloneState.refusal(shove: Shove): String? = when {
        shove.ours.size > MOST -> "At most three marbles move at once"
        shove.theirs.size >= shove.ours.size -> "It takes more marbles than theirs to push"
        shove.theirs.isNotEmpty() && marbles[shove.theirs.last() + shove.way] == turn -> "A marble of yours is in the way behind theirs"
        else -> null
    }

    private fun AbaloneState.shoved(shove: Shove): AbaloneState {
        val moving = shove.ours + shove.theirs
        val (going, staying) = moving.map { it + shove.way }.partition { it.isOnBoard }
        val after = copy(
            marbles = marbles - moving.toSet() + going.associateWith { marbles.getValue(it - shove.way) },
            moved = going.toSet(),
            said = null,
        )
        val off = staying.singleOrNull() ?: return if (shove.ours.size == 1) after.stepped(SideStep(shove.way, shove.ours)) else after.passed()
        val over = sideOf(off)
        val side = (0 until SIDES).sortedBy { minOf((it - over).mod(SIDES), (over - it).mod(SIDES)) }.first { gutters[it].size < PLACES }

        return after.copy(gutters = gutters.mapIndexed { at, gutter -> if (at == side) gutter + turn.other else gutter }).passed(Notice("pushes off a ${color(turn.other).word} marble", turn, Sound.DROP))
    }

    private fun AbaloneState.following(stepping: SideStep, from: Hex) =
        (from + stepping.way).let { to -> copy(marbles = marbles - from + (to to turn), moved = moved + to) }.stepped(stepping.copy(from = stepping.from + from))

    /** Its turn goes on while another marble beside those can follow them. */
    private fun AbaloneState.stepped(stepping: SideStep) = if (stepping.from.size < MOST && followers(stepping).isNotEmpty()) copy(stepping = stepping) else passed()

    /** The marbles of [turn]'s beside those of [stepping], in a row with them and not along their way, that can go the same way. */
    private fun AbaloneState.followers(stepping: SideStep): List<Hex> {
        val (way, from) = stepping
        val beside = if (from.size == 1) from[0].beside - setOf(from[0] + way, from[0] - way) else (from[1] - from[0]).let { listOf(from[0] - it, from.last() + it) }

        return beside.filter { marbles[it] == turn && (it + way).let { to -> to.isOnBoard && to !in marbles } }
    }

    private fun AbaloneState.passed(said: Notice? = this.said): AbaloneState {
        val next = copy(turn = turn.other, stepping = null, talk = Talk(), said = said)

        return when {
            pushedOff(turn) >= TO_WIN -> next.copy(winners = setOf(turn), said = Notice("wins", turn, Sound.CHEER))
            next.legal.isEmpty() -> next.copy(winners = setOf(turn), said = Notice("wins, since ${color(turn.other).word} can't move", turn))
            else -> next
        }
    }

    private fun AbaloneState.saying(next: Talk) = copy(talk = next, said = talk.heard(next, turn) ?: said)
}
