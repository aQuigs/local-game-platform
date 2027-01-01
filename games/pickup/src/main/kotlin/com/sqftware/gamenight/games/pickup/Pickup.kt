package com.sqftware.gamenight.games.pickup

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Try
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.showMoves
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlinx.serialization.Serializable

@Serializable
data class PickupState(val table: Table, val heap: Heap, val players: Int, val thrower: Seat) {
    val isThrown: Boolean get() = table[Pickup.pack].isEmpty()

    /** The spots where a card still lies. */
    val lying: Set<Int> get() = heap.spots.indices.filterTo(mutableSetOf()) { table[Pickup.card(it)].isNotEmpty() }
}

/** 52 Card Pickup: one seat throws the pack all over the table, and then everyone grabs cards at once. Whoever picks up the most wins. */
object Pickup : CardGame<PickupState> {
    override val name = "52 Card Pickup"
    override val overview = "The oldest prank in cards. One player throws the whole pack across the table, and everyone races to pick it up."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = PickupState.serializer()
    override val wire = 63
    override val players = 2..6
    override val options = listOf(showMoves)
    override val inPlay get() = recorded
    override val hasHands = false
    override val takesTurns = false
    override val isReplayed = false
    override val movesStandAlone = true

    internal val pack = PileId("pack")
    internal val toss = Move.Say("Throw the cards", at = listOf(pack))

    /** The card that lands [at] a spot of the heap. */
    internal fun card(at: Int) = PileId("card$at")

    internal fun grabbed(seat: Seat) = PileId("grabbed", seat)

    override fun howToPlay(rules: Rules) = lessons

    override fun start(players: Int, rules: Rules, seed: Long): PickupState {
        val random = Random(seed)
        val cards = standardDeck().shuffled(random)

        return lay(cards, Heap.thrown(cards.size, random), players, thrower = Seat(random.nextInt(players))) { if (random.nextBoolean()) Faces.UP else Faces.DOWN }
    }

    /** A game whose pack is to land on [heap], from its top card, the last, on down, for [start] and for tests that need to know where every card lands. */
    internal fun lay(cards: List<Card>, heap: Heap, players: Int, thrower: Seat = Seat(0), faces: (Int) -> Faces = { Faces.UP }): PickupState {
        val piles = buildMap {
            for (seat in seats(players)) put(grabbed(seat), Pile(emptyList(), Faces.DOWN, "Picked up"))
            put(pack, Pile(cards, Faces.DOWN, "Pack", place = middle))
            heap.spots.forEachIndexed { at, spot -> put(card(at), Pile(emptyList(), faces(at), "", place = spot.cell)) }
        }

        return PickupState(Table(piles), heap, players, thrower)
    }

    override fun table(state: PickupState) = state.table

    override fun notice(state: PickupState, seat: Seat) = outcome(state)?.lastWord() ?: if (state.isThrown) null else Notice("has the cards", state.thrower)

    override fun view(state: PickupState, seat: Seat): TableView = super.view(state, seat).copy(ask = if (state.isThrown) "Grab a card with nothing on it" else "Throw the cards")

    override fun choices(state: PickupState, seat: Seat): List<Choice<PickupState>> = when {
        state.isThrown -> state.clear.map { at ->
            Move.Take(card(at), grabbed(seat)).then(prompt = card(at)) { state.copy(table = state.table.moveAll(card(at), grabbed(seat))) }
        }
        seat == state.thrower -> listOf(toss.then { state.copy(table = state.table.dealt(pack, state.heap.spots.indices.map(::card), each = 1)) })
        else -> emptyList()
    }

    override fun tries(state: PickupState, seat: Seat) = state.lying.map { Try(Move.Take(card(it), grabbed(seat))) { "That card is under another" } }

    override fun isStudied(state: PickupState) = true

    override fun outcome(state: PickupState): Outcome? =
        if (!state.isThrown || state.lying.isNotEmpty()) null else placedByHighest(state.players) { state.table[grabbed(it)].size }

    override val stats: Stats<PickupState> = Stats(
        // For the others as much as for whoever took what lay on them
        sum("Cards uncovered") { seat -> if (this.seat == seat && before.isThrown) (after.clear - before.clear).size else 0 },
        atTheEnd("Aces picked up") { seat -> table[grabbed(seat)].count { it.rank == Rank.ACE } },
    )

    private val PickupState.clear get() = heap.clear(lying).toSet()
}
