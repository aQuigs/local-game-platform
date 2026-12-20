package com.sqftware.gamenight.games.rummy

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Melds
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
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
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.drawsFrom
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.handsWon
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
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

data class RummyState(
    val table: Table,
    val rules: Rules,
    /** Feeds the next deal. */
    val seed: Long,
    val handsDealt: Int,
    /** Null once the hand is over. */
    val turn: Seat?,
    /** Whether the seat in turn has drawn its card yet. */
    val drawn: Boolean,
    /** The card it drew, if that was from the discard pile and it still holds it. */
    val taken: Card?,
    /** The seats that have laid cards this hand. */
    val melded: Set<Seat>,
    /** Whether the seat in turn had laid none when its turn began. */
    val isFresh: Boolean,
    /** Whether the discards have been turned over to be the deck. */
    val restocked: Boolean,
    /** What the last move was, or how the hand ended. */
    val notice: Notice?,
    val scores: Scores,
)

/** Rummy: be rid of every card, by laying sets and runs on the table and adding to those that lie there. */
object Rummy : CardGame<RummyState> {
    val acesHighOption = RuleOption.Switch("rummy.acesHigh", "Aces high or low", default = false)
    val jokersOption = RuleOption.Switch("rummy.jokers", "Jokers are wild", default = false)
    val twoPacksOption = RuleOption.Switch("rummy.twoPacks", "Two packs", default = false)
    val meldFirst = RuleOption.Switch("rummy.meldFirst", "Lay a meld before adding to others", default = false)
    val discardLast = RuleOption.Switch("rummy.discardLast", "Go out on a discard", default = false)
    val doubleOption = RuleOption.Switch("rummy.double", "Going out in one turn scores double", default = false)
    val targetOption = RuleOption.Pick("rummy.target", "Points that win the game", choices = listOf(50, 100, 200), default = 100)

    override val name = "Rummy"
    override val wire = 60
    override val players = 2..5
    override val options = listOf(acesHighOption, jokersOption, twoPacksOption, meldFirst, discardLast, doubleOption, targetOption, showMoves)
    override val inPlay = MidGame(50)
    override val hasHands = true

    private const val JOKER_POINTS = 15
    private const val HIGH_ACE_POINTS = 15

    override fun howToPlay(rules: Rules) = paragraphs(
        "Be the first to reach ${rules[targetOption]} points. Get rid of your whole hand, and you score for every card the others still hold: " +
            "10 for a king, queen or jack, ${if (rules[acesHighOption]) HIGH_ACE_POINTS else 1} for an ace, and its number for any other." +
            if (rules[doubleOption]) " Lay your whole hand in one turn, with nothing laid before it, and you score double." else "",
        "You get rid of cards by laying melds on the table. A meld is a set, three or four cards of one rank, or a run, three or more in a row of one suit, " +
            "like the 5, 6 and 7 of hearts. " +
            if (rules[acesHighOption]) "Aces are low or high: A-2-3 is a run and so is Q-K-A, but K-A-2 isn't." else "Aces are low: A-2-3 is a run, but Q-K-A isn't.",
        "Jokers are wild: one stands for any card in a meld, as long as two of the cards there are real. At the end of a run it goes on the high end if it can. A joker left in a hand counts $JOKER_POINTS."
            .takeIf { rules[jokersOption] },
        "There are two of every card, but a set can't have the same card twice.".takeIf { rules[twoPacksOption] },
        "Start your turn by drawing from the deck or taking the top discard. Then lay any melds you have, and add cards one at a time to any meld on the table, yours or not." +
            if (rules[meldFirst]) " You can't add to any until you've laid one of your own this hand." else "",
        "End your turn by discarding a card, though not the one you just took from the discards if you have another. " +
            if (rules[discardLast]) "You need a card left to discard, even to go out." else "If a meld uses up your last card, there's no need to discard.",
        "If the deck runs out, the discards are turned over to make a new one. If that runs out too, nobody scores for the hand.",
    )

    val deck = PileId("deck")
    val discard = PileId("discard")

    /** As many as there can ever be. A hand never grows, so at most five seats lay two melds each: only the ten cards two players get are enough for three. */
    val melds = (1..10).map { PileId("meld$it") }

    private const val LAY = "Lay meld"
    private const val KEEP_ONE = "Keep a card to discard"

    fun hand(seat: Seat) = PileId("hand", seat)

    override fun start(players: Int, rules: Rules, seed: Long): RummyState =
        deal(List(players) { emptyList() }, deck = pack(decks = if (rules[twoPacksOption]) 2 else 1, jokers = rules[jokersOption]), rules = rules, seed = seed).dealtAgain()

    /** A hand from cards as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun deal(
        hands: List<List<Card>>,
        deck: List<Card> = emptyList(),
        discard: List<Card> = emptyList(),
        laid: List<List<Card>> = emptyList(),
        rules: Rules = Rules.DEFAULT,
        seed: Long = 0,
    ): RummyState {
        val everyone = seats(hands.size)
        val piles = buildMap {
            everyone.forEach { put(hand(it), Pile(hands[it.index], Faces.OWNER, "Hand", PileLayout.SPREAD)) }
            put(Rummy.deck, Pile(deck, Faces.DOWN, "Deck"))
            put(Rummy.discard, Pile(discard, Faces.UP, "Discard"))
            melds.forEachIndexed { index, id -> put(id, Pile(laid.getOrElse(index) { emptyList() }, Faces.UP, "Meld ${index + 1}", PileLayout.ROW)) }
        }

        return RummyState(
            Table(piles),
            rules,
            seed,
            handsDealt = 0,
            turn = everyone.first(),
            drawn = false,
            taken = null,
            melded = emptySet(),
            isFresh = true,
            restocked = false,
            notice = null,
            scores = everyone.associate { setOf(it) to 0 },
        )
    }

    override fun table(state: RummyState) = state.table

    override fun notice(state: RummyState, seat: Seat) = outcome(state)?.lastWord() ?: state.notice

    override fun hasLowAces(state: RummyState) = !state.rules[acesHighOption]

    override fun facts(state: RummyState, seat: Seat) = state.scores.facts()

    /** Of the places for a meld that are empty, only the next is shown. */
    override fun view(state: RummyState, seat: Seat): TableView {
        val spare = melds.filter { state.table[it].isEmpty() }.drop(1)
        val whole = super.view(state, seat)

        return whole.copy(piles = whole.piles.filter { it.id !in spare })
    }

    override fun choices(state: RummyState, seat: Seat): List<Choice<RummyState>> = when {
        state.turn == null -> listOf(nextHand.together { state.dealtAgain() })
        seat != state.turn -> emptyList()
        !state.drawn -> listOf(deck, discard).map { from -> Move.Flip(from, hand(seat)).then { state.drawing(seat, from) } }
        else -> state.newMelds(seat) + state.layOffs(seat) + state.discards(seat)
    }

    override fun tries(state: RummyState, seat: Seat): List<Try> {
        if (seat != state.turn || !state.drawn) return emptyList()

        val held = state.table[hand(seat)]
        val (laid, places) = melds.partition { state.table[it].isNotEmpty() }
        val mayAdd = !state.rules[meldFirst] || seat in state.melded

        val adds = laid.map { meld ->
            tryAny(hand(seat), held.size, meld) { (at) ->
                when {
                    !mayAdd -> "Lay a meld of your own first"
                    state.kinds.goesOn(state.table[meld], held[at]) -> KEEP_ONE
                    else -> "That can't be added there"
                }
            }
        }

        return adds +
            tryAny(hand(seat), held.size, places.first(), most = held.size, word = LAY) { if (state.kinds.makes(held, it)) KEEP_ONE else "That isn't a meld" } +
            tryAny(hand(seat), held.size, discard) { "You just took that card" }
    }

    override fun outcome(state: RummyState): Outcome? = if (state.scores.values.any { it >= state.rules[targetOption] }) state.scores.outcome() else null

    override val stats: Stats<RummyState> = Stats(
        handsWon(RummyState::scores),
        count("Melds laid") { seat -> (moveOf(seat) as? Move.Play)?.word == LAY },
        count("Cards added on") { seat -> (moveOf(seat) as? Move.Play)?.run { to in melds && word != LAY } },
        drawsFrom(discard, "Discards taken"),
        mostScored("Best hand", scores = RummyState::scores),
        most("Most left holding") { seat -> if (isHandOver) after.table[hand(seat)].sumOf { after.points(it) } else null },
        rounds = Rounds("hand", points = RummyState::scores) { isHandOver },
    )

    private val Change<RummyState>.isHandOver get() = starts { it.turn == null }

    private val RummyState.everyone get() = seats(scores.size)

    private fun RummyState.dealtAgain(): RummyState {
        val each = when (scores.size) {
            2 -> 10
            3, 4 -> 7
            else -> 6
        }
        val random = Random(seed)
        val dealt = withHands(Faces.OWNER, PileLayout.SPREAD).gathered(deck).shuffle(deck, random).dealt(deck, everyone.map(::hand), each).moveTop(deck, 1, discard)

        // Another seat starts each hand
        return copy(table = dealt, seed = random.nextLong(), handsDealt = handsDealt + 1, melded = emptySet(), restocked = false, notice = null).turnTo(everyone[handsDealt % scores.size])
    }

    private val RummyState.kinds get() = Melds(rules[acesHighOption])

    private fun RummyState.newMelds(seat: Seat): List<Choice<RummyState>> {
        val place = melds.first { table[it].isEmpty() }

        // Whoever is to find them may well lay a joker more than it takes
        return kinds.among(table[hand(seat)], withSpare = !rules[showMoves]).filter { mayLay(seat, it.size) }.map { cards -> Move.Play(hand(seat), cards, place, word = LAY).then { laying(seat, cards, place) } }
    }

    /** Whether [seat] may be rid of so many cards without a discard. */
    private fun RummyState.mayLay(seat: Seat, count: Int) = !rules[discardLast] || count < table[hand(seat)].size

    private fun RummyState.layOffs(seat: Seat): List<Choice<RummyState>> {
        if (!mayLay(seat, 1) || rules[meldFirst] && seat !in melded) {
            return emptyList()
        }

        return table[hand(seat)].flatMapIndexed { position, card ->
            melds.filter { kinds.goesOn(table[it], card) }.map { meld -> Move.Play(hand(seat), listOf(position), meld).then { adding(seat, position, meld) } }
        }
    }

    /** The card it took is not put straight back, unless it is all a seat has left: it would be stuck with it. */
    private fun RummyState.discards(seat: Seat): List<Choice<RummyState>> {
        val held = table[hand(seat)]

        return held.indices.filter { held[it] != taken }.ifEmpty { held.indices.toList() }.map { at -> Move.Play(hand(seat), listOf(at), discard).then { discarding(seat, at) } }
    }

    private fun RummyState.drawing(seat: Seat, from: PileId): RummyState {
        val card = table[from].last().takeIf { from == discard }

        return copy(table = table.moveTop(from, 1, hand(seat)), drawn = true, taken = card, notice = Notice(card?.let { "takes the $it" } ?: "draws a card", seat))
    }

    private fun RummyState.laying(seat: Seat, positions: List<Int>, place: PileId): RummyState {
        val laid = kinds.laid(table, hand(seat), positions, place)

        return copy(melded = melded + seat).played(seat, positions, laid, "lays ${laid[place].joinToString()}")
    }

    private fun RummyState.adding(seat: Seat, position: Int, meld: PileId): RummyState {
        val card = table[hand(seat)][position]

        return copy(melded = melded + seat).played(seat, listOf(position), kinds.added(table, hand(seat), position, meld), "adds the $card to a meld")
    }

    private fun RummyState.discarding(seat: Seat, position: Int): RummyState {
        val laid = table.move(hand(seat), listOf(position), discard)
        val played = played(seat, listOf(position), laid, "discards the ${laid[discard].last()}")

        return if (played.turn == null) played else played.turnPassed(seat)
    }

    /** [seat] has played the cards at [positions] in its hand, which leaves the table as [laid]. */
    private fun RummyState.played(seat: Seat, positions: List<Int>, laid: Table, did: String): RummyState {
        // Once it is laid, another just like it is free to go
        val kept = taken.takeIf { positions.none { at -> table[hand(seat)][at] == it } }
        val played = copy(table = laid, taken = kept, notice = Notice(did, seat))

        return if (laid[hand(seat)].isEmpty()) played.wonBy(seat) else played
    }

    private fun RummyState.wonBy(seat: Seat): RummyState {
        val isDouble = rules[doubleOption] && isFresh
        val points = everyone.sumOf { other -> table[hand(other)].sumOf { points(it) } } * if (isDouble) 2 else 1

        return copy(table = withHands(Faces.UP, PileLayout.ROW), turn = null, notice = Notice("goes out${if (isDouble) " in one turn" else ""} and scores $points", seat), scores = scores.adding { if (seat in it) points else 0 })
    }

    private fun RummyState.withHands(faces: Faces, layout: PileLayout) = everyone.fold(table) { table, seat -> table.turned(hand(seat), faces, layout) }

    private fun RummyState.points(card: Card) = when {
        card.isJoker -> JOKER_POINTS
        card.rank == Rank.ACE && rules[acesHighOption] -> HIGH_ACE_POINTS
        else -> card.rank.aceLow.coerceAtMost(10)
    }

    private fun RummyState.turnPassed(seat: Seat): RummyState {
        val next = everyone.inTurnAfter(seat).first()

        return when {
            table[deck].isNotEmpty() -> turnTo(next)
            restocked -> copy(turn = null, notice = Notice("The deck ran out again: nobody scores"))
            else -> copy(table = table.moveUnder(discard, table[discard].indices.toList().dropLast(1), deck), restocked = true).turnTo(next)
        }
    }

    private fun RummyState.turnTo(seat: Seat) = copy(turn = seat, drawn = false, taken = null, isFresh = seat !in melded)
}
