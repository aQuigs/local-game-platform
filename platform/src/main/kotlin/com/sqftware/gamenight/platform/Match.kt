package com.sqftware.gamenight.platform

/** What one seat is told after every move. */
data class Snapshot<M, V>(
    val version: Int,
    val view: V,
    val moves: List<M>,
    /** The version at which this seat was first offered [moves]: a move answers any snapshot from then on. */
    val offeredSince: Int,
    /** Every seat the game is waiting on, which a seat offered [moves] need not be. */
    val toAct: Set<Seat>,
    val outcome: Outcome?,
)

/** One game being played, as a value. This is the only place a move is checked and applied, whoever sends it. */
class Match<S, M, V> private constructor(
    private val game: Game<S, M, V>,
    val seats: List<Seat>,
    val state: S,
    val version: Int,
    previous: Match<S, M, V>?,
    mover: Seat?,
) {
    val outcome: Outcome? = game.outcome(state)

    private val next: S? = if (outcome == null) game.onward(state) else null

    private val moves: Map<Seat, List<M>> = seats.associateWith { if (next == null) game.legalMoves(state, it) else emptyList() }

    private val offeredSince: Map<Seat, Int> = seats.associateWith { seat ->
        // The mover is offered its moves afresh even when they read the same, since its own move changed what they would do
        val unchanged = previous != null && seat != mover && previous.moves[seat] == moves[seat]

        if (unchanged) previous.offeredSince.getValue(seat) else version
    }

    /** The match after what happens next by itself, if anything does. */
    val onward: Match<S, M, V>? get() = next?.let { Match(game, seats, it, version + 1, previous = this, mover = null) }

    /** Every seat with a legal move. */
    val able: Set<Seat> get() = moves.filterValues { it.isNotEmpty() }.keys

    val toAct: Set<Seat> get() = game.waitingOn(state, able)

    fun snapshot(seat: Seat) = Snapshot(version, game.view(state, seat), moves.getValue(seat), offeredSince.getValue(seat), toAct, outcome)

    /**
     * The match after [seat] makes [move], or null when that is not legal or is stale. A move is stale once its seat has
     * moved, or been offered other moves, since the snapshot numbered [seen], as when a second tap lands after the first
     * was played. Seats acting at once do not make each other stale.
     */
    fun play(seat: Seat, move: M, seen: Int): Match<S, M, V>? {
        val fresh = seen in offeredSince.getValue(seat)..version
        val legal = moves.getValue(seat).any { game.covers(it, move) }

        return if (fresh && legal) Match(game, seats, game.play(state, seat, move), version + 1, previous = this, mover = seat) else null
    }

    companion object {
        fun <S, M, V> start(game: Game<S, M, V>, players: Int, rules: Rules, seed: Long): Match<S, M, V> {
            require(players in game.players) { "${game.name} takes ${game.players} players, not $players" }

            return Match(game, seats(players), game.start(players, rules, seed), version = 0, previous = null, mover = null)
        }
    }
}
