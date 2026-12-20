package com.sqftware.gamenight.games.dominoes

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Direction
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.dominoPile
import com.sqftware.gamenight.table.dots
import com.sqftware.gamenight.table.drawsFrom
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.goingOut
import com.sqftware.gamenight.table.handsWon
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import com.sqftware.gamenight.table.tryAny
import com.sqftware.gamenight.table.views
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
    override val wire = 60
    override val players = 2..4
    override val options = listOf(drawOption, targetOption, showMoves)
    override val category = GameCategory.TILES
    override val inPlay = MidGame(25)
    override val hasHands = true
    override val deals = true

    /** How many tiles are never drawn, so that nobody can work out what the others hold. */
    private const val LEFT_LYING = 2

    override fun howToPlay(rules: Rules) = paragraphs(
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
        val starter = everyone.firstOrNull { opening in held.getValue(it) }

        return DominoesState(
            held,
            boneyard,
            listOf(start, left, right).associateWith { emptyList() },
            turn = starter,
            notice = starter?.let { Notice("has the highest double and starts", it) },
            scores = everyone.associate { setOf(it) to 0 },
            rules,
            seed,
        )
    }

    override fun choices(state: DominoesState, seat: Seat): List<Choice<DominoesState>> = when (state.turn) {
        null -> listOf(nextHand.together { state.dealtAgain() })
        seat -> state.plays(seat).ifEmpty { listOf(state.givingUp(seat)) }
        else -> emptyList()
    }

    override fun tries(state: DominoesState, seat: Seat): List<Try> {
        if (seat != state.turn) return emptyList()

        val held = state.hands.getValue(seat)
        val isFirst = state.line.getValue(start).isEmpty()
        val ends = if (isFirst) listOf(start) else listOf(left, right)
        val plays = ends.map { tryAny(hand(seat), held.size, it, word = held.goingOut) { if (isFirst) "The highest double goes first" else "That doesn't match" } }

        return plays + Try(state.givingUp(seat).move) { "You have a tile that fits" }
    }

    override fun outcome(state: DominoesState): Outcome? = if (state.scores.values.any { it >= state.rules[targetOption] }) state.scores.outcome() else null

    override val stats: Stats<DominoesState> = Stats(
        handsWon(DominoesState::scores),
        mostScored("Best hand", scores = DominoesState::scores),
        drawsFrom(boneyard, "Tiles drawn"),
        count("Passes") { seat -> moveOf(seat) == pass },
        sum("Dots left over") { seat -> if (isHandOver) after.hands.getValue(seat).dots else 0 },
        rounds = Rounds("hand", points = DominoesState::scores) { isHandOver },
    )

    private val Change<DominoesState>.isHandOver get() = starts { it.turn == null }

    // Past the first, a tile is turned to match where it goes, which the table does not say
    override fun showsAtOnce(move: Move, view: TableView) = move !is Move.Play || move.to == start

    override fun view(state: DominoesState, seat: Seat): TableView {
        val isOver = state.turn == null
        val started = dominoPile(start, "", PileLayout.STACK, state.line.getValue(start))
        val arms = directions.map { (arm, direction) -> dominoPile(arm, "", PileLayout.CHAIN, state.line.getValue(arm), PilePlace.Around(start, direction)) }
        val undrawn = dominoPile(boneyard, "Boneyard", if (state.rules[drawOption]) PileLayout.STACK else PileLayout.ASIDE, state.boneyard.map { null })

        return TableView(
            state.hands.views(PieceKind.DOMINO, seat, isOver) + started + arms + undrawn,
            outcome(state)?.lastWord() ?: state.notice,
            state.scores.facts() + if (isOver) state.hands.facts() else emptyList(),
        )
    }

    private val DominoesState.everyone get() = seats(scores.size)

    private val DominoesState.canDraw get() = rules[drawOption] && boneyard.size > LEFT_LYING

    /** The tile that has to be played first, where any was dealt. */
    private fun opening(hands: Collection<List<Domino>>): Domino? = hands.flatten().filter { it.isDouble }.maxByOrNull { it.dots }

    private fun DominoesState.dealtAgain(): DominoesState {
        val random = Random(seed)
        val dealt = scores.size * if (scores.size == 4) 6 else 7
        // Now and then nobody has a double to start with
        val tiles = generateSequence { Domino.set(6).shuffled(random) }.first { tiles -> tiles.take(dealt).any { it.isDouble } }
        val hands = tiles.take(dealt).chunked(dealt / scores.size) { hand -> hand.sortedWith(compareBy({ it.first }, { it.second })) }

        return deal(hands, tiles.drop(dealt), rules, random.nextLong()).copy(scores = scores)
    }

    private fun DominoesState.plays(seat: Seat): List<Choice<DominoesState>> {
        val held = hands.getValue(seat)

        fun laying(position: Int, to: PileId, tile: Domino) = Move.Play(hand(seat), listOf(position), to, word = held.goingOut).then { played(seat, position, to, tile) }

        val first = line.getValue(start).singleOrNull() ?: return listOfNotNull(opening(hands.values)).filter { it in held }.map { laying(held.indexOf(it), start, it) }
        // Between ends that are alike there is nothing to choose, so where they are shown a tile goes to the shorter side
        val ends = listOf(left, right).sortedBy { line.getValue(it).size }.map { it to (line.getValue(it).lastOrNull() ?: first).second }.distinctBy { (arm, end) -> if (rules[showMoves]) end else arm }

        return held.flatMapIndexed { position, tile -> ends.mapNotNull { (arm, end) -> tile.from(end)?.let { laying(position, arm, it) } } }
    }

    private fun DominoesState.played(seat: Seat, position: Int, to: PileId, tile: Domino): DominoesState {
        val kept = hands.getValue(seat).filterIndexed { at, _ -> at != position }
        val played = copy(hands = hands + (seat to kept), line = line + (to to line.getValue(to) + tile))

        return if (kept.isEmpty()) played.wonBy(seat, "goes out") else played.passedOn(Notice("plays $tile", seat))
    }

    private fun DominoesState.givingUp(seat: Seat): Choice<DominoesState> = if (canDraw) draw(seat) else pass.then { passedOn(Notice("passes", seat)) }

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
