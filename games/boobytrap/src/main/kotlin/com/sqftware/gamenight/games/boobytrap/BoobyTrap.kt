package com.sqftware.gamenight.games.boobytrap

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Disc
import com.sqftware.gamenight.table.DiscSize
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.SpringTray
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.mostInARow
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** How often a player alone may spring the trap and still win. */
private const val SPRINGS_ALONE = 3

data class BoobyTrapState(
    val players: Int,
    val rules: Rules,
    val turn: Seat,
    val pack: Pack,
    /** How the tray still looks until everyone has seen the bar jump: as the pieces were dropped in, or with only the piece out after a take that springs. */
    val shown: Pack? = null,
    /** The disc that whoever's turn it is found held tight, by its place. */
    val held: Int? = null,
    /** How many passes in a row the whole table has made. */
    val passes: Int = 0,
    val kept: List<List<DiscSize>> = List(players) { emptyList() },
    val springs: List<Int> = List(players) { 0 },
    val discard: List<DiscSize> = emptyList(),
    /** Those that the last spring popped out, from where they lay. */
    val popped: List<SpringTray.Spot> = emptyList(),
    val said: Notice? = null,
) {
    val seats get() = seats(players)

    internal val isAlone get() = players == 1

    internal val penalty get() = rules.worth(DiscSize.LARGE)

    fun keptPoints(seat: Seat) = kept[seat.index].sumOf(rules::worth)

    fun score(seat: Seat) = keptPoints(seat) - springs[seat.index] * penalty

    /** Alone, how many more times the trap may spring, which is less than none once it has sprung too often. */
    internal val springsLeft get() = SPRINGS_ALONE - springs[0]

    internal val passesLeft get() = 2 * players - passes

    internal val isOver get() = shown == null && (pack.left <= players || isAlone && springsLeft < 0)

    internal val canPass get() = !isAlone && rules[BoobyTrap.passingOption] && passesLeft > 0
}

/** Booby Trap: knobbed discs are taken one by one from a tray whose spring-loaded bar presses them together, and whoever makes it jump is penalized. */
object BoobyTrap : Game<BoobyTrapState> {
    val pointsOption = RuleOption.Pick("boobytrap.points", "Points", WORTHS.keys.toList(), default = 1, words = WORTHS.mapValues { (_, worths) -> worths.map(Int::toString).listed() })
    val passingOption = RuleOption.Switch("boobytrap.passing", "Passing", default = true)
    val smallestOption = RuleOption.Switch("boobytrap.smallest", "Smallest first", default = false)

    override val name = "Booby Trap"
    override val players = 1..8
    override val options = listOf(pointsOption, passingOption, smallestOption)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(50)
    override val hasHands = false
    override val wire = 116

    internal val tray = PileId("tray")
    internal val discard = PileId("discard")

    internal fun kept(seat: Seat) = PileId("kept", seat)

    /** For the disc at [place], by where it is in the tray's pile, after the tray itself and the discs before it that are still there. */
    internal fun BoobyTrapState.take(place: Int) = Move.Play(tray, listOf(1 + pack.present.subList(0, place).count { it }), kept(turn), word = "Touch")

    override fun howToPlay(rules: Rules): List<Lesson> {
        val worths = DiscSize.entries.map { "${it.dye.word} ${rules.worth(it)}" }

        return paragraphs(
            "Take pieces out of the tray without springing the trap. A spring bar presses them all together, and taking one that is held tight can make it jump.",
            "On your turn, pick a piece and touch it. A loose one comes right out, and is yours. One that is held tight stays put, and then you take it anyway.",
            "With others, you may pass instead, even after finding a piece held tight, until the whole table has passed twice in a row. Then the next player has to take whatever piece they pick.".takeIf { rules[passingOption] },
            "All the yellow pieces go first, then the blue, then the red.".takeIf { rules[smallestOption] },
            "A piece you take is yours, worth points by its size: ${worths.listed()}. If the bar jumps a mark of the ruler or more, you spring the trap: you lose ${rules.worth(DiscSize.LARGE)}, and that piece is out of play, with any that pop out.",
            "The game ends when as many pieces are left as there are players, or fewer, and the highest score wins: points kept, less penalties. Alone, take all but one, springing the trap no more than three times.",
        )
    }

    override fun start(players: Int, rules: Rules, seed: Long) =
        BoobyTrapState(players, rules, seats(players).random(Random(seed)), Pack.slammed(seed), shown = Pack.dropped(seed), said = Notice("In go the pieces"))

    override fun choices(state: BoobyTrapState, seat: Seat): List<Choice<BoobyTrapState>> {
        if (seat != state.turn) return emptyList()
        // What was found held, and what last popped out, is gone with the next move
        val next = state.copy(held = null, popped = emptyList())
        val takes = state.held?.let { held -> listOf(Move.Say("Take").then { next.took(held) }) } ?: state.inReach.map { place -> state.take(place).then { next.touched(place) } }

        return takes + listOfNotNull(Move.Say("Pass").then { next.passed() }.takeIf { state.canPass })
    }

    private val BoobyTrapState.inReach: List<Int>
        get() {
            val left = pack.inTray

            return if (rules[smallestOption]) left.filter { sizeOf(it) == sizeOf(left.first()) } else left
        }

    private fun BoobyTrapState.touched(place: Int) = if (pack.isLoose(place)) took(place) else copy(held = place, said = Notice("finds a ${sizeOf(place).dye.word} piece held tight", turn))

    private fun BoobyTrapState.took(place: Int): BoobyTrapState {
        val size = sizeOf(place)
        val taken = pack.take(place)
        val next = copy(pack = taken.pack, passes = 0, kept = kept.with(turn, kept[turn.index] + size), said = Notice("takes a ${size.dye.word} piece", turn))

        // A take that springs looks like any other until the bar jumps, once everyone has seen the piece come out
        return if (taken.sprang) next.copy(shown = pack.without(listOf(place))) else next.ended()
    }

    private fun BoobyTrapState.passed(): BoobyTrapState {
        val next = copy(passes = passes + 1, turn = seats.inTurnAfter(turn).first())

        return next.copy(said = if (next.canPass) Notice("passes", turn) else Notice("must take one", next.turn))
    }

    override fun onward(state: BoobyTrapState): BoobyTrapState? {
        val shown = state.shown ?: return null
        if (shown.bar == SpringTray.PULLED) return state.copy(shown = null, said = Notice("goes first", state.turn))
        val popped = shown.inTray.filterNot(state.pack.present::get)
        val hand = state.kept[state.turn.index]
        val sprung = state.copy(
            shown = null,
            kept = state.kept.with(state.turn, hand.dropLast(1)),
            springs = state.springs.with(state.turn, state.springs[state.turn.index] + 1),
            discard = state.discard + hand.last() + popped.map(::sizeOf),
            popped = popped.map(shown::spot),
        )

        return sprung.copy(said = sprung.sprung(popped.size)).ended()
    }

    private fun BoobyTrapState.sprung(popped: Int): Notice {
        if (isAlone && springsLeft < 0) return Notice("springs the trap a fourth time, and loses", turn)
        val pops = if (popped > 0) ", and $popped pop${if (popped == 1) "s" else ""} out" else ""

        return Notice((if (isAlone) "springs the trap: ${listOf("no springs", "one spring", "two springs")[springsLeft]} left" else "springs the trap: -$penalty") + pops, turn)
    }

    /** On to the next turn, or the end. */
    private fun BoobyTrapState.ended() = when {
        isOver && isAlone && springsLeft >= 0 -> copy(said = Notice("You clear the tray"))
        isOver -> this
        else -> copy(turn = seats.inTurnAfter(turn).first())
    }

    override fun pause(state: BoobyTrapState) = if (state.shown?.bar == SpringTray.PULLED) 1.seconds else 400.milliseconds

    override fun outcome(state: BoobyTrapState) = if (state.isOver) placedByHighest(state.players) { state.score(it) } else null

    override val stats: Stats<BoobyTrapState> = Stats(
        atTheEnd("Points kept") { seat -> keptPoints(seat) },
        count("Traps sprung") { seat -> hasSprung(seat) },
        mostInARow("Most safe takes in a row") { seat ->
            when {
                hasSprung(seat) -> false
                added { it.kept[seat.index].size } > 0 && after.shown == null -> true
                else -> null
            }
        },
    )

    private fun Change<BoobyTrapState>.hasSprung(seat: Seat) = added { it.springs[seat.index] } > 0

    // Whether the trap springs only the host knows
    override fun showsAtOnce(move: Move, view: TableView) = false

    override fun view(state: BoobyTrapState, seat: Seat): TableView {
        val lying = state.shown ?: state.pack
        val spots = List(DISCS) { if (lying.present[it]) lying.spot(it) else null }
        val trayView = SpringTray(spots, lying.bar, state.held, state.popped)
        val facts = state.seats.flatMap { each ->
            val springs = state.springs[each.index]
            if (state.isAlone) {
                listOf(Fact("Springs left", "${maxOf(state.springsLeft, 0)}", setOf(each)))
            } else {
                listOfNotNull(Fact("Score", "${state.score(each)}", setOf(each)), Fact("Penalties", "-${springs * state.penalty}", setOf(each)).takeIf { springs > 0 })
            }
        }
        val isAsked = seat == state.turn && state.shown == null && !state.isOver

        return TableView(
            listOf(PileView(tray, "${lying.left} piece${if (lying.left == 1) "" else "s"} left", PileLayout.STACK, listOf(trayView) + spots.filterNotNull().map { Disc(it.size) }, kind = PieceKind.SPRING_TRAY)) +
                state.seats.map { PileView(kept(it), "", PileLayout.ROW, state.kept[it.index].map(::Disc), kind = PieceKind.DISC) } +
                PileView(discard, "Out", PileLayout.HEAP, state.discard.map(::Disc), kind = PieceKind.DISC),
            state.said,
            facts,
            ask = when {
                !isAsked -> ""
                state.held != null -> if (state.canPass) "Take it, or pass (passes left: ${state.passesLeft})" else "Take it"
                state.canPass -> "Pick a piece to take, or pass"
                else -> "Pick a piece to take"
            },
        )
    }
}

private fun Pack.spot(place: Int) = SpringTray.Spot(sizeOf(place), xs[place], ys[place])

/** What each size is worth, small first, by what a small one is. */
private val WORTHS = mapOf(1 to listOf(1, 2, 3), 5 to listOf(5, 10, 20))

internal fun Rules.worth(size: DiscSize) = WORTHS.getValue(this[BoobyTrap.pointsOption])[size.ordinal]
