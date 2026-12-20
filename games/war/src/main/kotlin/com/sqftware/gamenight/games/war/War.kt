package com.sqftware.gamenight.games.war

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.collect
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Total
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.fewest
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random

sealed interface Ended {
    data class WonBy(val seat: Seat) : Ended

    /** A war whose every seat ran out of cards: nobody takes what is on the table, and it leaves the game. */
    data object Abandoned : Ended
}

data class WarState(
    val table: Table,
    val contenders: Contenders,
    val rules: Rules,
    /** Feeds each shuffle of a seat's winnings and moves on with every use, so a replay shuffles the same way. */
    val seed: Long,
    /** The seats still to turn a card in the battle on the table. */
    val toFlip: Set<Seat>,
    /** The seats in the battle on the table: everyone still in the game, or after a tie the seats fighting the war. */
    val fighting: Set<Seat>,
    /** How the battle on the table ended, once it has. Its cards lie there until its winner collects them, or with no winner until the next card is turned. */
    val ended: Ended?,
) {
    val winner: Seat? get() = (ended as? Ended.WonBy)?.seat
}

/**
 * War: everyone turns their top card and the highest takes them all. A tie is a war between the tied seats, or by house rule
 * everyone in the battle: each lays cards face down, one at a time, and turns one more, and the highest of those takes
 * everything on the table. The last seat with cards wins.
 */
object War : CardGame<WarState> {
    val stakeOption = RuleOption.Pick("war.stake", "Cards face down in a war", choices = listOf(1, 2, 3), default = 3)
    val everyoneOption = RuleOption.Switch("war.everyone", "Everyone fights in a war", default = false)
    val jokers = RuleOption.Switch("war.jokers", "Jokers", default = false)
    val executionOption = RuleOption.Switch("war.execution", "War execution", default = false)

    override val name = "War"
    override val players = 2..4
    override val options = listOf(stakeOption, everyoneOption, jokers, executionOption)
    override val inPlay = MidGame(50)
    override val hasHands = false

    override fun howToPlay(rules: Rules): List<Lesson> {
        val stake = when (rules[stakeOption]) {
            1 -> "a card"
            2 -> "two cards"
            else -> "some cards"
        }

        return paragraphs(
            "Win all the cards. Everyone starts with an equal share of the pack, face down.",
            "Each round, everyone turns over their top card. The highest card wins the round and all its cards. ${if (rules[jokers]) "Jokers are highest, then aces" else "Aces are high"}. " +
                "When your deck runs out, the cards you have won become your new deck.",
            "If the highest cards tie, it's war! ${if (rules[everyoneOption]) "Everyone lays $stake face down and turns" else "The tied players each lay $stake face down and turn"} over one more. " +
                "The highest of those wins everything on the table.${if (rules[executionOption]) " Or its winner executes the other players' cards from it, which leave the game." else ""}",
            "Run out of cards and you're out. The last player with cards wins.",
        )
    }

    fun deck(seat: Seat) = PileId("deck", seat)

    /**
     * What a seat has won. It is shuffled into the seat's deck as soon as the deck runs out, so no game can loop forever
     * and a seat with cards always has a deck to turn from.
     */
    fun winnings(seat: Seat) = PileId("winnings", seat)

    /** What a seat has in the battle on the table, in the order it laid it: the card it turned, then for each war its stake, face down, and one more turned. */
    fun played(seat: Seat) = PileId("played", seat)

    /** Cards out of the game: those left over from an uneven deal, and those of a war that was abandoned or executed. */
    val removed = PileId("removed")

    internal val execute = Move.Say("Execute")

    override fun start(players: Int, rules: Rules, seed: Long): WarState {
        val random = Random(seed)
        val cards = pack(jokers = rules[jokers]).shuffled(random)
        val each = cards.size / players
        val decks = cards.chunked(each).take(players)

        return deal(decks, cards.drop(each * players), rules, random.nextLong())
    }

    /** A game from decks as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun deal(
        decks: List<List<Card>>,
        leftOver: List<Card> = emptyList(),
        rules: Rules = Rules.DEFAULT,
        seed: Long = 0,
    ): WarState {
        val everyone = seats(decks.size)
        val piles = buildMap {
            for (seat in everyone) {
                put(deck(seat), Pile(decks[seat.index], Faces.DOWN, "Deck"))
                put(winnings(seat), Pile(emptyList(), Faces.UP, "Won", PileLayout.HEAP))
                put(played(seat), Pile(emptyList(), Faces.UP, "Played", PileLayout.ROW, PilePlace.InMiddle))
            }
            put(removed, Pile(leftOver, Faces.DOWN, "Out of play", PileLayout.ASIDE))
        }

        return WarState(Table(piles), Contenders(decks.size), rules, seed, toFlip = emptySet(), fighting = emptySet(), ended = null)
            .droppingSeatsWithoutCards()
            .startingBattle()
    }

    override fun table(state: WarState) = state.table

    override fun notice(state: WarState, seat: Seat): Notice? = outcome(state)?.lastWord() ?: when (val ended = state.ended) {
        is Ended.WonBy -> Notice("wins the round", ended.seat)
        Ended.Abandoned -> Notice("Nobody wins the round")
        // A seat that already has a card showing is turning another, which only a war asks for
        null -> if (state.toFlip.any { state.table[played(it)].isNotEmpty() }) Notice("War!") else null
    }

    override fun choices(state: WarState, seat: Seat): List<Choice<WarState>> {
        val mayFlip = when (state.ended) {
            null -> state.toFlip
            is Ended.WonBy -> return if (seat == state.winner) listOfNotNull(collect(state.inBattle).then { state.cleared() }, state.execution(seat)) else emptyList()
            // With nobody to collect its cards, anyone still in starts the next battle
            Ended.Abandoned -> state.stillIn
        }

        return if (seat in mayFlip) listOf(state.nextCard(seat)) else emptyList()
    }

    // Only the winner of a war has two buttons, where a tap meant for its deck may land
    override fun view(state: WarState, seat: Seat) = super.view(state, seat).copy(holdsTaps = choices(state, seat).size > 1)

    override fun outcome(state: WarState): Outcome? = state.contenders.outcome

    override val stats: Stats<WarState> = Stats(
        count("Battles won") { seat -> isDecided && after.winner == seat },
        count("Wars won") { seat -> isDecided && after.winner == seat && after.isWar },
        most("Most won at once") { seat -> if (isDecided && after.winner == seat) after.inBattle.sumOf { after.table[it].size } else null },
        fewest("Fewest cards held") { seat -> if (isDecided) after.held(seat) else null },
        rounds = Rounds("battle", label = "Cards held", points = { state -> state.contenders.seats.associate { setOf(it) to state.held(it) } }) { isDecided },
        totals = listOf(Total("war") { if (isDecided && after.isWar) 1 else 0 }),
    )

    private val Change<WarState>.isDecided get() = starts { it.ended != null }

    /** Whether any seat in the battle on the table has laid a second card. */
    private val WarState.isWar get() = contenders.seats.any { table[played(it)].size > 1 }

    /** The cards that are [seat]'s as a battle is decided, all of which are its winner's. */
    private fun WarState.held(seat: Seat): Int = cardsLeft(seat) + if (seat == winner) inBattle.sumOf { table[it].size } else 0

    private val WarState.stillIn: Set<Seat> get() = contenders.stillIn

    private fun WarState.cardsLeft(seat: Seat) = table[deck(seat)].size + table[winnings(seat)].size

    private val WarState.inBattle: List<PileId> get() = contenders.seats.map(::played).filter { table[it].isNotEmpty() }

    private fun WarState.startingBattle() = copy(toFlip = stillIn, fighting = stillIn, ended = null)

    /** Takes a battle that has ended off the table, to its winner or out of the game, and starts the next. */
    private fun WarState.cleared(): WarState = when (ended) {
        null -> this
        is Ended.WonBy -> sweptTo(winnings(ended.seat)).restocked(ended.seat).startingBattle()
        Ended.Abandoned -> sweptTo(removed).startingBattle()
    }

    /** By house rule, the winner of a war may put everyone else's cards from it out of the game, rather than collect them. */
    private fun WarState.execution(by: Seat): Choice<WarState>? =
        if (rules[executionOption] && isWar) execute.then { sweptTo(removed, inBattle - played(by)).cleared() } else null

    /** In a war, a seat first lays its stake face down, a card at a time, or as much of it as leaves one card to turn. */
    private fun WarState.nextCard(seat: Seat): Choice<WarState> {
        val staked = table.covered(played(seat)).size
        // There was a tie after each card that a seat has turned in this battle, so there is a stake to lay for each
        val owed = if (ended == null) rules[stakeOption] * (table[played(seat)].size - staked) - staked else 0

        return if (owed > 0 && cardsLeft(seat) > 1) {
            Move.Flip(deck(seat), played(seat), "Lay face down").then { copy(table = table.coverTop(deck(seat), played(seat))).restocked(seat) }
        } else {
            Move.Flip(deck(seat), played(seat)).then { cleared().turned(seat) }
        }
    }

    private fun WarState.turned(seat: Seat): WarState {
        val turned = copy(table = table.moveTop(deck(seat), 1, played(seat)), toFlip = toFlip - seat).restocked(seat)

        return if (turned.toFlip.isEmpty()) turned.decided() else turned
    }

    /** Run after anything that can empty a deck or add to winnings, so a deck is only ever empty when its winnings are too. */
    private fun WarState.restocked(seat: Seat): WarState {
        if (table[deck(seat)].isNotEmpty() || table[winnings(seat)].isEmpty()) {
            return this
        }

        val random = Random(seed)

        return copy(table = table.shuffle(winnings(seat), random).moveAll(winnings(seat), deck(seat)), seed = random.nextLong())
    }

    /** Every seat in the battle has turned its card: the highest wins, and a tie for highest is war. */
    private fun WarState.decided(): WarState {
        val highest = fighting.maxOf { table[played(it)].last().rank }
        val tied = fighting.filter { table[played(it)].last().rank == highest }
        // A seat with no card left to turn drops out of the war
        val able = if (tied.size == 1) tied else (if (rules[everyoneOption]) fighting else tied).filter { cardsLeft(it) > 0 }

        return when (able.size) {
            0 -> ended(Ended.Abandoned)
            1 -> ended(Ended.WonBy(able.single()))
            else -> copy(toFlip = able.toSet(), fighting = able.toSet())
        }
    }

    private fun WarState.ended(how: Ended): WarState {
        val revealed = contenders.seats.fold(table) { table, seat -> table.turned(played(seat), Faces.UP) }
        val over = copy(table = revealed, ended = how, fighting = emptySet())

        return over.droppingSeatsWithoutCards(except = over.winner)
    }

    private fun WarState.sweptTo(pile: PileId, piles: List<PileId> = inBattle) = copy(table = piles.fold(table) { table, played -> table.moveAll(played, pile) })

    /** [except] is the winner of the battle on the table, who is about to collect it and so still has cards coming. */
    private fun WarState.droppingSeatsWithoutCards(except: Seat? = null): WarState {
        val dropped = stillIn.filterTo(mutableSetOf()) { it != except && cardsLeft(it) == 0 }

        return copy(contenders = contenders.without(dropped))
    }
}
