package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.SideScore
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.saidOnce

/** Said by whoever won the cards lying in [piles], to take them: until then they lie there for all to see. */
fun collect(piles: List<PileId>) = Move.Say("Collect", piles)

interface CardGame<S> : DeckGame<S, Card>

/** A game of any kind of card [C]. */
interface DeckGame<S, C : Piece> : Game<S> {
    override val category: GameCategory get() = GameCategory.CARDS
    override val deals: Boolean get() = true

    val playedWith: Deck get() = Deck.PLAYING

    fun table(state: S): TableOf<C>

    fun notice(state: S, seat: Seat): Notice? = null

    /** The seats that win or lose together, where any do. */
    fun teams(state: S): List<Set<Seat>> = emptyList()

    /** What [seat] is told that no pile shows, which is no more than it may know. */
    fun facts(state: S, seat: Seat): List<Fact> = emptyList()

    /** Whether a hand is best sorted with its aces low. */
    fun hasLowAces(state: S): Boolean = false

    /** The ranks as a hand is sorted by them, where that is not as they usually go. */
    val highToLow: List<Rank> get() = emptyList()

    /** Whether most players would sort a hand by its suits or colors, rather than by how high its cards are. */
    val isSortedBySuit: Boolean get() = false

    /** What each chip that lies on a pile is worth, from the bottom, for everyone to see. */
    fun stakes(state: S): Map<PileId, List<Int>> = emptyMap()

    /** Scores that the table shows on cards, each as a [SideScore], beside the piles in the middle of it. */
    fun scoreCards(state: S): Scores = emptyMap()

    override fun view(state: S, seat: Seat): TableView {
        val partners = teams(state).firstOrNull { seat in it }.orEmpty() - seat

        return TableView(table(state).viewFor(seat, stakes(state)), notice(state, seat), facts(state, seat).saidOnce(seat, partners), partners, scoreCards(state).map { (side, points) -> SideScore(side, points) }, hasChoices, acesLow = hasLowAces(state), bySuit = isSortedBySuit, deck = playedWith, highToLow = highToLow)
    }
}
