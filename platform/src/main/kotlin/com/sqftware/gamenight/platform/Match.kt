package com.sqftware.gamenight.platform

/** What one seat is told after every move: its own view of the game and what it may do next. */
data class Snapshot<M, V>(
    /** Which state of the match this shows; a move says which one it was made against. */
    val version: Int,
    val view: V,
    val moves: List<M>,
    /** Every seat the game is waiting on. */
    val toAct: Set<Seat>,
    val outcome: Outcome?,
)

enum class Refusal {
    /** What the seat may do has changed since the snapshot its move answers. */
    STALE,
    NOT_LEGAL,
}

sealed interface Played<out T> {
    data class Accepted<T>(val match: T) : Played<T>

    data class Refused(val reason: Refusal) : Played<Nothing>
}

/**
 * One game being played. This is the only place a move is checked and applied, whoever sends it: the host's own screen,
 * another phone or a test. It is a value, so a host swaps in the whole next match on each move.
 */
class Match<S, M, V> private constructor(
    private val game: Game<S, M, V>,
    val seats: List<Seat>,
    val state: S,
    val version: Int,
    previous: Match<S, M, V>?,
) {
    private val moves: Map<Seat, List<M>> = seats.associateWith { game.legalMoves(state, it) }

    /** For each seat, the version at which it was first offered the moves it has now. */
    private val offeredSince: Map<Seat, Int> = seats.associateWith { seat ->
        if (previous != null && previous.moves[seat] == moves[seat]) previous.offeredSince.getValue(seat) else version
    }

    val outcome: Outcome? get() = game.outcome(state)

    val toAct: Set<Seat> get() = moves.filterValues { it.isNotEmpty() }.keys

    fun snapshot(seat: Seat) = Snapshot(version, game.view(state, seat), moves[seat].orEmpty(), toAct, outcome)

    /**
     * [seat] makes [move], having last seen the snapshot numbered [seen].
     *
     * The move is stale, and refused even if it would be legal, when what the seat may do has changed since that
     * snapshot: it was chosen from other options, or from the same options at a moment that has passed, as when a second
     * tap lands after the first was played. Seats acting at once do not make each other stale, since one seat's move
     * leaves what the others were offered as it was.
     */
    fun play(seat: Seat, move: M, seen: Int): Played<Match<S, M, V>> {
        val offered = moves[seat].orEmpty()
        val since = offeredSince[seat] ?: version

        return when {
            seen !in since..version -> Played.Refused(Refusal.STALE)
            move !in offered -> Played.Refused(Refusal.NOT_LEGAL)
            else -> Played.Accepted(Match(game, seats, game.play(state, seat, move), version + 1, previous = this))
        }
    }

    companion object {
        fun <S, M, V> start(game: Game<S, M, V>, players: Int, rules: Rules, seed: Long): Match<S, M, V> {
            require(players in game.players) { "${game.name} takes ${game.players} players, not $players" }

            return Match(game, seats(players), game.start(players, rules, seed), version = 0, previous = null)
        }
    }
}
