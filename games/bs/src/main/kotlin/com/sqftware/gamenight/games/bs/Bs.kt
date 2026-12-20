package com.sqftware.gamenight.games.bs

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.cards.playedBy
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.dealtOut
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByLowest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

/** The top [count] cards of the pile, which [seat] says are of [rank]. */
data class Claim(val seat: Seat, val rank: Rank, val count: Int)

/** The cards of the last play lie turned over for everyone to see, as [caller] said BS on them, or with no caller as the last of a hand. */
data class Reveal(val caller: Seat?)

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
    val reveal: Reveal? = null,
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
    override val inPlay = MidGame(50, deal = 1)
    override val hasHands = true
    override val takesTurns = false

    private const val OF_A_RANK = 4
    private val opener = Card(Rank.ACE, Suit.SPADES)

    override fun howToPlay(rules: Rules) = paragraphs(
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

    /** The cards of a play that are turned over, apart from the rest of the pile, which nobody gets to see. */
    val shown = PileId("shown")

    override fun start(players: Int, rules: Rules, seed: Long) =
        deal(pack(rules[decks], rules[jokers]).shuffled(Random(seed)).dealtOut(players), most = OF_A_RANK * rules[decks])

    /** A game from hands as given, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, most: Int = OF_A_RANK): BsState {
        val everyone = seats(hands.size)
        val piles = everyone.associate { hand(it) to Pile(hands[it.index], Faces.OWNER, "Hand", PileLayout.SPREAD) } +
            (pile to Pile(emptyList(), Faces.DOWN, "Pile")) + (shown to Pile(emptyList(), Faces.UP, "", PileLayout.ROW))

        return BsState(Table(piles), hands.size, everyone.first { opener in hands[it.index] }, opener.rank, claim = null, notice = null, most)
    }

    override fun table(state: BsState) = state.table

    override fun notice(state: BsState, seat: Seat) = outcome(state)?.lastWord() ?: state.notice

    override fun facts(state: BsState, seat: Seat) = listOf(Fact("Next:", state.rank.plural))

    // A play goes down face down, and the last cards are turned over
    override fun showsAtOnce(move: Move, view: TableView) = false

    override fun view(state: BsState, seat: Seat): TableView {
        val whole = super.view(state, seat)

        return whole.copy(piles = whole.piles.filter { it.id != shown || it.pieces.isNotEmpty() }, ask = if (seat == state.turn) "Play ${state.rank.plural}" else "")
    }

    override fun choices(state: BsState, seat: Seat): List<Choice<BsState>> =
        listOfNotNull(state.playing(seat).takeIf { seat == state.turn }, state.claim?.takeIf { it.seat != seat }?.let { state.calling(seat, it) })

    /** A call comes in the middle of the next seat's turn, which goes on once the cards have been seen. A hand's last cards may end the game. */
    override fun waitingOn(state: BsState, able: Set<Seat>) = if (state.reveal?.caller != null) setOf(state.turn) else able intersect setOf(state.turn)

    override fun onward(state: BsState): BsState? = state.reveal?.let { state.settled(it.caller) }

    override fun pause(state: BsState) = 2.seconds

    /** A seat that lied about its last cards has taken the pile, so one with no cards has won. */
    override fun outcome(state: BsState): Outcome? {
        val held = seats(state.players).map { state.table[hand(it)].size }

        return if (state.reveal == null && 0 in held) placedByLowest(state.players) { held[it.index] } else null
    }

    override val stats: Stats<BsState> = Stats(
        count("Lies told") { seat -> playedBy(seat, BsState::table).any { !it.isReal(before.rank) } },
        count("Times caught") { seat -> before.isLieShown && before.claim?.seat == seat },
        count("BS called right") { seat -> before.reveal?.caller == seat && before.isLieShown },
        count("BS called wrong") { seat -> before.reveal?.caller == seat && !before.isLieShown },
        sum("Cards picked up") { seat -> if (before.reveal == null) 0 else after.table[hand(seat)].size - before.table[hand(seat)].size },
        rounds = Rounds("pile taken", "piles taken", label = "Cards held", points = { state -> seats(state.players).associate { setOf(it) to state.table[hand(it)].size } }) {
            before.reveal != null && after.claim == null
        },
    )

    private fun Card.isReal(rank: Rank) = this.rank == rank || isJoker

    /** Whether the last play was a lie, once it lies turned over. */
    private val BsState.isLieShown get() = reveal != null && table[shown].any { !it.isReal(checkNotNull(claim).rank) }

    private fun BsState.playing(seat: Seat) = Move.Play(hand(seat), table[hand(seat)].indices.toList(), pile, most, "Play as ${rank.plural}").then { played(seat, it) }

    /** To be made before anyone else does, and before the next play. It names the rank, so that one which comes after that is stale and not a call on it. */
    private fun BsState.calling(seat: Seat, claim: Claim) = Move.Say("BS on ${claim.rank.plural}").then(prompt = claim) {
        copy(notice = Notice("calls BS on ${claim.rank.counted(claim.count)}!", seat)).turnedOver(caller = seat)
    }

    private fun BsState.played(seat: Seat, move: Move.Play): BsState {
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

    private fun BsState.turnedOver(caller: Seat?) = copy(table = table.moveTop(pile, checkNotNull(claim).count, shown), reveal = Reveal(caller))

    /** Whoever was wrong about the last play takes the pile: nobody, where it was real and had no [caller]. */
    private fun BsState.settled(caller: Seat?): BsState {
        return when {
            isLieShown -> takenBy(checkNotNull(claim).seat, "is caught and takes the pile")
            caller != null -> takenBy(caller, "is wrong and takes the pile")
            else -> copy(reveal = null)
        }
    }

    private fun BsState.takenBy(seat: Seat, said: String) =
        copy(table = table.moveAll(pile, hand(seat)).moveAll(shown, hand(seat)), claim = null, reveal = null, notice = Notice(said, seat))
}
