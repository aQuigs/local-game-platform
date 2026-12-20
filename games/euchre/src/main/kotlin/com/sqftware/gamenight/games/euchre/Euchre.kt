package com.sqftware.gamenight.games.euchre

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.CardOrder
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Tricks
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.cards.tricksTaken
import com.sqftware.gamenight.cards.twoJokers
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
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
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.partners
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.teamsAcross
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import kotlin.random.Random

/** Who named the trump suit, and whether they play without their partner, once they have said. */
data class Maker(val seat: Seat, val alone: Boolean? = null)

data class EuchreState(
    val tricks: Tricks,
    val rules: Rules,
    /** Feeds the next deal. */
    val seed: Long,
    val dealer: Seat,
    /** How many seats have passed on naming trump this hand: each may once on the card turned up, and once on the other suits. */
    val passes: Int,
    val trump: Suit?,
    val maker: Maker?,
    val scores: Scores,
    /** What the last seat to speak said, until a card is played. */
    val said: Notice?,
    /** Whether a player has called off the tricks left to play, which could not have changed the score. */
    val calledOff: Boolean = false,
)

/** Euchre: partners name a trump suit, whose jacks are the highest cards, and then must take three of the five tricks. */
object Euchre : CardGame<EuchreState> {
    val stickTheDealer = RuleOption.Switch("euchre.stickTheDealer", "Stick the dealer", default = true)
    val aloneOption = RuleOption.Switch("euchre.alone", "Playing alone", default = true)
    val jokerOption = RuleOption.Switch("euchre.joker", "A joker is the highest trump", default = false)
    val sureWinners = RuleOption.Switch("euchre.sureWinners", "Lead several sure winners at once", default = true)
    val targetOption = RuleOption.Pick("euchre.target", "Points that win the game", choices = listOf(5, 7, 10), default = 10)

    override val name = "Euchre"
    override val players = 4..4
    override val options = listOf(stickTheDealer, aloneOption, sureWinners, jokerOption, targetOption)
    override val inPlay = MidGame(25, deal = 2)
    override val hasHands = true
    override val isSortedBySuit = true

    override fun teams(players: Int, rules: Rules) = teamsAcross(2, each = 2)

    override fun teams(state: EuchreState) = partners

    private const val HAND = 5

    private val everyone = seats(4)
    private val joker = twoJokers.single { it.suit == Suit.SPADES }

    /** The cards a seat has led along with the one in the trick, each to lead a trick of its own. */
    internal fun ahead(seat: Seat) = PileId("ahead", seat)

    /** The nines and higher of every suit. */
    internal fun packFor(rules: Rules): List<Card> = standardDeck().filter { it.rank >= Rank.NINE } + listOfNotNull(joker.takeIf { rules[jokerOption] })

    override fun howToPlay(rules: Rules) = paragraphs(
        "Two against two, with partners across from each other. The first side to ${rules[targetOption]} points wins.",
        "It's played with the 9s up to the aces${if (rules[jokerOption]) " and a joker" else ""}. Everyone gets five cards, and one more is turned up.",
        "First, pick the trump suit. In turn, order up the turned-up card to make its suit trump, or pass. If it's ordered up, the dealer takes it and " +
            "discards a card. If everyone passes, go around again: name one of the other suits or pass. " +
            if (rules[stickTheDealer]) "If it comes back to the dealer, they have to name one." else "If everyone passes again, the next dealer deals a new hand.",
        (if (rules[jokerOption]) "The joker is the highest trump. If it's the card turned up, its suit is spades. Next is the jack of trump, and then" else "The jack of trump is the highest card. Next is") +
            " the other jack of the same color, which counts as a trump. Then ace, king, queen, 10, 9.",
        "Each trick, everyone plays one card. Play the suit that was led if you have it, or any card if you don't. " +
            "The highest trump wins the trick, or if there is none, the highest card of the suit led. The winner leads the next trick.",
        "If it's your lead and no card you haven't seen can beat two or more of yours, you can play those all at once.".takeIf { rules[sureWinners] },
        "The side that named trump needs three tricks to score 1 point, or all five to score 2. If they fall short, the other side scores 2." +
            if (rules[aloneOption]) " Whoever named trump can play alone, without their partner, and then all five tricks score 4." else "",
        "Once the tricks left can't change the score, anyone can end the hand.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): EuchreState =
        deal(List(players) { emptyList() }, kitty = packFor(rules), turnedUp = emptyList(), rules, seed).dealtBy(Seat(0))

    /** A hand with cards as given and the first seat to speak, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, kitty: List<Card>, turnedUp: List<Card>, rules: Rules = Rules.DEFAULT, seed: Long = 0): EuchreState {
        val ahead = everyone.associate { ahead(it) to Pile(emptyList(), Faces.UP, "Next", PileLayout.ROW, PilePlace.InMiddle) }
        val tricks = Tricks(Tricks.table(hands, kitty, "Kitty", ahead + Tricks.turnedUpPile(turnedUp)), everyone, leader = Seat(0))

        return EuchreState(tricks, rules, seed, dealer = Seat(3), passes = 0, trump = null, maker = null, scores = partners.associateWith { 0 }, said = null)
    }

    override fun table(state: EuchreState) = state.tricks.table

    override fun notice(state: EuchreState, seat: Seat): Notice? = outcome(state)?.lastWord() ?: when {
        state.handOver -> state.handWord()
        state.passedOut -> Notice("Everyone passes")
        state.discarding && seat == state.dealer -> Notice("Pick a card to discard")
        else -> state.said ?: state.tricks.winner?.let { Notice("wins the trick", it) }
    }

    override fun facts(state: EuchreState, seat: Seat) = buildList {
        add(Fact("Dealer", seats = setOf(state.dealer)))
        state.trump?.let { add(Fact("Trump", it.word)) }
        state.maker?.let { add(Fact("Maker", if (it.alone == true) "Alone" else "", setOf(it.seat))) }
        if (state.maker != null) {
            partners.mapTo(this) { Fact("Tricks", "${state.tricks.taken(it)}", it) }
        }
    }

    override fun scoreCards(state: EuchreState) = state.scores

    override fun choices(state: EuchreState, seat: Seat): List<Choice<EuchreState>> = when {
        state.handOver || state.passedOut -> listOf(nextHand.together { state.dealtBy(everyone.inTurnAfter(state.dealer).first()) })
        state.maker == null -> if (seat == state.bidder) state.bids() else emptyList()
        state.maker.alone == null -> if (seat == state.maker.seat) state.waysToPlay() else emptyList()
        state.discarding -> if (seat == state.dealer) state.discards() else emptyList()
        // A card picked on its own goes by the last play that has it, which just plays it
        else -> state.leadsAtOnce(seat) + state.tricks.choices(seat, order(state.trump)) { state.after(it) } + state.quickEnds()
    }

    // The dealer's discard goes face down, and of cards played together all but the first wait for their tricks
    override fun showsAtOnce(move: Move, view: TableView) = !(move is Move.Play && (move.positions.size > 1 || move.to == Tricks.undealt))

    override fun premoves(state: EuchreState, seat: Seat): List<Premove> =
        if (state.maker?.alone == null || state.discarding || state.handOver) emptyList() else state.tricks.premoves(seat, order(state.trump))

    /** Anyone may call off a hand that is settled, but it is still one seat's turn. */
    override fun waitingOn(state: EuchreState, able: Set<Seat>): Set<Seat> = if (state.settled) able intersect setOfNotNull(state.tricks.turn) else able

    /** A trick won by a seat with another card to lead is collected for it. */
    override fun onward(state: EuchreState): EuchreState? = state.tricks.winner?.takeIf { !state.handOver && state.tricks.table[ahead(it)].isNotEmpty() }?.let {
        state.after(state.tricks.collected().played(Move.Play(ahead(it), listOf(0), Tricks.played(it)), order(state.trump)))
    }

    override fun outcome(state: EuchreState): Outcome? = if (state.scores.values.any { it >= state.rules[targetOption] }) state.scores.outcome() else null

    override val stats: Stats<EuchreState> = Stats(
        tricksTaken { it.tricks },
        count("Trumps named") { seat -> isHandOver && after.maker?.seat == seat },
        count("Times euchred") { seat -> isHandOver && after.maker?.seat == seat && after.result(after.tricks.taken(after.makers)).first == after.defenders },
        count("Played alone") { seat -> isHandOver && after.maker == Maker(seat, alone = true) },
        rounds = Rounds("hand", points = EuchreState::scores) { isHandOver },
    )

    private val Change<EuchreState>.isHandOver get() = starts { it.handOver }

    /** The joker, if there is one, is the highest trump. The jack of trump is next, and then the other jack of its color, which is a trump too. */
    internal fun order(trump: Suit?): CardOrder {
        val right = trump?.let { Card(Rank.JACK, it) }
        val left = trump?.let { Card(Rank.JACK, it.sameColor) }

        return CardOrder(
            trump,
            suit = { if (trump != null && (it == left || it == joker)) trump else it.suit },
            height = {
                when (it) {
                    joker -> Rank.inSuit.size + 2
                    right -> Rank.inSuit.size + 1
                    left -> Rank.inSuit.size
                    else -> it.rank.ordinal
                }
            },
        )
    }

    /** The other suit of the same color. */
    private val Suit.sameColor get() = Suit.entries.first { it != this && it.isRed == isRed }

    private val EuchreState.passedOut get() = passes == 2 * everyone.size

    private val EuchreState.discarding get() = tricks.table[Tricks.hand(dealer)].size > HAND

    /** The seat to name trump or pass, until one has named it. */
    private val EuchreState.bidder get() = Seat((dealer.index + 1 + passes) % everyone.size)

    private val EuchreState.turnedUp: Card? get() = tricks.table[Tricks.turnedUp].singleOrNull()

    private fun EuchreState.bids(): List<Choice<EuchreState>> {
        val seat = bidder
        val pass = Move.Say("Pass").then { passed(seat) }

        turnedUp?.let { card ->
            return listOf(Move.Say("Order up").then { made(seat, card.suit, "orders it up") }, pass)
        }

        val suits = (Suit.entries - tricks.table[Tricks.undealt].last().suit).map { suit -> Move.Say(suit.word).then { made(seat, suit, "names ${suit.word.lowercase()}") } }

        return if (rules[stickTheDealer] && seat == dealer) suits else suits + pass
    }

    private fun EuchreState.waysToPlay() = listOf(Move.Say("With partner").then { started(isAlone = false) }, Move.Say("Alone").then { started(isAlone = true) })

    private fun EuchreState.discards() = tricks.table[Tricks.hand(dealer)].indices.map { at -> Move.Play(Tricks.hand(dealer), listOf(at), Tricks.undealt, word = "Discard").then { discarded(at) } }

    private fun EuchreState.quickEnds() = listOf(Move.Say("Quick end").then { copy(calledOff = true).scored() }).filter { settled }

    private fun EuchreState.dealtBy(dealer: Seat): EuchreState {
        val random = Random(seed)
        val dealt = Tricks.dealt(tricks.table, everyone, HAND, leader = everyone.inTurnAfter(dealer).first(), random)
        val turned = dealt.copy(table = dealt.table.moveTop(Tricks.undealt, 1, Tricks.turnedUp))

        return copy(tricks = turned, seed = random.nextLong(), dealer = dealer, passes = 0, trump = null, maker = null, said = null, calledOff = false)
    }

    /** The last seat to pass on the card turned up turns it down, onto the kitty, where its suit is the one nobody may name. */
    private fun EuchreState.passed(seat: Seat): EuchreState {
        val table = if (passes + 1 == everyone.size) tricks.table.moveAll(Tricks.turnedUp, Tricks.undealt) else tricks.table

        return copy(tricks = tricks.copy(table = table), passes = passes + 1, said = Notice("passes", seat))
    }

    private fun EuchreState.made(seat: Seat, trump: Suit, words: String): EuchreState {
        val made = copy(trump = trump, maker = Maker(seat), said = Notice(words, seat))

        return if (rules[aloneOption]) made else made.started(isAlone = false)
    }

    /** The maker has said how they play, so the dealer takes a card that was ordered up, unless it is the partner left out. */
    private fun EuchreState.started(isAlone: Boolean): EuchreState {
        val maker = checkNotNull(maker).seat
        val playing = if (isAlone) everyone - Seat((maker.index + 2) % everyone.size) else everyone
        val table = if (dealer in playing) tricks.table.moveAll(Tricks.turnedUp, Tricks.hand(dealer)) else tricks.table

        return copy(
            tricks = Tricks(table, playing, leader = playing.inTurnAfter(dealer).first()),
            maker = Maker(maker, isAlone),
            said = if (isAlone) Notice("plays alone", maker) else said,
        )
    }

    private fun EuchreState.discarded(position: Int) = copy(tricks = tricks.copy(table = tricks.table.move(Tricks.hand(dealer), listOf(position), Tricks.undealt)))

    /** Any few of the cards that no card [seat] has yet to see can beat. */
    private fun EuchreState.leadsAtOnce(seat: Seat): List<Choice<EuchreState>> {
        if (!rules[sureWinners] || seat != tricks.turn || tricks.winner != null || tricks.led != null) {
            return emptyList()
        }

        val held = tricks.table[Tricks.hand(seat)]
        val unseen = unseenBy(seat)
        val sure = held.indices.filter { at -> unseen.none { order(trump).beats(it, held[at]) } }

        val play = Move.Play(Tricks.hand(seat), sure, Tricks.played(seat), most = sure.size, word = "Play together").then { playedAtOnce(seat, it) }

        return if (sure.size > 1) listOf(play) else emptyList()
    }

    /** The others' hands and the kitty, but for a card on top of it that was turned down, or that [seat] discarded as the dealer. */
    private fun EuchreState.unseenBy(seat: Seat): List<Card> {
        val kitty = tricks.table[Tricks.undealt]
        val sawTop = passes >= everyone.size || seat == dealer

        return (everyone - seat).flatMap { tricks.table[Tricks.hand(it)] } + if (sawTop) kitty.dropLast(1) else kitty
    }

    /** The first of the cards goes to the trick. Any others win theirs whatever the order, and wait for it. */
    private fun EuchreState.playedAtOnce(seat: Seat, move: Move.Play): EuchreState {
        val table = tricks.table.move(move.from, move.positions.drop(1), ahead(seat))

        return after(tricks.copy(table = table).played(move.copy(positions = move.positions.take(1)), order(trump)))
    }

    private fun EuchreState.after(tricks: Tricks) = copy(tricks = tricks, said = null).run { if (tricks.over) scored() else this }

    private val EuchreState.handOver get() = tricks.over || calledOff

    /** Whether the hand scores the same however the tricks left are played, or wins the game either way. */
    private val EuchreState.settled: Boolean get() {
        if (maker == null || handOver) {
            return false
        }

        fun scores(taken: Int) = scoresAfter(taken).mapValues { (_, score) -> minOf(score, rules[targetOption]) }

        return scores(tricks.taken(makers)) == scores(HAND - tricks.taken(defenders))
    }

    private fun EuchreState.scored() = copy(scores = scoresAfter(tricks.taken(makers)))

    private fun EuchreState.scoresAfter(taken: Int): Scores = result(taken).let { (side, points) -> scores.adding { if (it == side) points else 0 } }

    private val EuchreState.makers get() = partners.first { checkNotNull(maker).seat in it }

    private val EuchreState.defenders get() = partners.first { it != makers }

    /** The side that takes the hand's points, and how many, once the makers have [taken] so many tricks. */
    private fun EuchreState.result(taken: Int): Pair<Set<Seat>, Int> = when {
        taken <= HAND / 2 -> defenders to 2
        taken < HAND -> makers to 1
        else -> makers to if (maker?.alone == true) 4 else 2
    }

    private fun EuchreState.handWord(): Notice {
        val (side, worth) = result(tricks.taken(makers))
        val points = if (worth == 1) "1 point" else "$worth points"

        return Notice(if (side == makers) "and partner score $points" else "and partner euchre them for $points", side.first())
    }
}
