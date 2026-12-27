package com.sqftware.gamenight.tools.recorder

import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Recorded
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.moved
import com.sqftware.gamenight.table.settledDeal
import com.sqftware.gamenight.table.waited
import kotlinx.serialization.json.Json

private val GAMES = Catalog.associateBy { it.name.lowercase() }

internal fun gameNamed(name: String): Game<*> = GAMES[name.lowercase()] ?: fail("No game is called $name. There are ${GAMES.keys.joinToString()}")

internal val Move.written: String get() = Json.encodeToString(Move.serializer(), this)

/** A line of a [Script]: [what] happens, as it is written there, and what is [said] of it. */
internal class Line(val what: String, val said: String = "") {
    constructor(recorded: Recorded) : this(recorded.move?.let { "${recorded.seat.index} ${it.written}" } ?: "$WAIT ${recorded.times}", recorded.said)

    val written get() = "$what | $said"

    /** What it records at [match], or null where there is no such move. */
    fun at(match: Match<*>): Recorded? {
        val (who, move) = "$what ".split(" ", limit = 2).map { it.trim() }
        if (who == WAIT) return waited(move.toInt(), said)
        val seat = who.toIntOrNull() ?: fail("Neither a seat nor a wait: $what")

        return if (move.startsWith("#")) match.shownTo(Seat(seat)).moves.getOrNull(move.drop(1).toInt() - 1)?.let { Recorded(Seat(seat), it, said) } else moved(seat, move, said)
    }

    companion object {
        private const val WAIT = "wait"
    }
}

/**
 * A recording as text, to be changed a line at a time:
 *
 *     hearts, 4 seats, seed 12, still 23 | What is said of the deal
 *     0 {"type":"say","word":"Collect"} | Seat 0's move, as devices write it
 *     1 #3 | Seat 1's, the third of those it is offered, as `play` numbers them
 *     wait 40 | Nobody moves while the game's time runs out 40 times
 *     // A note
 */
internal class Script(val game: Game<*>, val seats: Int, val seed: Long, val still: Int, val said: String, val lines: List<Line>) {
    val head get() = "${game.name.lowercase()}, $seats seats, seed $seed, still $still | $said"

    companion object {
        private val HEAD = Regex("(.+), (\\d+) seats, seed (-?\\d+), still (\\d+)")

        fun read(text: String): Script {
            val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("//") }.map { it.substringBefore(" |").trim() to it.substringAfter(" |", "").trim() }
            val (head, said) = lines.firstOrNull() ?: fail("The script is empty")
            val (name, seats, seed, still) = HEAD.matchEntire(head)?.destructured ?: fail("Not the head of a script: $head")

            return Script(gameNamed(name), seats.toInt(), seed.toLong(), still.toInt(), said, lines.drop(1).map { (what, said) -> Line(what, said) })
        }

        /** What [game] has to watch, or null where it has nothing or comes with drawings, which no line can say. */
        fun of(game: Game<*>): Script? = (game.inPlay as? Recording)?.takeIf { recording -> recording.moves.all { it.drawings.isEmpty() } }?.run {
            Script(game, seats, seed, still, said, moves.map(::Line))
        }
    }
}

/** A [line] of a script as it played: what it [recorded], from the match [before] it through each it came to [after]. */
internal class Played(val line: Line, val recorded: Recorded, val before: Match<*>, val after: List<Match<*>>)

/** A [script] as it is played from its deal, a line at a time, up to one that can't be, if any, which is [stuck]. */
internal class Performance(val script: Script) {
    val dealt: Match<*> = script.run {
        if (seats !in game.players) fail("${game.name} is for ${game.players} players")
        game.settledDeal(seats, Rules.DEFAULT, seed)
    }
    val played = mutableListOf<Played>()
    var stuck: Line? = null
        private set

    val last: Match<*> get() = played.lastOrNull()?.after?.last() ?: dealt

    val recording get() = Recording(script.seats, script.seed, script.still, script.said, played.map { it.recorded })

    /** Plays [line] next, and tells whether it could. */
    fun plays(line: Line): Boolean {
        val before = last
        val recorded = line.at(before)
        val after = recorded?.let { before.after(it) }

        if (after == null) stuck = line else played += Played(line, recorded, before, after.map { it.match })

        return after != null
    }
}

internal fun Script.performed() = Performance(this).also { lines.all(it::plays) }
