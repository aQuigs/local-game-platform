package com.sqftware.gamenight.games.open

import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.seats
import kotlin.random.Random

data class OpenState(
    val table: Table,
    val players: Int,
    /** Feeds the next shuffle. */
    val seed: Long,
    val ended: Boolean,
    /** What was done last, since with no turns nothing else tells who did it. */
    val notice: Notice?,
)

/** Open Table: a deck and somewhere to put cards, with no rules and no turns, for any game the players know and the app does not. */
object OpenPlay : CardGame<OpenState> {
    val decks = RuleOption.Pick("open.decks", "Decks", choices = listOf(1, 2, 3), default = 1)
    val jokers = RuleOption.Switch("open.jokers", "Jokers", default = false)

    override val name = "Open Table"
    override val players = 2..5
    override val options = listOf(decks, jokers)
    override val hasHands = true
    override val takesTurns = false

    // A word, since a pile taken to two places would be offered twice by the one name
    private val keep = CardMove.Say("Keep table")
    private val turn = CardMove.Say("Turn a card")
    private val deals = listOf(1, 5, 7).associateBy { CardMove.Say("Deal $it each") }
    private val gather = CardMove.Say("Gather and shuffle")
    private val end = CardMove.Say("End game")

    override fun howToPlay(rules: Rules) = listOf(
        "Play any card game you know, with ${listOf("a deck", "two decks", "three decks")[rules[decks] - 1]}${if (rules[jokers]) " and the jokers" else ""}. " +
            "The app keeps the cards and you keep the rules: nobody has a turn, and anyone can do anything at any time.",
        "Touch the deck to draw a card. Pick a card from your hand, then choose where it goes: on the table, face up in front of you, " +
            "face down on the cards you keep, back on the deck, or to another player.",
        "Pick a card from the table, or one you have laid in front of you, to put it in your hand. You can also take everything on the table, " +
            "to your hand or to the cards you keep.",
        "Use the buttons to turn a card from the deck onto the table, deal to everyone, or gather all the cards and shuffle them. " +
            "When you're done, end the game. Nobody wins or loses: that's up to you.",
    )

    val deck = PileId("deck")

    /** The cards face up in the middle, which are anyone's to take. */
    val middle = PileId("middle")

    fun hand(seat: Seat) = PileId("hand", seat)

    fun laid(seat: Seat) = PileId("laid", seat)

    fun kept(seat: Seat) = PileId("kept", seat)

    override fun start(players: Int, rules: Rules, seed: Long): OpenState {
        val random = Random(seed)

        return deal(List(players) { emptyList() }, pack(rules[decks], rules[jokers]).shuffled(random), random.nextLong())
    }

    /** A table with hands as given, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, deck: List<Card>, seed: Long = 0): OpenState {
        val piles = buildMap {
            hands.forEachIndexed { index, cards ->
                put(hand(Seat(index)), Pile(cards, Faces.OWNER, "Hand", PileLayout.SPREAD))
                put(laid(Seat(index)), Pile(emptyList(), Faces.UP, "Laid", PileLayout.ROW))
                put(kept(Seat(index)), Pile(emptyList(), Faces.DOWN, "Kept"))
            }
            put(OpenPlay.deck, Pile(deck, Faces.DOWN, "Deck"))
            put(middle, Pile(emptyList(), Faces.UP, "Table", PileLayout.ROW))
        }

        return OpenState(Table(piles), hands.size, seed, ended = false, notice = null)
    }

    override fun table(state: OpenState) = state.table

    override fun notice(state: OpenState, seat: Seat) = state.notice

    override fun legalMoves(state: OpenState, seat: Seat): List<CardMove> = if (state.ended) emptyList() else buildList {
        val hand = hand(seat)
        val others = seats(state.players) - seat

        fun plays(from: PileId, to: PileId) = state.table[from].indices.mapTo(this) { CardMove.Play(from, listOf(it), to) }

        (listOf(middle, laid(seat), kept(seat), deck) + others.map(::hand)).forEach { plays(hand, it) }
        listOf(middle, laid(seat)).forEach { plays(it, hand) }

        if (state.table[middle].isNotEmpty()) {
            add(CardMove.Take(middle, hand))
            add(keep)
        }

        if (state.table[deck].isNotEmpty()) {
            add(CardMove.Flip(deck, hand))
            add(turn)
            addAll(deals.keys)
        }
        add(gather)
        add(end)
    }

    override fun play(state: OpenState, seat: Seat, move: CardMove): OpenState {
        val done = when (move) {
            is CardMove.Flip -> state.copy(table = state.table.moveTop(move.from, 1, move.to))
            is CardMove.Play -> state.copy(table = state.table.move(move.from, move.positions, move.to))
            is CardMove.Take -> state.copy(table = state.table.moveAll(move.from, move.to))
            keep -> state.copy(table = state.table.moveAll(middle, kept(seat)))
            turn -> state.copy(table = state.table.moveTop(deck, 1, middle))
            gather -> state.gathered()
            end -> state.copy(ended = true)
            is CardMove.Swap -> throw IllegalArgumentException("Open Table has no $move")
            is CardMove.Say -> state.dealt(by = seat, each = deals.getValue(move))
        }

        return done.copy(notice = Notice(state.told(move), seat))
    }

    override fun outcome(state: OpenState): Outcome? = if (state.ended) Outcome(listOf(seats(state.players).toSet())) else null

    private fun OpenState.gathered(): OpenState {
        val random = Random(seed)

        return copy(table = table.gathered(deck).shuffle(deck, random), seed = random.nextLong())
    }

    /** One card at a time, starting after the seat that deals, until everyone has [each] or the deck runs out. */
    private fun OpenState.dealt(by: Seat, each: Int): OpenState {
        val cards = 1..minOf(each * players, table[deck].size)

        return copy(table = cards.fold(table) { dealt, card -> dealt.moveTop(deck, 1, hand(Seat((by.index + card) % players))) })
    }

    /** What a seat does by [move], which names a card only where everyone sees it. */
    private fun OpenState.told(move: CardMove): String = when (move) {
        is CardMove.Flip -> "draws a card"
        is CardMove.Play -> table[move.from][move.positions.single()].let { card ->
            when {
                move.to == middle -> "plays $card"
                move.to.name == "laid" -> "lays $card"
                move.to.name == "kept" -> "keeps a card"
                move.to == deck -> "puts a card on the deck"
                move.from.name == "hand" -> "gives a card away"
                else -> "picks up $card"
            }
        }
        is CardMove.Take -> "takes the table"
        is CardMove.Swap -> error("Open Table has no $move")
        keep -> "keeps the table"
        turn -> "turns ${table[deck].last()}"
        gather -> "gathers and shuffles"
        end -> "ends the game"
        is CardMove.Say -> move.word.replaceFirst("Deal", "deals")
    }
}
