package com.sqftware.gamenight.games.kings

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.cardsPlayed
import com.sqftware.gamenight.cards.playedBy
import com.sqftware.gamenight.cards.runsDownTo
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Direction
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByLowest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.tryAny
import kotlin.random.Random

data class KingsState(
    val table: Table,
    val players: Int,
    val turn: Seat,
    /** Whether the seat in turn has moved a card yet. */
    val moved: Boolean,
    /** How many turns in a row have ended with no card moved and none left to draw. */
    val idle: Int,
    /** What the last move was. */
    val notice: Notice?,
    val rules: Rules,
)

/**
 * Kings in the Corner: be rid of every card, by building piles down from king to ace in alternating colors. Four piles
 * start with a card beside the deck, and four more in the corners start with a king.
 */
object Kings : CardGame<KingsState> {
    val handOption = RuleOption.Pick("kings.hand", "Cards each", choices = listOf(5, 7, 10), default = 7)
    val drawIfIdle = RuleOption.Switch("kings.drawIfIdle", "Draw only if you don't play", default = false)

    override val name = "Kings in the Corner"
    override val wire = 60
    override val players = 2..4
    override val options = listOf(handOption, drawIfIdle, showMoves)
    override val inPlay = MidGame(25, deal = 1)
    override val hasHands = true

    override fun howToPlay(rules: Rules) = paragraphs(
        "Be the first to get rid of your cards. You start with ${rules[handOption]}. Four cards lie face up around the deck, each the start of a pile.",
        if (rules[drawIfIdle]) {
            "On your turn, make as many moves as you like, and say when you're done. If you make none, you draw a card."
        } else {
            "You draw a card as your turn begins. Then make as many moves as you like, and say when you're done."
        },
        "Play a card onto a pile if it's one rank lower than the pile's last card and the other color, like a red 6 on a black 7. " +
            "Aces are low. Kings start piles of their own in the four corners.",
        "You can also move a whole pile from beside the deck onto another, if its first card could be played there. " +
            "That leaves a gap where you can play any card.",
        "If the deck runs out and everyone passes in a row, the player with the fewest cards wins.",
    )

    val done = Move.Say("Done")

    val deck = PileId("deck")
    val sides = (1..4).map { PileId("side$it") }
    val corners = (1..4).map { PileId("corner$it") }

    private val piles = sides + corners
    private val toSides = listOf(Direction.UP, Direction.LEFT, Direction.RIGHT, Direction.DOWN)
    private val toCorners = listOf(Direction.UP_LEFT, Direction.UP_RIGHT, Direction.DOWN_LEFT, Direction.DOWN_RIGHT)

    fun hand(seat: Seat) = PileId("hand", seat)

    override fun start(players: Int, rules: Rules, seed: Long): KingsState {
        val cards = standardDeck().shuffled(Random(seed))
        val each = rules[handOption]
        val rest = cards.drop(players * each)

        return deal(cards.chunked(each).take(players), rest.take(sides.size), rest.drop(sides.size), rules)
    }

    /** A game from cards as given, with one of [around] to each side and [deck] bottom card first, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, around: List<Card>, deck: List<Card> = emptyList(), rules: Rules = Rules.DEFAULT): KingsState {
        fun laid(cards: List<Card>, label: String, direction: Direction) = Pile(cards, Faces.UP, label, PileLayout.ROW, PilePlace.Around(Kings.deck, direction))

        val onSides = sides.mapIndexed { index, id -> id to laid(listOfNotNull(around.getOrNull(index)), "Side ${index + 1}", toSides[index]) }
        val inCorners = corners.mapIndexed { index, id -> id to laid(emptyList(), "Corner ${index + 1}", toCorners[index]) }
        val middle = onSides + inCorners + (Kings.deck to Pile(deck, Faces.DOWN, "Deck"))
        val held = hands.mapIndexed { index, cards -> hand(Seat(index)) to Pile(cards, Faces.OWNER, "Hand", PileLayout.SPREAD) }

        return KingsState(Table((held + middle).toMap()), hands.size, Seat(0), moved = false, idle = 0, notice = null, rules).beginning()
    }

    override fun table(state: KingsState) = state.table

    override fun notice(state: KingsState, seat: Seat) = outcome(state)?.lastWord() ?: state.notice

    override fun hasLowAces(state: KingsState) = true

    override fun choices(state: KingsState, seat: Seat): List<Choice<KingsState>> =
        if (seat == state.turn) state.plays(seat) + state.shifts() + done.then { state.ending() } else emptyList()

    override fun tries(state: KingsState, seat: Seat): List<Try> {
        val shifts = sides.filter { state.table[it].isNotEmpty() }.flatMap { from -> (piles - from).map { Try(Move.Take(from, it)) } }

        return piles.map { tryAny(hand(seat), state.table[hand(seat)].size, it) } + shifts
    }

    /** A seat out of cards wins. Failing one, the game is stuck once every seat has passed with no card left to draw. */
    override fun outcome(state: KingsState): Outcome? {
        val left = seats(state.players).associateWith { state.table[hand(it)].size }

        return if (0 in left.values || state.idle == state.players) placedByLowest(state.players, score = left::getValue) else null
    }

    override val stats: Stats<KingsState> = Stats(
        cardsPlayed(),
        count("Kings played") { seat -> playedBy(seat, KingsState::table).any { it.rank == Rank.KING } },
        count("Piles moved") { seat -> moveOf(seat) is Move.Take },
        count("Idle turns") { seat -> moveOf(seat) == done && !before.moved },
    )

    private fun KingsState.plays(seat: Seat): List<Choice<KingsState>> = table[hand(seat)].flatMapIndexed { position, card ->
        piles.filter { accepts(it, card) || (it in sides && table[it].isEmpty()) }
            .map { to -> Move.Play(hand(seat), listOf(position), to).then { moving(table.move(hand(seat), listOf(position), to), "plays $card") } }
    }

    /** Each moves a whole pile, which a gap beside the deck is no place for: it would only leave another. */
    private fun KingsState.shifts(): List<Choice<KingsState>> = sides.flatMap { from ->
        val first = table[from].firstOrNull() ?: return@flatMap emptyList()

        // Empty corners are all alike, so where they are shown there is nothing to choose
        (piles - from).filter { accepts(it, first) }.distinctBy { if (rules[showMoves]) table[it] else it }.map { to -> Move.Take(from, to).then { moving(table.moveAll(from, to), "moves a pile") } }
    }

    private fun KingsState.accepts(pile: PileId, card: Card): Boolean {
        val top = table[pile].lastOrNull() ?: return pile in corners && card.rank == Rank.KING

        return top.runsDownTo(card)
    }

    private fun KingsState.moving(to: Table, did: String) = copy(table = to, moved = true, notice = Notice(did, turn))

    private fun KingsState.ending(): KingsState {
        val ended = if (rules[drawIfIdle] && !moved) drawing() else this
        val said = when {
            moved -> "is done"
            ended != this -> "draws a card"
            else -> "passes"
        }

        return ended.copy(
            turn = seats(players).inTurnAfter(turn).first(),
            moved = false,
            idle = if (moved || table[deck].isNotEmpty()) 0 else idle + 1,
            notice = Notice(said, turn),
        ).beginning()
    }

    private fun KingsState.beginning() = if (rules[drawIfIdle]) this else drawing()

    private fun KingsState.drawing() = if (table[deck].isEmpty()) this else copy(table = table.moveTop(deck, 1, hand(turn)))
}
