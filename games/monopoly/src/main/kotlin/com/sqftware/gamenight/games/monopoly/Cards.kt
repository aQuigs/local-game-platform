package com.sqftware.gamenight.games.monopoly

import com.sqftware.gamenight.games.monopoly.MonopolyCard.Arrest
import com.sqftware.gamenight.games.monopoly.MonopolyCard.Back
import com.sqftware.gamenight.games.monopoly.MonopolyCard.Collect
import com.sqftware.gamenight.games.monopoly.MonopolyCard.Fine
import com.sqftware.gamenight.games.monopoly.MonopolyCard.Gain
import com.sqftware.gamenight.games.monopoly.MonopolyCard.GoTo
import com.sqftware.gamenight.games.monopoly.MonopolyCard.Nearest
import com.sqftware.gamenight.games.monopoly.MonopolyCard.Pardon
import com.sqftware.gamenight.games.monopoly.MonopolyCard.Repairs
import com.sqftware.gamenight.games.monopoly.MonopolyCard.Treat
import com.sqftware.gamenight.table.DeedGroup
import com.sqftware.gamenight.table.Property

internal val Int.dollars get() = "$" + "$this".reversed().chunked(3).joinToString(",").reversed()

/** What whoever draws a card is to do, in its [words]. They are the app's own, so as to copy none of the real ones. */
sealed class MonopolyCard(val words: String) {
    data class Gain(val amount: Int) : MonopolyCard("The bank pays you ${amount.dollars}")

    data class Fine(val amount: Int) : MonopolyCard("Pay the bank ${amount.dollars}")

    data class Collect(val amount: Int) : MonopolyCard("Each other player pays you ${amount.dollars}")

    data class Treat(val amount: Int) : MonopolyCard("Pay each other player ${amount.dollars}")

    data class Repairs(val house: Int, val hotel: Int) : MonopolyCard("Pay the bank ${house.dollars} for each house you own and ${hotel.dollars} for each hotel")

    data class GoTo(val spot: Int) : MonopolyCard("Move ahead to ${Board.spaces[spot].title}")

    data class Nearest(val group: DeedGroup) :
        MonopolyCard("Move ahead to the next ${group.word}. If someone else owns it, pay them ${if (group == DeedGroup.UTILITY) "10 times a new roll" else "double the rent"}")

    data class Back(val spaces: Int) : MonopolyCard("Move back $spaces spaces")

    data object Arrest : MonopolyCard("You are sent to jail")

    data object Pardon : MonopolyCard("Keep this card. It lets you out of jail once")
}

val DrawPile.cards: List<MonopolyCard> get() = when (this) {
    DrawPile.CHANCE ->
        listOf(Property.ILLINOIS, Property.ST_CHARLES, Property.READING, Property.BOARDWALK).map { GoTo(Board.spot(Space.Lot(it))) } +
            listOf(DeedGroup.RAILROAD, DeedGroup.RAILROAD, DeedGroup.UTILITY).map(::Nearest) +
            listOf(GoTo(0), Back(3), Arrest, Pardon, Gain(50), Gain(150), Fine(15), Treat(50), Repairs(25, 100))
    DrawPile.CHEST ->
        listOf(200, 100, 100, 100, 50, 25, 20, 10).map(::Gain) +
            listOf(100, 50, 50).map(::Fine) +
            listOf(GoTo(0), Arrest, Pardon, Collect(10), Repairs(40, 115))
}
