package com.sqftware.gamenight.games.mousetrap

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.LoosePiece
import com.sqftware.gamenight.table.Placement
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

/**
 * Mouse Trap, the edition of 1994, by its makers' rules: the players build a trap together as they go around the board, then send each other's mice under its
 * cage and turn its crank. The last mouse left wins. Whoever turns the crank has the trap in hand, so their own screen moves its loose pieces, and what
 * becomes of them is worked out here.
 */
object MouseTrap : Game<MouseTrapState> {
    override val name = "Mouse Trap"
    override val overview = "Build a crazy contraption piece by piece as you go around the board, then turn the crank to drop the cage on the other mice."
    override val traits = Traits(Length.MEDIUM, Difficulty.EASY)
    override val serializer = MouseTrapState.serializer()
    override val players = 2..4
    override val options = emptyList<RuleOption<*>>()
    override val category = GameCategory.BOARD
    override val hasHands = false
    override val wire = 270
    override val inPlay get() = recorded
    override val glimpse = MidGame(105)

    internal val die = PileId("die")
    internal val trap = PileId("trap")

    internal val roll = Move.Roll(die)
    internal val hold = Move.Hold(trap)
    internal val pickUp = Move.Say("Pick up what you caught", at = listOf(trap))
    internal val done = Move.Say("Done")

    override fun howToPlay(rules: Rules) = howToPlay

    override fun start(players: Int, rules: Rules, seed: Long): MouseTrapState {
        val random = Random(seed)
        val first = seats(players).random(random)

        return MouseTrapState(random.nextLong(), first, Contenders(players), List(players) { 0 }, List(players) { 0 }, said = Notice("goes first", first))
    }

    override fun choices(state: MouseTrapState, seat: Seat): List<Choice<MouseTrapState>> = if (seat != state.turn) emptyList() else with(state) {
        when (phase) {
            Phase.Roll -> listOf(roll.then { rolled(seat) })
            is Phase.Building -> listOf(hold.then { made -> (made.held as? Contraption)?.let(trap::builtBy)?.let { built(it, phase) } ?: this })
            is Phase.Robbing -> phase.rivals.map { rival -> Move.Point(rival).then { robbed(rival, phase.pieces).next() } }
            is Phase.Cranking -> cranking(phase)
            is Phase.Caught -> listOf(pickUp.then { pickedUp() })
            else -> emptyList()
        }
    }

    /** With a mouse under the cage, there is every reason to go on, so nobody is done by a slip. A rival touched again is left alone after all. */
    private fun MouseTrapState.cranking(phase: Phase.Cranking): List<Choice<MouseTrapState>> = listOfNotNull(
        done.then { next() }.takeIf { underCage.isEmpty() },
        phase.move?.let { rival -> roll.then { copy(cheese = cheese.with(turn, cheese[turn.index] - 1)).rolled(rival) } },
        hold.then { made -> handled(made.held as? Contraption) }.takeIf { underCage.isNotEmpty() },
    ) + movable.map { rival -> Move.Point(rival).then { copy(phase = Phase.Cranking(rival.takeIf { it != phase.move })) } }

    override fun premoves(state: MouseTrapState, seat: Seat): List<Premove> = if (seat == state.turn || seat !in state.contenders.stillIn) emptyList() else listOf(Premove(roll))

    override fun waitingOn(state: MouseTrapState, able: Set<Seat>): Set<Seat> = if (onward(state) == null) able else setOf(state.turn)

    override fun onward(state: MouseTrapState): MouseTrapState? = with(state) {
        when (phase) {
            is Phase.Rolling -> copy(phase = Phase.Walking(phase.mouse, face, from = spaces[phase.mouse.index]), said = if (phase.mouse == turn) Notice("rolls $face", turn) else Notice("rolls $face for ${phase.mouse.named}", turn))
            is Phase.Walking -> stepped(phase)
            is Phase.Sent -> if (spaces[turn.index] == phase.to) next() else copy(spaces = spaces.with(turn, phase.to))
            is Phase.Placed -> seenOn(phase)
            is Phase.Launched -> if (phase.catches) copy(phase = Phase.Caught(phase.reaction), said = Notice("catches ${underCage.named}!", turn)) else escaped()
            else -> null
        }
    }

    override fun pause(state: MouseTrapState) = when (val phase = state.phase) {
        is Phase.Rolling -> 1100.milliseconds
        // For what is printed where it lands to be read before the turn passes, and what is seen of the board with it
        is Phase.Walking -> if (phase.left > 0) 280.milliseconds else 700.milliseconds
        is Phase.Placed -> 900.milliseconds
        is Phase.Launched -> (phase.reaction.millis + 700).milliseconds
        else -> 900.milliseconds
    }

    override fun view(state: MouseTrapState, seat: Seat) = state.view(seat)

    override fun outcome(state: MouseTrapState) = state.contenders.outcome

    override val stats: Stats<MouseTrapState> = Stats(
        sum("Mice caught") { seat -> if (seat == before.turn) -added { it.contenders.stillIn.size } else 0 },
        count("Times the trap was set off") { seat -> seat == after.turn && starts { it.phase is Phase.Launched } },
        count("Times it stalled") { seat -> seat == before.turn && (before.phase as? Phase.Launched)?.catches == false },
        sum("Cheese taken") { seat -> added { it.cheese[seat.index] }.coerceAtLeast(0) },
    )

    private fun MouseTrapState.rolled(mouse: Seat) = Random(seed).let { copy(seed = it.nextLong(), face = it.nextInt(1, 7), rolls = rolls + 1, phase = Phase.Rolling(mouse)) }

    private fun MouseTrapState.stepped(walk: Phase.Walking): MouseTrapState = when {
        walk.left > 0 -> copy(spaces = spaces.with(walk.mouse, next(spaces[walk.mouse.index])), phase = walk.copy(left = walk.left - 1))
        // Whoever moves a rival's mouse only moves it: what is printed there is for those who land by their own roll
        walk.mouse != turn -> atTheCrank()
        else -> landed()
    }

    private fun MouseTrapState.landed(): MouseTrapState = when (val space = space) {
        is Space.Build -> if (trap.isBuilt || contenders.stillIn.size !in space.players) next() else copy(phase = Phase.Building(min(space.parts, Contraption.PARTS - trap.built)))
        is Space.Cheese -> if (space.pieces > 0) fed(space.pieces) else losing(-space.pieces)
        is Space.Go -> copy(phase = Phase.Sent(spaces[turn.index], space.to), said = Notice(if (space.to > spaces[turn.index]) "moves ahead" else "goes back", turn))
        Space.Rob -> robbing(ROBBED)
        Space.Crank -> if (trap.isBuilt) atTheCrank() else next()
        Space.Safe, Space.Nothing -> next()
    }

    /** A turn at the crank goes on while there is a mouse to catch, or one to move. */
    private fun MouseTrapState.atTheCrank(said: Notice = if (underCage.isEmpty()) this.said else Notice("sets the trap", turn)) =
        if (underCage.isEmpty() && movable.isEmpty()) next(said) else copy(phase = Phase.Cranking(), said = said)

    /** It loses so many cheeses, or all it has, to the pile. */
    private fun MouseTrapState.losing(pieces: Int): MouseTrapState {
        val lost = min(pieces, cheese[turn.index])

        return if (lost == 0) next() else copy(cheese = cheese.with(turn, cheese[turn.index] - lost)).next(Notice("loses ${cheeses(lost)}", turn))
    }

    /** Takes cheese from the pile, and what that is short of from the rival with the most. */
    private fun MouseTrapState.fed(pieces: Int, said: Notice = Notice("takes ${cheeses(pieces)}", turn)): MouseTrapState {
        val there = min(pieces, pile)
        val fed = copy(cheese = cheese.with(turn, cheese[turn.index] + there), said = if (there > 0) said else this.said)

        return if (there < pieces) fed.robbing(pieces - there) else fed.next()
    }

    private fun MouseTrapState.robbing(pieces: Int): MouseTrapState {
        val most = rivals.maxOf { cheese[it.index] }
        val richest = rivals.filterTo(mutableSetOf()) { cheese[it.index] == most }

        return when {
            most == 0 -> next()
            richest.size == 1 -> robbed(richest.single(), pieces).next()
            else -> copy(phase = Phase.Robbing(richest, pieces))
        }
    }

    private fun MouseTrapState.robbed(rival: Seat, pieces: Int): MouseTrapState {
        val taken = min(pieces, cheese[rival.index])

        return copy(cheese = cheese.with(turn, cheese[turn.index] + taken).with(rival, cheese[rival.index] - taken), said = Notice("takes ${cheeses(taken)} from ${rival.named}", turn))
    }

    /** The next part is [on]. */
    private fun MouseTrapState.built(on: Contraption, building: Phase.Building) =
        copy(trap = on, phase = Phase.Placed(building.parts, building.cheese), said = Notice(if (on.isBuilt) "finishes the trap!" else "adds ${thePart(on.built)}", turn))

    /** Once all of this turn's parts are on, they are paid for. */
    private fun MouseTrapState.seenOn(placed: Phase.Placed) = if (placed.parts > 1) copy(phase = Phase.Building(placed.parts - 1, placed.cheese)) else fed(placed.cheese, said)

    /** The trap as whoever has it in hand moved it. A piece let go of stays only if it lies well enough to. */
    private fun MouseTrapState.handled(report: Contraption?): MouseTrapState {
        val told = report?.let(trap::after) ?: return this
        val set = trap.letGoBy(told)?.let(told::settled) ?: told
        if (!set.hasSnapped) return copy(trap = set)

        val launch = launch(set.setting(), set.jolt / JOLTS)

        return copy(
            trap = set.with(launch.after).run { copy(lies = lies - launch.down, turned = 0, jolt = 0, told = set.told + 1) },
            phase = Phase.Launched(launch.reaction, catches = launch.stalled == null),
            said = Notice("turns the crank…", turn, isPassing = true),
        )
    }

    /** A miss lets every mouse under the cage run to safety. */
    private fun MouseTrapState.escaped() = copy(spaces = spaces.mapIndexed { mouse, space -> if (Seat(mouse) in underCage) SAFE else space })
        .atTheCrank(Notice("misses, and ${underCage.named} ${if (underCage.size == 1) "runs" else "run"} to safety", turn))

    private fun MouseTrapState.pickedUp(): MouseTrapState {
        val mice = underCage
        val won = mice.sumOf { cheese[it.index] }
        val without = contenders.without(mice)
        val said = when {
            without.outcome != null -> "has the last mouse left!"
            won > 0 -> "takes ${mice.named}'s ${cheeses(won)}"
            else -> "has caught ${mice.named}"
        }

        return copy(contenders = without, cheese = cheese.mapIndexed { index, had -> if (Seat(index) in mice) 0 else if (index == turn.index) had + won else had })
            .atTheCrank(Notice(said, turn))
    }

    private fun MouseTrapState.next(said: Notice = this.said) = copy(turn = contenders.stillIn.inTurnAfter(turn).first(), phase = Phase.Roll, said = said)

    private fun cheeses(pieces: Int) = if (pieces == 1) "1 cheese" else "$pieces cheeses"

    /** How many cheeses a rival is robbed of at once. */
    private const val ROBBED = 3

    /** A [Contraption] tells a jolt in hundredths of a centimeter a second. */
    private const val JOLTS = 100.0
}
