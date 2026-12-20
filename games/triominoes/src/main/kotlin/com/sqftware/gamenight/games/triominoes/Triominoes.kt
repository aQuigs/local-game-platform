package com.sqftware.gamenight.games.triominoes

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Triomino
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.nextRound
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

data class TriominoesState(
    val hands: Map<Seat, List<Triomino>>,
    val pool: List<Triomino>,
    val laid: Map<Place, Triomino> = emptyMap(),
    /** Null until everyone has drawn their tiles, and once the round is over. */
    val turn: Seat? = null,
    /** How many tiles the seat in turn has had to draw. */
    val drawn: Int = 0,
    val notice: Notice? = null,
    val scores: Scores,
    val rules: Rules,
    /** Feeds the next shuffle. */
    val seed: Long,
)

/** Triominoes: three-sided tiles, which score what is on them, and more for a bridge or a hexagon. */
object Triominoes : Game<TriominoesState> {
    private const val ONE_ROUND = 0

    val targetOption = RuleOption.Pick("triominoes.target", "Points to win", choices = listOf(ONE_ROUND, 200, 400), default = 400, words = mapOf(ONE_ROUND to "One round"))
    val extendOption = RuleOption.Switch("triominoes.extend", "Adding to a bridge scores $BRIDGE", default = false)

    override val name = "Triominoes"
    override val wire = 60
    override val players = 2..4
    override val options = listOf(targetOption, extendOption, showMoves)
    override val category = GameCategory.TILES
    override val inPlay = MidGame(25, deal = 3)
    override val hasHands = true
    override val deals = true

    private const val MOST_DRAWN = 3
    private const val DRAWN = 5
    private const val STUCK = 10
    private const val OPENING = 10
    private const val OPENING_ZEROS = 40
    private const val OUT = 25

    private val START = Place(0, 0)

    /** The table is at least this far across and down from [START], to either side. */
    private val REACH = Place(4, 2)

    override fun howToPlay(rules: Rules) = paragraphs(
        "Score points by laying three-sided tiles. " + if (rules[targetOption] == ONE_ROUND) "Whoever has the most after one round wins." else "Once someone has ${rules[targetOption]}, that round is the last, and whoever has the most wins.",
        "Whoever has the highest triple, like 5-5-5, starts with it and scores $OPENING extra. Starting with 0-0-0 scores $OPENING_ZEROS. With no triples, the highest tile starts.",
        "On your turn, lay a tile against one on the table. The numbers have to match at every corner that touches. You score the three numbers on your tile.",
        "Build a bridge for $BRIDGE more: match one side, and the corner across from it. Close a hexagon of six tiles for $HEXAGON more." + if (rules[extendOption]) " A tile that adds to a bridge by matching two sides, without closing a hexagon, scores $BRIDGE more too." else "",
        "If nothing fits, draw a tile and lose $DRAWN points, up to three times. If the third doesn't fit either, lose $STUCK more and your turn is over.",
        "Whoever runs out of tiles scores $OUT, plus the numbers on everyone else's. If nobody can play, everyone loses what's on their own tiles.",
    )

    internal val pass = Move.Say("Pass")

    val pool = PileId("pool")

    fun hand(seat: Seat) = PileId("hand", seat)

    internal fun pile(place: Place) = PileId("${place.across},${place.down}")

    val tiles: List<Triomino> = Triomino.values.flatMap { a -> (a..Triomino.values.last).flatMap { b -> (b..Triomino.values.last).map { Triomino(a, b, it) } } }

    override fun start(players: Int, rules: Rules, seed: Long): TriominoesState = deal(List(players) { emptyList() }, rules = rules, seed = seed).gathered()

    /** A round with tiles as given, for [start] and for tests that need to know every one. */
    internal fun deal(hands: List<List<Triomino>>, pool: List<Triomino> = emptyList(), rules: Rules = Rules.DEFAULT, seed: Long = 0): TriominoesState {
        val everyone = seats(hands.size)

        return TriominoesState(everyone.associateWith { hands[it.index] }, pool, scores = everyone.associate { setOf(it) to 0 }, rules = rules, seed = seed).begun()
    }

    override fun choices(state: TriominoesState, seat: Seat): List<Choice<TriominoesState>> = when {
        state.isOver -> listOf(nextRound.together { state.gathered() })
        state.turn == null -> if (state.hands.getValue(seat).isEmpty()) listOf(Move.Flip(pool, hand(seat), "Draw ${state.each} tiles").then { state.taking(seat, state.each).begun() }) else emptyList()
        seat != state.turn -> emptyList()
        else -> state.fits(seat).map { fit -> Move.Play(hand(seat), listOf(fit.position), pile(fit.place)).then { state.played(seat, fit) } }
            .ifEmpty { listOf(state.givingUp(seat)) }
    }

    override fun tries(state: TriominoesState, seat: Seat): List<Try> {
        if (seat != state.turn) return emptyList()

        val plays = state.laid.around.ifEmpty { setOf(START) }.map { place ->
            tryAny(hand(seat), state.hands.getValue(seat).size, pile(place)) { if (state.laid.isEmpty()) "The highest goes first" else "That doesn't match" }
        }

        return plays + Try(state.givingUp(seat).move) { "You have a tile that fits" }
    }

    override fun outcome(state: TriominoesState): Outcome? = if (state.isOver && state.scores.values.any { it >= state.rules[targetOption] || state.rules[targetOption] == ONE_ROUND }) state.scores.outcome() else null

    override val stats: Stats<TriominoesState> = Stats(
        count("Bridges") { seat -> bonus(seat)?.points == BRIDGE },
        count("Hexagons") { seat -> (bonus(seat)?.points ?: 0) >= HEXAGON },
        count("Tiles drawn") { seat -> this.seat == seat && before.turn == seat && move is Move.Flip },
        count("Went out") { seat -> isRoundOver && after.hands.getValue(seat).isEmpty() },
        sum("Points left over") { seat -> if (isRoundOver) after.hands.getValue(seat).points else 0 },
        rounds = Rounds("round", points = TriominoesState::scores) { isRoundOver },
    )

    private val Change<TriominoesState>.isRoundOver get() = starts { it.isOver }

    /** What [seat] has earned by where it has just laid a tile, if it has. */
    private fun Change<TriominoesState>.bonus(seat: Seat): Bonus? =
        if (moveOf(seat) is Move.Play) before.laid.bonus(after.laid.keys.last(), extending = before.rules[extendOption]) else null

    // A tile is turned to fit where it goes, which the table says only where it shows possible moves
    override fun showsAtOnce(move: Move, view: TableView) = move !is Move.Play || move.positions.all { it in view.pile(move.to)?.turned.orEmpty() }

    override fun view(state: TriominoesState, seat: Seat): TableView {
        // All that could be next, for the table to lie still from turn to turn
        val places = state.laid.keys + state.laid.around + START + Place(-REACH.across, -REACH.down) + REACH
        val (left, top) = places.minOf { it.across } to places.minOf { it.down }
        val fits = if (seat == state.turn && state.rules[showMoves]) state.fits(seat).groupBy { it.place } else emptyMap()

        val board = places.map { place ->
            val cell = PilePlace.Cell(place.across - left, place.down - top, if (place.isUp) Shade.TRIANGLE_UP else Shade.TRIANGLE_DOWN, columns = 2)
            val glow = if (place == state.laid.keys.lastOrNull()) mapOf(0 to Glow.MOVED) else emptyMap()

            PileView(pile(place), "Place", PileLayout.STACK, listOfNotNull(state.laid[place]), cell, kind = PieceKind.TRIOMINO, glow = glow, turned = fits[place].orEmpty().associate { it.position to it.tile })
        }

        return TableView(
            state.hands.views(PieceKind.TRIOMINO, seat, state.isOver) + board + PileView(pool, "Pool", PileLayout.STACK, state.pool.map { null }, kind = PieceKind.TRIOMINO),
            state.notice,
            state.scores.facts(),
        )
    }

    private val TriominoesState.everyone get() = seats(scores.size)

    private val TriominoesState.isOver get() = turn == null && laid.isNotEmpty()

    /** How many tiles everyone starts with. */
    private val TriominoesState.each get() = if (scores.size == 2) 9 else 7

    /** The tile that has to be played first. */
    private val TriominoesState.opening get() = hands.values.flatten().maxWith(compareBy({ it.isTriple }, { it.points }, { it.numbers.max() }))

    /** All the tiles are mixed, for everyone to draw theirs. */
    private fun TriominoesState.gathered(): TriominoesState {
        val random = Random(seed)

        return copy(hands = hands.mapValues { emptyList() }, pool = tiles.shuffled(random), laid = emptyMap(), turn = null, drawn = 0, notice = null, seed = random.nextLong())
    }

    private fun TriominoesState.taking(seat: Seat, count: Int) = copy(hands = hands + (seat to hands.getValue(seat) + pool.takeLast(count)), pool = pool.dropLast(count))

    /** The first turn, once everyone has their tiles. */
    private fun TriominoesState.begun(): TriominoesState {
        if (hands.values.any { it.isEmpty() }) return this

        val tile = opening
        val first = everyone.first { tile in hands.getValue(it) }

        return copy(turn = first, notice = Notice("has the highest ${if (tile.isTriple) "triple" else "tile"} and starts", first))
    }

    /** A tile at a [position] of a hand, as it would lie at a [place]. */
    private data class Fit(val position: Int, val place: Place, val tile: Triomino)

    private fun TriominoesState.fits(seat: Seat): List<Fit> {
        val held = hands.getValue(seat)
        if (laid.isEmpty()) return listOf(Fit(held.indexOf(opening), START, opening))

        return laid.around.flatMap { place -> held.mapIndexedNotNull { position, tile -> laid.fitted(tile, place)?.let { Fit(position, place, it) } } }
    }

    private fun TriominoesState.played(seat: Seat, fit: Fit): TriominoesState {
        val (position, place, tile) = fit
        val kept = hands.getValue(seat).filterIndexed { at, _ -> at != position }
        val bonus = laid.bonus(place, extending = rules[extendOption])
        val points = tile.points + (bonus?.points ?: 0) + if (laid.isNotEmpty() || !tile.isTriple) 0 else if (tile.points == 0) OPENING_ZEROS else OPENING
        val made = listOfNotNull(bonus?.made, "scores $points").joinToString(" and ")
        val played = copy(hands = hands + (seat to kept), laid = laid + (place to tile)).scoring(seat, points)

        return if (kept.isEmpty()) played.wonBy(seat, points) else played.passedOn(Notice(made, seat, bonus?.let { Sound.CHEER }))
    }

    private fun TriominoesState.scoring(seat: Seat, points: Int) = copy(scores = scores.adding { if (seat in it) points else 0 })

    private fun TriominoesState.givingUp(seat: Seat): Choice<TriominoesState> = if (pool.isEmpty()) pass.then { passedOn(Notice("passes", seat)) } else draw(seat)

    private fun TriominoesState.draw(seat: Seat): Choice<TriominoesState> = Move.Flip(Triominoes.pool, hand(seat), "Nothing fits: draw for −$DRAWN").then {
        val drew = taking(seat, 1).copy(drawn = drawn + 1).scoring(seat, -DRAWN)

        if (drew.drawn < MOST_DRAWN || drew.fits(seat).isNotEmpty()) {
            drew.copy(notice = Notice("draws a tile and loses $DRAWN", seat)).unlessBlocked()
        } else {
            drew.scoring(seat, -STUCK).passedOn(Notice("draws three, can't play and loses ${DRAWN * MOST_DRAWN + STUCK} in all", seat))
        }
    }

    /** To the seat after the one in turn, which has done what [notice] says. */
    private fun TriominoesState.passedOn(notice: Notice) = copy(turn = everyone.inTurnAfter(checkNotNull(turn)).first(), drawn = 0, notice = notice).unlessBlocked()

    /** The round goes on while any seat can play, or draw what it may be able to. */
    private fun TriominoesState.unlessBlocked(): TriominoesState =
        if (pool.isNotEmpty() || everyone.any { fits(it).isNotEmpty() }) this else copy(turn = null, notice = Notice("Nobody can play. Everyone loses what they hold"), scores = scores.adding { side -> -hands.getValue(side.single()).points })

    private fun TriominoesState.wonBy(seat: Seat, points: Int): TriominoesState {
        val left = hands.values.sumOf { it.points }

        return copy(turn = null, notice = Notice("goes out and scores $points + $OUT + $left", seat, Sound.CHEER)).scoring(seat, OUT + left)
    }

    private val List<Triomino>.points get() = sumOf { it.points }
}
