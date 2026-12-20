package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val NO_CLOCK = 0
private const val AT_RANDOM = 1

/** The Binding of Isaac: Four Souls, second edition: kill monsters, buy items and betray your friends, to be the first with four souls. */
object FourSouls : Game<Table> {
    override val name = "Four Souls"
    override val players = 2..6
    override val category = GameCategory.CARDS
    override val wire = 154
    override val hasHands = true
    override val deals = true
    override val takesTurns = false
    override val inPlay = MidGame(60)
    override val stats = Stats.none<Table>()

    val characters = RuleOption.Pick("characters", "Characters to pick from", listOf(AT_RANDOM, 2), default = 2, words = mapOf(AT_RANDOM to "Dealt at random"), most = mapOf(2 to 5))
    val clock = RuleOption.Pick("clock", "Time to respond", listOf(3, 5, 8, NO_CLOCK), default = 5, words = mapOf(3 to "3 s", 5 to "5 s", 8 to "8 s", NO_CLOCK to "No clock"))
    val bonusSouls = RuleOption.Switch("bonusSouls", "Bonus souls", default = false)

    override val options = listOf(characters, clock, bonusSouls)

    override fun howToPlay(rules: Rules) = paragraphs(
        "Be the first with four souls, which the bosses you kill and some other cards are worth.",
        "Everyone starts with a character, ${if (rules[characters] == AT_RANDOM) "dealt at random" else "picked from ${rules[characters]}"}, that has an item of its own.",
        "On your turn you may play a loot card, attack a monster and buy an item for 10¢, in any order.",
        "Whatever anyone does, the others may respond to first${if (rules[clock] == NO_CLOCK) "" else ", within ${rules[clock]} seconds"}, and the last response happens first.",
        "Three bonus souls go to the first to have 25¢, ten loot cards or two guppy items.".takeIf { rules[bonusSouls] },
    )

    override fun start(players: Int, rules: Rules, seed: Long): Table {
        val random = Random(seed)
        val cards = allCards.filter { !it.isForThree || players > 2 }.groupBy { it.kind }
        val offered = cards.getValue(Kind.CHARACTER).shuffled(random).chunked(rules[characters]).take(players)

        val piles = Stock.entries.associateWith { stock -> Pile(cards.getValue(stock.kind).flatMap { card -> List(card.copies) { Copy(card, it + 1) } }.shuffled(random)) }
        val table = Table(
            seats = List(players) { Player() },
            things = emptyList(),
            piles = piles,
            slots = mapOf(Stock.MONSTERS to 2, Stock.TREASURE to 2),
            turn = Turn(Seat(0)),
            seed = random.nextLong(),
            seconds = rules[clock].takeIf { it != NO_CLOCK },
            opening = Opening(offered, picked = List(players) { null }, rolling = seats(players).toSet()),
        )
        val souls = if (rules[bonusSouls]) cards.getValue(Kind.SOUL) else emptyList()

        return souls.fold(table.withSlotsFilled()) { on, soul -> on.placed(Copy(soul), Spot.Aside).second }.opened().settled()
    }

    override fun choices(state: Table, seat: Seat): List<Choice<Table>> {
        val race = state.window?.number.takeIf { state.isOpen }

        return state.actions(seat).map { action -> state.moveFor(seat, action).then(prompt = race) { state.after(seat, action) } }
    }

    override fun waitingOn(state: Table, able: Set<Seat>) = state.waitsFor
    override fun isContested(state: Table) = state.isOpen

    override fun onward(state: Table) = if (state.isShowing) state.copy(isShowing = false).settled() else null

    override fun timer(state: Table): Duration? = state.seconds?.seconds.takeIf { state.isTimed }
    override fun timerFrom(state: Table): Any? = state.asked?.run { listOf(from.born, said.size) } ?: state.window?.run { listOf(number, turns) }
    override fun timeUp(state: Table) = state.timeIsUp()

    override fun view(state: Table, seat: Seat): TableView = state.seen(seat)

    override fun outcome(state: Table): Outcome? = state.outcome()
}
