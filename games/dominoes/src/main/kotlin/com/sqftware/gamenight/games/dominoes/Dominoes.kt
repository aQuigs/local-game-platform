package com.sqftware.gamenight.games.dominoes

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Direction
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random

data class DominoesState(
    val hands: Map<Seat, List<Domino>>,
    val boneyard: List<Domino>,
    /** The double it starts with, if it has started, and those to the left and right of that, each nearest first. */
    val line: Map<PileId, List<Domino>>,
    /** Null once the hand is over. */
    val turn: Seat?,
    /** What the last move was, or how the hand ended. */
    val notice: Notice?,
    val scores: Scores,
    val rules: Rules,
    /** Feeds the next deal. */
    val seed: Long,
)

/** Draw dominoes, or without drawing Block: be rid of every tile, by matching either end of one line. */
object Dominoes : Game<DominoesState> {
    val drawOption = RuleOption.Switch("dominoes.draw", "Draw when you can't play", default = true)
    val targetOption = RuleOption.Pick("dominoes.target", "Points that win the game", choices = listOf(50, 100, 200), default = 100)

    override val name = "Dominoes"
    override val players = 2..4
    override val options = listOf(drawOption, targetOption)
    override val medium = PieceKind.DOMINO
    override val hasHands = true

    /** How many tiles are never drawn, so that nobody can work out what the others hold. */
    private const val LEFT_LYING = 2

    override fun howToPlay(rules: Rules) = listOf(
        "Be the first to reach ${rules[targetOption]} points. Get rid of all your tiles, and you score a point for every dot on the tiles the others still hold.",
        "Whoever has the highest double starts each hand with it.",
        "On your turn, add a tile to either end of the line. The halves that touch have to match, like a 4 against a 4. If your tile fits both ends, tap the one you want.",
        if (rules[drawOption]) {
            "If you can't play, draw from the boneyard until you can. The last two tiles there are never drawn. Once only they are left, you pass instead."
        } else {
            "If you can't play, you pass. Tiles that weren't dealt stay out of the hand."
        },
        "If nobody can play, the hand is over, and whoever has the fewest dots wins it. They score everyone else's dots minus their own. If there's a tie for the fewest, nobody scores.",
    )

    internal val pass = Move.Say("Pass")

    val boneyard = PileId("boneyard")
    val start = PileId("start")
    val left = PileId("left")
    val right = PileId("right")

    private val directions = mapOf(left to Direction.LEFT, right to Direction.RIGHT)

    fun hand(seat: Seat) = PileId("hand", seat)

    override fun start(players: Int, rules: Rules, seed: Long): DominoesState = deal(List(players) { emptyList() }, rules = rules, seed = seed).dealtAgain()

    /** A hand from tiles as given, for [start] and for tests that need to know every one. */
    internal fun deal(hands: List<List<Domino>>, boneyard: List<Domino> = emptyList(), rules: Rules = Rules.DEFAULT, seed: Long = 0): DominoesState {
        val everyone = seats(hands.size)
        val held = everyone.associateWith { hands[it.index] }
        val opening = opening(hands)

        return DominoesState(
            held,
            boneyard,
            listOf(start, left, right).associateWith { emptyList() },
            turn = everyone.firstOrNull { opening in held.getValue(it) },
            notice = null,
            scores = everyone.associate { setOf(it) to 0 },
            rules,
            seed,
        )
    }

    override fun choices(state: DominoesState, seat: Seat): List<Choice<DominoesState>> = when (state.turn) {
        null -> listOf(nextHand.then { state.dealtAgain() })
        seat -> state.plays(seat).ifEmpty { listOf(if (state.canDraw) state.draw(seat) else pass.then { state.passedOn(Notice("passes", seat)) }) }
        else -> emptyList()
    }

    override fun outcome(state: DominoesState): Outcome? = if (state.scores.values.any { it >= state.rules[targetOption] }) state.scores.outcome() else null

    override fun view(state: DominoesState, seat: Seat): TableView {
        val isOver = state.turn == null
        val held = state.hands.map { (owner, tiles) ->
            val isTurnedUp = isOver && owner != seat

            pile(hand(owner), "Hand", if (isTurnedUp) PileLayout.ROW else PileLayout.SPREAD, tiles.map { tile -> tile.takeIf { isOver || owner == seat } })
        }
        val started = pile(start, "", PileLayout.STACK, state.line.getValue(start))
        val arms = directions.map { (arm, direction) -> pile(arm, "", PileLayout.CHAIN, state.line.getValue(arm), PilePlace.Around(start, direction)) }
        val undrawn = pile(boneyard, "Boneyard", if (state.rules[drawOption]) PileLayout.STACK else PileLayout.ASIDE, state.boneyard.map { null })
        val dots = state.hands.map { (owner, tiles) -> Fact("Dots", "${tiles.dots}", setOf(owner)) }

        return TableView(
            held + started + arms + undrawn,
            outcome(state)?.lastWord() ?: state.notice,
            state.scores.facts() + if (isOver) dots else emptyList(),
        )
    }

    private fun pile(id: PileId, label: String, layout: PileLayout, tiles: List<Domino?>, place: PilePlace = PilePlace.AtSeat) =
        PileView(id, label, layout, tiles, place, kind = PieceKind.DOMINO)

    private val List<Domino>.dots get() = sumOf { it.dots }

    private val DominoesState.everyone get() = seats(scores.size)

    private val DominoesState.canDraw get() = rules[drawOption] && boneyard.size > LEFT_LYING

    /** The tile that has to be played first, where any was dealt. */
    private fun opening(hands: Collection<List<Domino>>): Domino? = hands.flatten().filter { it.isDouble }.maxByOrNull { it.dots }

    private fun DominoesState.dealtAgain(): DominoesState {
        val random = Random(seed)
        val dealt = scores.size * if (scores.size == 4) 6 else 7
        // Now and then nobody has a double to start with
        val tiles = generateSequence { Domino.set.shuffled(random) }.first { tiles -> tiles.take(dealt).any { it.isDouble } }
        val hands = tiles.take(dealt).chunked(dealt / scores.size) { hand -> hand.sortedWith(compareBy({ it.first }, { it.second })) }

        return deal(hands, tiles.drop(dealt), rules, random.nextLong()).copy(scores = scores)
    }

    private fun DominoesState.plays(seat: Seat): List<Choice<DominoesState>> {
        val held = hands.getValue(seat)

        val word = "Domino!".takeIf { held.size == 1 }

        fun laying(position: Int, to: PileId, tile: Domino) = Move.Play(hand(seat), listOf(position), to, word = word).then { played(seat, position, to, tile) }

        val first = line.getValue(start).singleOrNull() ?: return listOfNotNull(opening(hands.values)).filter { it in held }.map { laying(held.indexOf(it), start, it) }
        // Between ends that are alike there is nothing to choose, so a tile goes to the shorter side
        val ends = listOf(left, right).sortedBy { line.getValue(it).size }.map { it to (line.getValue(it).lastOrNull() ?: first).second }.distinctBy { it.second }

        return held.flatMapIndexed { position, tile -> ends.mapNotNull { (arm, end) -> tile.from(end)?.let { laying(position, arm, it) } } }
    }

    private fun DominoesState.played(seat: Seat, position: Int, to: PileId, tile: Domino): DominoesState {
        val kept = hands.getValue(seat).filterIndexed { at, _ -> at != position }
        val played = copy(hands = hands + (seat to kept), line = line + (to to line.getValue(to) + tile))

        return if (kept.isEmpty()) played.wonBy(seat, "goes out") else played.passedOn(Notice("plays $tile", seat))
    }

    private fun DominoesState.draw(seat: Seat): Choice<DominoesState> = Move.Flip(Dominoes.boneyard, hand(seat), "Draw a tile").then {
        copy(hands = hands + (seat to hands.getValue(seat) + boneyard.last()), boneyard = boneyard.dropLast(1), notice = Notice("draws a tile", seat)).unlessBlocked()
    }

    /** To the seat after the one in turn, which has done what [notice] says. */
    private fun DominoesState.passedOn(notice: Notice) = copy(turn = everyone.inTurnAfter(checkNotNull(turn)).first(), notice = notice).unlessBlocked()

    /** The hand goes on while any seat can play, or draw what it may be able to. */
    private fun DominoesState.unlessBlocked(): DominoesState {
        if (canDraw || everyone.any { plays(it).isNotEmpty() }) return this

        val fewest = everyone.groupBy { hands.getValue(it).dots }.minBy { it.key }.value

        return fewest.singleOrNull()?.let { wonBy(it, "has the fewest dots") } ?: copy(turn = null, notice = Notice("Nobody can play, and nobody scores: it's a tie"))
    }

    private fun DominoesState.wonBy(seat: Seat, how: String): DominoesState {
        val points = hands.entries.sumOf { (owner, tiles) -> if (owner == seat) -tiles.dots else tiles.dots }

        return copy(turn = null, notice = Notice("$how and scores $points", seat), scores = scores.adding { if (seat in it) points else 0 })
    }
}
