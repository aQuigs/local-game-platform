package com.sqftware.gamenight.games.popparade

import com.sqftware.gamenight.games.popparade.PopParadeState.Stage
import com.sqftware.gamenight.table.Choice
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
import com.sqftware.gamenight.table.PopDie
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tiebreaker
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.quarter
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

data class PopParadeState(
    /** Feeds the next pop, and moves on with it. */
    val seed: Long,
    val rules: Rules,
    val turn: Seat,
    /** Where each of every seat's pegs is, as its side counts. */
    val spots: List<List<Int>>,
    val die: PopDie,
    /** How often it has been popped. */
    val pops: Int = 0,
    val stage: Stage = Stage.POP,
    /** The holes of the pegs that moved last. */
    val moved: Set<PileId> = emptySet(),
    val said: Notice,
) {
    val seats get() = seats(spots.size)
    val hasWinner get() = spots.any { pegs -> pegs.all { it in FINISH } }

    fun finished(seat: Seat) = spots[seat.index].count { it in FINISH }

    /** What a turn waits for: a press of the bubble, its die to lie still, or a peg to be moved. */
    enum class Stage { POP, POPPING, MOVE }
}

/** What the seat to move can do: take its peg at [index] [to] a spot. */
internal data class Step(val index: Int, val to: Int)

/** Trouble, on its board of 1986: a die that pops in a bubble takes pegs once around the road to their Finish, and sends those of others back home. */
object PopParade : Game<PopParadeState> {
    val pegs = RuleOption.Pick("popparade.pegs", "Pegs each", choices = listOf(3, 4), default = 4)
    val isExact = RuleOption.Switch("popparade.exact", "Exact number to finish", default = true)
    val onesStartOthers = RuleOption.Switch("popparade.ones", "A 1 starts everyone else", default = false)

    override val name = "Trouble"
    override val players = 2..4
    override val options = listOf(pegs, isExact, onesStartOthers)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(200, deal = 2)
    override val hasHands = false
    override val wire = 105

    override fun howToPlay(rules: Rules) = paragraphs(
        "Be the first to get all ${if (rules[pegs] == 4) "four" else "three"} of your pegs from Home, once around the road and into your Finish.",
        "Press the bubble on your turn to pop the die, then move one of your pegs that many holes clockwise. If you can move, you have to. If you can't, your turn is over.",
        "Only a 6 gets a peg out of Home, onto your Start. Whatever you do with a 6, you pop again.",
        "A 1 moves nothing of yours. Instead, everyone else gets a peg from Home onto their Start, unless they have one there. If nobody can, you move 1 as usual.".takeIf { rules[onesStartOthers] },
        "Land on someone else's peg and it goes back Home. You can jump over pegs, but you can't land on one of your own.",
        "Once around, a peg turns down the lane of your color into your Finish, where nobody else can go. " +
            if (rules[isExact]) "You need the exact number to get to an open hole there, and can move farther in later." else "Any number that gets it there will do, and it goes as far in as it can.",
    )

    internal val bubble = PileId("bubble")
    internal val pop = Move.Say("Pop", at = listOf(bubble))

    override fun start(players: Int, rules: Rules, seed: Long): PopParadeState {
        val random = Random(seed)
        val first = seats(players).random(random)

        return PopParadeState(random.nextLong(), rules, first, List(players) { List(rules[pegs]) { HOME } }, PopDie.popped(random), said = Notice("goes first", first))
    }

    override fun choices(state: PopParadeState, seat: Seat): List<Choice<PopParadeState>> = when {
        seat != state.turn -> emptyList()
        state.stage == Stage.POP -> listOf(pop.then { state.popped() })
        else -> state.steps().map { step -> state.moving(step).then { state.landed(step) } }
    }

    override fun premoves(state: PopParadeState, seat: Seat): List<Premove> = if (seat == state.turn) emptyList() else listOf(Premove(pop))

    override fun waitingOn(state: PopParadeState, able: Set<Seat>) = if (state.stage == Stage.POPPING) setOf(state.turn) else able

    override fun onward(state: PopParadeState): PopParadeState? = with(state) {
        when {
            stage != Stage.POPPING -> null
            die.face == 1 && rules[onesStartOthers] && starting.isNotEmpty() -> othersStarted()
            steps().isEmpty() -> ended(Notice("pops a ${die.face} and can't move", turn))
            else -> copy(stage = Stage.MOVE, said = Notice("pops a ${die.face}", turn))
        }
    }

    /** The die has to lie still, and then to be read. */
    override fun pause(state: PopParadeState) = (state.die.millis + 500).milliseconds

    override fun outcome(state: PopParadeState) = if (state.hasWinner) placedByHighest(state.spots.size, Tiebreaker("pegs farther along") { state.spots[it.index].sum() }, score = state::finished) else null

    override val stats: Stats<PopParadeState> = Stats(
        atTheEnd("Pegs in Finish") { seat -> finished(seat) },
        sum("Sent others home") { seat -> if (moveOf(seat) is Move.Play) before.seats.sumOf { before.sentHome(it, after) } else null },
        sum("Sent home") { seat -> before.sentHome(seat, after) },
        count("Sixes popped") { seat -> moveOf(seat) == pop && after.die.face == 6 },
        count("Pops without a move") { seat -> before.turn == seat && before.stage == Stage.POPPING && after.stage == Stage.POP },
    )

    /** How many pegs of [seat] went back home on the way to [now]. */
    private fun PopParadeState.sentHome(seat: Seat, now: PopParadeState) = spots[seat.index].zip(now.spots[seat.index]).count { (from, to) -> from != HOME && to == HOME }

    /** The seats go around the table as their colors go around the board, from the one at the bottom left. */
    private fun PopParadeState.side(seat: Seat) = Side.entries[(Side.BLUE.ordinal + seat.quarter(spots.size)) % Side.entries.size]

    /** The hole that a peg of [seat] is in at a [spot], which on the road is the same for every seat. */
    internal fun PopParadeState.hole(seat: Seat, spot: Int, index: Int = 0) = PileId(side(seat).label(spot, index))

    private fun PopParadeState.moving(step: Step) = Move.Play(hole(turn, spots[turn.index][step.index], step.index), listOf(0), hole(turn, step.to))

    internal fun PopParadeState.steps(): List<Step> {
        val mine = spots[turn.index]

        fun from(spot: Int): Int? = when {
            spot == HOME -> START.takeIf { die.face == 6 }
            rules[isExact] || spot + die.face <= LAST -> (spot + die.face).takeIf { it <= FINISH.last }
            spot <= LAST -> FINISH.last { it !in mine }
            else -> null
        }

        return mine.mapIndexedNotNull { index, spot -> from(spot)?.takeIf { it !in mine }?.let { Step(index, it) } }
    }

    private fun PopParadeState.popped() = Random(seed).let { copy(die = PopDie.popped(it), seed = it.nextLong(), pops = pops + 1, stage = Stage.POPPING) }

    private fun PopParadeState.landed(step: Step): PopParadeState {
        val now = putting(turn, step.index, step.to)
        val what = when {
            spots[turn.index][step.index] == HOME -> "starts a peg"
            step.to in FINISH -> "gets a peg to Finish ${step.to - LAST}"
            else -> "goes ${die.face}"
        }

        return now.copy(moved = setOf(hole(turn, step.to))).ended(Notice(what + sending(now), turn))
    }

    /** With that peg at a [spot], and that of anyone else who was there back home. */
    private fun PopParadeState.putting(seat: Seat, index: Int, spot: Int): PopParadeState {
        val hole = hole(seat, spot)

        return copy(spots = seats.map { each -> spots[each.index].mapIndexed { at, was -> if (each == seat && at == index) spot else if (hole(each, was, at) == hole) HOME else was } })
    }

    /** Whose pegs go back home on the way to [now], to end a notice with. */
    private fun PopParadeState.sending(now: PopParadeState) = seats.filter { sentHome(it, now) > 0 }.let { sent -> if (sent.isEmpty()) "" else " and sends ${sent.map { it.named }.listed()} home" }

    /** Whoever a 1 can start a peg for. Without any it has to move one, or a peg that needs a 1 to finish could wait for it forever. */
    private val PopParadeState.starting get() = (seats - turn).filter { HOME in spots[it.index] && START !in spots[it.index] }

    private fun PopParadeState.othersStarted(): PopParadeState {
        val now = starting.fold(this) { state, seat -> state.putting(seat, spots[seat.index].indexOf(HOME), START) }

        return now.copy(moved = starting.map { hole(it, START) }.toSet()).ended(Notice("pops a 1, which starts a peg for ${starting.map { it.named }.listed()}${sending(now)}", turn))
    }

    private fun PopParadeState.ended(said: Notice) = copy(turn = if (die.face == 6 || hasWinner) turn else seats.inTurnAfter(turn).first(), stage = Stage.POP, said = said)

    /** A peg stands taller than the empty hole it is put in, which only the host's view makes room for. */
    override fun showsAtOnce(move: Move, view: TableView) = false

    override fun view(state: PopParadeState, seat: Seat): TableView = with(state) {
        val steps = if (stage == Stage.MOVE) steps() else emptyList()
        val standing = seats.flatMap { owner -> spots[owner.index].mapIndexed { index, spot -> pile(owner, spot, index, side(owner).peg) } }
        val holes = (standing + steps.map { pile(turn, it.to) }).distinctBy { it.id }

        TableView(
            listOf(PileView(bubble, "Bubble", PileLayout.STACK, listOf(die), BUBBLE, kind = PieceKind.PROP, rolls = listOf(pops))) + holes,
            outcome(state)?.lastWord() ?: said,
            seats.flatMap { listOf(Fact(side(it).title, seats = setOf(it)), Fact("Finish", "${finished(it)}", setOf(it))) },
            board = PrintedBoard.POPPER,
            ask = when {
                stage == Stage.POP && die.face == 6 && pops > 0 -> "Pop again"
                steps.isEmpty() -> ""
                steps.all { it.to == START } -> "Start a peg"
                steps.any { it.to == START } -> "Start a peg or go 6"
                else -> "Go ${die.face}"
            },
        )
    }

    /** A hole, with the [peg] that stands in it, if any. */
    private fun PopParadeState.pile(seat: Seat, spot: Int, index: Int = 0, peg: Token? = null): PileView {
        val hole = hole(seat, spot, index)

        return PileView(hole, hole.name, PileLayout.STACK, listOfNotNull(peg), side(seat).place(spot, index, isTaken = peg != null), kind = PieceKind.TOKEN, glow = if (hole in moved) mapOf(0 to Glow.MOVED) else emptyMap())
    }
}
