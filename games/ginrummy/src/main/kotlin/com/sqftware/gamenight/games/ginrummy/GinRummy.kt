package com.sqftware.gamenight.games.ginrummy

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Melds
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.drawsFrom
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.gained
import com.sqftware.gamenight.table.handsWon
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import com.sqftware.gamenight.table.tryAny
import kotlin.random.Random

/** What a hand waits on the seat in turn for. */
sealed interface Stage {
    /** To take the first card turned up or pass, which the other seat may have [passed]. */
    data class Upcard(val passed: Boolean = false) : Stage

    /** To draw a card, which is from the deck if both seats have [refused] the first discard. */
    data class Drawing(val refused: Boolean = false) : Stage

    /** To discard, but not the card it has [taken] from the discards, or to knock. */
    data class Discarding(val taken: Card? = null) : Stage

    /** For nobody, while its melds are laid for the seat in turn, which has knocked. */
    data object Knocked : Stage

    /** To lay its melds, and to lay off on the other seat's, which has knocked. */
    data object Answering : Stage

    data object Over : Stage

    /** For nobody: the cards are gathered, so that nobody's go straight into another's hand. */
    data object Gathered : Stage
}

data class GinRummyState(
    val table: Table,
    val rules: Rules,
    /** Feeds the next deal. */
    val seed: Long,
    val scores: Scores,
    val dealer: Seat,
    val turn: Seat,
    val stage: Stage,
    /** The most that the cards in no meld may come to for a seat to knock. */
    val limit: Int,
    /** What points are multiplied by in this hand. */
    val worth: Int,
    val notice: Notice?,
)

/** Gin Rummy: make melds of nearly a whole hand, and knock while the rest comes to less than the other seat's. */
object GinRummy : CardGame<GinRummyState> {
    val targetOption = RuleOption.Pick("ginRummy.target", "Points that win the game", choices = listOf(50, 100, 200), default = 100)
    val knockOption = RuleOption.Pick("ginRummy.knock", "Knock with", choices = listOf(TEN, UPCARD, GIN), default = TEN, words = mapOf(TEN to "10 or less", UPCARD to "Upcard or less", GIN to "Gin only"))

    override val name = "Gin Rummy"
    override val wire = 60
    override val players = 2..2
    override val options = listOf(targetOption, knockOption, showMoves)
    override val inPlay = MidGame(25)
    override val hasHands = true

    // The choices of what to knock with
    internal const val TEN = 10
    internal const val UPCARD = 1
    internal const val GIN = 0

    private const val DEALT = 10
    private const val BONUS = 25

    /** A hand that comes to this many cards in the deck is nobody's. */
    private const val LAST = 2

    private val kinds = Melds()

    private const val JUST_TAKEN = "You just took that card"

    val deck = PileId("deck")
    val discard = PileId("discard")
    val knock = PileId("knock")

    internal val pass = Move.Say("Pass")
    internal val done = Move.Say("Done")

    fun hand(seat: Seat) = PileId("hand", seat)

    /** As many as ten cards make. */
    fun melds(seat: Seat) = (1..3).map { PileId("meld$it", seat) }

    override fun howToPlay(rules: Rules): List<Lesson> {
        val limit = when (rules[knockOption]) {
            TEN -> "10 or less"
            UPCARD -> "no more than the first card turned up"
            else -> null
        }

        return paragraphs(
            "Be the first to ${rules[targetOption]} points.",
            "Each player is dealt ten cards. Collect melds: sets of three or four cards of one rank, and runs of three or more in a row of one suit. Aces are low.",
            "Cards in no meld are unmatched, and count against you: 10 for a king, queen or jack, 1 for an ace, and its number for any other.",
            "Draw from the deck or take the top discard, then discard another card. The first card turned up is offered to each player before anyone draws.",
            if (limit == null) {
                "Once every card but your discard is in a meld, you have gin: lay your discard face down on Knock."
            } else {
                "Once your unmatched cards come to $limit, you can knock: lay your discard face down on Knock. With nothing unmatched, you have gin."
            },
            "Then your melds are laid for you. The other player lays theirs" + if (limit == null) "." else ", and can lay off unmatched cards by adding them to your melds, unless you have gin.",
            "The knocker scores the difference between the two players' unmatched cards. But if the other player's come to no more than the knocker's, that's an undercut, and they score the difference plus $BONUS.".takeIf { limit != null },
            "Gin scores $BONUS plus the other player's unmatched cards.",
            "If the first card turned up is a spade, the hand counts double.".takeIf { rules[knockOption] == UPCARD },
            "If only $LAST cards are left in the deck, nobody scores for the hand. The winner of a hand deals the next, and the other player goes first.",
        )
    }

    override fun start(players: Int, rules: Rules, seed: Long): GinRummyState {
        val random = Random(seed)
        val dealer = seats(players).random(random)

        return deal(List(players) { emptyList() }, standardDeck(), rules = rules, seed = random.nextLong()).dealtBy(dealer)
    }

    /** A hand from cards as given, bottom card first, with the first seat to draw, for [start] and for tests that need to know every card. */
    internal fun deal(
        hands: List<List<Card>>,
        deck: List<Card> = emptyList(),
        discard: List<Card> = emptyList(),
        rules: Rules = Rules.DEFAULT,
        seed: Long = 0,
    ): GinRummyState {
        val turn = Seat(0)
        val everyone = seats(hands.size)
        val piles = buildMap {
            put(GinRummy.deck, Pile(deck, Faces.DOWN, "Deck"))
            put(GinRummy.discard, Pile(discard, Faces.UP, "Discard"))
            put(knock, Pile(emptyList(), Faces.DOWN, "Knock"))
            for (seat in everyone) {
                melds(seat).forEach { put(it, Pile(emptyList(), Faces.UP, "Meld", PileLayout.ROW)) }
                put(hand(seat), Pile(hands[seat.index], Faces.OWNER, "Hand", PileLayout.SPREAD))
            }
        }

        return GinRummyState(Table(piles), rules, seed, everyone.associate { setOf(it) to 0 }, turn.other, turn, Stage.Drawing(), limit = TEN, worth = 1, notice = null)
    }

    override fun table(state: GinRummyState) = state.table

    override fun notice(state: GinRummyState, seat: Seat) = state.notice

    override fun hasLowAces(state: GinRummyState) = true

    override fun facts(state: GinRummyState, seat: Seat): List<Fact> {
        val limit = if (state.limit == GIN) Fact("Gin only") else Fact("Knock at", "${state.limit}")
        val double = Fact("Counts double").takeIf { state.worth > 1 }
        val unmatched = Fact("Unmatched", "${state.unmatched(seat)}", setOf(seat), isSecret = true).takeUnless { !state.rules[showMoves] || state.stage in setOf(Stage.Knocked, Stage.Answering, Stage.Over, Stage.Gathered) }
        val left = seats(2).filter { state.table.faces(hand(it)) == Faces.UP }.map { Fact("Left", "${state.left(it)}", setOf(it)) }

        return state.scores.facts() + left + listOfNotNull(unmatched, limit, double)
    }

    // A knock goes face down
    override fun showsAtOnce(move: Move, view: TableView) = (move as? Move.Play)?.to != knock

    /** Of the places for a meld that are empty, only one that a meld may be laid in is shown, or tried in, and no hand that is. */
    override fun view(state: GinRummyState, seat: Seat): TableView {
        val places = if (state.stage != Stage.Answering) emptyList() else if (state.rules[showMoves]) state.lays().map { (it.move as Move.Play).to } else listOfNotNull(state.place)
        val spare = seats(2).flatMap { melds(it) + hand(it) }.filter { state.table[it].isEmpty() } - places.toSet()
        val whole = super.view(state, seat)

        return whole.copy(piles = whole.piles.filter { it.id !in spare })
    }

    override fun choices(state: GinRummyState, seat: Seat): List<Choice<GinRummyState>> {
        fun drawing(from: PileId) = Move.Flip(from, hand(seat)).then { state.drawing(from) }

        return when (val stage = state.stage) {
            Stage.Gathered, Stage.Knocked -> emptyList()
            Stage.Over -> listOf(nextHand.together { state.gathered() })
            else if seat != state.turn -> emptyList()
            is Stage.Upcard -> listOf(drawing(discard), pass.then { state.passing(stage) })
            is Stage.Drawing -> if (stage.refused) listOf(drawing(deck)) else listOf(drawing(deck), drawing(discard))
            is Stage.Discarding -> state.discards(stage)
            Stage.Answering -> state.lays().let { lays -> lays + listOfNotNull(done.then { state.laid() }.takeIf { state.isEnough(lays) }) }
        }
    }

    override fun tries(state: GinRummyState, seat: Seat): List<Try> {
        val held = state.table[hand(seat)]
        val stage = state.stage

        return when {
            stage is Stage.Discarding -> listOf(
                tryAny(hand(seat), held.size, discard) { JUST_TAKEN },
                tryAny(hand(seat), held.size, knock, word = "Knock") { (at) -> if (held[at] == stage.taken) JUST_TAKEN else "You have too much unmatched to knock" },
            )
            stage == Stage.Answering -> listOfNotNull(state.place?.let { place -> tryAny(hand(seat), held.size, place, most = held.size) { "That isn't a meld" } }) +
                state.onto.map { meld -> tryAny(hand(seat), held.size, meld, word = state.adding(meld)) { "That can't be added there" } } +
                Try(done) { "You have more to lay" }
            else -> emptyList()
        }
    }

    /** One meld after another is laid for the knocker, so as to leave it the least. A seat with nothing left to lay has no need to say so. */
    override fun onward(state: GinRummyState): GinRummyState? = when {
        state.stage == Stage.Gathered -> state.dealtBy(state.dealer)
        state.stage == Stage.Knocked -> Held(state.table[hand(state.turn)]).best().firstOrNull()?.let { state.laying(it, checkNotNull(state.place)) } ?: state.laid()
        state.stage == Stage.Answering && state.lays().isEmpty() -> state.laid()
        else -> null
    }

    override fun outcome(state: GinRummyState): Outcome? = if (state.scores.values.any { it >= state.rules[targetOption] }) state.scores.outcome() else null

    override val stats: Stats<GinRummyState> = Stats(
        handsWon(GinRummyState::scores),
        count("Times knocked") { seat -> isKnock && after.turn == seat },
        count("Gins") { seat -> isKnock && after.turn == seat && after.unmatched(seat) == 0 },
        count("Undercuts") { seat -> before.stage == Stage.Answering && before.turn == seat && gained(seat, GinRummyState::scores) > 0 },
        drawsFrom(discard, "Discards taken"),
        mostScored("Best hand", scores = GinRummyState::scores),
        rounds = Rounds("hand", points = GinRummyState::scores) { starts { it.stage == Stage.Over } },
    )

    private val Change<GinRummyState>.isKnock get() = starts { it.stage == Stage.Knocked }

    private val Seat.other get() = Seat(1 - index)

    private val Card.points get() = rank.aceLow.coerceAtMost(10)

    private fun GinRummyState.left(seat: Seat) = table[hand(seat)].sumOf { it.points }

    private fun GinRummyState.gathered(): GinRummyState {
        val squared = seats(2).fold(table.gathered(deck)) { table, seat -> table.turned(hand(seat), Faces.OWNER, PileLayout.SPREAD) }

        return copy(table = squared, stage = Stage.Gathered, notice = Notice("deals", dealer))
    }

    private fun GinRummyState.dealtBy(dealer: Seat): GinRummyState {
        val random = Random(seed)
        val hands = listOf(dealer.other, dealer).map(::hand)
        val dealt = table.shuffle(deck, random).dealt(deck, hands, DEALT).moveTop(deck, 1, discard)
        val upcard = dealt[discard].single()
        val byUpcard = rules[knockOption] == UPCARD

        return copy(
            table = dealt,
            seed = random.nextLong(),
            dealer = dealer,
            turn = dealer.other,
            stage = Stage.Upcard(),
            limit = if (byUpcard) upcard.points else rules[knockOption],
            worth = if (byUpcard && upcard.suit == Suit.SPADES) 2 else 1,
            notice = offering(upcard, dealer.other),
        )
    }

    private fun offering(upcard: Card, seat: Seat) = Notice("can take the $upcard or pass", seat)

    private fun GinRummyState.passing(upcard: Stage.Upcard): GinRummyState = copy(
        turn = turn.other,
        stage = if (upcard.passed) Stage.Drawing(refused = true) else Stage.Upcard(passed = true),
        notice = if (upcard.passed) Notice("passes too", turn) else offering(table[discard].last(), turn.other),
    )

    private fun GinRummyState.drawing(from: PileId): GinRummyState {
        val card = table[from].last().takeIf { from == discard }

        return copy(table = table.moveTop(from, 1, hand(turn)), stage = Stage.Discarding(card), notice = Notice(card?.let { "takes the $it" } ?: "draws a card", turn))
    }

    private fun GinRummyState.discards(stage: Stage.Discarding): List<Choice<GinRummyState>> {
        val held = Held(table[hand(turn)])

        return held.discards(stage).flatMap { at ->
            val play = Move.Play(hand(turn), listOf(at), discard)
            val knocking = play.copy(to = knock, word = "Knock").takeIf { held.least(held.positions - at) <= limit }

            listOfNotNull(play.then { discarding(at) }, knocking?.then { knocking(at) })
        }
    }

    private fun GinRummyState.discarding(position: Int): GinRummyState {
        val discarded = table.move(hand(turn), listOf(position), discard)

        return if (discarded[deck].size <= LAST) {
            copy(table = discarded, stage = Stage.Over, notice = Notice("The deck ran out: nobody scores"))
        } else {
            copy(table = discarded, turn = turn.other, stage = Stage.Drawing(), notice = Notice("discards the ${discarded[discard].last()}", turn))
        }
    }

    private fun GinRummyState.knocking(position: Int): GinRummyState {
        val knocked = copy(table = table.move(hand(turn), listOf(position), knock), stage = Stage.Knocked)

        return knocked.copy(notice = Notice(if (knocked.unmatched(turn) == 0) "has gin!" else "knocks!", turn, Sound.KNOCK))
    }

    /** What [seat]'s hand comes to with all the melds it can, and one card too many discarded. */
    private fun GinRummyState.unmatched(seat: Seat): Int {
        val held = Held(table[hand(seat)])
        val stage = stage

        return if (stage is Stage.Discarding && seat == turn) held.discards(stage).minOf { held.least(held.positions - it) } else held.least()
    }

    /** Whether the seat in turn may be done, with these [lays] left to it: never with a meld in hand, which it would only be sorry for. */
    private fun GinRummyState.isEnough(lays: List<Choice<GinRummyState>>) = lays.none { table[(it.move as Move.Play).to].isEmpty() }

    /** Where the seat in turn lays its next meld. */
    private val GinRummyState.place get() = melds(turn).firstOrNull { table[it].isEmpty() }

    /** The melds it may add to: the other seat's too, unless that had gin. */
    private val GinRummyState.onto get() = (melds(turn) + if (table[hand(turn.other)].isNotEmpty()) melds(turn.other) else emptyList()).filter { table[it].isNotEmpty() }

    private fun GinRummyState.adding(meld: PileId) = if (meld.seat == turn) "Add" else "Lay off"

    /** Every meld the seat in turn may lay, and every card it may add to one. */
    private fun GinRummyState.lays(): List<Choice<GinRummyState>> {
        val held = Held(table[hand(turn)])
        val fresh = held.melds.mapNotNull { cards -> place?.let { Move.Play(hand(turn), cards, it).then { laying(cards, it.to) } } }
        val added = held.positions.flatMap { at ->
            onto.filter { kinds.goesOn(table[it], held.cards[at]) }.map { meld -> Move.Play(hand(turn), listOf(at), meld, word = adding(meld)).then { adding(at, meld) } }
        }

        return fresh + added
    }

    private fun GinRummyState.laying(positions: List<Int>, place: PileId): GinRummyState {
        val laid = kinds.laid(table, hand(turn), positions, place)

        return copy(table = laid, notice = Notice("lays ${laid[place].joinToString()}", turn))
    }

    private fun GinRummyState.adding(position: Int, meld: PileId): GinRummyState {
        val card = table[hand(turn)][position]

        return copy(table = kinds.added(table, hand(turn), position, meld), notice = Notice(if (meld.seat == turn) "adds the $card" else "lays off the $card", turn))
    }

    /** The seat in turn has laid all it will, so the rest of its hand is laid out for all to see. */
    private fun GinRummyState.laid(): GinRummyState {
        val shown = copy(table = table.turned(hand(turn), Faces.UP, PileLayout.ROW))
        val left = left(turn)

        return if (stage == Stage.Answering) shown.scored() else shown.copy(turn = turn.other, stage = Stage.Answering, notice = Notice(if (left == 0) "has gin!" else "has $left left", turn))
    }

    private fun GinRummyState.scored(): GinRummyState {
        val knocker = turn.other
        val (knockers, others) = left(knocker) to left(turn)

        return when {
            table[hand(knocker)].isEmpty() -> wonBy(knocker, others + BONUS, "has gin")
            knockers < others -> wonBy(knocker, others - knockers, "wins $knockers to $others")
            else -> wonBy(turn, knockers - others + BONUS, "undercuts $others to $knockers")
        }
    }

    private fun GinRummyState.wonBy(seat: Seat, points: Int, how: String): GinRummyState {
        val scored = copy(stage = Stage.Over, dealer = seat, scores = scores.adding { if (seat in it) points * worth else 0 })

        return scored.copy(notice = Notice("$how, and scores ${points * worth}${if (outcome(scored) == null) "" else " to win the game"}", seat))
    }

    /** A hand of [cards] with all the [melds] in it. */
    private class Held(val cards: List<Card>) {
        val positions = cards.indices.toSet()
        val melds = kinds.among(cards)

        fun discards(stage: Stage.Discarding) = positions.filter { cards[it] != stage.taken }

        /** The melds to lay of those at [left], so that the rest come to the least, and then with the fewest runs, as more can be laid off on those. */
        fun best(left: Set<Int> = positions): List<List<Int>> =
            melds.filter(left::containsAll).map { listOf(it) + best(left - it.toSet()) }.minWithOrNull(compareBy({ worth(left, it) }, { it.count(::isRun) })).orEmpty()

        fun least(left: Set<Int> = positions): Int = worth(left, best(left))

        private fun isRun(meld: List<Int>) = meld.distinctBy { cards[it].suit }.size == 1

        private fun worth(left: Set<Int>, laid: List<List<Int>>) = (left - laid.flatten().toSet()).sumOf { cards[it].points }
    }
}
