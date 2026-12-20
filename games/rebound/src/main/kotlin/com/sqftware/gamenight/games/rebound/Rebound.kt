package com.sqftware.gamenight.games.rebound

import com.sqftware.gamenight.table.Alley
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Teams
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.outcomeAt
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sides
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.tieAt
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

private const val TARGET = 500
private const val EACH = 4

/** Red's and Blue's, as the pucks and score slides of the game are. */
private val DYES = listOf(Dye.RED, Dye.BLUE)

enum class Step {
    AIM,
    ROLL,

    /** All eight have been played and have stopped, and the round is scored. */
    SCORED,
}

data class ReboundState(
    /** The side that plays first this round, of [sides]. */
    val first: Int,
    val scores: Scores,
    /** This round's, in the order they were played. */
    val pucks: List<Puck> = emptyList(),
    val step: Step = Step.AIM,
    val clacks: Int = 0,
    val knocks: Int = 0,
    val drops: Int = 0,
    /** How many lay in the pit as the puck that rolls was pushed. */
    val downAtPush: Int = 0,
    val said: Notice? = null,
) {
    /** Red's and then Blue's: a seat alone, or partners. */
    val sides: List<Set<Seat>> get() = scores.keys.toList()

    /** Of [sides], whose puck is played [nth] in the round, and who plays it. */
    fun side(nth: Int): Int = (first + nth) % 2

    fun shooter(nth: Int = pucks.size): Seat = sides[side(nth)].let { it.elementAt(nth / 2 % it.size) }

    /** What [side] has scored this round so far, as the pucks lie. */
    fun scoring(side: Int): Int = pucks.filter { it.dye == DYES[side] }.sumOf(::worth)
}

/** How far each line printed across the left alley lies from the near wall, in meters, and what it is worth. */
internal val LINES = listOf(0.103 to 100, 0.152 to 50, 0.203 to 20, Alley.FOUL to 10)

/** What a puck is worth where it lies: what is printed on the line it is on, or the last it passed on its way down the left alley, and nothing short of the first or in the pit. */
internal fun worth(puck: Puck): Int = if (puck.isDown || puck.at.x > 0) 0 else LINES.firstOrNull { (along, _) -> puck.at.y - Alley.PUCK <= along }?.second ?: 0

/** Rebound, Ideal's game of 1971: push pucks up an alley to bounce off two rubber cushions and roll back down the other onto lines worth points. */
object Rebound : Game<ReboundState> {
    override val name = "Rebound"
    override val players = 2..4
    override val options = emptyList<Nothing>()
    override val category = GameCategory.MARBLES
    override val inPlay = MidGame(5, deal = 2)
    override val hasHands = false
    override val wire = 137

    internal val board = PileId("board")
    internal val push = Move.Shoot(board, from = 0, behind = 0)

    override fun howToPlay(rules: Rules) = paragraphs(
        "Be the first to $TARGET points. Each side has four pucks, red or blue. With three or four players, two of you are a team and take turns with its pucks.",
        "On your turn, put your finger on your puck behind the foul line in the right alley, push it up the alley and let go: it goes the way your finger went, " +
            "and the faster your finger, the faster it goes. If you are still holding it when your finger reaches the foul line, you take the shot over.",
        "The puck bounces off the two rubber cushions at the far end and rolls back down the left alley. Where it stops, it scores the number on the line " +
            "it is on, or the last line it passed: 10, 20, 50 or 100. Short of the 10, or in the pit at the end, it scores nothing.",
        "Every puck stays where it stops until the round is over, so knock your opponent's into the pit, or your own on to a better line. Once all eight " +
            "are played, the round is scored, and whoever scored more in it goes first in the next, or after a tie, whoever went second.",
        "If both sides pass $TARGET in the same round, the higher score wins, and if it's a tie, you play another round.",
    )

    override fun start(players: Int, rules: Rules, seed: Long) = ReboundState(first = Random(seed).nextInt(2), scores = sides(players).associateWith { 0 }).firstUp()

    override fun teams(players: Int, rules: Rules) = if (players > 2) Teams(DYES.map { it.title }, most = 2) else null

    override fun teamed(state: ReboundState, teams: List<Int>) = state.copy(scores = seats(teams.size).groupBy { teams[it.index] }.toSortedMap().values.associate { it.toSet() to 0 }).firstUp()

    private fun ReboundState.firstUp() = copy(said = Notice("goes first", shooter()))

    override fun choices(state: ReboundState, seat: Seat): List<Choice<ReboundState>> =
        if (state.step == Step.AIM && seat == state.shooter()) listOf(push.then { state.pushed(seat, it) }) else emptyList()

    private fun ReboundState.pushed(seat: Seat, shot: Move.Shoot): ReboundState {
        val puck = Puck(DYES[side(pucks.size)], seat, Alley.letGo(shot.from ?: 0, shot.behind ?: 0), shot.way * pushed(shot.fast))

        return copy(pucks = pucks + puck, step = Step.ROLL, downAtPush = pucks.count { it.isDown }, said = null)
    }

    override fun waitingOn(state: ReboundState, able: Set<Seat>) = if (state.step == Step.ROLL) setOf(state.pucks.last().by) else able

    override fun onward(state: ReboundState) = when (state.step) {
        Step.ROLL -> state.rolledOn()
        Step.SCORED -> state.takeIf { outcome(it) == null }?.nextRound()
        Step.AIM -> null
    }

    override fun pause(state: ReboundState) = if (state.step == Step.ROLL) TICK.seconds else 3.seconds

    private fun ReboundState.rolledOn(): ReboundState {
        val roll = pucks.rolled()
        val now = copy(pucks = roll.pucks, clacks = clacks + roll.clacks, knocks = knocks + roll.knocks, drops = drops + roll.drops)

        return when {
            roll.pucks.any { it.isRolling } -> now
            now.pucks.size < 2 * EACH -> now.copy(step = Step.AIM, said = now.stopped())
            else -> now.scored()
        }
    }

    /** Where the puck just played has stopped, and how many others it sent into the pit. */
    private fun ReboundState.stopped(): Notice {
        val puck = pucks.last()
        val sent = pucks.count { it.isDown } - downAtPush - if (puck.isDown) 1 else 0
        val lies = when {
            puck.isDown -> "puts a puck in the pit"
            worth(puck) > 0 -> "puts a puck on the ${worth(puck)}"
            puck.at.y > Alley.LONG -> "leaves a puck by the cushions"
            puck.at.x > 0 -> "leaves a puck in the right alley"
            else -> "leaves a puck short of the 10"
        }

        return Notice(lies + if (sent > 0) " and knocks ${if (sent == 1) "one" else "$sent"} into the pit" else "", puck.by)
    }

    private fun ReboundState.scored(): ReboundState {
        val won = scores.adding { side -> scoring(sides.indexOf(side)) }
        val told = DYES.indices.joinToString(", ") { "${DYES[it].title} ${scoring(it)}" }

        return copy(step = Step.SCORED, scores = won, said = won.tieAt(TARGET, "round") ?: Notice("This round: $told"))
    }

    private fun ReboundState.nextRound(): ReboundState {
        val (red, blue) = DYES.indices.map(::scoring)

        return copy(first = if (red == blue) 1 - first else if (red > blue) 0 else 1, pucks = emptyList(), step = Step.AIM).firstUp()
    }

    override fun outcome(state: ReboundState): Outcome? = if (state.step == Step.SCORED) state.scores.outcomeAt(TARGET) else null

    override val stats: Stats<ReboundState> = Stats(
        sum("Pucks on the 100") { seat -> ofRound(seat).count { worth(it) == 100 } },
        sum("Pucks in the pit") { seat -> ofRound(seat).count { it.isDown } },
        mostScored("Best round") { it.scores },
        rounds = Rounds("round", points = { it.scores }) { isRoundOver },
    )

    private val Change<ReboundState>.isRoundOver get() = before.step != Step.SCORED && after.step == Step.SCORED

    /** The pucks [seat] played in a round that this ends. */
    private fun Change<ReboundState>.ofRound(seat: Seat): List<Puck> = if (isRoundOver) after.pucks.filter { it.by == seat } else emptyList()

    override fun view(state: ReboundState, seat: Seat): TableView {
        val inHand = if (state.step == Step.SCORED) emptyList() else (state.pucks.size until 2 * EACH).map { DYES[state.side(it)] }
        val alley = Alley(
            state.pucks.map { Alley.Puck(it.dye, fine(it.at.x), fine(it.at.y)) },
            inHand,
            state.sides.map(state.scores::getValue),
            clacks = state.clacks,
            knocks = state.knocks,
            drops = state.drops,
        )
        val mine = state.sides.firstOrNull { seat in it }.orEmpty()

        return TableView(
            listOf(PileView(board, "Board", PileLayout.STACK, listOf(alley), kind = PieceKind.ALLEY)),
            state.said,
            state.sides.mapIndexed { side, seats -> Fact(DYES[side].title, "${state.scores.getValue(seats)}", seats) },
            partners = mine - seat,
            ask = if (state.step == Step.AIM && seat == state.shooter()) "Push your puck up the right alley · let go before the foul line" else "",
            // Nobody pushes by mistake
            holdsTaps = false,
        )
    }
}

private fun fine(meters: Double) = (meters * Alley.FINE).roundToInt()
