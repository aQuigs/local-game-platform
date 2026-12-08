package com.sqftware.gamenight.cards

import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.seats
import kotlin.random.Random
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * The smallest card game, for testing the contract without a real game's rules: seats take turns turning the top card of
 * their two-card hand onto a shared pile, and once every hand is empty the game ends with everyone tied. The rest of the
 * pack sits in a stock nobody touches.
 */
object Turnover : CardGame<Turnover.State> {
    data class State(val table: Table, val turn: Seat, val players: Int)

    val pile = PileId("pile")
    val stock = PileId("stock")

    fun hand(seat: Seat) = PileId("hand", seat)

    override val name = "Turnover"
    override val players = 2..3
    override val options = emptyList<RuleOption<*>>()
    override val hasHands = true

    override fun howToPlay(rules: Rules) = listOf("Turn the top card of your hand onto the pile.")

    override fun start(players: Int, rules: Rules, seed: Long): State {
        val cards = standardDeck().shuffled(Random(seed))
        val hands = seats(players).associate { hand(it) to Pile(cards.subList(it.index * 2, it.index * 2 + 2), Faces.OWNER, "Hand") }
        val shared = mapOf(pile to Pile(emptyList(), Faces.UP, "Pile"), stock to Pile(cards.drop(players * 2), Faces.DOWN, "Stock"))

        return State(Table(hands + shared), Seat(0), players)
    }

    override fun table(state: State) = state.table

    override fun legalMoves(state: State, seat: Seat): List<CardMove> =
        if (seat == state.turn && state.table[hand(seat)].isNotEmpty()) listOf(CardMove.Flip(hand(seat), pile)) else emptyList()

    override fun play(state: State, seat: Seat, move: CardMove) =
        state.copy(table = state.table.moveTop(hand(seat), 1, pile), turn = Seat((seat.index + 1) % state.players))

    override fun outcome(state: State): Outcome? {
        val everyone = seats(state.players)

        return if (everyone.all { state.table[hand(it)].isEmpty() }) Outcome(listOf(everyone.toSet())) else null
    }
}

class TurnoverContractTest : CardGameContract<Turnover.State>(Turnover)

/** The contract is only worth having if a broken card game fails it. */
class CardGameContractTest {
    private open class Broken : CardGame<Turnover.State> by Turnover

    // Anonymous, because the test runner would take a named subclass of the contract for a test class of its own
    private fun contractFor(game: CardGame<Turnover.State>) = object : CardGameContract<Turnover.State>(game) {}

    @Test
    fun aGameThatLosesACardFails() {
        val lossy = object : Broken() {
            override fun play(state: Turnover.State, seat: Seat, move: CardMove): Turnover.State {
                val played = Turnover.play(state, seat, move).table
                val withoutThePile = played.ids.associateWith { Pile(if (it == Turnover.pile) emptyList() else played[it], Faces.UP, "Pile") }

                return state.copy(table = Table(withoutThePile), turn = Seat((seat.index + 1) % state.players))
            }
        }

        assertThrows(AssertionError::class.java) { contractFor(lossy).theTableAlwaysHoldsExactlyThePack() }
    }

    @Test
    fun aGameThatDealsACardTwiceFails() {
        val doubled = object : Broken() {
            override fun start(players: Int, rules: Rules, seed: Long): Turnover.State {
                val dealt = Turnover.start(players, rules, seed)
                val twin = dealt.table[Turnover.hand(Seat(0))].take(1)
                val piles = dealt.table.ids.associateWith { Pile(if (it == Turnover.pile) twin else dealt.table[it], Faces.UP, "Pile") }

                return dealt.copy(table = Table(piles))
            }
        }

        assertThrows(AssertionError::class.java) { contractFor(doubled).theTableAlwaysHoldsExactlyThePack() }
    }

    @Test
    fun aGameThatDealsTheSameCardsWhateverTheSeedFails() {
        val fixed = object : Broken() {
            override fun start(players: Int, rules: Rules, seed: Long) = Turnover.start(players, rules, seed = 0)
        }

        assertThrows(AssertionError::class.java) { contractFor(fixed).anotherSeedDealsOtherCards() }
    }

    @Test
    fun aGameThatShowsASeatAnotherSeatsHandFails() {
        val leaky = object : Broken() {
            override fun view(state: Turnover.State, seat: Seat) =
                TableView(state.table.viewFor(seat).map { it.copy(cards = state.table[it.id]) })
        }

        assertThrows(AssertionError::class.java) { contractFor(leaky).aViewShowsEveryPileWithCardsAndOnlyTheFacesItsPileAllows() }
    }

    @Test
    fun aGameThatLeavesAPileWithCardsOutOfAViewFails() {
        val secretive = object : Broken() {
            override fun view(state: Turnover.State, seat: Seat) = TableView(state.table.viewFor(seat).filter { it.id != Turnover.stock })
        }

        assertThrows(AssertionError::class.java) { contractFor(secretive).aViewShowsEveryPileWithCardsAndOnlyTheFacesItsPileAllows() }
    }

    @Test
    fun aGameThatDeniesItsHandsFails() {
        val open = object : Broken() {
            override val hasHands = false
        }

        assertThrows(AssertionError::class.java) { contractFor(open).seatsSeeDifferentCardsOnlyInAGameThatHasHands() }
    }

    @Test
    fun aGameThatOffersAMoveFromAPileThatIsNotThereFails() {
        val lost = object : Broken() {
            override fun legalMoves(state: Turnover.State, seat: Seat) =
                Turnover.legalMoves(state, seat).map { CardMove.Flip(PileId("nowhere"), Turnover.pile) }
        }

        assertThrows(AssertionError::class.java) { contractFor(lost).everyMoveOfferedNamesPilesAndCardsOnTheTable() }
    }

    @Test
    fun aGameThatOffersAPlayOfACardThatIsNotThereFails() {
        val short = object : Broken() {
            override fun legalMoves(state: Turnover.State, seat: Seat) =
                Turnover.legalMoves(state, seat).map { CardMove.Play(Turnover.hand(seat), listOf(2), Turnover.pile) }
        }

        assertThrows(AssertionError::class.java) { contractFor(short).everyMoveOfferedNamesPilesAndCardsOnTheTable() }
    }
}
