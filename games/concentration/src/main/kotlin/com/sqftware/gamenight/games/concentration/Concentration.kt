package com.sqftware.gamenight.games.concentration

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.countRemembering
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.mostInARow
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

/** Cards in a row: on an upright phone of the usual size, any more and they are narrower, any fewer and their rows are too many for its height. */
private const val ACROSS = 8

data class ConcentrationState(
    val table: Table,
    val rules: Rules,
    val turn: Seat,
    /** How many each seat has found, whose cards lie aside together, since the facts count them. */
    val pairs: List<Int>,
    /** Where the cards turned up this turn lie, the first first. */
    val turned: List<Int> = emptyList(),
    val misses: Int = 0,
    val said: Notice? = null,
) {
    val players: Int get() = pairs.size

    /** Every place a card was laid, as many as there are cards, since none leaves the table. */
    val places: IntRange get() = table.cards.indices

    val isOver: Boolean get() = places.all { table[Concentration.spot(it)].isEmpty() }

    val isPair: Boolean
        get() = turned.size == 2 && turned.map { table[Concentration.spot(it)].single() }.let { (one, other) ->
            one.rank == other.rank && (!rules[Concentration.sameColor] || one.suit.isRed == other.suit.isRed)
        }

    val isMiss: Boolean get() = turned.size == 2 && !isPair
}

/** Concentration: the whole pack lies face down, and players turn up two cards at a time to find pairs, remembering where each was. */
object Concentration : CardGame<ConcentrationState> {
    val sameColor = RuleOption.Switch("concentration.color", "Same color", default = false)
    val goAgain = RuleOption.Switch("concentration.again", "Go again", default = true)

    override val name = "Concentration"
    override val players = 1..6
    override val options = listOf(sameColor, goAgain)
    override val inPlay = MidGame(120, deal = 2)
    override val hasHands = false

    val taken = PileId("taken")

    fun spot(at: Int) = PileId("spot$at")

    override fun howToPlay(rules: Rules) = paragraphs(
        "Find the most pairs. Every card lies face down.",
        "On your turn, turn up any card, then another, for everyone to see. If they're the same rank" +
            "${if (rules[sameColor]) " and color, like the 7 of hearts and the 7 of diamonds" else ""}, they're a pair: take them${if (rules[goAgain]) " and go again" else ""}.",
        "If not, everyone gets a good look before they're turned back face down right where they lay, so remember them! " +
            if (rules[goAgain]) "Your turn ends there." else "Either way, your turn ends there.",
        "The game ends once every pair is taken. Alone, find them all with as few misses as you can.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): ConcentrationState {
        val random = Random(seed)

        return laidOut(standardDeck().shuffled(random), players, rules, first = seats(players).random(random))
    }

    /** A game with [cards] laid face down in rows from the far left, for [start] and for tests that need to know where each lies. */
    internal fun laidOut(cards: List<Card>, players: Int, rules: Rules = Rules.DEFAULT, first: Seat = Seat(0)): ConcentrationState {
        val piles = buildMap {
            cards.forEachIndexed { at, card -> put(spot(at), Pile(listOf(card), Faces.DOWN, "", place = cell(at, cards.size))) }
            put(taken, Pile(emptyList(), Faces.DOWN, "Cards taken", PileLayout.ASIDE))
        }

        return ConcentrationState(Table(piles), rules, first, List(players) { 0 }, said = Notice("goes first", first).takeIf { players > 1 })
    }

    /** Where the card [at] a place lies of so many [laid], with a last row that is short in the middle. */
    private fun cell(at: Int, laid: Int): PilePlace.Cell {
        val row = at / ACROSS

        return PilePlace.Cell(at % ACROSS + (ACROSS - minOf(ACROSS, laid - row * ACROSS)) / 2, row, Shade.BARE)
    }

    override fun table(state: ConcentrationState) = state.table

    override fun notice(state: ConcentrationState, seat: Seat): Notice? =
        outcome(state)?.lastWord(with = if (state.misses == 1) "1 miss" else "${state.misses} misses") ?: state.said

    override fun facts(state: ConcentrationState, seat: Seat): List<Fact> =
        if (state.players == 1) listOf(Fact("Misses", "${state.misses}", setOf(state.turn))) else seats(state.players).map { Fact("Pairs", "${state.pairs[it.index]}", setOf(it)) }

    override fun view(state: ConcentrationState, seat: Seat): TableView = super.view(state, seat).copy(
        ask = when {
            seat != state.turn || state.isOver || state.isMiss -> ""
            state.isPair -> "Take the pair"
            state.turned.isEmpty() -> "Turn up any card"
            else -> "Turn up another"
        },
    )

    override fun choices(state: ConcentrationState, seat: Seat): List<Choice<ConcentrationState>> = with(state) {
        when {
            seat != turn -> emptyList()
            isPair -> turned.map { at -> Move.Take(spot(at), taken).then { took() } }
            else -> places.filter { it !in turned && table[spot(it)].isNotEmpty() }.map { at -> Move.Flip(spot(at), spot(at)).then { turning(at) } }
        }
    }

    private fun ConcentrationState.turning(at: Int): ConcentrationState {
        val up = copy(table = table.turned(spot(at), Faces.UP), turned = turned + at)

        return when {
            up.isPair -> up.copy(said = Notice("finds a pair of ${table[spot(at)].single().rank.plural}", turn))
            up.isMiss -> up.copy(misses = misses + 1, said = Notice("misses", turn))
            else -> up
        }
    }

    private fun ConcentrationState.took() = copy(
        table = turned.fold(table) { lying, at -> lying.moveAll(spot(at), taken) },
        pairs = pairs.with(turn, pairs[turn.index] + 1),
        turned = emptyList(),
        turn = if (rules[goAgain]) turn else next,
        said = said.takeIf { rules[goAgain] },
    )

    /** Once everyone has had a good look at a miss, it is turned back where it lay. */
    override fun onward(state: ConcentrationState): ConcentrationState? = with(state) {
        if (isMiss) copy(table = turned.fold(table) { lying, at -> lying.turned(spot(at), Faces.DOWN) }, turned = emptyList(), turn = next, said = null) else null
    }

    override fun pause(state: ConcentrationState) = 2500.milliseconds

    // A tap takes both cards of the pair, of which a guest's screen would move only the one tapped
    override fun showsAtOnce(move: Move, view: TableView) = move !is Move.Take

    private val ConcentrationState.next get() = seats(players).inTurnAfter(turn).first()

    override fun outcome(state: ConcentrationState): Outcome? = if (state.isOver) placedByHighest(state.players) { state.pairs[it.index] } else null

    override val stats: Stats<ConcentrationState> = Stats(
        count("Misses") { seat -> found(seat) == false },
        mostInARow("Most pairs in a row") { seat -> found(seat) },
        countRemembering("Pairs from memory") { seat, earlier -> found(seat) == true && earlier.any { it.move == move } },
    )

    /** Whether [seat] found a pair by turning up a second card with this, or null where it turned up none. */
    private fun Change<ConcentrationState>.found(seat: Seat): Boolean? = if (this.seat == seat && move is Move.Flip && after.turned.size == 2) after.isPair else null
}
