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
import com.sqftware.gamenight.table.dollars
import kotlinx.serialization.Serializable

/** What whoever draws a card is to do, in its [words]. */
@Serializable
sealed class MonopolyCard(val words: String) {
    @Serializable
    data class Gain(val amount: Int, val why: String) : MonopolyCard("$why\nCollect ${amount.dollars}")

    @Serializable
    data class Fine(val amount: Int, val why: String) : MonopolyCard("$why\nPay ${amount.dollars}")

    @Serializable
    data class Collect(val amount: Int) : MonopolyCard("It's your birthday\nCollect ${amount.dollars} from every player")

    @Serializable
    data class Treat(val amount: Int) : MonopolyCard("You are elected chairman of the board\nPay each player ${amount.dollars}")

    @Serializable
    data class Repairs(val house: Int, val hotel: Int, val why: String) : MonopolyCard("$why\nPay ${house.dollars} per house and ${hotel.dollars} per hotel")

    @Serializable
    data class GoTo(val spot: Int, val how: String = "Advance to") : MonopolyCard(
        "$how ${Board.spaces[spot].title}" + when (spot) {
            0 -> "\nCollect $200"
            Board.spaces.lastIndex -> ""
            else -> "\nIf you pass GO, collect $200"
        },
    )

    @Serializable
    data class Nearest(val group: DeedGroup) :
        MonopolyCard("Advance to the nearest ${group.word}\nIf someone else owns it, pay them ${if (group == DeedGroup.UTILITY) "ten times a new roll" else "twice the rent"}")

    @Serializable
    data class Back(val spaces: Int) : MonopolyCard("Go back $spaces spaces")

    @Serializable
    data object Arrest : MonopolyCard("Go directly to jail\nDo not pass GO, do not collect $200")

    @Serializable
    data object Pardon : MonopolyCard("Get Out of Jail Free\nKeep this card until you use or trade it")
}

val DrawPile.cards: List<MonopolyCard> get() = when (this) {
    DrawPile.CHANCE -> listOf(Property.ILLINOIS, Property.ST_CHARLES, Property.BOARDWALK).map { GoTo(Board.spot(Space.Lot(it))) } +
        listOf(DeedGroup.RAILROAD, DeedGroup.RAILROAD, DeedGroup.UTILITY).map(::Nearest) +
        listOf(
            GoTo(Board.spot(Space.Lot(Property.READING)), "Take a trip to"),
            GoTo(0),
            Back(3),
            Arrest,
            Pardon,
            Gain(50, "The bank pays you a dividend"),
            Gain(150, "Your building loan matures"),
            Fine(15, "Speeding fine"),
            Treat(50),
            Repairs(25, 100, "Make general repairs on all your property"),
        )
    DrawPile.CHEST -> listOf(
        Gain(200, "Bank error in your favor"),
        Gain(100, "Your life insurance matures"),
        Gain(100, "Your holiday fund matures"),
        Gain(100, "You inherit some money"),
        Gain(50, "You sell some stock"),
        Gain(25, "You are paid a consultancy fee"),
        Gain(20, "Income tax refund"),
        Gain(10, "You win second prize in a beauty contest"),
        Fine(100, "Hospital fees"),
        Fine(50, "Doctor's fee"),
        Fine(50, "School fees"),
        GoTo(0),
        Arrest,
        Pardon,
        Collect(10),
        Repairs(40, 115, "You are assessed for street repairs"),
    )
}
