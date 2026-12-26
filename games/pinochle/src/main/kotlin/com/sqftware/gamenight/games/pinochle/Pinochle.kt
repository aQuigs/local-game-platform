package com.sqftware.gamenight.games.pinochle

import com.sqftware.gamenight.cards.CardOrder
import com.sqftware.gamenight.cards.Duty
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.TrickGame
import com.sqftware.gamenight.cards.TrickState
import com.sqftware.gamenight.cards.Tricks
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.cards.tricksTaken
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tiebreaker
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.giveUpHand
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.partners
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sideOf
import com.sqftware.gamenight.table.teamsAcross
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.tieAt
import com.sqftware.gamenight.table.together
import kotlinx.serialization.Serializable

/** What a hand has come to, in order. Three take the KITTY and BURY as many cards, where partners PASS four and RETURN as many, and a hand given up goes straight from DECIDE to OVER. */
enum class Step { BID, KITTY, BURY, TRUMP, PASS, RETURN, MELD, DECIDE, PLAY, OVER }

@Serializable
data class PinochleState(
    override val tricks: Tricks,
    val rules: Rules,
    override val seed: Long,
    val auction: Auction,
    val scores: Scores,
    /** What the hand came to, once it is over. */
    val earned: Scores = emptyMap(),
    val step: Step = Step.BID,
    val trump: Suit? = null,
    /** What each seat has to lay down, from when the passing is done. */
    val melds: Map<Seat, List<Meld>> = emptyMap(),
    /** What was last said or done. */
    val said: Notice? = null,
) : TrickState {
    override val isHandOver get() = step == Step.OVER
}

/** Pinochle: bid for the trump suit, lay down what your hand scores together, and take the rest of your bid in tricks. */
object Pinochle : TrickGame<PinochleState>() {
    val targetOption = RuleOption.Pick("pinochle.target", "Points that win the game", choices = listOf(1000, 1500), default = 1500)
    val passingOption = RuleOption.Switch("pinochle.passing", "Partners pass four cards", default = true)
    val beatOption = RuleOption.Switch("pinochle.beat", "Beat the trick if you can", default = true)

    override val name = "Pinochle"
    override val overview = "Bid for the trump suit, lay down melds such as the jack of diamonds with the queen of spades, then take tricks. Every card comes twice."
    override val traits = Traits(Length.LONG, Difficulty.HARD)
    override val serializer = PinochleState.serializer()
    override val wire = 259
    override val players = 3..4
    override val options = listOf(targetOption, passingOption, beatOption)
    override val inPlay = MidGame(15, deal = 62)
    override val highToLow = ranks

    /** How many cards partners pass, and how many are in the kitty of three alone. */
    internal const val PASSED = 4
    internal const val KITTY = 3

    /** What an ace, a ten or a king taken in a trick is worth, and the last trick. */
    internal const val COUNTER = 10

    /** What all the tricks of a hand are worth. */
    internal const val ALL_TRICKS = 250

    // More than one hand can lay
    private const val PLACES = 11

    internal val deck: List<Card> = pack(2).filter { it.rank in ranks }

    internal val layDown = Move.Say("Lay down")
    internal val playOn = Move.Say("Play")

    /** Where [seat] lays each of its melds. */
    fun places(seat: Seat) = List(PLACES) { PileId("meld${it + 1}", seat) }

    internal fun orderFor(trump: Suit?, rules: Rules = Rules.DEFAULT) = CardOrder(trump, height = { -ranks.indexOf(it.rank) }, duty = if (rules[beatOption]) Duty.WIN else Duty.TRUMP)

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun worths(rules: Rules) = combinations(Suit.HEARTS).distinctBy { it.name }.map { (_, name, worth, double, cards) -> Worth(name, "$worth, double ${double.grouped}", PieceKind.CARD, cards) }

    override fun teams(players: Int, rules: Rules) = if (players == 4) teamsAcross(2, each = 2) else null

    override fun teams(state: PinochleState) = state.scores.keys.filter { it.size > 1 }

    override fun start(players: Int, rules: Rules, seed: Long): PinochleState = deal(List(players) { emptyList() }, kitty = deck, rules, seed).dealtBy(Seat(0))

    /** A hand with cards as given and the first seat to bid, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, kitty: List<Card> = emptyList(), rules: Rules = Rules.DEFAULT, seed: Long = 0): PinochleState {
        val everyone = seats(hands.size)
        val melds = everyone.flatMap(::places).associateWith { Pile(emptyList(), Faces.UP, "Meld", PileLayout.ROW) }
        val turnedUp = Tricks.turnedUp to Pile(emptyList(), Faces.UP, "Kitty", PileLayout.ROW)
        val tricks = Tricks(Tricks.table(hands, kitty, "Kitty", Tricks.passedPiles(everyone) + melds + turnedUp), everyone, leader = Seat(0))

        return PinochleState(tricks, rules, seed, Auction(everyone.last(), everyone), (if (hands.size == 4) partners else everyone.map(::setOf)).associateWith { 0 })
    }

    override fun PinochleState.handWord() = scores.tieAt(rules[targetOption], "hand") ?: said

    override fun PinochleState.prompt(seat: Seat) = said

    override fun facts(state: PinochleState, seat: Seat): List<Fact> = with(state) {
        buildList {
            trump?.let { add(Fact("Trump", it.word)) }

            // Before a side's other amounts, for the result to tell. No seat has the room for both this and how the hand goes
            for ((side, score) in scores) {
                val change = earned[side]

                if (step == Step.BID) add(Fact("Score", score.grouped, side))
                if (change != null) add(Fact("Score", "${score.grouped} (${if (change > 0) "+" else ""}${change.grouped})", side))
            }

            if (bidder == null) {
                add(Fact("Dealer", seats = setOf(auction.dealer)))
                auction.bids.mapTo(this) { (each, bid) -> Fact("Bid", bid.grouped, setOf(each)) }
                (everyone - auction.stillIn).mapTo(this) { Fact("Passed", seats = setOf(it)) }
            } else {
                add(Fact("Bid", auction.high.grouped, setOf(checkNotNull(bidder))))
            }

            for (side in scores.keys) {
                val shown = side.filterTo(mutableSetOf()) { step > Step.MELD || hasLaid(it) }
                val goal = if (step == Step.PLAY && bidder in side && missing > 0) " of $missing" else ""

                if (shown.isNotEmpty()) add(Fact("Meld", inMelds(shown).grouped, side))
                if (step == Step.PLAY || tricks.over) add(Fact("Tricks", "${inTricks(side, seat)}$goal", side, isSecret = step == Step.PLAY && knowsDiscards(seat) && seat in side))
            }
        }
    }

    /** Only the piles that hold cards, or that some are to go to, by what they are for now, and what each meld comes to. */
    override fun view(state: PinochleState, seat: Seat): TableView = with(state) {
        val whole = super.view(state, seat)
        val spreads = melds.flatMap { (each, melds) -> places(each).zip(melds.spreads()) }.toMap()

        val piles = whole.piles.filter { it.pieces.isNotEmpty() || it.id == aside?.pile || step == Step.PLAY && it.id.name in setOf("played", "won") }.map { pile ->
            val spread = spreads[pile.id]

            when {
                spread != null -> pile.copy(label = spread.melds.joinToString(" + ") { it.name }, tally = spread.melds.joinToString(" + ") { it.points.grouped })
                pile.id == aside?.pile -> pile.copy(label = "To ${checkNotNull(aside).word.lowercase()}")
                pile.id == Tricks.undealt && step > Step.BURY -> pile.copy(label = "Discards")
                else -> pile
            }
        }

        whole.copy(piles = piles)
    }

    override fun choices(state: PinochleState, seat: Seat): List<Choice<PinochleState>> = with(state) {
        val aside = aside

        when {
            step == Step.OVER -> listOf(nextHand.together { dealtBy(everyone.inTurnAfter(auction.dealer).first()) })
            seat !in asked -> emptyList()
            aside != null -> aside.choices()
            step == Step.BID -> auction.legal().map { call -> call.then { calling(it) } }
            step == Step.KITTY -> listOf(Move.Take(Tricks.turnedUp, Tricks.hand(seat), "Take the kitty").then { copy(step = Step.BURY).moving { moveAll(Tricks.turnedUp, Tricks.hand(seat)) } })
            step == Step.TRUMP -> Suit.entries.map { suit -> Move.Say(suit.word).then { naming(suit) } }
            step == Step.MELD -> listOf(layDown.then { layingDown(seat) })
            step == Step.DECIDE -> listOf(giveUpHand.then { givenUp() }) + if (missing <= ALL_TRICKS) listOf(playOn.then { playing() }) else emptyList()
            else -> tricks.choices(seat, orderFor(trump, rules)) { after(it) }
        }
    }

    override fun premoves(state: PinochleState, seat: Seat): List<Premove> =
        if (state.step == Step.PLAY) state.tricks.premoves(seat, orderFor(state.trump, state.rules)) else emptyList()

    // Cards set aside go on once there are enough
    override fun showsAtOnce(move: Move, view: TableView) = move !is Move.Play || move.word == null

    /** The bidder's side wins if it gets there by making its bid, even with another ahead of it. */
    override fun outcome(state: PinochleState): Outcome? = with(state) {
        val target = rules[targetOption]
        if (step != Step.OVER || scores.values.max() < target) return null

        val bid = scores.getValue(bidders)
        val result = if (bid >= target && earned.getValue(bidders) > 0) {
            scores.mapValues { (_, score) -> minOf(score, bid) }.outcome(Tiebreaker("won the bid") { if (it in bidders) 1 else 0 }, Tiebreaker("more points") { scores.getValue(scores.sideOf(it)) })
        } else {
            scores.outcome()
        }

        result.takeUnless { 0 in it.tied }
    }

    override val stats: Stats<PinochleState> = Stats(
        count("Bids won") { seat -> isHandOver && after.bidder == seat },
        count("Times set") { seat -> isHandOver && after.bidder == seat && after.earned.getValue(after.bidders) < 0 },
        most("Best meld") { seat -> if (isHandOver) after.melds.getValue(seat).points.takeIf { it > 0 } else null },
        tricksTaken { it.tricks },
        mostScored("Best hand", scores = PinochleState::scores),
        rounds = Rounds("hand", points = PinochleState::scores) { isHandOver },
    )

    private val PinochleState.everyone get() = tricks.playing

    private val PinochleState.bidder: Seat? get() = auction.winner

    private val PinochleState.bidders: Set<Seat> get() = scores.sideOf(checkNotNull(bidder))

    private val PinochleState.partner: Seat? get() = (bidders - checkNotNull(bidder)).singleOrNull()

    /** The seats that the hand waits on, before it is over. */
    private val PinochleState.asked: Set<Seat> get() = when (step) {
        Step.BID -> setOf(auction.turn)
        Step.PASS -> setOfNotNull(partner)
        Step.MELD -> everyone.filterTo(mutableSetOf()) { melds.getValue(it).isNotEmpty() && !hasLaid(it) }
        Step.PLAY -> setOfNotNull(tricks.turn)
        else -> setOfNotNull(bidder)
    }

    override fun PinochleState.ask(seat: Seat) = if (seat !in asked) "" else when (step) {
        Step.BURY, Step.PASS, Step.RETURN -> checkNotNull(aside).run { "Pick $left ${if (left < count) "more " else ""}to ${word.lowercase()}" }
        Step.KITTY -> "Tap the kitty to take it"
        Step.TRUMP -> "Pick trump"
        Step.DECIDE -> if (missing > ALL_TRICKS) "Can't make your bid" else "Need ${maxOf(missing - buried, 0)}"
        else -> ""
    }

    private fun PinochleState.hasLaid(seat: Seat) = tricks.table[places(seat).first()].isNotEmpty()

    /** What the bidder's side has yet to take in tricks when play begins. */
    private val PinochleState.missing: Int get() = auction.high - inMelds(bidders)

    private fun PinochleState.inMelds(seats: Set<Seat>): Int = seats.sumOf { melds.getValue(it).points }

    private fun PinochleState.moving(change: Table.() -> Table) = copy(tricks = tricks.copy(table = tricks.table.change()))

    private fun PinochleState.dealtBy(dealer: Seat): PinochleState {
        val kitty = if (everyone.size == 3) KITTY else 0

        return dealt((deck.size - kitty) / everyone.size, leader = dealer) { dealt, next -> PinochleState(dealt, rules, next, Auction(dealer, everyone), scores) }
    }

    private fun PinochleState.calling(call: Move.Say): PinochleState {
        val seat = auction.turn
        val called = copy(auction = auction.calling(call), said = Notice(call.bid?.let { "bids ${it.count.grouped}" } ?: "passes", seat))
        val bidder = called.bidder ?: return called

        val told = Notice("${if (called.auction.bids.isEmpty()) "is stuck with" else "wins the bid at"} ${called.auction.high.grouped}", bidder)
        val won = called.copy(tricks = tricks.copy(leader = bidder), said = told)

        return if (won.partner == null) won.copy(step = Step.KITTY).moving { moveAll(Tricks.undealt, Tricks.turnedUp) } else won.copy(step = Step.TRUMP)
    }

    private fun PinochleState.naming(suit: Suit): PinochleState {
        val named = copy(trump = suit, said = Notice("makes ${suit.word.lowercase()} trump", bidder))

        return if (partner != null && rules[passingOption]) named.copy(step = Step.PASS) else named.toMeld()
    }

    /** So many cards that [seat] picks, a few at a time if it likes, to go [to] somewhere once it has them all, and [then] what comes of it. */
    private class Aside(val state: PinochleState, seat: Seat, val count: Int, val word: String, val to: PileId, val then: PinochleState.() -> PinochleState) {
        val pile = Tricks.passed(seat)
        private val hand = Tricks.hand(seat)
        private val lying = state.tricks.table[pile].size
        val left = count - lying

        fun choices(): List<Choice<PinochleState>> {
            val back = Move.Take(pile, hand, "Take back").then { state.moving { moveAll(pile, hand) } }
            val put = Move.Play(hand, state.tricks.table[hand].indices.toList(), pile, most = left, word = word).then { play ->
                state.moving { move(hand, play.positions, pile) }.run { if (play.positions.size == left) moving { moveAll(pile, to) }.then() else this }
            }

            return listOfNotNull(back.takeIf { lying > 0 }, put)
        }
    }

    private val PinochleState.aside: Aside? get() {
        val bidder = bidder ?: return null
        fun passing(from: Seat, to: Seat, then: PinochleState.() -> PinochleState) = Aside(this, from, PASSED, "Pass", Tricks.hand(to)) { copy(said = Notice("passes four cards", from)).then() }

        return when (step) {
            Step.BURY -> Aside(this, bidder, KITTY, "Discard", Tricks.undealt) { copy(step = Step.TRUMP, said = Notice("discards three cards", bidder)) }
            Step.PASS -> passing(checkNotNull(partner), bidder) { copy(step = Step.RETURN) }
            Step.RETURN -> passing(bidder, checkNotNull(partner)) { toMeld() }
            else -> null
        }
    }

    private fun PinochleState.toMeld() = copy(step = Step.MELD, melds = everyone.associateWith { melds(tricks.table[Tricks.hand(it)], checkNotNull(trump)) }).onceLaid()

    private fun PinochleState.onceLaid() = if (asked.isEmpty()) copy(step = Step.DECIDE) else this

    private fun PinochleState.layingDown(seat: Seat): PinochleState {
        val hand = Tricks.hand(seat)
        val laid = places(seat).zip(melds.getValue(seat).spreads()).fold(tricks.table) { table, (place, spread) ->
            spread.cards.fold(table) { left, card -> left.move(hand, listOf(left[hand].indexOf(card)), place) }
        }

        return moving { laid }.copy(said = Notice("lays down ${melds.getValue(seat).points.grouped}", seat)).onceLaid()
    }

    /** With every meld back in its hand, for the bidder to lead. */
    private fun PinochleState.playing() = moving { everyone.fold(this) { table, seat -> places(seat).fold(table) { left, place -> left.moveAll(place, Tricks.hand(seat)) } } }.copy(step = Step.PLAY, said = null)

    private fun PinochleState.after(tricks: Tricks) = copy(tricks = tricks).run { if (tricks.over) scored() else this }

    private fun counters(cards: List<Card>) = COUNTER * cards.count { it.rank == Rank.ACE || it.rank == Rank.TEN || it.rank == Rank.KING }

    /** What the bidder discarded, which counts as taken in tricks. */
    private val PinochleState.buried: Int get() = counters(tricks.table[Tricks.undealt])

    /** Whether [seat] alone knows what was discarded, before the hand is over. */
    private fun PinochleState.knowsDiscards(seat: Seat) = seat == bidder && tricks.table[Tricks.undealt].isNotEmpty()

    /** What [side] has taken in tricks, as far as [seat] knows, or everything. */
    private fun PinochleState.inTricks(side: Set<Seat>, seat: Seat? = bidder): Int =
        side.sumOf { counters(tricks.captured(it)) } + (if (bidder in side && (tricks.over || seat == bidder)) buried else 0) + if (tricks.over && tricks.winner in side) COUNTER else 0

    /** The bidder's side scores all of its points or loses its bid. A side that takes nothing in tricks loses its meld, unless that is nines of trump alone. */
    private fun PinochleState.scored(): PinochleState {
        val bid = auction.high
        val made = inMelds(bidders) + inTricks(bidders)
        val told = if (made < bid) "goes set, ${bid - made} short of ${bid.grouped}" else "makes ${bid.grouped} with ${made.grouped}"

        return ending(told) { side ->
            val taken = inTricks(side)

            when {
                side == bidders -> if (made < bid) -bid else made
                taken > 0 || side.flatMap { melds.getValue(it) }.all { it.cards.first().rank == Rank.NINE } -> inMelds(side) + taken
                else -> 0
            }
        }
    }

    private fun PinochleState.givenUp() = ending("gives up the hand and loses ${auction.high.grouped}") { side -> if (side == bidders) -auction.high else inMelds(side) }

    private fun PinochleState.ending(told: String, points: (Set<Seat>) -> Int): PinochleState {
        val earned = scores.mapValues { (side, _) -> points(side) }

        return copy(step = Step.OVER, earned = earned, scores = scores.adding(earned::getValue), said = Notice(told, bidder))
    }
}
