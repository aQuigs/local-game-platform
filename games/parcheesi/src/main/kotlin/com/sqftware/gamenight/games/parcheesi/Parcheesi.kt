package com.sqftware.gamenight.games.parcheesi

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.DieShape
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.Pawn
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tiebreaker
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.get
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.pawns
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.quarter
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sentBack
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import com.sqftware.gamenight.table.without
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.serialization.Serializable

@Serializable
data class ParcheesiState(
    /** Feeds each roll and moves on with it. */
    val seed: Long,
    val rules: Rules,
    val turn: Seat,
    /** Where each of every seat's pawns is, as its side counts. */
    val spots: List<List<Int>>,
    val dice: List<Int> = listOf(1, 1),
    /** What is under the dice, where that is played too. */
    val bottoms: List<Int> = emptyList(),
    val rolls: Int = 0,
    /** How many of these [turn] has rolled in a row. */
    val doublets: Int = 0,
    /** The numbers still to be played: those rolled, and once they are gone those they [earned]. */
    val left: List<Int> = emptyList(),
    val earned: List<Int> = emptyList(),
    /** The blockades of [turn] at each roll it has had, whose two may not make another together. */
    val blockades: List<Set<Int>> = emptyList(),
    /** Since the last roll. */
    val moved: Set<Pawn> = emptySet(),
    val said: Notice,
) {
    val seats get() = seats(spots.size)
    val hasWinner get() = spots.any { pawns -> pawns.all { it == HOME } }
    val isBonus get() = left.any { it !in Die.faces }
}

/** What the pawn at [index] of the seat to move can do: go [to] a spot, for the numbers it [uses]. */
internal data class Step(val index: Int, val to: Int, val uses: List<Int>)

/** Parcheesi: two dice, played one at a time, take pawns around the board and home, past blockades and safety spaces. */
object Parcheesi : Game<ParcheesiState> {
    val bonuses = RuleOption.Switch("parcheesi.bonuses", "Bonus moves", default = true)
    val penalty = RuleOption.Switch("parcheesi.penalty", "Third doublet penalty", default = true)
    val togetherOption = RuleOption.Switch("parcheesi.together", "Blockades move together", default = false)

    override val name = "Parcheesi"
    override val overview = "Race four pawns around the cross-shaped board. Land on others to send them back to the start, and team up two of yours to block the way."
    override val traits = Traits(Length.MEDIUM, Difficulty.MODERATE)
    override val serializer = ParcheesiState.serializer()
    override val players = 2..4
    override val options = listOf(bonuses, penalty, togetherOption)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(150)
    override val hasHands = false
    override val wire = 156

    internal val dice = PileId("dice")
    internal val roll = Move.Roll(dice)

    private const val PAWNS = 4
    private const val CAPTURE = 20
    private const val HOMECOMING = 10
    private const val THIRD = 3

    /** What enters a pawn. */
    private val FIVES = listOf(listOf(5), listOf(4, 1), listOf(3, 2))

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long): ParcheesiState {
        val random = Random(seed)
        val first = seats(players).random(random)

        return ParcheesiState(random.nextLong(), rules, first, List(players) { List(PAWNS) { START } }, said = Notice("goes first", first))
    }

    override fun choices(state: ParcheesiState, seat: Seat): List<Choice<ParcheesiState>> = with(state) {
        when {
            seat != turn || isPenalized -> emptyList()
            left.isEmpty() -> listOf(roll.then { rolled() })
            else -> steps().map { step -> moving(step).then { landed(step) } }
        }
    }

    override fun premoves(state: ParcheesiState, seat: Seat): List<Premove> = if (seat == state.turn) emptyList() else listOf(Premove(roll))

    override fun waitingOn(state: ParcheesiState, able: Set<Seat>) = if (state.hasWinner) able else setOf(state.turn)

    /** What nobody can play is lost, once it has been seen. */
    override fun onward(state: ParcheesiState): ParcheesiState? = with(state) {
        when {
            isPenalized -> penalized()
            isStuck -> copy(left = emptyList()).settled().run { if (isStuck) copy(said = Notice("can't go ${left.words}", turn)) else this }
            else -> null
        }
    }

    override fun pause(state: ParcheesiState) = 1600.milliseconds

    override fun outcome(state: ParcheesiState) = if (state.hasWinner) placedByHighest(state.spots.size, Tiebreaker("pawns farther along") { state.spots[it.index].sum() }) { state.home(it) } else null

    override val stats: Stats<ParcheesiState> = Stats(
        atTheEnd("Pawns home") { seat -> home(seat) },
        sum("Captures") { seat -> if (this.seat == seat) sentBack().count { it.seat != seat } else null },
        sum("Sent back to START") { seat -> sentBack().count { it.seat == seat } },
        count("Doublets") { seat -> moveOf(seat) == roll && after.doublets > 0 },
        count("Nowhere to go") { seat -> moveOf(seat) == roll && after.isStuck },
        count("Bonus moves") { seat -> before.isBonus && moveOf(seat) is Move.Play },
    )

    private fun Change<ParcheesiState>.sentBack() = before.spots.sentBack(after.spots, START)

    private fun ParcheesiState.home(seat: Seat) = spots[seat.index].count { it == HOME }

    /** The seats go around the table as their colors go around the board. */
    private fun ParcheesiState.side(seat: Seat) = Side.entries[seat.quarter(spots.size)]

    private val ParcheesiState.isPenalized get() = doublets == THIRD && rules[penalty]

    private val ParcheesiState.isStuck get() = left.isNotEmpty() && !hasWinner && steps().isEmpty()

    /** Where a [spot] of [seat] is, which for one on the track is the same for every seat. */
    internal fun ParcheesiState.space(seat: Seat, spot: Int): PileId = side(seat).space(spot)

    private fun ParcheesiState.lying(): Map<PileId, List<Pawn>> = spots.pawns.groupBy { space(it.seat, spots[it]) }

    /** With any of the pawns that lie there. */
    private fun ParcheesiState.moving(step: Step): Move.Play {
        val from = spots[turn.index][step.index]

        return Move.Play(space(turn, from), spots[turn.index].filter { it == from }.indices.toList(), space(turn, step.to), most = 1)
    }

    /**
     * As many of the numbers left as can be played have to be, and with the bottoms of the dice all of them or none. Of two pawns on a space,
     * the one that goes is the one free to join any other, since nobody can tell them apart.
     */
    internal fun ParcheesiState.steps(): List<Step> {
        val ways = open().groupBy { it.uses.size + went(it).playable() }
        val most = ways.keys.maxOrNull() ?: return emptyList()

        return if (bottoms.isNotEmpty() && !isBonus && most < left.size) emptyList() else ways.getValue(most).sortedBy { step -> blockades.any { step.index in it } }.distinctBy { spots[turn.index][it.index] to it.to }
    }

    /** How many of the numbers left can be played, in the order that plays the most. */
    private fun ParcheesiState.playable(): Int {
        var most = 0

        for (step in open()) {
            most = maxOf(most, step.uses.size + went(step).playable())
            if (most == left.size) break
        }

        return most
    }

    /** What one of the numbers left can do, whatever that leaves for the others. A five that can enter a pawn has to. */
    private fun ParcheesiState.open(): List<Step> {
        val mine = spots[turn.index]
        val lying = lying()
        val five = FIVES.firstOrNull { left.containsAll(it) }

        fun isBlocked(spot: Int) = spot < HOME && lying[space(turn, spot)].orEmpty().size > 1
        fun isOpen(index: Int, spot: Int) = spot == HOME || lying[space(turn, spot)].orEmpty().all { if (it.seat == turn) setOf(index, it.index) !in blockades else !isSafe(spot) }

        if (five != null && START in mine && !isBlocked(0)) return listOf(Step(mine.indexOf(START), to = 0, five))

        return mine.indices.filter { mine[it] in 0 until HOME }.flatMap { index -> left.distinct().map { Step(index, mine[index] + it, listOf(it)) } }
            .filter { (index, to) -> to <= HOME && (mine[index] + 1..to).none(::isBlocked) && isOpen(index, to) }
    }

    /** Whoever else is where a [step] goes is sent back. */
    private fun ParcheesiState.caught(step: Step): List<Pawn> = lying()[space(turn, step.to)].orEmpty().filter { it.seat != turn }

    private fun ParcheesiState.went(step: Step): ParcheesiState {
        val pawn = Pawn(turn, step.index)
        val caught = caught(step)
        val earns = if (rules[bonuses]) caught.map { CAPTURE } + listOf(HOMECOMING).filter { step.to == HOME } else emptyList()

        return copy(spots = caught.fold(spots) { now, other -> now.with(other, START) }.with(pawn, step.to), left = left.without(step.uses), earned = earned + earns, moved = moved + pawn)
    }

    private fun ParcheesiState.rolled(): ParcheesiState = Random(seed).let { random -> rolled(List(2) { Die.faces.random(random) }).copy(seed = random.nextLong()) }

    /** For tests and How to play, which need to know the dice. */
    internal fun ParcheesiState.rolled(dice: List<Int>): ParcheesiState {
        val mine = spots[turn.index]
        val pairs = mine.indices.filter { mine[it] in 0 until HOME }.groupBy { mine[it] }.values.filter { it.size > 1 }.map { it.toSet() }
        val rolled = copy(dice = dice, rolls = rolls + 1, doublets = if (dice.distinct().size == 1) doublets + 1 else 0, blockades = if (rules[togetherOption]) emptyList() else blockades + pairs, moved = emptySet())
        val bottoms = if (rolled.doublets > 0 && !rolled.isPenalized && rules[bonuses] && START !in mine) dice.map { Die.faces.last + Die.faces.first - it } else emptyList()
        val now = rolled.copy(bottoms = bottoms, left = if (rolled.isPenalized) emptyList() else dice + bottoms)
        val what = when {
            now.doublets == 0 -> dice.words
            now.isPenalized -> "double ${dice.first()}s, a third doublet"
            now.bottoms.isEmpty() -> "double ${dice.first()}s"
            else -> "double ${dice.first()}s, with ${bottoms.first()}s under them"
        }

        return now.copy(said = Notice("rolls $what${if (now.isStuck) ", and can't move" else ""}", turn))
    }

    internal fun ParcheesiState.landed(step: Step): ParcheesiState {
        val caught = caught(step).firstOrNull()?.let { " and sends ${it.seat.named} back to START" }.orEmpty()
        val what = when {
            spots[turn.index][step.index] == START -> "enters a pawn"
            step.to == HOME -> "gets a pawn HOME"
            else -> "goes ${step.uses.sum()}"
        }
        val now = went(step).settled()

        return now.copy(said = Notice("$what$caught${if (now.isStuck) ", but can't go ${now.left.words}" else ""}", turn))
    }

    /** What was earned is played once the dice are, and a doublet rolls again after that. */
    private fun ParcheesiState.settled(): ParcheesiState = when {
        left.isNotEmpty() || hasWinner -> this
        earned.isNotEmpty() -> copy(left = earned, earned = emptyList())
        doublets > 0 -> this
        else -> ended()
    }

    private fun ParcheesiState.ended() = copy(turn = seats.inTurnAfter(turn).first(), doublets = 0, blockades = emptyList())

    /** The pawn nearest HOME, but not in it, goes back. */
    private fun ParcheesiState.penalized(): ParcheesiState {
        val nearest = spots.pawns.filter { it.seat == turn && spots[it] in 0 until HOME }.maxByOrNull { spots[it] } ?: return ended().copy(said = Notice("loses the turn for a third doublet", turn))

        return ended().copy(spots = spots.with(nearest, START), said = Notice("puts a pawn back in START for a third doublet", turn))
    }

    private val List<Int>.words get() = map(Int::toString).listed()

    /** With the side of [seat] near it, and so its START at the right. */
    override fun view(state: ParcheesiState, seat: Seat): TableView = with(state) {
        val turned = (-side(seat).ordinal).mod(Side.entries.size)
        val steps = steps()
        val lying = lying()
        val board = (seats.flatMap { each -> spots[each.index].map { each to it } } + steps.map { turn to it.to }).distinctBy { (each, spot) -> space(each, spot) }.map { (each, spot) ->
            val id = space(each, spot)
            val pawns = lying[id].orEmpty()

            PileView(id, side(each).label(spot), PileLayout.SPREAD, pawns.map { side(it.seat).pawn }, id.place(turned), kind = PieceKind.TOKEN, glow = if (pawns.any { it in moved }) mapOf(0 to Glow.MOVED) else emptyMap())
        }

        TableView(
            board + thrown(),
            outcome(state)?.lastWord() ?: said,
            seats.flatMap { listOf(Fact(side(it).title, seats = setOf(it)), Fact("Home", "${home(it)}", setOf(it))) },
            board = PrintedBoard.PARCHEESI,
            ask = ask(steps),
            turned = turned,
        )
    }

    /** The numbers rolled, with those that have been played faded, and one more die for each bonus still to be. */
    private fun ParcheesiState.thrown(): PileView {
        val rolled = dice + bottoms
        val used = rolled.indices.filter { at -> rolled.take(at + 1).count { it == rolled[at] } > left.count { it == rolled[at] } }
        val bonuses = (left + earned).filter { it !in Die.faces }

        return PileView(
            Parcheesi.dice, "", PileLayout.ROW, rolled.map(::Die) + bonuses.map { OddDie(DieShape.CUBE, Dye.ORANGE, "+$it") },
            kind = PieceKind.DIE, faded = used.toSet(), rolls = rolled.map { rolls } + bonuses.map { 0 },
        )
    }

    private fun ParcheesiState.ask(steps: List<Step>): String {
        val then = if (earned.isEmpty()) "" else ", then ${earned.words} more"

        return when {
            steps.isEmpty() -> if (left.isEmpty() && doublets > 0 && !isPenalized && !hasWinner) "Roll again" else ""
            steps.first().to == 0 -> "Enter a pawn$then"
            isBonus -> "Go ${left.words} more"
            else -> "Go ${left.words}$then"
        }
    }
}
