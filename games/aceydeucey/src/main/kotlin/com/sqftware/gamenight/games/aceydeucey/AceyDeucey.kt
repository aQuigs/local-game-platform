package com.sqftware.gamenight.games.aceydeucey

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.table.Bid
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.GamblingGame
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Takings
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.buyIn
import com.sqftware.gamenight.table.buyInOption
import com.sqftware.gamenight.table.cashOut
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.inReds
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.within
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

@Serializable
data class AceyDeuceyState(
    val table: Table,
    val rules: Rules,
    /** Feeds each shuffle and moves on with every use, so a replay shuffles the same way. */
    val seed: Long,
    val round: Int,
    val dealer: Seat,
    /** The seats yet to have a turn this round, which ends with the dealer's. The first has the cards that lie out. */
    val toPlay: List<Seat>,
    /** What each seat has besides what it has bet. */
    val chips: Map<Seat, Int>,
    val pot: Int = 0,
    /** What the first of [toPlay] has bet on the third card, 0 if it passed, or null while it is yet to say or once that card is down. */
    val bet: Int? = null,
    /** Whether a first card that is an ace was called low, or null until it is called. */
    val aceLow: Boolean? = null,
    /** Whether the third card after a pair was called higher, or null until it is called. */
    val callsHigher: Boolean? = null,
    /** Those who have cashed out, and may buy back in while others play. */
    val cashedOut: Set<Seat> = emptySet(),
    /** Whether what was in the pot has been split, which ends the game. */
    val isSplit: Boolean = false,
    val isOver: Boolean = false,
    /** What was last done or won. */
    val said: Notice? = null,
)

/** Acey Deucey, or In-Between: two cards are turned up, and the player bets from a pot that everyone antes into that the next falls between them. */
object AceyDeucey : CardGame<AceyDeuceyState>, GamblingGame<AceyDeuceyState> {
    internal const val ANTE = 1
    internal const val CHIPS = 20

    val postPaysDouble = RuleOption.Switch("aceydeucey.post", "Post pays double", default = true)

    override val name = "Acey Deucey"
    override val overview = "Two cards are turned up, and you bet that the next one falls between them. Hit one of them exactly, and it costs you double."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = AceyDeuceyState.serializer()
    override val players = 2..MOST_SEATED
    override val usualMost = 10
    override val options = listOf(buyInOption, postPaysDouble)
    override val category = GameCategory.GAMBLING
    override val inPlay get() = recorded
    override val hasHands = false
    // The first to tell of what each seat has in all
    override val wire = 99

    override fun howToPlay(rules: Rules) = lessons(rules)

    /** What a chip is worth, in dollars. */
    internal fun chip(rules: Rules) = rules[buyInOption] / CHIPS

    /** An ante, and the smallest bet with what it may cost. */
    override fun leastToPlay(rules: Rules) = chip(rules) * (ANTE + if (rules[postPaysDouble]) 2 else 1)

    override fun boughtInto(state: AceyDeuceyState, has: List<Int>) = state.copy(chips = state.chips.within(has, chip(state.rules)))

    val deck = PileId("deck")
    val discards = PileId("discards")
    val pot = PileId("pot")

    /** What is bet on the third card, beside the pot. */
    val staked = PileId("bet")

    /** The two cards turned up, and the gap between them in the middle that the third goes in. */
    val left = PileId("left")
    val middle = PileId("middle")
    val right = PileId("right")

    /** The chips in front of a seat. */
    fun stack(seat: Seat) = PileId("stack", seat)

    val pass = Move.Say("Pass")
    val high = Move.Say("Ace high")
    val low = Move.Say("Ace low")
    val higher = Move.Say("Higher")
    val lower = Move.Say("Lower")

    fun betting(chips: Int) = Move.Say("Bet $chips", bid = Bid(chips))

    /** The most there is to bet, at one touch, which a count would take as many to reach. */
    val betThePot = Move.Say("Bet the pot")

    private fun bettingMost(chips: Int, pot: Int) = if (chips == pot) betThePot else Move.Say("Bet $chips")

    override fun start(players: Int, rules: Rules, seed: Long): AceyDeuceyState {
        val piles = buildMap {
            // The cards on a line of their own, each in its place even while empty, which as a stack would be a place for chips
            for (id in listOf(left, middle, right)) put(id, Pile(emptyList(), Faces.UP, "", PileLayout.ROW))
            put(deck, Pile(standardDeck(), Faces.DOWN, "Deck", place = PilePlace.InMiddle))
            put(discards, Pile(emptyList(), Faces.DOWN, "Discards", place = PilePlace.InMiddle))
            for (id in listOf(pot, staked)) put(id, Pile(emptyList(), Faces.UP, "", place = PilePlace.InMiddle))
            for (seat in seats(players)) put(stack(seat), Pile(emptyList(), Faces.UP, ""))
        }
        val dealer = Seat(players - 1)

        return AceyDeuceyState(Table(piles), rules, seed, round = 1, dealer, seats(players).inTurnAfter(dealer), seats(players).associateWith { CHIPS }).shuffled()
    }

    override fun table(state: AceyDeuceyState) = state.table

    override fun notice(state: AceyDeuceyState, seat: Seat): Notice? = outcome(state)?.lastWord() ?: state.said

    override fun facts(state: AceyDeuceyState, seat: Seat): List<Fact> = buildList {
        val turn = setOfNotNull(state.turn)

        add(Fact("Round", "${state.round}"))
        add(Fact("Pot", "${state.pot}"))
        add(Fact("Chip", chip(state.rules).dollars))
        add(Fact("Dealer", seats = setOf(state.dealer)))
        for ((owner, chips) in state.chips) {
            add(Fact("Chips", "$chips", setOf(owner)))
            when {
                owner in state.cashedOut -> add(Fact("Cashed out", seats = setOf(owner)))
                !state.isOver && !state.canBet(owner) -> add(Fact("Out", seats = setOf(owner)))
            }
        }
        state.aceLow?.let { add(Fact(if (it) "Ace low" else "Ace high", seats = turn)) }
        state.callsHigher?.let { add(Fact(if (it) "Higher" else "Lower", seats = turn)) }
        state.bet?.takeIf { it > 0 }?.let { add(Fact("Bet", "$it", turn)) }
    }

    override fun stakes(state: AceyDeuceyState): Map<PileId, List<Int>> =
        (state.chips.mapKeys { stack(it.key) } + mapOf(pot to state.pot, staked to (state.bet ?: 0))).mapValues { inReds(it.value) }

    /** A bet is its seat's until the third card is down. */
    override fun takings(state: AceyDeuceyState): Takings = Takings(state.chips.keys.map { state.worth(it) }, chip(state.rules))

    override fun choices(state: AceyDeuceyState, seat: Seat): List<Choice<AceyDeuceyState>> = with(state) {
        // For an ante, or leaving for a while would save the antes that passing does not
        if (seat in cashedOut) return listOfNotNull(buyIn.then { back(seat) }.takeIf { back(seat).canBet(seat) })
        if (seat != turn) return emptyList()

        fun saying(move: Move.Say, words: String, effect: AceyDeuceyState.() -> AceyDeuceyState) = move.then { effect().copy(said = Notice(words, seat)) }

        val leaving = saying(cashOut, "cashes out") { copy(cashedOut = cashedOut + seat, bet = 0) }
        val passing = saying(pass, "passes") { copy(bet = 0) }

        listOf(leaving) + when {
            table[right].isEmpty() -> listOf(saying(high, "calls the ace high") { copy(aceLow = false) }, saying(low, "calls the ace low") { copy(aceLow = true) })
            isPair && callsHigher == null -> {
                val rank = table[right].single().rank

                listOfNotNull(saying(higher, "calls higher") { copy(callsHigher = true) }.takeIf { rank != Rank.ACE }, saying(lower, "calls lower") { copy(callsHigher = false) }.takeIf { rank != Rank.TWO }) + passing
            }
            else -> {
                val most = minOf(pot, couldPay(seat))

                fun bet(move: Move.Say, amount: Int) = saying(move, "bets $amount") { copy(chips = chips + (seat to chips.getValue(seat) - amount), bet = amount) }

                (1 until most).map { bet(betting(it), it) } + bet(bettingMost(most, pot), most) + passing
            }
        }
    }

    override fun waitingOn(state: AceyDeuceyState, able: Set<Seat>) = able - state.cashedOut

    /** Each card turned is a step of its own, for everyone to see it land, and so are clearing them away and the split at the end. */
    override fun onward(state: AceyDeuceyState): AceyDeuceyState? = with(state) {
        when {
            isOver -> null
            table[middle].isNotEmpty() || isConsecutive || bet == 0 -> cleared()
            table[left].isEmpty() -> next()
            table[right].isEmpty() -> if (isAceToCall && aceLow == null) null else dealingSecond()
            bet != null -> dealing(middle) { landed() }
            else -> null
        }
    }

    override fun pause(state: AceyDeuceyState) = when {
        state.table[middle].isNotEmpty() || state.isConsecutive || state.isSplit -> 2.seconds
        // The second card, with nothing said that is yet to be read
        state.values.size == 1 && state.said == null -> 400.milliseconds
        else -> 1.seconds
    }

    override fun outcome(state: AceyDeuceyState): Outcome? = if (state.isOver) placedByHighest(state.chips.size, score = state.chips::getValue) else null

    override val stats: Stats<AceyDeuceyState> = Stats(
        most("Biggest win") { seat -> if (lands) added { it.worth(seat) }.takeIf { it > 0 } else null },
        count("Posts hit") { seat -> lands && after.turn == seat && after.landing == Landing.POST },
        most("Biggest pot faced") { seat -> before.pot.takeIf { this.seat == seat && after.bet != null } },
        rounds = Rounds("round", label = "Chips after each round", points = { state -> state.chips.mapKeys { setOf(it.key) } }) { after.round > before.round },
    )

    private val Change<AceyDeuceyState>.lands get() = starts { it.table[middle].isNotEmpty() }

    internal enum class Landing { BETWEEN, OUTSIDE, POST }

    private val AceyDeuceyState.turn get() = toPlay.firstOrNull()

    private fun AceyDeuceyState.worth(seat: Seat) = chips.getValue(seat) + if (seat == turn) bet ?: 0 else 0

    /** The most that [seat] could bet were the pot no limit: what it could pay on the post, with any bet it has down. */
    private fun AceyDeuceyState.couldPay(seat: Seat) = worth(seat) / if (rules[postPaysDouble]) 2 else 1

    private fun AceyDeuceyState.canBet(seat: Seat) = couldPay(seat) > 0

    private fun AceyDeuceyState.back(seat: Seat) = copy(cashedOut = cashedOut - seat, chips = chips + (seat to chips.getValue(seat) - ANTE), pot = pot + ANTE)

    private val AceyDeuceyState.here get() = chips.keys - cashedOut

    /** Those who play on, of whom there have to be two. */
    private val AceyDeuceyState.playing get() = here.filter { canBet(it) }

    /** Of the cards turned up, with a first ace called low as 1. */
    private val AceyDeuceyState.values get() = listOf(left, right).mapNotNull { pile -> table[pile].singleOrNull()?.let { if (pile == left && aceLow == true) 1 else it.rank.aceHigh } }

    /** How far apart the two cards turned up are, once both are. */
    private val AceyDeuceyState.spread get() = values.takeIf { it.size == 2 }?.let { (one, other) -> abs(one - other) }

    internal val AceyDeuceyState.isAceToCall get() = table[left].single().rank == Rank.ACE

    internal val AceyDeuceyState.isConsecutive get() = spread == 1

    private val AceyDeuceyState.isPair get() = spread == 0

    internal val AceyDeuceyState.landing: Landing
        get() {
            val third = table[middle].single()
            val (lowest, highest) = values.sorted()
            val between = when (callsHigher) {
                null -> third.rank.aceHigh in lowest + 1 until highest
                true -> third.rank.aceHigh > highest
                false -> third.rank.aceHigh < lowest
            }

            return when {
                listOf(left, right).any { table[it].single().rank == third.rank } -> Landing.POST
                between -> Landing.BETWEEN
                else -> Landing.OUTSIDE
            }
        }

    /** With the turn passed to the next seat that plays on, and if this round is over to the next round, unless too few do for another. */
    private tailrec fun AceyDeuceyState.upNext(): AceyDeuceyState {
        val waiting = toPlay.dropWhile { it !in playing }
        if (waiting.isNotEmpty() || playing.size < 2) return copy(toPlay = waiting)

        val next = here.inTurnAfter(dealer).first()

        return copy(round = round + 1, dealer = next, toPlay = chips.keys.inTurnAfter(next)).upNext()
    }

    private fun AceyDeuceyState.shuffled() = table.moveAll(discards, deck).shuffled(deck, seed).let { (table, seed) -> copy(table = table, seed = seed) }

    /** Once the cards are cleared away: the end, an ante where the pot is empty, or the next player's cards. */
    private fun AceyDeuceyState.next(): AceyDeuceyState {
        if (isSplit) return copy(isOver = true)

        val next = upNext()

        return when {
            next.playing.size < 2 -> next.split()
            pot == 0 -> next.anted()
            else -> next.copy(said = null).dealing(left)
        }
    }

    /** Turns the top card of the deck onto [pile], or where the deck has run out, shuffles the discards into it first, as a step of its own. */
    private fun AceyDeuceyState.dealing(pile: PileId, then: AceyDeuceyState.() -> AceyDeuceyState = { this }): AceyDeuceyState =
        if (table[deck].isEmpty()) shuffled().copy(said = Notice("The discards are shuffled into the deck")) else copy(table = table.moveTop(deck, 1, pile)).then()

    private fun AceyDeuceyState.dealingSecond() = dealing(right) { if (isConsecutive) copy(said = Notice("has two cards in a row, so no bet", turn)) else this }

    private fun AceyDeuceyState.anted(): AceyDeuceyState {
        val paying = here.filter { chips.getValue(it) >= ANTE }
        val who = if (paying.size == here.size) "Everyone" else "Everyone with chips"

        return copy(chips = chips.mapValues { (seat, has) -> if (seat in paying) has - ANTE else has }, pot = paying.size * ANTE, said = Notice("$who antes $ANTE"))
    }

    private fun AceyDeuceyState.landed(): AceyDeuceyState {
        val seat = toPlay.first()
        val amount = checkNotNull(bet)
        val has = chips.getValue(seat)
        val post = if (rules[postPaysDouble]) amount else 0

        return when (landing) {
            Landing.BETWEEN -> copy(chips = chips + (seat to has + 2 * amount), pot = pot - amount, said = Notice("wins $amount", seat))
            Landing.OUTSIDE -> copy(pot = pot + amount, said = Notice("loses $amount", seat))
            Landing.POST -> copy(chips = chips + (seat to has - post), pot = pot + amount + post, said = Notice("hits the post and loses ${amount + post}", seat))
        }.copy(bet = null)
    }

    /** The round passes here, if it is over, so that what each seat has after it is told before the next ante. */
    private fun AceyDeuceyState.cleared() =
        copy(table = listOf(left, middle, right).fold(table) { lying, id -> lying.moveAll(id, discards) }, toPlay = toPlay.drop(1), bet = null, aceLow = null, callsHigher = null).upNext()

    /**
     * The end, once the pot is split as a step of its own, for everyone to see it before the winner is named. Those who left share in it too, or whoever
     * was first to stop would lose by it. Any odd chips stay in the pot, as whoever got them would be ahead by where they sit.
     */
    private fun AceyDeuceyState.split(): AceyDeuceyState {
        val share = pot / chips.size
        val odd = pot % chips.size
        if (share == 0) return copy(toPlay = emptyList(), isOver = true)

        val stays = if (odd > 0) ", $odd left in it" else ""

        return copy(chips = chips.mapValues { it.value + share }, pot = odd, toPlay = emptyList(), isSplit = true, said = Notice("The pot is split: $share each$stays"))
    }
}
