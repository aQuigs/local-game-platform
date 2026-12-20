package com.sqftware.gamenight.games.paperfootball

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Desk
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

private const val TRIES = 4
private const val TOUCHDOWN = 6

/** What a ball is flicked for. One kicked through the goal is [worth] so many points. */
enum class Shot(val worth: Int) { SLIDE(0), EXTRA(1), FIELD_GOAL(3) }

data class PaperFootballState(
    /** How many turns each player gets. */
    val turns: Int,
    val turn: Seat,
    /** Of the next flick, each of which spins its own way. */
    val seed: Long,
    val at: Pose,
    /** Where the ball goes back to if it falls off. */
    val from: Pose = at,
    /** Of the ball, while it moves. */
    val speed: Pose? = null,
    /** How many turns both players have had in all. */
    val taken: Int = 0,
    val points: List<Int> = listOf(0, 0),
    val shot: Shot = Shot.SLIDE,
    val tries: Int = 0,
    /** Whether what was done with the ball is over, for everyone to see before it is laid elsewhere. */
    val isDone: Boolean = false,
    val said: Notice? = null,
)

/** Paper football: a folded sheet of paper is flicked across a desk to hang over its edge, and then through a goal of fingers. */
object PaperFootball : Game<PaperFootballState> {
    val turnsOption = RuleOption.Pick("paperfootball.turns", "Turns each", choices = listOf(3, 5, 7), default = 5)

    override val name = "Paper Football"
    override val players = 2..2
    override val options = listOf(turnsOption)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(10)
    override val hasHands = false
    override val wire = 80

    internal val desk = PileId("desk")
    internal val flick = Move.Flick(desk)
    internal val fieldGoal = Move.Say("Field goal")

    override fun howToPlay(rules: Rules) = paragraphs(
        "Score the most points in ${rules[turnsOption]} turns each. Flick the paper ball with your finger: swipe it toward the far edge of the desk, and the faster you swipe, the farther it goes.",
        "You have $TRIES tries a turn, each from where the ball stopped. If it falls off the desk, that try is gone and the ball goes back to where you flicked it from.",
        "Stop it with a point hanging over the far edge for a touchdown, worth $TOUCHDOWN. Then kick it once through the other player's fingers for ${Shot.EXTRA.worth} more.",
        "On your last try you can kick a field goal from where the ball is instead, worth ${Shot.FIELD_GOAL.worth}. A kick must go between the fingers and over the thumbs.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): PaperFootballState {
        val random = Random(seed)
        val first = Seat(random.nextInt(2))

        return PaperFootballState(rules[turnsOption], first, random.nextLong(), at = laid(random), said = Notice("goes first", first))
    }

    override fun choices(state: PaperFootballState, seat: Seat): List<Choice<PaperFootballState>> = if (seat != state.turn) emptyList() else listOfNotNull(
        flick.then { state.flicked(it) },
        fieldGoal.then { state.kickingFrom(state.at, Shot.FIELD_GOAL) }.takeIf { state.shot == Shot.SLIDE && state.tries == TRIES - 1 },
    )

    private fun PaperFootballState.flicked(by: Move.Flick) = copy(
        seed = seed + 1,
        from = at,
        speed = if (shot == Shot.SLIDE) by.slid(Random(seed)) else by.kicked(),
        said = Notice(if (shot == Shot.SLIDE) "flicks the ball" else "kicks", turn, Sound.FLICK, isPassing = true),
    )

    private fun PaperFootballState.kickingFrom(lying: Pose, shot: Shot) = copy(shot = shot, at = lying.stood(), isDone = false)

    override fun waitingOn(state: PaperFootballState, able: Set<Seat>) = if (able.isEmpty() && outcome(state) == null) setOf(state.turn) else able

    override fun onward(state: PaperFootballState) = when {
        state.speed != null -> if (state.shot == Shot.SLIDE) state.sliding() else state.flying()
        state.isDone -> state.followed()
        else -> null
    }

    override fun pause(state: PaperFootballState) = if (state.speed != null) TICK.seconds else 1.5.seconds

    private fun PaperFootballState.sliding(): PaperFootballState {
        val flight = Flight(at, speed).next(Flight::slide)
        val now = copy(at = flight.at, speed = flight.speed)
        val missed = now.copy(tries = tries + 1, isDone = tries + 1 == TRIES)
        val left = TRIES - missed.tries

        return when {
            flight.speed != null -> now.copy(said = said?.copy(sound = Sound.SLIDE))
            flight.at.isOnFloor -> missed.copy(isDone = true, said = Notice("Off the desk", sound = Sound.LAND))
            flight.at.isHanging -> now.copy(isDone = true).scoring(TOUCHDOWN, "Touchdown!")
            left == 0 -> missed.copy(said = Notice("is out of tries", turn))
            else -> missed.copy(said = Notice(if (left == 1) "has 1 try left" else "has $left tries left", turn, isPassing = true))
        }
    }

    private fun PaperFootballState.flying(): PaperFootballState {
        val flight = Flight(at, speed).next(Flight::fly)
        val now = copy(at = flight.at, speed = flight.speed)

        // Said as it goes through or comes down, while it is still on its way
        return when {
            isDone || flight.come == null -> now
            flight.come == Kick.GOOD -> now.copy(isDone = true).scoring(shot.worth, Kick.GOOD.said)
            else -> now.copy(isDone = true, said = Notice(flight.come.said, sound = Sound.LAND))
        }
    }

    private fun PaperFootballState.scoring(worth: Int, cry: String) = copy(
        points = points.mapIndexed { seat, points -> if (seat == turn.index) points + worth else points },
        said = Notice("$cry $worth ${if (worth == 1) "point" else "points"}", sound = Sound.CHEER),
    )

    private fun PaperFootballState.followed() = when {
        shot != Shot.SLIDE || tries == TRIES -> copy(taken = taken + 1, turn = turn.other, tries = 0, shot = Shot.SLIDE, at = laid(Random(-seed)), isDone = false)
        at.isOnFloor -> copy(at = from, isDone = false)
        else -> kickingFrom(Pose(0.0, Desk.LONG / 2), Shot.EXTRA)
    }

    override fun outcome(state: PaperFootballState) = if (state.taken < 2 * state.turns) null else placedByHighest(players = 2) { state.points[it.index] }

    override val stats: Stats<PaperFootballState> = Stats(
        count("Touchdowns") { seat -> scored(seat) == TOUCHDOWN },
        count("Extra points") { seat -> scored(seat) == Shot.EXTRA.worth },
        count("Field goals") { seat -> scored(seat) == Shot.FIELD_GOAL.worth },
        count("Kicks missed") { seat -> before.turn == seat && starts { it.isDone && it.shot != Shot.SLIDE } && scored(seat) == 0 },
        count("Off the desk") { seat -> before.turn == seat && starts { it.speed == null && it.shot == Shot.SLIDE && it.at.isOnFloor } },
        rounds = Rounds("round", points = { state -> seats(2).associate { setOf(it) to state.points[it.index] } }) { after.taken > before.taken && after.taken % 2 == 0 },
    )

    private fun Change<PaperFootballState>.scored(seat: Seat): Int = after.points[seat.index] - before.points[seat.index]

    override fun view(state: PaperFootballState, seat: Seat) = TableView(
        listOf(PileView(desk, "Desk", PileLayout.STACK, listOf(Desk(state.turn, state.at.shown(), isGoal = state.shot != Shot.SLIDE)), kind = PieceKind.DESK)),
        state.said,
        listOf(0, 1).map { Fact("Points", "${state.points[it]}", setOf(Seat(it))) } + Fact("Turn", "${minOf(state.taken / 2 + 1, state.turns)} of ${state.turns}"),
        ask = when {
            state.speed != null || state.isDone -> ""
            state.shot == Shot.SLIDE -> "Flick the ball: try ${state.tries + 1} of $TRIES"
            else -> "Flick it through the goal for ${state.shot.worth}"
        },
        // Nobody flicks by mistake
        holdsTaps = false,
    )
}
