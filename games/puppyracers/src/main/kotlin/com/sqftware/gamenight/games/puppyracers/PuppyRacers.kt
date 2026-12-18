package com.sqftware.gamenight.games.puppyracers

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Yard
import com.sqftware.gamenight.table.Yard.Companion.STEPS
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.math.pow
import kotlin.random.Random

/** In the bowl as the box shows them, the first nearest the left track. */
private val balls = listOf(Dye.RED, Dye.ORANGE, Dye.YELLOW, Dye.BLUE, Dye.PURPLE)

/** More than half of them, which nobody can catch up with. */
private val WINS = balls.size / 2 + 1

private val puppies = listOf("Yellow puppy", "Dalmatian")

private val COUNT = listOf("One", "Two", "THREE!")

/**
 * How likely each ball in the bowl is not to have rolled to the end of a track as its puppy gets there, and how likely one that is pushed
 * back is to pop out of the track as it goes through the gate, which the box says to put back in the yard. No source gives either.
 */
private const val MISSED = 0.6
private const val POPS = 0.15

/** How far along its track a racer is coming back as the ball it pushes goes through its gate, to roll off into its side yard or pop out. */
internal const val GATE = 21

/** The [yard] as it is, with so many of the [COUNT] said that the race starts on the last. */
data class RacersState(val yard: Yard, val seed: Long, val counted: Int = 0) {
    fun home(seat: Seat) = yard.balls.count { it.track == seat.index && it.home != null }

    fun carried(seat: Seat) = yard.balls.indexOfFirst { it.track == seat.index && it.isPushed }.takeIf { it >= 0 }

    val bowl get() = yard.balls.indices.filter { yard.balls[it].isInBowl }
}

/** Puppy Racers: both players mash their button to race their puppy up its track to fetch a ball from the yard and back, and the first to bring home three wins. */
object PuppyRacers : Game<RacersState> {
    override val name = "Puppy Racers"
    override val players = 2..2
    override val options = emptyList<Nothing>()
    override val category = GameCategory.BOARD
    override val hasHands = false
    override val takesTurns = false
    override val hasChoices = false
    override val wire = 125

    // A press does the same whatever its seat has pressed since, so a player mashes faster than their line answers
    override val movesStandAlone = true

    private val yard = PileId("yard")
    val press = Move.Press(yard)

    override fun howToPlay(rules: Rules) = listOf(
        "Fetch the most balls. Your puppy is on your side: the yellow one on the left, the Dalmatian on the right.",
        "On THREE!, press your button as fast as you can. Each press moves your puppy up its track, through the gate and into the yard.",
        "There it flips over and pushes back down whatever ball has rolled in front of it. The ball rolls into your side yard, unless it pops out on the way, and your puppy flips again at the bottom and races back up.",
        "Your puppy flips over only if you press your button in the middle. Anywhere else, its head starts to flip and falls back.",
        "The first to fetch $WINS of the ${balls.size} balls wins.",
    )

    override fun start(players: Int, rules: Rules, seed: Long) = RacersState(Yard(List(players) { Yard.Racer() }, balls.map { Yard.Ball(it) }), seed)

    override fun onward(state: RacersState) = if (state.counted < COUNT.size - 1) state.copy(counted = state.counted + 1) else null

    override fun choices(state: RacersState, seat: Seat): List<Choice<RacersState>> = listOf(press.then(prompt = yard) { state.pressed(seat, it.isHard) })

    private fun RacersState.pressed(seat: Seat, isHard: Boolean): RacersState {
        val was = yard.racers[seat.index]
        val racer = was.pressed(isHard)
        val moved = copy(yard = yard.copy(racers = yard.racers.with(seat, racer)))
        val luck by lazy { Random(seed + seat.index * 1_000_003L + racer.presses).nextDouble() }
        val carried = carried(seat)

        return when {
            // Whichever has rolled to the end of its track, if any has
            racer.turnedAtTheBowl(was) && bowl.isNotEmpty() && luck >= MISSED.pow(bowl.size) ->
                moved.withBall(if (seat.index == 0) bowl.first() else bowl.last()) { copy(track = seat.index) }

            racer.isComingBack && racer.step == GATE && carried != null -> moved.withBall(carried) { if (luck < POPS) copy(track = null) else copy(home = this@pressed.home(seat)) }
            else -> moved
        }
    }

    private fun Yard.Racer.turnedAtTheBowl(was: Yard.Racer) = isComingBack && !was.isComingBack && step == STEPS

    private fun RacersState.withBall(ball: Int, change: Yard.Ball.() -> Yard.Ball) = copy(yard = yard.copy(balls = yard.balls.mapIndexed { at, it -> if (at == ball) it.change() else it }))

    override fun view(state: RacersState, seat: Seat): TableView {
        val left = state.bowl.size

        return TableView(
            listOf(PileView(yard, "$left ${if (left == 1) "ball" else "balls"} in the yard", PileLayout.STACK, listOf(state.yard), kind = PieceKind.YARD)),
            notice = state.said(),
            facts = seats(state.yard.racers.size).map { Fact(puppies[it.index], "${state.home(it)}", setOf(it)) },
            holdsTaps = false,
            ask = "Press to race",
        )
    }

    private fun RacersState.said(): Notice? {
        val first = outcome(this)?.places?.first()?.single()

        return when {
            first != null -> Notice("fetches $WINS!", first, Sound.CHEER)
            yard.racers.all { it.presses < 3 } -> Notice(COUNT[counted])
            else -> null
        }
    }

    override fun outcome(state: RacersState): Outcome? =
        if (seats(state.yard.racers.size).none { state.home(it) >= WINS }) null else placedByHighest(state.yard.racers.size, score = state::home)

    override val stats: Stats<RacersState> = Stats(
        atTheEnd("Balls fetched") { seat -> home(seat) },
        count("Trips without a ball") { seat -> after.yard.racers[seat.index].turnedAtTheBowl(before.yard.racers[seat.index]) && after.carried(seat) == null },
        count("Balls popped out") { seat -> before.carried(seat) != null && after.carried(seat) == null && before.home(seat) == after.home(seat) },
        count("Presses") { seat -> moveOf(seat) != null },
    )
}
