package com.sqftware.gamenight.games.eelsandescalators

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.NO_CLOCK
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.glide
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.timeToRespond
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** How long there is to respond without a clock, where the game goes on by itself all the same, and how many times as long where there is much to weigh. */
private const val UNHURRIED = 8
private const val LONG = 4

/** The board game of 2021 in its Sailor Mouth Mode: a race that eels slide back and escalators carry ahead, with cards that move all of them, and its Show Mode without cards. */
object EelsAndEscalators : Game<EelsState> {
    val show = RuleOption.Switch("eels.show", "Show Mode", default = false)
    val youLose = RuleOption.Switch("eels.youLose", "“You Lose” Eel", default = true)
    val long = RuleOption.Switch("eels.long", "Long Eel", default = false)
    val exact = RuleOption.Switch("eels.exact", "Land on FINISH exactly", default = false)
    val threes = RuleOption.Switch("eels.threes", "Es-Ca-La-Tors", default = false)
    val clock = timeToRespond("eels.clock").copy(onlyWith = { !it[show] })

    override val name = "Eels and Escalators"
    override val overview = "Ride the escalators up, and don't slide down the eels. Everyone lays them out, and then plays cards to move them under each other."
    override val traits = Traits(Length.MEDIUM, Difficulty.EASY)
    override val serializer = EelsState.serializer()
    override val players = 2..10
    override val usualMost = BOX
    override val options = listOf(show, youLose, long, exact, threes, clock)
    override val category = GameCategory.BOARD
    override val isNiche = true
    override val wire = 308
    override val hasHands = true

    // Cards are played whenever their player likes
    override val takesTurns = false

    override val inPlay get() = recorded

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long): EelsState {
        val random = Random(seed)
        val first = seats(players).random(random)
        // No other eel may be nearer to START than the “You Lose” one, so it comes before them
        val toLay = listOfNotNull(
            if (rules[youLose]) Ride.YOU_LOSE else Ride.FOURTH_EEL,
            Ride.FIRST_ESCALATOR, Ride.FIRST_EEL, Ride.SECOND_ESCALATOR, Ride.SECOND_EEL, Ride.THIRD_ESCALATOR, Ride.THIRD_EEL,
            Ride.LONG_EEL.takeIf { rules[long] },
        )
        val hasCards = !rules[show]

        return EelsState(
            rules, random.nextLong(), List(players) { Player() }, Turn(first), first, toLay,
            packs = if (hasCards) Pack.entries.associateWith { Card.pack(it, players).shuffled(random) } else emptyMap(),
            sailors = if (hasCards) Sailor.entries.shuffled(random) else emptyList(),
        )
    }

    override fun choices(state: EelsState, seat: Seat): List<Choice<EelsState>> = state.choices(seat)

    override fun premoves(state: EelsState, seat: Seat): List<Premove> =
        if (seat == state.active || seat in state.waitsFor || state.isLaying) emptyList() else listOf(Premove(state.moveFor(seat, Act.Rolls)))

    override fun waitingOn(state: EelsState, able: Set<Seat>) = state.waitsFor

    /** Whether anyone could do something while play waits for another, as far as everyone can see. */
    override fun isContested(state: EelsState) = state.isOpen
    override fun isStudied(state: EelsState) = false

    // An eel or an escalator turns as it is laid, a pawn stands aside for others, and a card is first held up for all to read
    override fun showsAtOnce(move: Move, view: TableView) = false

    override fun onward(state: EelsState): EelsState? = when {
        state.asked != null -> if (state.asked.question.waitsFor.isEmpty()) state.after(null) else null
        state.isOver -> state.does(Answer(state.active, Act.EndsTurn))
        else -> null
    }

    override fun canBeStopped(state: EelsState) = state.asked?.question?.run { waitsFor.isEmpty() && asks.isNotEmpty() } == true

    override fun pause(state: EelsState): Duration {
        val gone = state.gone

        return when {
            canBeStopped(state) -> (state.seconds ?: UNHURRIED).seconds / 2
            state.isRead -> state.shown!!.card.words.length.let { letters -> (1200 + letters * 25).milliseconds }
            gone != null && state.winner == null -> state.wayOf(gone.seat).let { (via, to) -> glide(via.firstOrNull() ?: to, via.drop(1), to) } + 500.milliseconds
            else -> 1100.milliseconds
        }
    }

    override fun timer(state: EelsState): Duration? = state.asked?.question?.takeIf { it.hurries }?.let { question -> state.seconds?.let { (if (question.isLong) it * LONG else it).seconds } }
    override fun timerFrom(state: EelsState): Any? = state.prompt
    override fun timeUp(state: EelsState): EelsState = state.timeIsUp()

    override fun view(state: EelsState, seat: Seat): TableView = state.seen(seat)

    override fun outcome(state: EelsState): Outcome? = wonBy(listOfNotNull(state.winner), state.players.size) { seat -> state[seat].run { if (isOut) -1 else space } }

    override val stats = Stats<EelsState>(
        count("Escalators ridden") { seat -> rode(seat) > 0 },
        count("Eels slid down") { seat -> rode(seat) < 0 },
        count("Cards played") { seat -> after.isRead && !before.isRead && after.shown in before[seat].hand },
        most("Biggest climb") { seat -> rode(seat).takeIf { it > 0 } },
        most("Longest slide") { seat -> (-rode(seat)).takeIf { it > 0 } },
    )

    private val EelsState.seconds: Int? get() = rules[clock].takeIf { it != NO_CLOCK }
}
