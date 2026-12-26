package com.sqftware.gamenight.games.fivesandthrees

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.DominoLine
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Pegboard
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.dominoPile
import com.sqftware.gamenight.table.gained
import com.sqftware.gamenight.table.goingOut
import com.sqftware.gamenight.table.hands
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcomeAt
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.sideOf
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.teamsAcross
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import com.sqftware.gamenight.table.tryAny
import com.sqftware.gamenight.table.views
import kotlin.random.Random
import kotlinx.serialization.Serializable

@Serializable
data class FivesAndThreesState(
    val hands: Map<Seat, List<Domino>>,
    /** Those that nobody was dealt, which stay out of the hand. */
    val boneyard: List<Domino>,
    val board: Pegboard,
    /** Who starts this hand. */
    val starter: Seat,
    val rules: Rules,
    /** Feeds the next deal. */
    val seed: Long,
    val line: DominoLine = DominoLine(),
    /** Null once the hand is over. */
    val turn: Seat? = starter,
    /** What the seat in turn has scored and is yet to peg. */
    val due: Int = 0,
    /** What the last move was, and how the hand ended. */
    val notice: Notice? = null,
) {
    val scores: Scores get() = board.scores
}

/** Fives and Threes, as in British pubs: a line of dominoes scores whenever fives or threes go evenly into what its two ends come to. */
object FivesAndThrees : Game<FivesAndThreesState> {
    val targetOption = RuleOption.Pick("fivesAndThrees.target", "Points that win the game", choices = listOf(61, 121), default = 61)
    val exactOption = RuleOption.Switch("fivesAndThrees.exact", "Exact finish", default = true)

    override val name = "Fives and Threes"
    override val overview = "Dominoes scored on a pegboard, as played in British pubs. Make the ends of the line add up to fives or threes, and peg to exactly 61."
    override val traits = Traits(Length.MEDIUM, Difficulty.MODERATE)
    override val serializer = FivesAndThreesState.serializer()

    // An app before it lays the first tile across the line, as if it were a double
    override val wire = 248
    override val players = 2..4
    override val options = listOf(targetOption, exactOption, showMoves)
    override val category = GameCategory.TILES
    override val inPlay = MidGame(7, deal = 37)
    override val hasHands = true
    override val deals = true

    /** For going out, on top of what the last tile makes. */
    private const val OUT = 1

    override fun howToPlay(rules: Rules): List<Lesson> = lessons(rules)

    override fun worths(rules: Rules): List<Worth> =
        (1..MOST).groupBy(::worth).minus(0).toSortedMap().map { (worth, totals) -> Worth("Ends that make ${totals.joinToString(" or ")}", points(worth), PieceKind.DOMINO, pieces = emptyList()) }

    internal val knock = Move.Say("Knock")

    private val boneyard = PileId("boneyard")

    fun hand(seat: Seat) = PileId("hand", seat)

    override fun teams(players: Int, rules: Rules) = if (players == 4) teamsAcross(2, each = 2) else null

    override fun start(players: Int, rules: Rules, seed: Long): FivesAndThreesState {
        val random = Random(seed)
        val starter = seats(players).random(random)

        return deal(List(players) { emptyList() }, starter = starter, rules = rules, seed = random.nextLong()).dealtTo(starter, "goes first, picked at random")
    }

    /** A hand from tiles as given, for [start] and for tests that need to know every one. */
    internal fun deal(hands: List<List<Domino>>, boneyard: List<Domino> = emptyList(), starter: Seat = Seat(0), rules: Rules = Rules.DEFAULT, seed: Long = 0) =
        FivesAndThreesState(seats(hands.size).associateWith { hands[it.index] }, boneyard, Pegboard(rules[targetOption], hands.size), starter, rules, seed)

    override fun choices(state: FivesAndThreesState, seat: Seat): List<Choice<FivesAndThreesState>> = when {
        state.turn == null -> listOf(nextHand.together { state.dealtTo(state.everyone.inTurnAfter(state.starter).first(), "is next to start") })
        seat != state.turn -> emptyList()
        state.due > 0 -> listOf(Pegboard.peg(state.due).then { state.pegged(seat) })
        else -> state.plays(seat).ifEmpty { listOf(knock.then { state.goingOn(seat, Notice("knocks", seat, Sound.KNOCK)) }) }
    }

    override fun tries(state: FivesAndThreesState, seat: Seat): List<Try> {
        if (seat != state.turn || state.due > 0) return emptyList()

        val held = state.hands.getValue(seat)

        return state.line.places.map { tryAny(hand(seat), held.size, it, word = held.goingOut) { "That doesn't match" } } + Try(knock) { "You have a tile that fits" }
    }

    override fun outcome(state: FivesAndThreesState): Outcome? = state.scores.outcomeAt(state.rules[targetOption])

    override val stats: Stats<FivesAndThreesState> = Stats(
        sum("Points pegged") { pegged(it) },
        most("Best tile") { pegged(it) },
        count("Times made 15") { seat -> moveOf(seat) is Move.Play && after.line.open == 15 },
        count("Went out") { seat -> moveOf(seat) is Move.Play && after.hands.getValue(seat).isEmpty() },
        count("Knocks") { seat -> moveOf(seat) == knock },
        rounds = Rounds("hand", points = FivesAndThreesState::scores) { starts { it.turn == null } },
    )

    private fun Change<FivesAndThreesState>.pegged(seat: Seat): Int? = gained(seat, FivesAndThreesState::scores).takeIf { it > 0 && moveOf(seat) != null }

    override fun showsAtOnce(move: Move, view: TableView) = DominoLine.showsAtOnce(move)

    override fun view(state: FivesAndThreesState, seat: Seat): TableView = TableView(
        state.hands.views(PieceKind.DOMINO, seat, isOver = state.turn == null) + state.line.views() + dominoPile(boneyard, "Boneyard", PileLayout.ASIDE, state.boneyard.map { null }) + state.board.view(),
        outcome(state)?.lastWord() ?: state.notice,
        state.board.facts(),
        partners = state.scores.sideOf(seat) - seat,
    )

    private val FivesAndThreesState.everyone get() = hands.keys

    private fun FivesAndThreesState.dealtTo(starter: Seat, how: String): FivesAndThreesState {
        val random = Random(seed)
        val each = if (everyone.size == 2) 7 else 5
        val tiles = Domino.set(6).shuffled(random)

        return deal(tiles.hands(everyone.size, each), tiles.drop(everyone.size * each), starter, rules, random.nextLong()).copy(board = board, notice = Notice(how, starter))
    }

    private fun FivesAndThreesState.plays(seat: Seat): List<Choice<FivesAndThreesState>> {
        val held = hands.getValue(seat)

        return held.flatMapIndexed { position, tile ->
            line.placesFor(tile).map { Move.Play(hand(seat), listOf(position), it, word = held.goingOut).then { play -> played(seat, tile, play.to) } }
        }
    }

    private fun FivesAndThreesState.played(seat: Seat, tile: Domino, to: PileId): FivesAndThreesState {
        val laid = copy(hands = hands + (seat to hands.getValue(seat) - tile), line = line.adding(tile, to))
        val made = worth(laid.line.open)
        val out = if (laid.isOut(seat)) OUT else 0
        val needed = rules[targetOption] - scores.getValue(scores.sideOf(seat))

        val said = listOfNotNull("makes ${laid.line.open} for ${points(made)}".takeIf { made > 0 }, "goes out for ${points(out)}".takeIf { out > 0 }).joinToString(" and ").ifEmpty { "plays ${laid.line[to].last()}" }

        return when {
            made + out == 0 -> laid.goingOn(seat, Notice(said, seat))
            rules[exactOption] && made + out > needed -> laid.goingOn(seat, Notice("$said, but needs exactly $needed", seat))
            else -> laid.copy(due = made + out, notice = Notice(said, seat))
        }
    }

    private fun FivesAndThreesState.pegged(seat: Seat): FivesAndThreesState {
        val pegged = copy(board = board.pegging(seat, due), due = 0)

        return if (outcome(pegged) != null) pegged.copy(turn = null) else pegged.goingOn(seat, checkNotNull(notice))
    }

    /** To the next seat that has any tiles, now that [seat] has done what [notice] says, unless a side is out or nobody can play. */
    private fun FivesAndThreesState.goingOn(seat: Seat, notice: Notice): FivesAndThreesState = when {
        isOut(seat) -> copy(turn = null, notice = notice)
        everyone.all { plays(it).isEmpty() } -> copy(turn = null, notice = notice.copy(text = "${notice.text}. Nobody can play, so the hand is over"))
        else -> copy(turn = everyone.inTurnAfter(seat).first { hands.getValue(it).isNotEmpty() }, notice = notice)
    }

    /** Whether nobody on its side has a tile left. */
    private fun FivesAndThreesState.isOut(seat: Seat) = scores.sideOf(seat).all { hands.getValue(it).isEmpty() }
}

/** The most that two ends come to for any points, as a double six and a double four. */
private const val MOST = 20

/** What ends that come to [total] score: a point for each five and each three in it, where they go evenly into it. */
internal fun worth(total: Int): Int = listOf(5, 3).sumOf { if (total % it == 0) total / it else 0 }

internal fun points(count: Int): String = "${Count(count, "point", "points")}"
