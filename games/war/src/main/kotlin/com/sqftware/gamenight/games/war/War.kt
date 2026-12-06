package com.sqftware.gamenight.games.war

import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.seats
import kotlin.random.Random

/** How a battle ended. */
sealed interface Ended {
    data class WonBy(val seat: Seat) : Ended

    /** A war whose every seat ran out of cards: nobody takes what is on the table, and it leaves the game. */
    data object Abandoned : Ended
}

/** How many rounds a game lasts: with no [limit], as many as it takes one seat to win every card. Written as the setup page shows it. */
data class Rounds(val limit: Int?) {
    override fun toString() = limit?.toString() ?: "All"
}

data class WarState(
    val table: Table,
    val players: Int,
    /** How many cards each seat lays face down when a battle ties. */
    val stake: Int,
    /** Rounds still to play, or null for as many as it takes. A round is one battle, with every war it comes to. */
    val roundsLeft: Int?,
    /** Feeds each shuffle of a seat's winnings and moves on with every use, so a replay shuffles the same way. */
    val seed: Long,
    /** The seats still to turn a card in the battle on the table. */
    val toFlip: Set<Seat>,
    /** The seats in the battle on the table: everyone still in the game, or after a tie only the seats fighting the war. */
    val fighting: Set<Seat>,
    /** How the battle on the table ended, once it has. Its cards lie there for all to see until the next card is turned. */
    val ended: Ended?,
    /** The seats that ran out of cards, first out first; seats that went out in the same battle share an entry. */
    val out: List<Set<Seat>>,
) {
    val winner: Seat? get() = (ended as? Ended.WonBy)?.seat
}

/**
 * War: everyone turns their top card and the highest takes them all. A tie is a war between the tied seats: each lays
 * cards face down, turns one more, and the highest of those takes everything on the table. The last seat with cards wins,
 * or the one with the most when the house rules stop it sooner.
 */
object War : CardGame<WarState> {
    val stakeOption = RuleOption("war.stake", "Cards face down in a war", choices = listOf(1, 2, 3), default = 3)
    val roundsOption = RuleOption("war.rounds", "Rounds to play, then most cards wins", listOf(null, 30, 60, 100).map(::Rounds), default = Rounds(null))

    override val name = "War"
    override val players = 2..4
    override val options = listOf(stakeOption, roundsOption)

    override fun howToPlay(rules: Rules): List<String> {
        val limit = rules[roundsOption].limit
        val aim = if (limit == null) "Win all the cards." else "Win the most cards."
        val end = if (limit == null) "The last player with cards wins." else "After $limit rounds, the player with the most cards wins."
        val stake = when (rules[stakeOption]) {
            1 -> "a card"
            2 -> "two cards"
            else -> "some cards"
        }

        return listOf(
            "$aim Everyone starts with an equal share of the pack, face down.",
            "Each round, everyone turns over their top card. The highest card takes them all, and aces are high. " +
                "When your deck runs out, the cards you have won become your new deck.",
            "If the highest cards tie, it's war! The tied players each lay $stake face down and turn over one more. " +
                "The highest of those takes everything on the table.",
            "Run out of cards and you're out. $end",
        )
    }

    fun deck(seat: Seat) = PileId("deck", seat)

    /**
     * What a seat has won. It is shuffled into the seat's deck as soon as the deck runs out, so no game can loop forever
     * and a seat with cards always has a deck to turn from.
     */
    fun winnings(seat: Seat) = PileId("winnings", seat)

    fun faceUp(seat: Seat) = PileId("faceUp", seat)

    fun faceDown(seat: Seat) = PileId("faceDown", seat)

    /** Cards out of the game: those left over from an uneven deal, and those of a war that was abandoned. */
    val removed = PileId("removed")

    override fun start(players: Int, rules: Rules, seed: Long): WarState {
        val random = Random(seed)
        val cards = standardDeck().shuffled(random)
        val each = cards.size / players
        val decks = cards.chunked(each).take(players)

        return deal(decks, cards.drop(each * players), rules[stakeOption], rules[roundsOption].limit, random.nextLong())
    }

    /** A game from decks as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun deal(
        decks: List<List<Card>>,
        leftOver: List<Card> = emptyList(),
        stake: Int = stakeOption.default,
        rounds: Int? = null,
        seed: Long = 0,
    ): WarState {
        val everyone = seats(decks.size)
        val piles = buildMap {
            for (seat in everyone) {
                put(deck(seat), Pile(decks[seat.index], Faces.DOWN, "Deck"))
                put(winnings(seat), Pile(emptyList(), Faces.DOWN, "Won"))
                put(faceDown(seat), Pile(emptyList(), Faces.DOWN, "Stake"))
                put(faceUp(seat), Pile(emptyList(), Faces.UP, "Played", PileLayout.ROW))
            }
            put(removed, Pile(leftOver, Faces.DOWN, "Out of play", PileLayout.ASIDE))
        }

        return WarState(Table(piles), decks.size, stake, rounds, seed, toFlip = emptySet(), fighting = emptySet(), ended = null, out = emptyList())
            .droppingSeatsWithoutCards()
            .startingBattle()
    }

    override fun table(state: WarState) = state.table

    override fun notice(state: WarState): Notice? = outcome(state)?.let(::lastWord) ?: when (val ended = state.ended) {
        is Ended.WonBy -> Notice("takes the cards", ended.seat)
        Ended.Abandoned -> Notice("Nobody wins these cards")
        // A seat that already has a card showing is turning another, which only a war asks for
        null -> if (state.toFlip.any { state.table[faceUp(it)].isNotEmpty() }) Notice("War!") else null
    }

    private fun lastWord(outcome: Outcome): Notice {
        val winner = outcome.places.first().singleOrNull()

        return if (winner == null) Notice("It's a tie for first place") else Notice("wins the game", winner)
    }

    override fun legalMoves(state: WarState, seat: Seat): List<CardMove> {
        if (outcome(state) != null) {
            return emptyList()
        }

        // Once a battle has ended, anyone still in starts the next one by turning a card. A winner's deck may be empty then,
        // when every card it has left lies on the table it is about to collect.
        val mayFlip = if (state.ended != null) state.stillIn else state.toFlip

        return if (seat in mayFlip) listOf(CardMove.Flip(deck(seat), faceUp(seat))) else emptyList()
    }

    override fun play(state: WarState, seat: Seat, move: CardMove): WarState {
        val flipped = state.cleared().flipped(seat)

        return if (flipped.toFlip.isEmpty()) flipped.decided() else flipped
    }

    override fun outcome(state: WarState): Outcome? {
        val stillIn = state.stillIn

        if (stillIn.size > 1 && state.roundsLeft != 0) {
            return null
        }

        val byCards = stillIn.groupBy { state.cardsWon(it) }.toSortedMap(reverseOrder()).values.map { it.toSet() }

        return Outcome(byCards + state.out.reversed())
    }

    private val WarState.stillIn: Set<Seat> get() = seats(players).toSet() - out.flatten().toSet()

    private fun WarState.cardsLeft(seat: Seat) = table[deck(seat)].size + table[winnings(seat)].size

    /** A seat's cards when a battle has ended, with those on the table if it won them. */
    private fun WarState.cardsWon(seat: Seat) =
        cardsLeft(seat) + if (seat == winner) seats(players).sumOf { table[faceUp(it)].size + table[faceDown(it)].size } else 0

    private fun WarState.startingBattle() = copy(toFlip = stillIn, fighting = stillIn, ended = null)

    /** Takes a battle that has ended off the table, to its winner or out of the game, and starts the next. */
    private fun WarState.cleared(): WarState = when (ended) {
        null -> this
        is Ended.WonBy -> sweptTo(winnings(ended.seat)).restocked(ended.seat).startingBattle()
        Ended.Abandoned -> sweptTo(removed).startingBattle()
    }

    /** In a war, a seat first lays its stake face down, or as much of it as leaves one card to turn. */
    private fun WarState.flipped(seat: Seat): WarState {
        val atWar = table[faceUp(seat)].isNotEmpty()
        val staked = if (atWar) minOf(stake, cardsLeft(seat) - 1) else 0

        var state = this
        repeat(staked) { state = state.drawn(seat, faceDown(seat)) }
        state = state.drawn(seat, faceUp(seat))

        return state.copy(toFlip = toFlip - seat)
    }

    private fun WarState.drawn(seat: Seat, to: PileId) = copy(table = table.moveTop(deck(seat), 1, to)).restocked(seat)

    /** Run after anything that can empty a deck or add to winnings, so a deck is only ever empty when its winnings are too. */
    private fun WarState.restocked(seat: Seat): WarState {
        if (table[deck(seat)].isNotEmpty() || table[winnings(seat)].isEmpty()) {
            return this
        }

        val random = Random(seed)

        return copy(table = table.shuffle(winnings(seat), random).moveAll(winnings(seat), deck(seat)), seed = random.nextLong())
    }

    /** Every seat in the battle has turned its card: the highest wins, and seats tied for highest go to war. */
    private fun WarState.decided(): WarState {
        val highest = fighting.maxOf { table[faceUp(it)].last().rank }
        val tied = fighting.filter { table[faceUp(it)].last().rank == highest }
        // A seat with no card left to turn drops out of the war
        val able = if (tied.size == 1) tied else tied.filter { cardsLeft(it) > 0 }

        return when (able.size) {
            0 -> ended(Ended.Abandoned)
            1 -> ended(Ended.WonBy(able.single()))
            else -> copy(toFlip = able.toSet(), fighting = able.toSet())
        }
    }

    private fun WarState.ended(how: Ended): WarState {
        val over = copy(ended = how, fighting = emptySet(), roundsLeft = roundsLeft?.minus(1))

        return over.droppingSeatsWithoutCards(except = over.winner)
    }

    /** Moves every card of the battle on the table onto [pile]. */
    private fun WarState.sweptTo(pile: PileId): WarState {
        val swept = seats(players).fold(table) { table, seat -> table.moveAll(faceUp(seat), pile).moveAll(faceDown(seat), pile) }

        return copy(table = swept)
    }

    /** [except] is the winner of the battle on the table, who is about to collect it and so still has cards coming. */
    private fun WarState.droppingSeatsWithoutCards(except: Seat? = null): WarState {
        val dropped = stillIn.filterTo(mutableSetOf()) { it != except && cardsLeft(it) == 0 }

        return if (dropped.isEmpty()) this else copy(out = out + listOf(dropped))
    }
}
