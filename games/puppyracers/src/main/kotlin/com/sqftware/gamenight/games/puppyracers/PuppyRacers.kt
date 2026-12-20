package com.sqftware.gamenight.games.puppyracers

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
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Yard
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.countRemembering
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random

/** In the bowl as the box shows them, the first nearest the left track. */
private val dyes = listOf(Dye.RED, Dye.ORANGE, Dye.YELLOW, Dye.BLUE, Dye.PURPLE)

private val puppies = listOf("Yellow puppy", "Dalmatian")

private val COUNT = listOf("One", "Two", "THREE!")

/** How many ticks each of the [COUNT] is said for, and how many there are before the race starts on the last. */
private const val SECOND = 15
private val COUNTED = (COUNT.size - 1) * SECOND

/**
 * A player who has pressed so many times [alone], with nobody else pressing and no ball coming through their gate, as when the other has
 * left, tips the toy toward their side at one press in so many, as they would to get at the balls on the other.
 */
private const val LONELY = 4 * Yard.STEPS
private const val TIPS = 16

/** The [racers] and [balls] once so many [ticks] have gone by, the first of them for the count, and how many presses each seat has made [alone]. */
data class RacersState(val racers: List<Yard.Racer>, val balls: List<Ball>, val seed: Long, val ticks: Int = 0, val alone: List<Int> = racers.map { 0 }) {
    fun home(seat: Seat) = balls.count { it.side == seat.index && it.isHome }

    /** How many balls have gone through the gate of [seat], whether or not they are home yet. */
    fun fetched(seat: Seat) = balls.count { it.side == seat.index }

    fun ticked() = after(balls.rolled(racers)).copy(ticks = ticks + 1)

    /** With [these] balls, counting presses alone again from none for each seat that one has gone through the gate of since. */
    fun after(these: List<Ball>) = copy(balls = these, alone = alone.mapIndexed { at, presses -> if (these.count { it.side == at } > fetched(Seat(at))) 0 else presses })
}

/** Puppy Racers: both players mash their button to race their puppy up its track to fetch a ball from the yard and back, and once every ball is home, whoever has the most wins. */
object PuppyRacers : Game<RacersState> {
    override val name = "Puppy Racers"
    override val players = 2..2
    override val options = emptyList<Nothing>()
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(60, deal = 1)
    override val hasHands = false
    override val takesTurns = false
    override val hasChoices = false
    override val wire = 125

    // A press does the same whatever its seat has pressed since, so a player mashes faster than their line answers
    override val movesStandAlone = true

    private val yard = PileId("yard")
    val press = Move.Press(yard)

    override fun howToPlay(rules: Rules) = paragraphs(
        "Fetch the most balls. Your puppy is on your side: the yellow one on the left, the Dalmatian on the right.",
        "On THREE!, press your button as fast as you can. Each press moves your puppy up its track, through the gate and into the yard.",
        "There it flips over and pushes back down any ball that has rolled in front of it, through the gate and down past the wall, where the ball rolls into your side yard. Then it flips again at the bottom and races back up.",
        "Your puppy flips over only if you press your button in the middle. Anywhere else on it, its head starts to flip and falls back. Your button has to come back up before it can be pressed again.",
        "Once all ${dyes.size} balls are in the side yards, whoever fetched the most wins.",
    )

    override fun start(players: Int, rules: Rules, seed: Long) = RacersState(List(players) { Yard.Racer() }, startingBalls(Random(seed)), seed)

    /** The count, through which the balls roll down into the bowl and nobody can press. */
    override fun onward(state: RacersState) = if (state.ticks < COUNTED) state.ticked() else null

    override fun pause(state: RacersState) = TICK

    override fun timer(state: RacersState) = TICK.takeIf { state.ticks >= COUNTED && state.balls.any { !it.isStill } }

    override fun showsTimer(state: RacersState) = false

    // Its timer only lets the balls roll on
    override fun isDeadline(state: RacersState) = false

    override fun timeUp(state: RacersState) = state.ticked()

    override fun choices(state: RacersState, seat: Seat): List<Choice<RacersState>> = listOf(press.then(prompt = yard) { state.pressed(seat, it.isHard) })

    private fun RacersState.pressed(seat: Seat, isHard: Boolean): RacersState {
        val racer = racers[seat.index].pressed(isHard)
        val moved = racers.with(seat, racer)
        val random = Random(seed + seat.index * 1_000_003L + racer.presses)
        val tips = alone[seat.index] >= LONELY && random.nextInt(TIPS) == 0
        val jolted = balls.pressedBy(moved, random, tippedTo = seat.index.takeIf { tips })

        return copy(racers = moved, alone = alone.mapIndexed { at, presses -> if (at == seat.index) presses + 1 else 0 }).after(jolted)
    }

    override fun view(state: RacersState, seat: Seat): TableView {
        val left = state.balls.count { it.isInBowl }
        val shown = Yard(state.racers, state.balls.mapIndexed { at, ball -> ball.shown(dyes[at]) })

        return TableView(
            listOf(PileView(yard, "$left ${if (left == 1) "ball" else "balls"} in the yard", PileLayout.STACK, listOf(shown), kind = PieceKind.YARD)),
            notice = state.said(),
            facts = seats(state.racers.size).map { Fact(puppies[it.index], "${state.home(it)}", setOf(it)) },
            holdsTaps = false,
            ask = "Press to race",
        )
    }

    private fun RacersState.said(): Notice? {
        val first = outcome(this)?.places?.first()?.single()

        return when {
            first != null -> Notice("fetches ${home(first)}!", first, Sound.CHEER)
            racers.all { it.presses < 3 } -> Notice(COUNT[minOf(ticks / SECOND, COUNT.size - 1)])
            else -> null
        }
    }

    override fun outcome(state: RacersState): Outcome? = if (state.balls.all { it.isHome }) placedByHighest(state.racers.size, score = state::home) else null

    override val stats: Stats<RacersState> = Stats(
        atTheEnd("Balls fetched") { seat -> home(seat) },
        countRemembering("Trips without a ball") { seat, earlier ->
            turns(seat, atTheBowl = false) && earlier.lastOrNull { it.turns(seat, atTheBowl = true) }?.after?.fetched(seat) == after.fetched(seat)
        },
        count("Presses") { seat -> moveOf(seat) != null },
    )

    /** Whether the racer of [seat] turns here, at the bowl or back at its start. */
    private fun Change<RacersState>.turns(seat: Seat, atTheBowl: Boolean) =
        before.racers[seat.index].isComingBack != atTheBowl && after.racers[seat.index].isComingBack == atTheBowl
}
