package com.sqftware.gamenight.games.sorry

import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.PileOf
import com.sqftware.gamenight.cards.TableOf
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tiebreaker
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.quarter
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

/** A pawn of [seat], by its place among those it has. */
data class Pawn(val seat: Seat, val index: Int)

data class SorryState(
    /** Feeds the next shuffle, and moves on with it. */
    val seed: Long,
    val turn: Seat,
    /** Where each of every seat's pawns is, as its side counts. */
    val spots: List<List<Int>>,
    val table: TableOf<PrintedCard>,
    /** What is still to be moved of a 7, by another pawn than the one that [moved] last. */
    val left: Int = 0,
    val moved: Pawn? = null,
    val said: Notice,
) {
    val seats get() = seats(spots.size)
    val drawn get() = table[Sorry.card].singleOrNull()?.print
    val hasWinner get() = spots.any { pawns -> pawns.all { it == HOME } }
}

/**
 * What the pawn at [index] of the seat to move can do: go [by] so many, backward if that is less than none, [to] a spot. Where the card says no
 * number, it starts from its Start or [swaps] places with whoever is there.
 */
internal data class Step(val index: Int, val to: Int, val by: Int = 0, val swaps: Boolean = false)

/** Sorry!: cards take pawns around the board to their home, and send those of others back to their start. */
object Sorry : Game<SorryState> {
    val pawns = RuleOption.Pick("sorry.pawns", "Pawns each", choices = listOf(3, 4), default = 4)

    override val name = "Sorry!"
    override val players = 2..4
    override val options = listOf(pawns)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(90, deal = 2)
    override val hasHands = false
    override val wire = 82

    override fun howToPlay(rules: Rules) = paragraphs(
        "Be the first to get all ${if (rules[pawns] == 4) "four" else "three"} of your pawns from Start to Home.",
        "Draw a card on your turn and do what it says. If you can move, you have to, even if it hurts you. If you can't, your turn is over.",
        "Only a 1 or a 2 gets a pawn out of Start, onto the circle outside it. After a 2, draw again.",
        "Pawns go clockwise. A 4 goes backward, and a 10 can go back 1 instead. Once a pawn has backed up at least two spaces past its circle, it can go straight into its safety zone.",
        "Land on someone else's pawn and it goes back to its Start. You can jump over pawns, but you can't land on one of your own.",
        "Land on the triangle of a slide that isn't your color and you slide to its end. Every pawn in the way goes back to Start, even yours.",
        "Nobody else can enter your safety zone. You need the exact number to get Home.",
        "A 7 can be split between two pawns. An 11 can trade places with an opponent's pawn instead, and you can pass if you can't go 11 forward.",
        "With a Sorry! card, a pawn from your Start takes the place of any opponent's pawn on the track, and that one goes back to its Start.",
    )

    internal val pack = PileId("pack")
    internal val card = PileId("card")
    internal val discards = PileId("discards")
    internal val draw = Move.Flip(pack, card)
    internal val pass = Move.Say("Pass")

    /** There is one more 1 than of any other. */
    internal val cards = Print.sheets.getValue(Deck.PACE).flatMap { print -> List(if (print == Print.PACE_1) 5 else 4) { PrintedCard(print) } }

    override fun start(players: Int, rules: Rules, seed: Long): SorryState {
        val random = Random(seed)
        val first = seats(players).random(random)

        return deal(cards.shuffled(random), List(players) { List(rules[pawns]) { START } }, first, random.nextLong())
    }

    /** A game from a pack as given, whose last card is drawn first, for [start] and for tests that need to know every card. */
    internal fun deal(cards: List<PrintedCard>, spots: List<List<Int>>, first: Seat, seed: Long = 0, discarded: List<PrintedCard> = emptyList()): SorryState {
        // Sideways on the board, as it has places for them, and what is drawn large enough to read
        val piles = mapOf(
            pack to PileOf(cards, Faces.DOWN, "Pack", place = bare(30, 20, 8, 11).copy(turn = 90)),
            discards to PileOf(discarded, Faces.UP, "Discards", place = bare(30, 37, 8, 11).copy(turn = 270)),
            card to PileOf(emptyList<PrintedCard>(), Faces.UP, "Card", place = bare(24, 69, 20, 27)),
        )

        return SorryState(seed, first, spots, TableOf(piles), said = Notice("goes first", first))
    }

    override fun choices(state: SorryState, seat: Seat): List<Choice<SorryState>> = with(state) {
        if (seat != turn) return emptyList()
        if (drawn == null) return listOf(draw.then { drew() })

        val steps = steps()

        steps.map { step -> moving(step).then { landed(step) } } + listOfNotNull(pass.then { ended(Notice("passes", turn)) }.takeIf { steps.all { it.swaps } && drawn == Print.PACE_11 })
    }

    override fun premoves(state: SorryState, seat: Seat): List<Premove> = if (seat == state.turn) emptyList() else listOf(Premove(draw))

    override fun waitingOn(state: SorryState, able: Set<Seat>) = if (state.hasWinner) able else setOf(state.turn)

    override fun onward(state: SorryState): SorryState? = with(state) {
        when {
            isSliding -> slid()
            drawn == null -> if (table[pack].isEmpty()) reshuffled() else null
            steps().isEmpty() -> ended()
            else -> null
        }
    }

    /** A pawn is seen to land before it slides, and a card that does nothing long enough to be read. */
    override fun pause(state: SorryState) = if (state.isSliding) 500.milliseconds else 1600.milliseconds

    override fun outcome(state: SorryState) = if (state.hasWinner) placedByHighest(state.spots.size, Tiebreaker("pawns farther along") { state.spots[it.index].sum() }) { state.home(it) } else null

    override val stats: Stats<SorryState> = Stats(
        atTheEnd("Pawns home") { seat -> home(seat) },
        sum("Sent others back") { seat -> if (before.turn == seat) before.seats.filter { it != seat }.sumOf { sentBack(it) } else null },
        sum("Sent back to Start") { seat -> sentBack(seat) },
        count("Slides") { seat -> before.turn == seat && before.isSliding },
        count("Sorry! cards") { seat -> moveOf(seat) == draw && after.drawn == Print.PACE_SORRY },
        count("Nowhere to go") { seat -> moveOf(seat) == draw && after.steps().isEmpty() },
    )

    /** How many pawns of [seat] this sent back to Start. */
    private fun Change<SorryState>.sentBack(seat: Seat) = before.spots[seat.index].zip(after.spots[seat.index]).count { (from, to) -> from != START && to == START }

    private fun SorryState.home(seat: Seat) = spots[seat.index].count { it == HOME }

    /** The seats go around the table as their colors go around the board. */
    private fun SorryState.side(seat: Seat) = Side.entries[(Side.YELLOW.ordinal + seat.quarter(spots.size)) % Side.entries.size]

    private val SorryState.everyone get() = seats.flatMap { seat -> spots[seat.index].indices.map { Pawn(seat, it) } }

    private fun SorryState.spot(pawn: Pawn) = spots[pawn.seat.index][pawn.index]

    /** Which space of the track it is on, if it is on that. */
    private fun SorryState.square(pawn: Pawn) = spot(pawn).takeIf { it in TRACK }?.let(side(pawn.seat)::square)

    /** Whether the pawn that [moved][SorryState.moved] has yet to slide. */
    internal val SorryState.isSliding get() = moved?.let { side(it.seat).slide(spot(it)) > 0 } ?: false

    private fun SorryState.putting(pawn: Pawn, spot: Int) = copy(spots = spots.with(pawn.seat, spots[pawn.seat.index].mapIndexed { index, each -> if (index == pawn.index) spot else each }))

    /** Where [seat]'s pawns at a [spot] lie, which for one on the track is the same for every seat. */
    internal fun SorryState.pile(seat: Seat, spot: Int): PileId = side(seat).label(spot).let(::PileId)

    /** With any of the pawns that lie there. */
    private fun SorryState.moving(step: Step): Move.Play {
        val from = spots[turn.index][step.index]

        return Move.Play(pile(turn, from), spots[turn.index].filter { it == from }.indices.toList(), pile(turn, step.to), most = 1)
    }

    /** All that the card drawn lets its player do, or what is left of it. */
    internal fun SorryState.steps(): List<Step> {
        if (drawn == null || isSliding) return emptyList()

        val mine = spots[turn.index]
        val side = side(turn)
        val out = mine.indexOf(START)
        val starting = if (out < 0 || 0 in mine) emptyList() else listOf(Step(out, to = 0))
        val others = everyone.filter { it.seat != turn }.mapNotNull { square(it) }.map(side::spot)

        fun going(by: Int) = mine.indices.filter { mine[it] in BEHIND until HOME }.map { Step(it, side.after(mine[it], by), by) }.filter { it.to == HOME || it.to < HOME && it.to !in mine }

        return when (drawn) {
            Print.PACE_1, Print.PACE_2 -> starting + going(drawn.number)
            Print.PACE_4 -> going(-4)
            Print.PACE_7 -> if (left > 0) going(left).filter { it.index != moved?.index } else (1..6).flatMap(::going).filter { canFinish(it) } + going(7)
            Print.PACE_10 -> going(10) + going(-1)
            // Where both come to the same space, whoever is there goes back to Start
            Print.PACE_11 -> (going(11) + mine.indices.filter { mine[it] in TRACK }.flatMap { index -> others.map { Step(index, it, swaps = true) } }).distinctBy { it.index to it.to }
            Print.PACE_SORRY -> if (out < 0) emptyList() else others.map { Step(out, it) }
            else -> going(drawn.number)
        }
    }

    private val Print?.number get() = checkNotNull(this).word.toInt()

    /** Whether another pawn can go what this [step] leaves of a 7, once it has sent back any that it does. */
    private fun SorryState.canFinish(step: Step) = landed(step).let { if (it.isSliding) it.slid() else it }.steps().isNotEmpty()

    private fun SorryState.drew(): SorryState {
        val now = copy(table = table.moveTop(pack, 1, card), moved = null)
        val what = when (now.drawn) {
            Print.PACE_SORRY -> "a Sorry! card"
            Print.PACE_8, Print.PACE_11 -> "an ${now.drawn.number}"
            else -> "a ${now.drawn.number}"
        }

        return now.copy(said = Notice("draws $what${if (now.steps().isEmpty()) " and can't move" else ""}", turn))
    }

    private fun SorryState.landed(step: Step): SorryState {
        val pawn = Pawn(turn, step.index)
        val there = everyone.firstOrNull { it.seat != turn && pile(it.seat, spot(it)) == pile(turn, step.to) }
        val back = if (there == null) this else putting(there, if (step.swaps) side(there.seat).spot(side(turn).square(spot(pawn))) else START)
        val words = when {
            step.swaps -> "trades places with ${there?.seat?.named}"
            drawn == Print.PACE_SORRY -> "says Sorry! to ${there?.seat?.named}"
            else -> step.said + there?.let { " and sends ${it.seat.named} back to Start" }.orEmpty()
        }

        return back.putting(pawn, step.to).copy(left = if (drawn == Print.PACE_7 && left == 0) 7 - step.by else 0, moved = pawn, said = Notice(words, turn)).done()
    }

    private val Step.said get() = when {
        by == 0 -> "starts a pawn"
        to == HOME -> "gets a pawn Home"
        by < 0 -> "goes back ${-by}"
        else -> "goes $by"
    }

    /** To the end of the slide, past every pawn on it. */
    private fun SorryState.slid(): SorryState {
        val pawn = checkNotNull(moved)
        val side = side(pawn.seat)
        val from = spot(pawn)
        val end = from + side.slide(from)
        val path = (from + 1..end).map(side::square)
        val hit = everyone.filter { square(it) in path }
        val whose = hit.map { if (it.seat == turn) "their own pawn" else it.seat.named }.distinct()
        // With what it did where it landed, which was shown for a moment only
        val words = "${said.text}, then slides" + if (hit.isEmpty()) "" else " and sends ${whose.joinToString(" and ")} back to Start"

        return hit.fold(this) { state, other -> state.putting(other, START) }.putting(pawn, end).copy(said = Notice(words, turn, Sound.SLIDE)).done()
    }

    /** The card has been played, unless there is something left of it. */
    private fun SorryState.done() = if (isSliding || left > 0 || hasWinner) this else ended()

    private fun SorryState.ended(said: Notice = this.said) = copy(table = table.moveAll(card, discards), turn = if (drawn == Print.PACE_2) turn else seats.inTurnAfter(turn).first(), said = said)

    private fun SorryState.reshuffled(): SorryState {
        val random = Random(seed)

        return copy(table = table.moveAll(discards, pack).shuffle(pack, random), seed = random.nextLong(), said = Notice("The discards are shuffled into a new pack"))
    }

    /** A pawn stands taller than the empty space it is put on, which only the host's view makes room for. */
    override fun showsAtOnce(move: Move, view: TableView) = false

    override fun view(state: SorryState, seat: Seat): TableView = with(state) {
        val steps = steps()
        val lying = everyone.groupBy { pile(it.seat, spot(it)) }
        val spots = (everyone.map { it.seat to spot(it) } + steps.map { turn to it.to }).distinctBy { (seat, spot) -> pile(seat, spot) }.map { (seat, spot) ->
            val id = pile(seat, spot)
            val pawns = lying[id].orEmpty()
            val glow = if (moved in pawns) mapOf(0 to Glow.MOVED) else emptyMap()

            PileView(id, id.name, PileLayout.SPREAD, pawns.map { side(it.seat).pawn }, side(seat).place(spot, isTaken = pawns.isNotEmpty()), kind = PieceKind.TOKEN, glow = glow)
        }

        TableView(
            table.viewFor(seat) + spots,
            outcome(state)?.lastWord() ?: said,
            seats.flatMap { listOf(Fact(side(it).title, seats = setOf(it)), Fact("Home", "${home(it)}", setOf(it))) },
            deck = Deck.PACE,
            board = PrintedBoard.SLIDES,
            ask = if (steps.isEmpty()) "" else ask(),
        )
    }

    /** What the card says, which is in small print on it. */
    private fun SorryState.ask() = when {
        left > 0 -> "Move another pawn $left"
        drawn == Print.PACE_1 || drawn == Print.PACE_2 -> "Start a pawn or go forward ${drawn.number}"
        drawn == Print.PACE_4 -> "Go back 4"
        drawn == Print.PACE_7 -> "Go 7, or split it"
        drawn == Print.PACE_10 -> "Go forward 10 or back 1"
        drawn == Print.PACE_11 -> "Go 11, or trade places"
        drawn == Print.PACE_SORRY -> "Whose place do you take?"
        else -> "Go forward ${drawn.number}"
    }
}
