package com.sqftware.gamenight.games.indianpoker

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Takings
import com.sqftware.gamenight.table.Tiebreaker
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random

data class IndianPokerState(
    val table: Table,
    val rules: Rules,
    /** Feeds each shuffle and moves on with every use, so a replay shuffles the same way. */
    val seed: Long,
    /** Which of the game's hands is on the table, or about to be. */
    val hand: Int,
    val dealer: Seat,
    val contenders: Contenders,
    /** What each seat has besides what it has put in the pot. */
    val chips: Map<Seat, Int>,
    /** What each seat has put in the pot this hand: at least an ante, for which it got its card. */
    val bets: Map<Seat, Int> = emptyMap(),
    /** The seats yet to bet or answer a bet, in turn. */
    val toBet: List<Seat> = emptyList(),
    val folded: Set<Seat> = emptySet(),
    /** Once the betting is over, what each seat that won has yet to take out of the pot. */
    val won: Map<Seat, Int> = emptyMap(),
    /** What was last done or won. */
    val said: Notice? = null,
)

/** Indian Poker: everyone holds a card to their forehead, where all but they can see it, and bets that it is the highest. */
object IndianPoker : CardGame<IndianPokerState> {
    private const val ENDLESS = 0
    private const val NO_LIMIT = Int.MAX_VALUE
    private const val ANTE = 1

    /** How many hands an endless game goes before its ante goes up, so that it does end. */
    private const val ANTE_RISES = 10

    private const val SMALLEST_RAISE = 1
    private const val USUAL_RAISE = 5
    private const val RED = 5

    val handsOption = RuleOption.Pick("indianpoker.hands", "Hands", choices = listOf(10, 20, ENDLESS), default = 10, words = mapOf(ENDLESS to "No limit"))
    val chipsOption = RuleOption.Pick("indianpoker.chips", "Chips to start with", choices = listOf(10, 20, 50), default = 20)
    val raiseOption = RuleOption.Pick("indianpoker.raise", "Biggest raise", choices = listOf(SMALLEST_RAISE, 2, USUAL_RAISE, NO_LIMIT), default = USUAL_RAISE, words = mapOf(NO_LIMIT to "No limit"))

    override val name = "Indian Poker"
    override val players = 2..8
    override val options = listOf(handsOption, chipsOption, raiseOption)
    override val category = GameCategory.GAMBLING
    override val hasHands = true
    // The first to tell of what each seat has in all
    override val wire = 99

    override fun howToPlay(rules: Rules) = listOf(
        "Everyone can see your card but you. Bet that it's the highest, or scare the others into folding. " +
            if (rules[handsOption] == ENDLESS) "Win every chip to win the game." else "Whoever has the most chips after ${rules[handsOption]} hands wins.",
        "Everyone starts with ${rules[chipsOption]} chips. Each hand, put $ANTE in the pot, then take a card and hold it to your forehead without looking." +
            if (rules[handsOption] == ENDLESS) " Every $ANTE_RISES hands, it goes up by 1." else "",
        "Then bet in turn, from the dealer's left. If nobody has bet, check to stay in for free, or bet. Once somebody has, call to match them, raise to bet more, or fold to drop out. " +
            "You can raise by ${raises(rules).joinToString(" or ")}${if (rules[raiseOption] == NO_LIMIT) " or go all in" else ""}.",
        "When everyone still in has put in the same, look at your card. The highest takes the pot, and aces are high. A tie splits it. If everyone else folds, you win whatever you have.",
        "If you run short, you can still call with all you have left. Then you can win only as much from each player as you put in yourself.",
    )

    private fun raises(rules: Rules) = setOf(SMALLEST_RAISE, minOf(rules[raiseOption], USUAL_RAISE))

    fun card(seat: Seat) = PileId("forehead", seat)

    /** The chips in front of a seat, and those in the middle. Neither ever holds a card. */
    fun stack(seat: Seat) = PileId("stack", seat)

    val pot = PileId("pot")
    val deck = PileId("deck")

    fun ante(seat: Seat, chips: Int = ANTE) = Move.Flip(deck, card(seat), "Ante $chips")

    val fold = Move.Say("Fold")
    val check = Move.Say("Check")
    val allIn = Move.Say("All in")

    fun take(chips: Int) = Move.Say("Take $chips", listOf(pot))

    /** For the dealer to say when everyone has seen enough of the last hand. */
    val shuffle = Move.Say("Shuffle", listOf(deck))

    override fun start(players: Int, rules: Rules, seed: Long): IndianPokerState {
        val piles = buildMap {
            for (seat in seats(players)) {
                put(card(seat), Pile(emptyList(), Faces.OTHERS, "Card", PileLayout.ROW))
                put(stack(seat), Pile(emptyList(), Faces.UP, label = ""))
            }
            put(deck, Pile(standardDeck(), Faces.DOWN, "Deck"))
            put(pot, Pile(emptyList(), Faces.UP, label = ""))
        }

        return IndianPokerState(Table(piles), rules, seed, hand = 1, dealer = Seat(players - 1), Contenders(players), seats(players).associateWith { rules[chipsOption] }).shuffled()
    }

    override fun table(state: IndianPokerState) = state.table

    override fun notice(state: IndianPokerState, seat: Seat): Notice? = outcome(state)?.lastWord() ?: state.said ?: Notice("Ante up").takeIf { state.isAnteing }

    override fun facts(state: IndianPokerState, seat: Seat): List<Fact> = buildList {
        val hands = state.rules[handsOption]
        val hand = if (state.isSpent) state.hand - 1 else state.hand

        add(Fact("Hand", if (hands == ENDLESS) "$hand" else "$hand of $hands"))
        add(Fact("Pot", "${state.inPot}"))
        for ((owner, chips) in state.chips) {
            val whose = setOf(owner)

            add(Fact("Chips", "$chips", whose))
            when {
                owner !in state.contenders.stillIn -> add(Fact("Out", seats = whose))
                owner in state.folded -> add(Fact("Folded", seats = whose))
                owner in state.bets && state.won.isEmpty() -> add(if (chips == 0) Fact("All in", seats = whose) else Fact("Bet", "${state.bets.getValue(owner)}", whose))
            }
        }
    }

    override fun stakes(state: IndianPokerState): Map<PileId, List<Int>> = (state.chips.mapKeys { stack(it.key) } + (pot to state.inPot)).mapValues { inReds(it.value) }

    /** In reds and some white ones for small bets, so that whoever has more chips has taller stacks of them. */
    private fun inReds(amount: Int): List<Int> {
        val reds = (amount / RED - 1).coerceAtLeast(0)

        return List(reds) { RED } + List(amount - reds * RED) { 1 }
    }

    override fun choices(state: IndianPokerState, seat: Seat): List<Choice<IndianPokerState>> = when (seat) {
        in state.won -> listOf(take(state.won.getValue(seat)).then { state.taken(seat) })
        state.dealer.takeIf { state.isSpent } -> listOf(shuffle.then { state.shuffled() })
        in state.toAnte -> listOf(ante(seat, state.ante(seat)).then { state.anted(seat) })
        state.toBet.firstOrNull() -> state.bids(seat)
        else -> emptyList()
    }

    /** Everyone sees the last bet before the cards. */
    override fun onward(state: IndianPokerState): IndianPokerState? = if (state.isBettingOver) state.settled() else null

    override fun outcome(state: IndianPokerState): Outcome? {
        val (stillIn, out) = state.contenders.run { stillIn to out }
        val over = stillIn.size == 1 || state.rules[handsOption] in ENDLESS + 1 until state.hand
        val lasted = Tiebreaker("lasted longer") { seat -> out.indexOfFirst { seat in it } }

        return if (over) placedByHighest(state.chips.size, lasted, score = state.chips::getValue) else null
    }

    /** A pot that has been won is nobody's until it is taken, for the win to be seen as its chips go over. */
    override fun takings(state: IndianPokerState): Takings {
        val bets = if (state.won.isEmpty()) state.bets else emptyMap()

        return Takings(seats(state.chips.size).map { state.chips.getValue(it) + (bets[it] ?: 0) }, startedWith = state.rules[chipsOption])
    }

    override val stats: Stats<IndianPokerState> = Stats(
        count("Pots won") { seat -> isSettled && seat in after.won },
        most("Biggest pot won") { seat -> if (isSettled) after.won[seat] else null },
        count("Times folded") { seat -> moveOf(seat) == fold },
        count("Folded the best") { seat -> isSettled && seat in after.folded && seat in after.best(after.bets.keys) },
        count("Times all in") { seat -> this.seat == seat && starts { it.chips.getValue(seat) == 0 } },
        rounds = Rounds("hand", label = "Chips after each hand", points = { state -> state.chips.mapKeys { setOf(it.key) } }) { after.hand > before.hand },
    )

    private val Change<IndianPokerState>.isSettled get() = starts { it.won.isNotEmpty() }

    private val IndianPokerState.ante get() = ANTE + if (rules[handsOption] == ENDLESS) (hand - 1) / ANTE_RISES else 0

    private fun IndianPokerState.ante(seat: Seat) = minOf(ante, chips.getValue(seat))

    private val IndianPokerState.isAnteing get() = bets.keys != contenders.stillIn

    /** Whether the cards of the last hand still lie where they were. */
    private val IndianPokerState.isSpent get() = bets.isEmpty() && chips.keys.any { table[card(it)].isNotEmpty() }

    private val IndianPokerState.toAnte get() = if (isSpent) emptySet() else contenders.stillIn - bets.keys

    /** Nobody is left to bet, or only one who has nothing to call and nobody who could answer a bet. */
    private val IndianPokerState.isBettingOver get() = !isAnteing && won.isEmpty() && (toBet.isEmpty() || toBet.all { bets.getValue(it) == highest } && funded.size <= 1)

    private val IndianPokerState.inPot get() = won.ifEmpty { bets }.values.sum()

    private val IndianPokerState.live get() = contenders.stillIn - folded

    private val IndianPokerState.funded get() = live.filter { chips.getValue(it) > 0 }

    private val IndianPokerState.highest get() = bets.values.max()

    private fun IndianPokerState.rank(seat: Seat) = table[card(seat)].single().rank

    private fun IndianPokerState.best(of: Collection<Seat>) = of.filter { seat -> rank(seat) == of.maxOf { rank(it) } }.inTurnAfter(dealer)

    private fun IndianPokerState.paying(seat: Seat, amount: Int) = copy(chips = chips + (seat to chips.getValue(seat) - amount), bets = bets + (seat to (bets[seat] ?: 0) + amount))

    private fun IndianPokerState.anted(seat: Seat): IndianPokerState {
        val held = paying(seat, ante(seat)).copy(table = table.moveTop(deck, 1, card(seat)))

        return if (held.isAnteing) held else held.copy(toBet = held.funded.inTurnAfter(dealer))
    }

    private fun IndianPokerState.shuffled(): IndianPokerState {
        val random = Random(seed)
        val gathered = table.gathered(deck).shuffle(deck, random)

        return copy(table = chips.keys.fold(gathered) { table, seat -> table.turned(card(seat), Faces.OTHERS) }, seed = random.nextLong(), said = null)
    }

    private fun IndianPokerState.bids(seat: Seat): List<Choice<IndianPokerState>> {
        val owed = highest - bets.getValue(seat)
        val left = chips.getValue(seat) - owed
        val rivals = funded - seat
        val verb = if (highest <= ante) "Bet" else "Raise"

        fun raising(move: Move.Say, by: Int, words: String) = move.then { answered(seat, owed + by, Notice(words, seat)).copy(toBet = rivals.inTurnAfter(seat)) }

        return buildList {
            if (owed > 0) add(fold.then { folding(seat) })
            when {
                owed == 0 -> add(check.then { answered(seat, 0, Notice("checks", seat, Sound.KNOCK)) })
                left > 0 -> add(Move.Say("Call $owed").then { answered(seat, owed, Notice("calls", seat)) })
                else -> add(allIn.then { answered(seat, owed + left, Notice("is all in", seat)) })
            }
            if (rivals.isNotEmpty()) {
                raises(rules).filter { it < left }.mapTo(this) { raising(Move.Say("$verb $it"), it, "${verb.lowercase()}s $it") }
                if (left in 1..rules[raiseOption]) add(raising(allIn, left, "goes all in"))
            }
        }
    }

    private fun IndianPokerState.answered(seat: Seat, amount: Int, said: Notice) = paying(seat, amount).copy(toBet = toBet.drop(1), said = said)

    /** Whoever folds sees at last what they had, and puts it down. */
    private fun IndianPokerState.folding(seat: Seat) =
        copy(table = table.turned(card(seat), Faces.OWNER), toBet = toBet.drop(1), folded = folded + seat, said = Notice("folds", seat))

    private fun IndianPokerState.settled(): IndianPokerState {
        // What nobody matched was never at stake
        val (second, first) = bets.values.sorted().takeLast(2)
        val matched = paying(bets.keys.first { bets[it] == first }, second - first)
        val won = matched.shares()

        val best = best(live)
        val winner = best.first()
        val said = when {
            live.size == 1 -> Notice("wins, as everyone else folded", winner)
            best.size > 1 -> Notice(if (won.keys == best.toSet() && won.values.max() - won.values.min() < 2) "It's a tie, so the pot is split" else "It's a tie")
            // Others share what is beyond the reach of one who was all in
            else -> Notice("wins ${if (won.size > 1) "${won.getValue(winner)} " else ""}with the ${table[card(winner)].single()}", winner)
        }

        return matched.copy(table = live.fold(table) { table, seat -> table.turned(card(seat), Faces.UP) }, toBet = emptyList(), won = won, said = said)
    }

    /** What each seat gets of the pot. What all the seats still in have put in goes to the best of them, what all but the poorest have to the best of those, and so on. */
    private fun IndianPokerState.shares(): Map<Seat, Int> = buildMap {
        val levels = live.map { bets.getValue(it) }.distinct().sorted()

        for ((below, level) in (listOf(0) + levels).zip(levels)) {
            val part = bets.values.sumOf { minOf(it, level) - minOf(it, below) }
            val best = best(live.filter { bets.getValue(it) >= level })

            // An odd chip goes to the first from the dealer's left
            best.forEachIndexed { index, seat -> put(seat, (get(seat) ?: 0) + part / best.size + if (index < part % best.size) 1 else 0) }
        }
    }

    private fun IndianPokerState.taken(seat: Seat): IndianPokerState {
        val paid = copy(chips = chips + (seat to chips.getValue(seat) + won.getValue(seat)), won = won - seat)

        return if (paid.won.isEmpty()) paid.handOver() else paid
    }

    private fun IndianPokerState.handOver(): IndianPokerState {
        val left = contenders.without(contenders.stillIn.filterTo(mutableSetOf()) { chips.getValue(it) == 0 })

        return copy(hand = hand + 1, dealer = left.stillIn.inTurnAfter(dealer).first(), contenders = left, bets = emptyMap(), folded = emptySet())
    }
}
