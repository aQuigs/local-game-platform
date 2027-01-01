package com.sqftware.gamenight.games.solitaire

import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.EarlyEnd
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MOST_SEATED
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
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.amountIn
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.clock
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.lookingAt
import com.sqftware.gamenight.table.looks
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** One player's game. */
@Serializable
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

@Serializable
data class SolitaireState(val hands: List<Hand>, val rules: Rules, val seconds: Int = 0, val said: Said? = null) {
    val seats: List<Seat> get() = seats(hands.size)
}

/** Klondike, which is what most people call solitaire: each player has the same deal to themselves, and whoever gets all of it home in the fewest moves wins. */
object Solitaire : Game<SolitaireState> {
    val drawOption = RuleOption.Pick("solitaire.draw", "Cards turned over at a time", choices = listOf(1, 3), default = 1)

    override val name = "Solitaire"
    override val overview = "The one that came with the computer. Move cards in alternating colors to dig out the aces, alone or racing friends with the same deal."
    override val traits = Traits(Length.SHORT, Difficulty.MODERATE)
    override val serializer = SolitaireState.serializer()
    override val wire = 64
    override val players = 1..MOST_SEATED
    override val usualMost = 6
    override val options = listOf(drawOption, showMoves)
    override val category = GameCategory.CARDS
    override val inPlay get() = recorded
    override val glimpse get() = glimpsed
    override val hasHands = true
    override val deals = true
    override val takesTurns = false
    override val isReplayed = false

    /** How many cards long a column is at the least. It has all the height there is. */
    private const val LENGTH = 3

    /** For how many seconds everyone is told that someone has finished or resigned. */
    private const val SAID_FOR = 6

    /** More than anyone makes in a game. */
    private const val MOST_MOVES = 1_000_000

    private val homes = List(HOMES) { Goal.Home(it) }
    private val columns = List(COLUMNS) { Goal.Column(it) }

    override fun howToPlay(rules: Rules) = lessons(rules)

    val finish = Move.Say("Finish")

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
        val looks = looks(state.hands.size, seat, hand.watched) { state.with(seat) { copy(watched = it) } }

        return when {
            hand.watched != null || hand.ended != null -> looks
            hand.isResigning -> listOf(
                EarlyEnd.RESIGNING.yes.then { state.with(seat) { copy(isResigning = false, ended = state.seconds) }.saying(Notice("resigns", seat)) },
                EarlyEnd.RESIGNING.no.then { state.with(seat) { copy(isResigning = false) } },
            )
            else -> state.plays(seat) + looks + EarlyEnd.RESIGNING.ask.then { state.with(seat) { copy(isResigning = true) } }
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

    override fun isStudied(state: SolitaireState) = true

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

    // One that came out, which is told by its moves, is better than any that did not, by the cards it got home
    override fun meritOf(score: String) = amountIn(score)?.let { if ("Moves" in score) MOST_MOVES - it else it }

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

        return TableView(state.board(shown) { shown == seat || hand.knows(it) }, state.notice(hand), state.facts(), acesLow = true)
    }

    /** The board of the winner, or until then of whoever is ahead of those still playing, as any player may look at it, less what some of them have yet to turn up. */
    override fun watched(state: SolitaireState, alike: TableView): TableView = with(state) {
        val ahead = outcome(state)?.places?.first()?.first() ?: seats.filter { hands[it.index].ended == null }.maxBy { hands[it.index].layout.home }

        TableView(board(ahead) { card -> hands.all { it.knows(card) } }, lastWord() ?: said?.notice ?: lookingAt(ahead), facts(), acesLow = true)
    }

    /** Nothing is left to give away once its own game is over. */
    private fun Hand.knows(card: Card) = ended != null || layout.hasShown(card)

    private fun SolitaireState.board(shown: Seat, isKnown: (Card) -> Boolean): List<PileView> {
        val layout = hands[shown.index].layout
        fun pile(id: PileId, label: String, layout: PileLayout, cards: List<Card?>, place: PilePlace) = PileView(id, label, layout, cards.map { card -> card?.takeIf(isKnown) }, place)

        val top = listOf(
            pile(stock(shown), "Deck", PileLayout.STACK, layout.stock.map { null }, bare(0, 0, 1, 1)),
            pile(waste(shown), "", PileLayout.STACK, layout.waste, bare(1, 0, 1, 1)),
            pile(drawn(shown), "Turned over", PileLayout.FAN, layout.drawn, bare(1, 0, COLUMNS - HOMES - 1, 1)),
        )
        val homes = layout.homes.mapIndexed { index, cards -> pile(home(shown, index), "Home ${index + 1}", PileLayout.STACK, cards, bare(COLUMNS - HOMES + index, 0, 1, 1)) }
        val columns = layout.columns.mapIndexed { index, (down, up) -> pile(column(shown, index), "Column ${index + 1}", PileLayout.FAN, down.map { null } + up, bare(index, 1, 1, LENGTH)) }

        return top + homes + columns
    }

    private fun SolitaireState.notice(hand: Hand): Notice? = lastWord() ?: when {
        hand.watched != null -> lookingAt(hand.watched)
        hand.isResigning -> Notice("Resign the game?")
        else -> said?.notice
    }

    private fun SolitaireState.saying(notice: Notice) = copy(said = Said(notice, until = seconds + SAID_FOR))

    private fun SolitaireState.lastWord(): Notice? {
        val winners = outcome(this)?.places?.first() ?: return null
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
