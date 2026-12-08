package com.sqftware.gamenight.games.bs

import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Fact
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.Rank
import com.sqftware.gamenight.cards.Suit
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.dealtOut
import com.sqftware.gamenight.cards.lastWord
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.cards.placedByLowest
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.inTurnAfter
import com.sqftware.gamenight.platform.seats
import kotlin.random.Random

/** The top [count] cards of the pile, which [seat] says are of [rank]. */
data class Claim(val seat: Seat, val rank: Rank, val count: Int)

data class BsState(
    val table: Table,
    val players: Int,
    val turn: Seat,
    /** What the next cards played are said to be. */
    val rank: Rank,
    /** The last play, while it can be called. */
    val claim: Claim?,
    val notice: Notice?,
    /** The most cards a seat may play at once, which is all there are of a rank. */
    val most: Int,
)

/**
 * BS: be rid of every card. Each seat in turn plays some face down as the next rank, whatever they are. Any other may call
 * BS until the next play, and whichever of the two was wrong takes the pile.
 */
object Bs : CardGame<BsState> {
    val decks = RuleOption.Pick("bs.decks", "Decks", choices = listOf(1, 2), default = 1)
    val jokers = RuleOption.Switch("bs.jokers", "Jokers are wild", default = false)

    override val name = "BS"
    override val players = 3..5
    override val options = listOf(decks, jokers)
    override val hasHands = true
    override val takesTurns = false

    private const val OF_A_RANK = 4
    private val opener = Card(Rank.ACE, Suit.SPADES)

    override fun howToPlay(rules: Rules) = listOfNotNull(
        "Be the first to get rid of all your cards, by lying if you have to.",
        "All the cards${if (rules[decks] == 1) "" else " of two decks"} are dealt out. ${if (rules[decks] == 1) "The" else "A"} player with the ace of spades starts by playing aces, the next plays 2s, then 3s, " +
            "and so on up to kings and around again.",
        "On your turn, play one to ${if (rules[decks] == 1) "four" else "eight"} cards face down. The table is told they're the rank you have to play, but they can be anything.",
        "Jokers are wild: one is always real, whatever rank it's played as.".takeIf { rules[jokers] },
        "If you think someone lied, call BS before the next player plays. The cards are turned over. If any of them isn't what it should be, " +
            "the player who lied takes the whole pile. If they're all real, you take it.",
        "When you play your last cards, they're always turned over. If they're real, you win. If not, you take the pile.",
    )

    fun hand(seat: Seat) = PileId("hand", seat)

    val pile = PileId("pile")

    override fun start(players: Int, rules: Rules, seed: Long) =
        deal(pack(rules[decks], rules[jokers]).shuffled(Random(seed)).dealtOut(players), most = OF_A_RANK * rules[decks])

    /** A game from hands as given, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, most: Int = OF_A_RANK): BsState {
        val everyone = seats(hands.size)
        val piles = everyone.associate { hand(it) to Pile(hands[it.index], Faces.OWNER, "Hand", PileLayout.SPREAD) } +
            (pile to Pile(emptyList(), Faces.DOWN, "Pile"))

        return BsState(Table(piles), hands.size, everyone.first { opener in hands[it.index] }, opener.rank, claim = null, notice = null, most)
    }

    override fun table(state: BsState) = state.table

    override fun notice(state: BsState, seat: Seat) = outcome(state)?.lastWord() ?: state.notice

    override fun facts(state: BsState, seat: Seat) = listOf(Fact("Next:", state.rank.plural))

    override fun legalMoves(state: BsState, seat: Seat): List<CardMove> {
        if (outcome(state) != null) {
            return emptyList()
        }

        val play = CardMove.Play(hand(seat), state.table[hand(seat)].indices.toList(), pile, state.most, "Play as ${state.rank.plural}")
        // It names the rank, so that a call which comes after the next play is stale and not a call on that one
        val call = state.claim?.takeIf { it.seat != seat }?.let { CardMove.Say("BS on ${it.rank.plural}") }

        return listOfNotNull(play.takeIf { seat == state.turn }, call)
    }

    override fun waitingOn(state: BsState, able: Set<Seat>) = able.filterTo(mutableSetOf()) { it == state.turn }

    /** To call BS before anyone else does, and before the next play. */
    override fun prompt(state: BsState, move: CardMove): Any? = state.claim.takeIf { move is CardMove.Say }

    override fun play(state: BsState, seat: Seat, move: CardMove): BsState = when (move) {
        is CardMove.Play -> state.played(seat, move)
        is CardMove.Say -> state.turnedOver(caller = seat)
        is CardMove.Flip, is CardMove.Take, is CardMove.Swap -> throw IllegalArgumentException("BS has no $move")
    }

    /** A seat that lied about its last cards has taken the pile, so one with no cards has won. */
    override fun outcome(state: BsState): Outcome? {
        val held = seats(state.players).map { state.table[hand(it)].size }

        return if (0 in held) placedByLowest(state.players) { held[it.index] } else null
    }

    private fun BsState.played(seat: Seat, move: CardMove.Play): BsState {
        val count = move.positions.size
        val next = copy(
            table = table.move(move.from, move.positions, move.to),
            turn = seats(players).inTurnAfter(seat).first(),
            rank = Rank.inSuit[(rank.ordinal + 1) % Rank.inSuit.size],
            claim = Claim(seat, rank, count),
            notice = Notice("plays ${rank.counted(count)}", seat),
        )

        // To call the last cards of a hand would cost nothing, so nobody has to
        return if (next.table[hand(seat)].isEmpty()) next.turnedOver(caller = null) else next
    }

    /** Whoever was wrong about the last play takes the pile: nobody, where it was real and had no [caller]. */
    private fun BsState.turnedOver(caller: Seat?): BsState {
        val (seat, rank, count) = checkNotNull(claim)
        val cards = table[pile].takeLast(count)
        val shown = cards.joinToString()

        return when {
            cards.any { it.rank != rank && !it.isJoker } -> takenBy(seat, "is caught with $shown and takes the pile")
            caller != null -> takenBy(caller, "calls BS on $shown and takes the pile")
            else -> this
        }
    }

    private fun BsState.takenBy(seat: Seat, said: String) = copy(table = table.moveAll(pile, hand(seat)), claim = null, notice = Notice(said, seat))
}
