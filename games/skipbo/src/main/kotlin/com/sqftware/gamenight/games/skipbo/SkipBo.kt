package com.sqftware.gamenight.games.skipbo

import com.sqftware.gamenight.cards.DeckGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.PileOf
import com.sqftware.gamenight.cards.TableOf
import com.sqftware.gamenight.cards.cardsPlayed
import com.sqftware.gamenight.cards.playedBy
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.isWild
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByLowest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random

data class SkipBoState(
    val table: TableOf<ColorCard>,
    val players: Int,
    /** Feeds the next shuffle. */
    val seed: Long,
    val turn: Seat = Seat(0),
    /** Whether the seat in turn fills its hand: before its first play, and once it has played all of it. */
    val isDrawing: Boolean = true,
    val notice: Notice? = null,
)

/** Skip-Bo: build piles from 1 to 12 in the middle, and be the first to play all of a stock that shows only its top card. */
object SkipBo : DeckGame<SkipBoState, ColorCard> {
    val stockOption = RuleOption.Pick("skipBo.stock", "Cards in each stock", choices = listOf(30, 20, 10), default = 30, most = mapOf(30 to 4))

    override val name = "Skip-Bo"
    override val wire = 73
    override val players = 2..6
    override val options = listOf(stockOption)
    override val inPlay = MidGame(25)
    override val hasHands = true
    override val playedWith = Deck.NUMERAL

    private const val HAND = 5
    private const val TOP = 12

    internal val cards: List<ColorCard> = List(12) { (1..TOP).map { ColorCard(CardSign.NUMBER, it) } }.flatten() + List(18) { ColorCard(CardSign.WILD) }

    override fun howToPlay(rules: Rules) = paragraphs(
        "Be the first to play all ${rules[stockOption]} cards of your stock${if (rules[stockOption] == 30) ", or 20 with five or six players" else ""}. Only its top card is face up.",
        "Everyone builds up to four piles in the middle. Each starts with a 1 and goes up by one to 12, when it's cleared away. A pile's count is how high it has come.",
        "A Skip-Bo card is wild: it goes on any pile, as whatever number comes next.",
        "Your turn starts with five cards in your hand. Play as many cards as you like, or none: from your hand, the top of your stock, or the top of any of your four discard piles. Play your whole hand, and you get five more.",
        "To end your turn, put a card from your hand on any of your discard piles. You can play it later, but only from the top.",
        "When the deck runs out, the cleared piles are shuffled into a new one. If there are none, play on with the cards you have, and pass once your hand is empty. " +
            "When every hand is empty and nobody can play, everything but the stocks is shuffled into a new deck, and the top card of each stock goes to the bottom.",
    )

    val deck = PileId("deck")
    val cleared = PileId("cleared")
    val builds = List(4) { PileId("build$it") }

    fun stock(seat: Seat) = PileId("stockpile", seat)

    fun discards(seat: Seat) = List(4) { PileId("discard$it", seat) }

    fun hand(seat: Seat) = PileId("hand", seat)

    val pass = Move.Say("Pass")

    override fun start(players: Int, rules: Rules, seed: Long): SkipBoState {
        val random = Random(seed)
        val shuffled = cards.shuffled(random)
        val each = rules.fitted(options, players)[stockOption]

        return deal(shuffled.chunked(each).take(players), deck = shuffled.drop(each * players), seed = random.nextLong())
    }

    /** A game from cards as given, bottom card first, for [start] and for tests that need to know every card. The [discards] are the first seat's. */
    internal fun deal(
        stocks: List<List<ColorCard>>,
        hands: List<List<ColorCard>> = stocks.map { emptyList() },
        discards: List<List<ColorCard>> = emptyList(),
        builds: List<List<ColorCard>> = emptyList(),
        deck: List<ColorCard> = emptyList(),
        cleared: List<ColorCard> = emptyList(),
        seed: Long = 0,
    ): SkipBoState {
        val piles = buildMap {
            put(SkipBo.deck, PileOf(deck, Faces.DOWN, "Deck"))
            SkipBo.builds.forEachIndexed { index, pile -> put(pile, PileOf(builds.getOrElse(index) { emptyList() }, Faces.UP, "Build")) }
            put(SkipBo.cleared, PileOf(cleared, Faces.DOWN, "Cleared", PileLayout.ASIDE))

            for (seat in seats(stocks.size)) {
                val theirs = discards.takeIf { seat == Seat(0) }.orEmpty()

                discards(seat).forEachIndexed { index, pile -> put(pile, PileOf(theirs.getOrElse(index) { emptyList() }, Faces.UP, "Discard")) }
                put(stock(seat), PileOf(stocks[seat.index], Faces.TOP, "Stock"))
                put(hand(seat), PileOf(hands[seat.index], Faces.OWNER, "Hand", PileLayout.SPREAD))
            }
        }

        return SkipBoState(TableOf(piles), stocks.size, seed)
    }

    override fun table(state: SkipBoState) = state.table

    override fun notice(state: SkipBoState, seat: Seat) = outcome(state)?.lastWord() ?: state.notice

    override fun choices(state: SkipBoState, seat: Seat): List<Choice<SkipBoState>> = with(state) {
        when {
            seat != turn -> emptyList()
            table[hand(seat)].isEmpty() -> plays(seat) + pass.then { ended(Notice("passes", turn)) }
            else -> plays(seat) + discarding()
        }
    }

    override fun waitingOn(state: SkipBoState, able: Set<Seat>) = if (outcome(state) == null) setOf(state.turn) else able

    override fun onward(state: SkipBoState): SkipBoState? = with(state) {
        val complete = builds.firstOrNull { table[it].size == TOP }
        val lacking = HAND - table[hand(turn)].size

        when {
            complete != null -> copy(table = table.moveAll(complete, cleared))
            table[deck].isEmpty() && spent.any { table[it].isNotEmpty() } -> reshuffled()
            isDrawing && lacking > 0 && table[deck].isNotEmpty() -> copy(table = table.moveTop(deck, minOf(lacking, table[deck].size), hand(turn)))
            else -> null
        }
    }

    override fun outcome(state: SkipBoState): Outcome? = with(state) {
        if (everyone.all { table[stock(it)].isNotEmpty() }) null else placedByLowest(players) { table[stock(it)].size }
    }

    override val stats: Stats<SkipBoState> = Stats(
        cardsPlayed(),
        count("Stock cards played") { seat -> (moveOf(seat) as? Move.Play)?.from == stock(seat) },
        count("Skip-Bos played") { seat -> playedBy(seat, SkipBoState::table).any { it.isWild } && (move as Move.Play).to in builds },
        count("Piles finished") { seat -> this.seat == seat && starts { state -> builds.any { state.table[it].size == TOP } } },
    )

    private val SkipBoState.everyone get() = seats(players)

    private val SkipBoState.isStuck get() = table[cleared].isEmpty() && everyone.all { table[hand(it)].isEmpty() && plays(it).isEmpty() }

    /** What a new deck is made of, which once nobody can do anything is all there is, builds too. */
    private val SkipBoState.spent get() = if (isStuck) table.ids - deck - everyone.map(::stock).toSet() else setOf(cleared)

    private fun SkipBoState.reshuffled(): SkipBoState {
        val random = Random(seed)
        val shuffled = spent.fold(table) { table, pile -> table.moveAll(pile, deck) }.shuffle(deck, random)
        val next = copy(table = shuffled, seed = random.nextLong(), notice = Notice("The cleared piles are shuffled into a new deck"))

        return if (isStuck) next.copy(table = shuffled.withNewTops(everyone), notice = Notice("Nobody can play, so everything but the stocks is shuffled")) else next
    }

    /** The same ones could stop play again, however the rest is shuffled. */
    private fun TableOf<ColorCard>.withNewTops(seats: List<Seat>) =
        seats.fold(this) { table, seat -> table.moveTop(stock(seat), 1, cleared).moveUnder(cleared, listOf(0), stock(seat)) }

    private fun SkipBoState.plays(seat: Seat): List<Choice<SkipBoState>> {
        val held = table[hand(seat)].indices.map { hand(seat) to it }
        val tops = (discards(seat) + stock(seat)).filter { table[it].isNotEmpty() }.map { it to table[it].lastIndex }

        return (held + tops).flatMap { (from, at) ->
            builds.filter { table[from][at].goesOn(table[it]) }.map { to -> Move.Play(from, listOf(at), to).then { playing(from, at, to) } }
        }
    }

    private fun ColorCard.goesOn(build: List<ColorCard>) = isWild || number == build.size + 1

    private fun SkipBoState.playing(from: PileId, at: Int, to: PileId): SkipBoState {
        val card = table[from][at]
        val played = table.move(from, listOf(at), to)
        val number = if (card.isWild) " as ${played[to].size}" else ""
        val source = if (from == stock(turn)) " from the stock" else ""

        return copy(table = played, isDrawing = played[hand(turn)].isEmpty(), notice = Notice("plays ${card.named}$number$source", turn))
    }

    private fun SkipBoState.discarding(): List<Choice<SkipBoState>> = table[hand(turn)].flatMapIndexed { at, card ->
        discards(turn).map { to ->
            Move.Play(hand(turn), listOf(at), to).then { copy(table = table.move(hand(turn), listOf(at), to)).ended(Notice("discards ${card.named}", turn)) }
        }
    }

    private fun SkipBoState.ended(notice: Notice) = copy(turn = everyone.inTurnAfter(turn).first(), isDrawing = true, notice = notice)

    private val ColorCard.named get() = if (isWild) "a Skip-Bo" else "$number"
}
