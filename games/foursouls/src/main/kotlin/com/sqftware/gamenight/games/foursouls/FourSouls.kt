package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

internal const val NO_CLOCK = 0
internal const val AT_RANDOM = 1

/** The Binding of Isaac: Four Souls, second edition: kill monsters, buy items and betray your friends, to be the first with four souls. */
object FourSouls : Game<Table> {
    override val name = "Isaac: Four Souls"
    override val overview = "The card game of The Binding of Isaac. Fight monsters, collect loot and treasure, make shaky deals with the others, and be the first to four souls."
    override val formerName = "Four Souls"
    override val traits = Traits(Length.LONG, Difficulty.HARD)
    override val serializer = Table.serializer()
    override val players = 2..6
    override val category = GameCategory.CARDS
    override val isNiche = true
    override val wire = 221
    override val hasHands = true
    override val deals = true
    override val takesTurns = false
    override val inPlay = MidGame(140, deal = 115)
    override val stats = Stats<Table>(
        count("Monsters killed") { seat -> (happened as? Waiting.Dying)?.run { who is Target.OfThing && before.thing(who.number) != null && killer == seat } },
        count("Deaths") { seat -> (happened as? Waiting.Dying)?.who == seat.target },
        count("Items bought") { seat -> before.active == seat && added { it.turn.bought } > 0 },
        count("Loot cards played") { seat -> after.stack.any { it is Waiting.Loot && it.number >= before.born && it.cause.source != null && it.by == seat } },
        sum("Coins gained") { seat -> added { it[seat].cents }.coerceAtLeast(0) },
        rounds = Rounds("turn", label = "Souls after each turn", points = { table -> seats(table.seats.size).associate { setOf(it) to table.score(it) } }) { endsTurn || after.winners.isNotEmpty() },
    )

    private val Change<Table>.endsTurn: Boolean get() = before.opening == null && after.turn.phase == Phase.START && (before.turn.phase != Phase.START || after.active != before.active)

    /** What was next to happen before this, and has. */
    private val Change<Table>.happened: Waiting? get() = before.stack.lastOrNull()?.takeIf { next -> after.stack.none { it.number == next.number } }

    val characters = RuleOption.Pick("foursouls.characters", "Characters to pick from", listOf(AT_RANDOM, 2), default = 2, words = mapOf(AT_RANDOM to "Dealt at random"), most = mapOf(2 to 5))
    val clock = RuleOption.Pick("foursouls.clock", "Time to respond", listOf(3, 5, 8, NO_CLOCK), default = 5, words = mapOf(3 to "3 s", 5 to "5 s", 8 to "8 s", NO_CLOCK to "No clock"))
    val bonusSouls = RuleOption.Switch("foursouls.bonusSouls", "Bonus souls", default = false)
    val wipesShop = RuleOption.Switch("foursouls.wipesShop", "Bosses wipe the shop", default = false)

    override val options = listOf(characters, clock, bonusSouls, wipesShop) + Box.entries.mapNotNull { it.rule }

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long): Table {
        val random = Random(seed)
        val boxes = Box.entries.filter { it.isIn(rules) }.toSet()
        val copies = allCards.filter { !it.isOutside && (!it.isForThree || players > 2) }.flatMap { it.copies(boxes) }.groupBy { it.card.kind }
        val people = copies.getValue(Kind.CHARACTER).map { it.card }
        val offered = people.shuffled(random).chunked(rules[characters]).take(players)

        val piles = Stock.entries.filter { it.kind in copies }.associateWith { stock -> Pile(copies.getValue(stock.kind).shuffled(random)) }
        val table = Table(
            seats = List(players) { Player() },
            things = emptyList(),
            piles = piles,
            slots = mapOf(Stock.MONSTERS to 2, Stock.TREASURE to 2, Stock.ROOMS to 1).filterKeys { it in piles },
            outside = people,
            turn = Turn(Seat(0)),
            seed = random.nextLong(),
            seconds = rules[clock].takeIf { it != NO_CLOCK },
            wipesShop = rules[wipesShop],
            opening = Opening(offered, picked = List(players) { null }, rolling = seats(players).toSet()),
        )
        val souls = if (rules[bonusSouls]) copies.getValue(Kind.SOUL) else emptyList()

        return souls.fold(table.withSlotsFilled()) { on, soul -> on.placed(soul, Spot.Aside).second }.opened().settled()
    }

    override fun choices(state: Table, seat: Seat): List<Choice<Table>> {
        val race = state.window?.number.takeIf { state.isOpen }

        return state.actions(seat).map { action -> state.moveFor(seat, action).then(prompt = race, isPassing = state.isPassing(action)) { state.after(seat, action) } }
    }

    override fun waitingOn(state: Table, able: Set<Seat>) = state.waitsFor
    override fun isContested(state: Table) = state.isOpen

    override fun onward(state: Table) = if (state.isShowing) state.sawIt().settled() else null

    /** Whoever plays something may still want to respond to it, which is all there is time for where nobody else could. */
    override fun canBeStopped(state: Table) = state.stack.lastOrNull()?.player?.let(state::mayAdd) == true

    /** A die that is about to be changed has to land first, each card is there to be seen before it changes that, and what it comes to is there to be read. */
    override fun pause(state: Table) = state.telling?.run { if (isTold) 1800 else if (told % 2 == 1) 700 else 1200 }?.milliseconds ?: if (canBeStopped(state)) 2.seconds else super.pause(state)

    override fun timer(state: Table): Duration? = state.seconds?.seconds.takeIf { state.isTimed }
    override fun timerFrom(state: Table): Any? = state.asked?.run { listOf(act, from.born, said.count { it is Said.Answered }) } ?: state.window?.run { listOf(number, turns) }
    override fun timeUp(state: Table) = state.timeIsUp()

    override fun view(state: Table, seat: Seat): TableView = state.seen(seat)

    override fun outcome(state: Table): Outcome? = state.outcome()
}
