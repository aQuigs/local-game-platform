package com.sqftware.gamenight.games.dominoes

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.DominoLine
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.dominoPile
import com.sqftware.gamenight.table.dots
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.goingOut
import com.sqftware.gamenight.table.hands
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.partners
import com.sqftware.gamenight.table.saidOnce
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.sideOf
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import com.sqftware.gamenight.table.tryAny
import com.sqftware.gamenight.table.views
import kotlin.random.Random
import kotlinx.serialization.Serializable

@Serializable
data class DominoesState(
    val hands: Map<Seat, List<Domino>>,
    val boneyard: List<Domino>,
    val line: DominoLine,
    /** Null once the hand is over. */
    val turn: Seat?,
    /** What the last move was, or how the hand ended. */
    val notice: Notice?,
    val scores: Scores,
    /** The scores before the last move. */
    val before: Scores,
    val rules: Rules,
    /** Feeds the next deal. */
    val seed: Long,
    /** Who won the last hand, which once this one is over it is, or null before the first and after a tie. */
    val winner: Seat? = null,
)

/** Dominoes laid end to end: be rid of every tile, by matching an open end of the line, and draw when none matches. */
abstract class DrawGame : Game<DominoesState> {
    abstract val targetOption: RuleOption<Int>

    /** Whether a seat may draw with a tile that fits. */
    abstract val anywayOption: RuleOption.Switch

    /** How many tiles each of so many [players] is dealt. */
    protected abstract fun handOf(players: Int): Int

    protected abstract fun spins(rules: Rules): Boolean

    /** How many tiles whoever can't play has to leave in the boneyard as they draw, or null where they pass without drawing. */
    protected abstract fun leftLying(rules: Rules): Int?

    /** Whether whoever wins a hand starts the next, with any tile. The highest double does otherwise. */
    protected open val winnerLeads: Boolean = false

    /** What a tile scores that leaves this line. */
    protected open fun pointsFor(line: DominoLine): Int = 0

    /** What a hand scores for whoever wins it, by the dots that the [others] and their [own] side still hold. */
    protected abstract fun pointsFor(others: Int, own: Int): Int

    /** What the table tells of a line besides its tiles, if anything turns on that. */
    protected open fun factsOf(line: DominoLine): List<Fact> = emptyList()

    override val wire = 249
    override val serializer = DominoesState.serializer()
    override val players = 2..4
    override val category = GameCategory.TILES
    override val hasHands = true
    override val deals = true

    internal val pass = Move.Say("Pass")

    val boneyard = PileId("boneyard")

    fun hand(seat: Seat) = PileId("hand", seat)

    override fun start(players: Int, rules: Rules, seed: Long): DominoesState = deal(List(players) { emptyList() }, rules = rules, seed = seed).dealtAgain()

    /** A hand from tiles as given, for [start] and for tests that need to know every one. */
    internal fun deal(hands: List<List<Domino>>, boneyard: List<Domino> = emptyList(), rules: Rules = Rules.DEFAULT, seed: Long = 0, winner: Seat? = null): DominoesState {
        val everyone = seats(hands.size)
        val held = everyone.associateWith { hands[it.index] }
        val opening = opening(hands)
        val starter = leading(winner) ?: everyone.firstOrNull { opening in held.getValue(it) }
        val scores = (if (teams(hands.size, rules) == null) everyone.map(::setOf) else partners).associateWith { 0 }

        return DominoesState(
            held,
            boneyard,
            DominoLine(spins = spins(rules)),
            turn = starter,
            notice = starter?.let { Notice(if (it == leading(winner)) "won the last hand and starts" else "has the highest double and starts", it) },
            scores,
            before = scores,
            rules,
            seed,
            winner,
        )
    }

    override fun choices(state: DominoesState, seat: Seat): List<Choice<DominoesState>> = state.copy(before = state.scores).run {
        when (turn) {
            null -> listOf(nextHand.together { dealtAgain() })
            seat -> plays(seat).let { plays -> if (plays.isEmpty() || canDrawAnyway) plays + givingUp(seat) else plays }
            else -> emptyList()
        }
    }

    override fun tries(state: DominoesState, seat: Seat): List<Try> {
        if (seat != state.turn) return emptyList()

        val held = state.hands.getValue(seat)
        val refusal = if (state.line.first == null) "The highest double goes first" else "That doesn't match"
        val plays = state.line.places.map { tryAny(hand(seat), held.size, it, word = held.goingOut) { refusal } }

        return plays + Try(state.givingUp(seat).move) { "You have a tile that fits" }
    }

    override fun outcome(state: DominoesState): Outcome? = if (state.isWon) state.scores.outcome() else null

    protected val Change<DominoesState>.isHandOver get() = starts { it.turn == null }

    override fun showsAtOnce(move: Move, view: TableView) = DominoLine.showsAtOnce(move)

    override fun view(state: DominoesState, seat: Seat): TableView {
        val isOver = state.turn == null
        val undrawn = dominoPile(boneyard, "Boneyard", if (leftLying(state.rules) != null) PileLayout.STACK else PileLayout.ASIDE, state.boneyard.map { null })
        val outcome = outcome(state)
        val scores = state.scores.map { (side, score) ->
            val before = state.before.getValue(side)
            Fact("Score", if (score > before && outcome == null) "$before (+${score - before})" else "$score", side)
        }

        val partners = state.scores.sideOf(seat) - seat

        return TableView(
            state.hands.views(PieceKind.DOMINO, seat, isOver) + state.line.views() + undrawn,
            outcome?.lastWord() ?: state.notice,
            (scores + factsOf(state.line) + if (isOver) state.hands.facts() else emptyList()).saidOnce(seat, partners),
            partners,
        )
    }

    private val DominoesState.everyone get() = seats(hands.size)

    private val DominoesState.canDraw get() = leftLying(rules).let { it != null && boneyard.size > it }

    /** Whether a seat may draw with a tile that fits, though not in place of the one that starts the line. */
    private val DominoesState.canDrawAnyway get() = rules[anywayOption] && canDraw && line.first != null

    /** Who starts a hand with any tile, if anyone does, after one that [winner] won. */
    private fun leading(winner: Seat?) = winner.takeIf { winnerLeads }

    private val DominoesState.isWon get() = scores.values.any { it >= rules[targetOption] }

    /** The tile that has to be played first, where any was dealt and nobody leads. */
    private fun opening(hands: Collection<List<Domino>>): Domino? = hands.flatten().filter { it.isDouble }.maxByOrNull { it.dots }

    private fun DominoesState.dealtAgain(): DominoesState {
        val random = Random(seed)
        val each = handOf(hands.size)
        val dealt = hands.size * each
        // Now and then nobody has a double to start with
        val tiles = generateSequence { Domino.set(6).shuffled(random) }.first { tiles -> leading(winner) != null || tiles.take(dealt).any { it.isDouble } }

        return deal(tiles.hands(hands.size, each), tiles.drop(dealt), rules, random.nextLong(), winner).copy(scores = scores, before = scores)
    }

    private fun DominoesState.plays(seat: Seat): List<Choice<DominoesState>> {
        val held = hands.getValue(seat)

        fun laying(position: Int, to: PileId) = Move.Play(hand(seat), listOf(position), to, word = held.goingOut).then { played(seat, position, to) }

        if (line.first == null) return held.indices.filter { leading(winner) != null || held[it] == opening(hands.values) }.map { laying(it, DominoLine.START) }
        // Where the places that come to the same are shown, a tile goes to the shorter side
        fun places(tile: Domino) = line.placesFor(tile).let { all -> if (rules[showMoves]) all.sortedBy { line[it].size }.distinctBy { line.adding(tile, it).run { ends.map { end -> end.number }.sorted() to factsOf(this) } } else all }

        return held.flatMapIndexed { position, tile -> places(tile).map { laying(position, it) } }
    }

    private fun DominoesState.played(seat: Seat, position: Int, to: PileId): DominoesState {
        val held = hands.getValue(seat)
        val line = line.adding(held[position], to)
        val points = pointsFor(line)
        val told = Notice("plays ${held[position]}" + if (points > 0) " for $points" else "", seat)
        val played = copy(hands = hands + (seat to held - held[position]), line = line, notice = told).scoring(seat, points)

        return when {
            played.isWon -> played.copy(turn = null, winner = seat.takeIf { held.size == 1 })
            held.size == 1 -> played.wonBy(seat, "goes out")
            else -> played.passedOn()
        }
    }

    private fun DominoesState.scoring(seat: Seat, points: Int) = copy(scores = scores.adding { if (seat in it) points else 0 })

    private fun DominoesState.givingUp(seat: Seat): Choice<DominoesState> = if (canDraw) draw(seat) else pass.then { copy(notice = Notice("passes", seat)).passedOn() }

    private fun DominoesState.draw(seat: Seat): Choice<DominoesState> = Move.Flip(this@DrawGame.boneyard, hand(seat), "Draw a tile").then {
        copy(hands = hands + (seat to hands.getValue(seat) + boneyard.last()), boneyard = boneyard.dropLast(1), notice = Notice("draws a tile", seat)).unlessBlocked()
    }

    private fun DominoesState.passedOn() = copy(turn = everyone.inTurnAfter(checkNotNull(turn)).first()).unlessBlocked()

    /** The hand goes on while any seat can play, or draw what it may be able to. */
    private fun DominoesState.unlessBlocked(): DominoesState {
        if (canDraw || everyone.any { plays(it).isNotEmpty() }) return this

        val fewest = scores.keys.groupBy { dotsOf(it) }.minBy { it.key }.value.singleOrNull()
        // Of partners, whoever has the fewer
        val winner = fewest?.minBy { hands.getValue(it).dots }

        return winner?.let { wonBy(it, "has the fewest dots") } ?: copy(turn = null, notice = Notice("Nobody can play, and it's a tie for the fewest dots"), winner = null)
    }

    private fun DominoesState.dotsOf(side: Set<Seat>) = side.sumOf { hands.getValue(it).dots }

    private fun DominoesState.wonBy(seat: Seat, how: String): DominoesState {
        val own = scores.sideOf(seat)
        val points = pointsFor(others = scores.keys.filter { it != own }.sumOf { dotsOf(it) }, own = dotsOf(own))

        // With what the tile just played scored for them
        val scored = notice?.takeIf { it.seat == seat && scores != before }?.let { "${it.text}, " }.orEmpty()

        return copy(turn = null, notice = Notice("$scored$how and scores $points", seat), winner = seat).scoring(seat, points)
    }
}
