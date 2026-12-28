package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

internal const val NO_CLOCK = 0

/** How long there is to respond without a clock, where the game goes on by itself all the same. */
private const val UNHURRIED = 8

/** How many times as long there is for a choice with much to weigh. */
private const val LONG = 4

/** Munchkin, in its color edition: kick open doors, kill monsters, take their Treasure and stab your friends in the back, to be the first at Level 10. */
object Munchkin : Game<Table> {
    override val name = "Munchkin"
    override val overview = "Kill the monsters, steal the treasure, stab your buddy. A silly dungeon crawl on cards, where friends help each other only until it pays not to."
    override val traits = Traits(Length.LONG, Difficulty.MODERATE)
    override val serializer = Table.serializer()
    override val players = 3..6
    override val category = GameCategory.CARDS
    override val isNiche = true
    override val wire = 291
    override val hasHands = true
    override val deals = true
    override val takesTurns = false

    val listens = RuleOption.Switch("munchkin.listens", "Listen at the door", default = false)
    val sharesWins = RuleOption.Switch("munchkin.sharesWins", "Shared victories", default = false)
    val clock = RuleOption.Pick("munchkin.clock", "Time to respond", listOf(3, 5, 8, NO_CLOCK), default = 5, words = mapOf(3 to "3 s", 5 to "5 s", 8 to "8 s", NO_CLOCK to "No clock"))
    override val options = listOf(listens, sharesWins, clock)

    override val inPlay get() = recorded

    override val stats = Stats<Table>(
        count("Fights won") { seat -> before.isWonBy(seat, after) },
        count("Deaths") { seat -> !before[seat].isDead && after[seat].isDead },
        rounds = Rounds("turn", label = "Level after each turn", points = { table -> seats(table.players.size).associate { setOf(it) to table[it].level } }) { endsTurn || after.winners.isNotEmpty() },
    )

    private val Change<Table>.endsTurn: Boolean get() = before.opening == null && after.turn.phase == Phase.BEFORE && before.active != after.active

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long): Table = dealt(players, seed, rules[clock].takeIf { it != NO_CLOCK }, rules[listens], rules[sharesWins])

    override fun choices(state: Table, seat: Seat): List<Choice<Table>> = state.choices(seat)
    override fun waitingOn(state: Table, able: Set<Seat>) = state.waitsFor
    override fun isContested(state: Table) = state.isContested

    /** What is put on a player is turned up for all to read first, or goes to their hand, and what is put into a fight is raced for. */
    override fun showsAtOnce(move: Move, view: TableView) = false

    override fun onward(state: Table): Table? = if (state.asked?.question?.waitsFor?.isEmpty() == true) state.after(null) else null
    override fun canBeStopped(state: Table) = state.asked?.question?.asks?.isNotEmpty() == true

    /** What is turned up has words to read, and whoever could do something about it needs a moment to think. */
    override fun pause(state: Table): Duration = when {
        canBeStopped(state) -> (state.seconds ?: UNHURRIED).seconds / 2
        state.shown.isNotEmpty() -> 2.seconds
        else -> 1200.milliseconds
    }

    /** Whoever holds a win up has longer too, but nobody has forever. */
    override fun timer(state: Table): Duration? {
        val question = state.asked?.question
        val claim = state.fight?.claim
        val isTimed = if (question != null) question.silence != null else claim != null
        val isLong = question?.isLong ?: claim?.holding?.isNotEmpty() == true

        return state.seconds?.takeIf { isTimed }?.let { (if (isLong) it * LONG else it).seconds }
    }

    override fun timerFrom(state: Table): Any? = listOf(state.asked?.answers?.size, state.stakes, state.fight?.claim?.turns)
    override fun timeUp(state: Table): Table = state.timeIsUp()

    override fun view(state: Table, seat: Seat): TableView = state.seen(seat)

    override fun outcome(state: Table): Outcome? = if (state.winners.isEmpty()) null else placedByHighest(state.players.size) { if (it in state.winners) Table.WINNING else state[it].level }
}

/** Whether [seat] won the fight there was, as it was over by [then]. Only that brings more levels than those for what was killed outright before. */
internal fun Table.isWonBy(seat: Seat, then: Table): Boolean = fight?.run { fighter == seat && then.fight == null && then[seat].level > this@isWonBy[seat].level + earned } == true

/** Whoever has yet to answer is given the mildest answer there is, or lets a win go through. */
private fun Table.timeIsUp(): Table = if (asked != null) after(checkNotNull(asked.question.silence)) else waitsFor.fold(this) { table, seat -> if (table.fight?.claim == null) table else table.does(Deed.SaysOkay(seat)) }
