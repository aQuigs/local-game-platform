package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.then
import org.junit.Assert.assertThrows
import org.junit.Test

class TurnoverContractTest : CardGameContract<Turnover.State>(Turnover)

/** The contract is only worth having if a broken card game fails it. */
class CardGameContractTest {
    private open class Broken : CardGame<Turnover.State> by Turnover

    // Anonymous, because the test runner would take a named subclass of the contract for a test class of its own
    private fun contractFor(game: CardGame<Turnover.State>) = object : CardGameContract<Turnover.State>(game) {}

    @Test
    fun aGameThatLosesACardFails() {
        val lossy = object : Broken() {
            override fun choices(state: Turnover.State, seat: Seat) = Turnover.choices(state, seat).map { choice ->
                choice.move.then { move ->
                    val played = choice.effect(move).table
                    val withoutThePile = played.ids.associateWith { Pile(if (it == Turnover.pile) emptyList() else played[it], Faces.UP, "Pile") }

                    state.copy(table = Table(withoutThePile), turn = Seat((seat.index + 1) % state.players))
                }
            }
        }

        assertThrows(AssertionError::class.java) { contractFor(lossy).theTableAlwaysHoldsExactlyThePack() }
    }

    @Test
    fun aGameThatChangesTheStateItWasGivenFails() {
        val scribbler = object : Broken() {
            // A pile that has been moved to is a list that can be written to
            override fun choices(state: Turnover.State, seat: Seat) = Turnover.choices(state, seat).map { choice ->
                choice.move.then { move -> choice.effect(move).also { (state.table[Turnover.pile] as? ArrayList<Card>)?.clear() } }
            }
        }

        assertThrows(AssertionError::class.java) { contractFor(scribbler).randomPlayEndsWithEverySeatPlacedOnceAndNoMovesLeft() }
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
                TableView(state.table.viewFor(seat).map { it.copy(pieces = state.table[it.id]) })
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
            override fun choices(state: Turnover.State, seat: Seat) =
                Turnover.choices(state, seat).map { Move.Flip(PileId("nowhere"), Turnover.pile).then(effect = it.effect) }
        }

        assertThrows(AssertionError::class.java) { contractFor(lost).everyMoveOfferedCanBeMadeAtTheTableAndIsOneChoice() }
    }

    @Test
    fun aGameThatOffersAPlayOfACardThatIsNotThereFails() {
        val short = object : Broken() {
            override fun choices(state: Turnover.State, seat: Seat) =
                Turnover.choices(state, seat).map { Move.Play(Turnover.hand(seat), listOf(2), Turnover.pile).then { state } }
        }

        assertThrows(AssertionError::class.java) { contractFor(short).everyMoveOfferedCanBeMadeAtTheTableAndIsOneChoice() }
    }

    @Test
    fun aGameThatOffersOneMoveAsTwoChoicesFails() {
        val ambiguous = object : Broken() {
            override fun choices(state: Turnover.State, seat: Seat) = Turnover.choices(state, seat).flatMap { listOf(it, it) }
        }

        assertThrows(AssertionError::class.java) { contractFor(ambiguous).everyMoveOfferedCanBeMadeAtTheTableAndIsOneChoice() }
    }

    @Test
    fun aGameWithMovesThatLookAlikeToATouchFails() {
        val alike = object : Broken() {
            override fun choices(state: Turnover.State, seat: Seat) = Turnover.choices(state, seat).flatMap { choice ->
                listOf("Gently", "Firmly").map { word -> Move.Play(Turnover.hand(seat), listOf(0), Turnover.pile, word = word).then { choice.effect(choice.move) } }
            }
        }

        assertThrows(AssertionError::class.java) { contractFor(alike).everyMoveOfferedCanBeMadeAtTheTableAndIsOneChoice() }
    }
}
