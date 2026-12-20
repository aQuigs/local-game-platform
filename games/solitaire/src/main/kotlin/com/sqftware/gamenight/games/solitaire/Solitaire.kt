package com.sqftware.gamenight.games.solitaire

import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.EarlyEnd
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Said
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tiebreaker
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.clock
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

/** One player's game. */
data class Hand(
    val layout: Layout,
    val moves: Int = 0,
    /** The second it ended in, once its player has finished or resigned. */
    val ended: Int? = null,
    val isResigning: Boolean = false,
    /** Whose cards its player looks at in place of their own. */
    val watched: Seat? = null,
) {
    val isFinished: Boolean get() = layout.home == PACK

    /** What came of it, once it has ended. */
    val result: String get() = if (isFinished) "in $moves moves and ${clock(checkNotNull(ended))}" else "with ${layout.home} of $PACK cards home"
}

data class SolitaireState(val hands: List<Hand>, val rules: Rules, val seconds: Int = 0, val said: Said? = null) {
    val seats: List<Seat> get() = seats(hands.size)
}

/** Klondike, which is what most people call solitaire: each player has the same deal to themselves, and whoever gets all of it home in the fewest moves wins. */
object Solitaire : Game<SolitaireState> {
    val drawOption = RuleOption.Pick("solitaire.draw", "Cards turned over at a time", choices = listOf(1, 3), default = 1)

    override val name = "Solitaire"
    override val wire = 64
    override val players = 1..6
    override val options = listOf(drawOption, showMoves)
    override val category = GameCategory.CARDS
    override val inPlay = MidGame(200, deal = 2)
    override val hasHands = true
    override val deals = true
    override val takesTurns = false
    // Each plays a board of their own, which every seat is shown under the same names
    override val isWatched = false

    /** How many cards long a column is at the least. It has all the height there is. */
    private const val LENGTH = 3

    /** For how many seconds everyone is told that someone has finished or resigned. */
    private const val SAID_FOR = 6

    private val homes = List(HOMES) { Goal.Home(it) }
    private val columns = List(COLUMNS) { Goal.Column(it) }

    override fun howToPlay(rules: Rules) = paragraphs(
        "Get all your cards home: four piles at the top, each a suit in order from ace to king.",
        "In the seven columns, play a card on one that's one rank higher and the other color, like a red 6 on a black 7. Any cards on top of it go along. Only a king can go in an empty column.",
        "Tap the deck to turn over ${if (rules[drawOption] == 1) "a card" else "${rules[drawOption]} cards"}. You can play the last one turned over. When the deck runs out, tap its place to turn it all back over, as often as you like.",
        "Each card or run you play is a move, and so is each tap on the deck. Once nothing is hidden, Finish sends the rest home, at a move a card.",
        "With friends, everyone has the same deal. If more than one of you finishes, the fewest moves wins, and then the least time. If nobody does, the most cards home wins.",
        "Tap a player's name to look at their cards. Any you haven't turned up yourself lie face down there, so that they don't give yours away. Resign if you're stuck.",
    )

    val finish = Move.Say("Finish")
    val back = Move.Say("Back to your cards")

    fun stock(seat: Seat) = PileId("stock", seat)

    fun waste(seat: Seat) = PileId("waste", seat)

    fun drawn(seat: Seat) = PileId("drawn", seat)

    fun home(seat: Seat, index: Int) = PileId("home$index", seat)

    fun column(seat: Seat, index: Int) = PileId("column$index", seat)

    fun turn(seat: Seat) = Move.Flip(stock(seat), drawn(seat))

    fun turnBack(seat: Seat) = Move.Say("Turn back over", at = listOf(stock(seat)))

    override fun start(players: Int, rules: Rules, seed: Long) = deal(players, Layout.of(standardDeck().shuffled(Random(seed))), rules)

    /** A game with the same [layout] for everyone, for [start] and for tests that need to know every card. */
    internal fun deal(players: Int, layout: Layout, rules: Rules = Rules.DEFAULT) = SolitaireState(List(players) { Hand(layout) }, rules)

    override fun choices(state: SolitaireState, seat: Seat): List<Choice<SolitaireState>> {
        val hand = state.hands[seat.index]
        val visits = (state.seats - seat - setOfNotNull(hand.watched)).map { other -> Move.Point(other).then { state.with(seat) { copy(watched = other) } } }

        return when {
            hand.watched != null -> visits + back.then { state.with(seat) { copy(watched = null) } }
            hand.ended != null -> visits
            hand.isResigning -> listOf(
                EarlyEnd.RESIGNING.yes.then { state.with(seat) { copy(isResigning = false, ended = state.seconds) }.saying(Notice("resigns", seat)) },
                EarlyEnd.RESIGNING.no.then { state.with(seat) { copy(isResigning = false) } },
            )
            else -> state.plays(seat) + visits + EarlyEnd.RESIGNING.ask.then { state.with(seat) { copy(isResigning = true) } }
        }
    }

    /** Any card that shows may be tried anywhere that cards are played. */
    override fun tries(state: SolitaireState, seat: Seat): List<Try> {
        val hand = state.hands[seat.index]
        if (hand.watched != null || hand.ended != null || hand.isResigning) return emptyList()

        val plays = hand.layout.runs.keys.groupBy({ it.from }, { it.position }).flatMap { (from, positions) ->
            from.targets.map { to -> Try(Move.Play(from.of(seat), positions, to.of(seat), most = 1)) }
        }

        return plays + listOfNotNull(Try(turn(seat)).takeIf { hand.layout.stock.isNotEmpty() })
    }

    /** Nobody is kept waiting by another, each with cards of their own, until one is done. */
    override fun waitingOn(state: SolitaireState, able: Set<Seat>): Set<Seat> = state.seats.filter { state.hands[it.index].ended == null }.toSet().takeIf { it.size < state.hands.size }.orEmpty()

    /** The tick of the clock that everyone plays by. */
    override fun timer(state: SolitaireState) = 1.seconds

    override fun showsTimer(state: SolitaireState) = false

    // Time that only goes by, which a move does as well just after
    override fun isDeadline(state: SolitaireState) = false

    override fun timeUp(state: SolitaireState) = (state.seconds + 1).let { now -> state.copy(seconds = now, said = state.said?.takeIf { it.until > now }) }

    override fun outcome(state: SolitaireState): Outcome? {
        val ended = state.hands.map { it.ended ?: return null }

        return placedByHighest(state.hands.size, Tiebreaker("fewer moves") { -state.hands[it.index].moves }, Tiebreaker("less time") { -ended[it.index] }) { state.hands[it.index].layout.home }
    }

    override val stats: Stats<SolitaireState> = Stats(
        atTheEnd("Moves") { seat -> hands[seat.index].moves },
        count("Times through deck") { seat -> moveOf(seat) == turnBack(seat) },
        most("Longest run moved") { seat -> (move as? Move.Play)?.takeIf { this.seat == seat }?.let { before.hands[seat.index].layout.run(seat, it).size } },
        count("Peeks at others") { seat -> moveOf(seat) is Move.Point },
    )

    /** The cards that go along as [seat] makes [play]. */
    private fun Layout.run(seat: Seat, play: Move.Play) = runs.entries.first { (start, _) -> start.from.of(seat) == play.from && start.position == play.positions.single() }.value

    override fun view(state: SolitaireState, seat: Seat): TableView {
        val hand = state.hands[seat.index]
        val shown = hand.watched ?: seat
        val layout = state.hands[shown.index].layout

        // Nothing is left to give away once its own game is over
        fun isKnown(card: Card) = shown == seat || hand.ended != null || hand.layout.hasShown(card)
        fun pile(id: PileId, label: String, layout: PileLayout, cards: List<Card?>, place: PilePlace) = PileView(id, label, layout, cards.map { card -> card?.takeIf(::isKnown) }, place)

        val top = listOf(
            pile(stock(shown), "Deck", PileLayout.STACK, layout.stock.map { null }, bare(0, 0, 1, 1)),
            pile(waste(shown), "", PileLayout.STACK, layout.waste, bare(1, 0, 1, 1)),
            pile(drawn(shown), "Turned over", PileLayout.FAN, layout.drawn, bare(1, 0, COLUMNS - HOMES - 1, 1)),
        )
        val homes = layout.homes.mapIndexed { index, cards -> pile(home(shown, index), "Home ${index + 1}", PileLayout.STACK, cards, bare(COLUMNS - HOMES + index, 0, 1, 1)) }
        val columns = layout.columns.mapIndexed { index, (down, up) -> pile(column(shown, index), "Column ${index + 1}", PileLayout.FAN, down.map { null } + up, bare(index, 1, 1, LENGTH)) }

        return TableView(top + homes + columns, state.notice(hand), state.facts(), acesLow = true)
    }

    private fun SolitaireState.notice(hand: Hand): Notice? = outcome(this)?.let { lastWord(it.places.first()) } ?: when {
        hand.watched != null -> Notice("These are ${hand.watched.named}'s cards")
        hand.isResigning -> Notice("Resign the game?")
        else -> said?.notice
    }

    private fun SolitaireState.saying(notice: Notice) = copy(said = Said(notice, until = seconds + SAID_FOR))

    private fun SolitaireState.lastWord(winners: Set<Seat>): Notice {
        val best = hands[winners.first().index]

        return when {
            hands.size == 1 -> if (best.isFinished) Notice("You did it ${best.result}!", sound = Sound.CHEER) else Notice("You end ${best.result}")
            winners.size > 1 -> Notice("It's a tie for first place, ${best.result}")
            else -> Notice("wins ${best.result}", winners.single())
        }
    }

    /** The time is told in minutes as it runs, since every second of it would send everyone the whole table again. */
    private fun SolitaireState.facts(): List<Fact> = listOfNotNull(Fact("Time", "${seconds / 60} min").takeIf { hands.any { it.ended == null } }) + hands.zip(seats) { hand, seat ->
        listOfNotNull(
            Fact("Home", "${hand.layout.home}", setOf(seat)).takeUnless { hand.isFinished },
            Fact("Moves", "${hand.moves}", setOf(seat)),
            hand.ended?.let { if (hand.isFinished) Fact("Time", clock(it), setOf(seat)) else Fact("Resigned", seats = setOf(seat)) },
        )
    }.flatten()

    private fun SolitaireState.plays(seat: Seat): List<Choice<SolitaireState>> {
        val layout = hands[seat.index].layout
        val runs = layout.runs.flatMap { (start, run) ->
            start.from.targets.filter { layout.accepts(it, run) }.map { to -> Move.Play(start.from.of(seat), listOf(start.position), to.of(seat)).then { moving(seat, layout.moved(start, run, to)) } }
        }

        return runs + listOfNotNull(
            turn(seat).then { moving(seat, layout.turned(rules[drawOption])) }.takeIf { layout.stock.isNotEmpty() },
            turnBack(seat).then { moving(seat, layout.restocked()) }.takeIf { layout.stock.isEmpty() && layout.isTurnedOver },
            finish.then { moving(seat, layout.finished(), moves = PACK - layout.home) }.takeIf { layout.isOpen },
        )
    }

    private fun SolitaireState.moving(seat: Seat, layout: Layout, moves: Int = 1): SolitaireState {
        val hand = hands[seat.index].let { it.copy(layout = layout, moves = it.moves + moves) }
        if (!hand.isFinished) return with(seat) { hand }

        return hand.copy(ended = seconds).let { finished -> with(seat) { finished }.saying(Notice("finishes ${finished.result}", seat, Sound.CHEER)) }
    }

    private fun SolitaireState.with(seat: Seat, change: Hand.() -> Hand) = copy(hands = hands.with(seat, hands[seat.index].change()))

    /** Where its cards can go. */
    private val Place.targets: List<Goal> get() = (if (this is Goal.Home) emptyList() else homes) + columns.filter { it != this }

    private fun Place.of(seat: Seat): PileId = when (this) {
        Place.Waste -> waste(seat)
        Place.Drawn -> drawn(seat)
        is Goal.Home -> home(seat, index)
        is Goal.Column -> column(seat, index)
    }
}
