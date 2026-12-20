package com.sqftware.gamenight.games.bananagrams

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.EarlyEnd
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.LetterTile
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.clock
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.letterTiles
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.thenPlayed
import com.sqftware.gamenight.table.with
import com.sqftware.gamenight.words.spelled
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** One player's tiles: those [held] are yet to be laid in their [grid]. */
data class Hand(
    val held: List<LetterTile>,
    val grid: Grid = Grid(),
    /** Whether the wrong words in it are shown, until a tile is moved. */
    val isChecked: Boolean = false,
    val isResigning: Boolean = false,
    /** Why its player is out of the game, once they are. */
    val out: String? = null,
    /** Whose words they look at since. */
    val watched: Seat? = null,
)

data class BananagramsState(
    val rules: Rules,
    val hands: List<Hand>,
    val bunch: List<LetterTile>,
    /** Whether everyone's tiles are turned up. */
    val isSplit: Boolean = false,
    val seconds: Int = 0,
    val said: Notice? = null,
    /** Who has called Bananas!, while everyone looks at their words. */
    val caller: Seat? = null,
    /** Whether those have been checked. */
    val isJudged: Boolean = false,
)

/** Bananagrams: everyone at once makes a crossword of their own, and whoever has used up their tiles has everyone draw another, until there are too few. */
object Bananagrams : Game<BananagramsState> {
    /** How many tiles are drawn for one that is dumped. */
    private const val DUMPED_FOR = 3

    /** How many wrong words are told of. */
    private const val TOLD = 3

    private val TILES = letterTiles("A13 B3 C3 D6 E18 F3 G4 H3 I12 J2 K2 L5 M3 N8 O11 P3 Q2 R9 S6 T9 U6 V3 W3 X2 Y3 Z2")

    val peelOption = RuleOption.Switch("bananagrams.peel", "Peel for more tiles", default = true)
    val rottenOption = RuleOption.Switch("bananagrams.rotten", "A wrong word puts you out", default = true)

    override val name = "Bananagrams"
    override val wire = 81
    override val players = 1..8
    override val options = listOf(peelOption, rottenOption)
    override val category = GameCategory.WORDS
    override val inPlay get() = recorded
    override val hasHands = true
    override val deals = true
    override val takesTurns = false
    // Each builds words on a table of their own, and is asked to resign or join their words in a notice of their own
    override val isWatched = false

    override fun howToPlay(rules: Rules) = paragraphs(
        "Use up all your letters in a crossword of your own before anyone else does. Everyone plays at once, so be quick!",
        "You each start with 21 tiles, or 15 with five or six players, or 11 with more. The rest are the bunch. When everyone's ready, anyone calls Split! and all your tiles turn over.",
        "Drag tiles onto the table to make words that read across or down and all join up. Move them around as often as you like.",
        if (rules[peelOption]) {
            "When your last tile is down, call Peel! Everyone then takes another tile from the bunch, and so do you. Once there aren't enough left to go around, whoever uses up their tiles first calls Bananas! and wins. If you play alone, the first 21 tiles are all you need to use."
        } else {
            "When your last tile is down, call Bananas! and you win."
        },
        "Stuck with a letter? Drag it to the bunch to dump it, and you get $DUMPED_FOR others for it.",
        if (rules[rottenOption]) {
            "Everyone looks at the winner's words. If one isn't in the dictionary, such as a name, that player is a rotten banana and out of the game. Their tiles go back in the bunch, and the others play on."
        } else {
            "Your words are checked whenever you call. If one isn't in the dictionary, such as a name, it's marked in red for you to change."
        },
    )

    val bunch = PileId("bunch")
    val split = Move.Say("Split!")
    val peel = Move.Say("Peel!")
    val bananas = Move.Say("Bananas!")

    fun hand(seat: Seat) = PileId("hand", seat)

    fun pile(square: Square, seat: Seat) = PileId("${square.column},${square.row}", seat)

    private fun dealt(players: Int) = if (players <= 4) 21 else if (players <= 6) 15 else 11

    override fun start(players: Int, rules: Rules, seed: Long): BananagramsState {
        val tiles = TILES.shuffled(Random(seed))
        val each = dealt(players)

        return BananagramsState(rules, tiles.take(each * players).chunked(each).map { Hand(it) }, tiles.drop(each * players))
    }

    override fun choices(state: BananagramsState, seat: Seat): List<Choice<BananagramsState>> {
        val hand = state.hands[seat.index]

        return when {
            !state.isSplit -> listOf(split.then { state.copy(isSplit = true, said = Notice("calls Split!", seat)) })
            hand.out != null -> (state.playing - setOfNotNull(hand.watched)).map { other -> Move.Point(other).then { state.with(seat) { copy(watched = other) } } }
            hand.isResigning -> listOf(
                EarlyEnd.RESIGNING.yes.then { state.without(seat, "Resigned").copy(said = Notice("resigns", seat)) },
                EarlyEnd.RESIGNING.no.then { state.with(seat) { copy(isResigning = false) } },
            )
            else -> listOfNotNull(
                state.arranging(seat),
                if (hand.isDone) state.calling(seat) else null,
                EarlyEnd.RESIGNING.ask.then { state.with(seat) { copy(isResigning = true) } },
            )
        }
    }

    /** Nobody is kept waiting by another. */
    override fun waitingOn(state: BananagramsState, able: Set<Seat>): Set<Seat> = if (state.isSplit) emptySet() else able

    /** The tick of the clock that everyone plays by. */
    override fun timer(state: BananagramsState) = if (state.isSplit && state.caller == null) 1.seconds else null

    override fun showsTimer(state: BananagramsState) = false

    // Time that only goes by, which a move does as well just after
    override fun isDeadline(state: BananagramsState) = false

    override fun timeUp(state: BananagramsState) = state.copy(seconds = state.seconds + 1)

    override fun onward(state: BananagramsState): BananagramsState? = when {
        state.caller == null || state.winner != null -> null
        state.isJudged -> state.without(state.caller, "Rotten banana").copy(caller = null, isJudged = false)
        else -> state.judged(state.caller)
    }

    /** For everyone to read the words, and then which of them are wrong. */
    override fun pause(state: BananagramsState): Duration = if (state.isJudged) 5.seconds else 3.seconds

    override fun outcome(state: BananagramsState): Outcome? {
        val winner = state.winner ?: return null

        return placedByHighest(state.seats.size) { if (it == winner) 2 else if (it in state.playing) 1 else 0 }
    }

    override val stats: Stats<BananagramsState> = Stats(
        count("Peels called") { seat -> moveOf(seat) == peel && after.bunch.size < before.bunch.size },
        count("Tiles dumped") { seat -> (moveOf(seat) as? Move.Play)?.to == bunch },
        atTheEnd("Tiles laid") { seat -> hands[seat.index].grid.laid.size },
        atTheEnd("Words made") { seat -> hands[seat.index].grid.right.size },
        atTheEnd("Longest word") { seat -> hands[seat.index].grid.right.maxOfOrNull { it.size } ?: 0 },
    )

    // Tiles are arranged as one move, of which a dump goes face down into the bunch
    override fun showsAtOnce(move: Move, view: TableView) = move !is Move.Arrange

    override fun view(state: BananagramsState, seat: Seat): TableView {
        val hand = state.hands[seat.index]
        val shown = state.winner ?: state.caller ?: hand.watched ?: seat
        val grid = state.hands[shown.index].grid
        val wrong = if (state.hands[shown.index].isChecked) grid.wrong.flatten().toSet() else emptySet()

        val squares = grid.window.squares.map { square ->
            val (across, down) = square.column - grid.window.left to grid.window.top - square.row
            val glow = if (square in wrong) mapOf(0 to Glow.THREATENED) else emptyMap()

            PileView(pile(square, shown), "Row ${down + 1}, column ${across + 1}", PileLayout.STACK, listOfNotNull(grid.laid[square]), bare(across, down, 1, 1), kind = PieceKind.IVORY_TILE, glow = glow)
        }

        return TableView(
            squares +
                // With room for as many as it began with, for the rest to stay where it is. Nobody else's is here, which would send everyone the whole table again for every tile that anyone lays
                PileView(hand(seat), "Hand", PileLayout.SPREAD, hand.held.map { tile -> tile.takeIf { state.isSplit } }, gaps = (hand.held.size until dealt(state.hands.size)).toSet(), kind = PieceKind.IVORY_TILE) +
                PileView(bunch, "Bunch", PileLayout.STACK, state.bunch.map { null }, kind = PieceKind.POUCH),
            state.notice(hand),
            state.seats.mapNotNull { other -> state.hands[other.index].out?.let { Fact(it, seats = setOf(other)) } },
            // A tile is easily moved back, unlike a tap on a button, such as the one that comes up where Split! was just as someone else calls it
            holdsTaps = !state.isSplit || state.seconds == 0 || hand.isDone || hand.isResigning || hand.out != null,
        )
    }

    private val Hand.isDone get() = held.isEmpty() && grid.isJoined

    private val BananagramsState.seats get() = seats(hands.size)

    private val BananagramsState.playing get() = seats.filter { hands[it.index].out == null }

    /** Whoever called with no word wrong, or is the last one left. A player alone has nobody else to end with. */
    private val BananagramsState.winner: Seat? get() = when {
        caller != null -> caller.takeIf { isJudged && !hands[it.index].isChecked }
        hands.size == 1 -> seats.single().takeIf { playing.isEmpty() }
        else -> playing.singleOrNull()
    }

    /** Whether whoever is done now is done for good, with no more tiles for everyone to draw. */
    private val BananagramsState.isLast get() = !rules[peelOption] || hands.size == 1 || bunch.size < playing.size

    private fun BananagramsState.notice(hand: Hand): Notice? = when {
        winner != null -> lastWord()
        caller != null -> said
        hand.isResigning -> Notice("Resign the game?")
        hand.isChecked -> Notice(told(hand.grid))
        hand.watched != null -> Notice("These are ${hand.watched.named}'s words")
        hand.out != null -> Notice("Tap a player to see their words")
        hand.held.isEmpty() && !hand.grid.isJoined -> Notice("Join all your words")
        else -> said
    }

    private fun BananagramsState.lastWord(): Notice = when {
        caller != null -> Notice("goes bananas and wins in ${clock(seconds)}!", caller, Sound.CHEER)
        hands.size == 1 -> Notice("Better luck next time")
        else -> Notice("is the last one left, and wins", winner)
    }

    private fun told(grid: Grid) = grid.wrong.map(grid.laid::spelled).distinct().run { "${joinToString(limit = TOLD)} ${if (size == 1) "isn't a word" else "aren't words"}" }

    private fun BananagramsState.with(seat: Seat, change: Hand.() -> Hand) = copy(hands = hands.with(seat, hands[seat.index].change()))

    /** Any tile of [seat] goes anywhere on its table, back to its hand, or to the bunch while that has enough to give for it. */
    private fun BananagramsState.arranging(seat: Seat): Choice<BananagramsState> {
        val (held, grid) = hands[seat.index]
        val squares = grid.window.squares.associateBy { pile(it, seat) }
        val pieces = held.indices.map { PiecePlace(hand(seat), it) } + grid.laid.keys.map { PiecePlace(pile(it, seat), 0) }
        val free = squares.filterValues { it !in grid.laid }.keys

        return Move.Arrange(pieces, free.toList() + hand(seat) + listOfNotNull(Bananagrams.bunch.takeIf { bunch.size >= DUMPED_FOR })).thenPlayed { play ->
            val position = play.positions.single()
            val from = squares[play.from]
            val tile = if (from == null) held[position] else grid.laid.getValue(from)
            val lifted = if (from == null) Hand(held.filterIndexed { at, _ -> at != position }, grid) else Hand(held, grid.with(grid.laid - from))

            when (play.to) {
                hand(seat) -> with(seat) { lifted.copy(held = lifted.held + tile) }
                Bananagrams.bunch -> with(seat) { lifted.copy(held = lifted.held + bunch.take(DUMPED_FOR)) }.copy(bunch = mixed(bunch.drop(DUMPED_FOR), listOf(tile)), said = Notice("dumps a tile", seat))
                else -> with(seat) { lifted.copy(grid = grid.with(lifted.grid.laid + (squares.getValue(play.to) to tile))) }
            }
        }
    }

    private fun BananagramsState.calling(seat: Seat): Choice<BananagramsState> = (if (isLast) bananas else peel).then {
        when {
            !rules[rottenOption] && hands[seat.index].grid.wrong.isNotEmpty() -> with(seat) { copy(isChecked = true) }
            isLast -> copy(caller = seat, said = Notice("calls Bananas!", seat))
            else -> peeled(seat)
        }
    }

    private fun BananagramsState.peeled(by: Seat): BananagramsState {
        val drawn = playing.zip(bunch).toMap()

        return copy(hands = hands.zip(seats) { hand, seat -> hand.copy(held = hand.held + listOfNotNull(drawn[seat])) }, bunch = bunch.drop(drawn.size), said = Notice("calls Peel!", by))
    }

    private fun BananagramsState.judged(caller: Seat): BananagramsState {
        val grid = hands[caller.index].grid
        if (grid.wrong.isEmpty()) return copy(isJudged = true)

        return with(caller) { copy(isChecked = true) }.copy(isJudged = true, said = Notice("is a rotten banana! ${told(grid)}", caller, Sound.BUST))
    }

    /** The game without [seat], whose tiles go back in the bunch. */
    private fun BananagramsState.without(seat: Seat, why: String): BananagramsState {
        val (held, grid) = hands[seat.index]

        return with(seat) { Hand(emptyList(), out = why) }.copy(bunch = mixed(bunch, held + grid.laid.values))
    }

    /** These [tiles] mixed in with the [bunch], by what nobody has seen of it. */
    private fun mixed(bunch: List<LetterTile>, tiles: List<LetterTile>) = (bunch + tiles).shuffled(Random(bunch.hashCode()))
}
