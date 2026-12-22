package com.sqftware.gamenight.games.monopoly

import com.sqftware.gamenight.table.Deed
import com.sqftware.gamenight.table.DeedGroup
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Property
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules): List<Lesson> {
    val isShort = rules[Monopoly.shortGame]

    return listOf(
        Lesson(
            if (isShort) "Buy property and charge rent for it. Everyone starts with $1,500 and two properties. When the first player goes bankrupt, whoever is richest wins."
            else "Buy property, charge rent for it, and drive everyone else bankrupt. Everyone starts with $1,500, and the last one left wins.",
        ),
        Lesson(
            "On your turn, roll the dice and move. ${if (rules[Monopoly.doubleGo]) "You collect $400 when you land on GO, and $200 when you pass it." else "You collect $200 when you land on GO or pass it."} " +
                "After doubles you go again, but three in a row send you to jail. " +
                "Land on a property nobody owns, and you can buy it. ${if (rules[Monopoly.auctions]) "If you don't, it goes to whoever bids the most for it, which can still be you." else "If you don't, it stays with the bank."} Land on someone else's, and you pay them rent.",
            title = "Your turn",
        ),
        Lesson(
            "Own every property of a color, which usually takes a trade, and its rent doubles. Houses and hotels there raise it much more. Each deed says how much.",
            title = "Rent",
            shows = rents,
        ),
        Lesson(
            "Once you own every property of a color, tap your deeds to build houses there, as evenly as you can: ${if (isShort) "three" else "four"} on each, then a hotel. The bank has 32 houses and 12 hotels, and buys them back at half price.",
            title = "Building",
            shows = building(rules),
        ),
        Lesson(
            "If you need money, mortgage a property that has no buildings on its color. Nobody pays rent for it until you pay that back, with 10% on top. " +
                "You can trade properties too, and pay 10% for a mortgaged one you're given, but not again if you pay it off by the end of your turn.",
            title = "Mortgages and trades",
        ),
        Lesson(
            "To get out of jail, roll doubles, use a card or pay $50. After ${if (isShort) "one try" else "three tries"} you have to pay." +
                if (rules[Monopoly.noJailRent]) " While you're in jail, nobody pays you rent." else "",
            title = "Jail",
        ),
        Lesson(
            (if (rules[Monopoly.parkingPot]) "Taxes, fines and fees go in a pot, and whoever lands on Free Parking collects it. " else "Nothing happens on Free Parking. ") +
                "If you can't pay what you owe, you're out, and all you have goes to whoever you owe.",
        ),
    )
}

private val you = Seat(0)
private val color = DeedGroup.LIGHT_BLUE.properties
private val avenue = Property.CONNECTICUT

/** You own the light blue properties that have so many [houses], or a hotel, by where they are on the board. */
private fun owning(vararg houses: Int, rules: Rules = Rules.DEFAULT) =
    MonopolyState(rules, List(2) { Player() }, emptyMap(), seed = 0, you, holdings = color.reversed().zip(houses.asList()).associate { (property, count) -> property to Holding(you, count) })

private val rents: Illustration get() {
    fun Scene.paying(what: String, state: MonopolyState) = copy(caption = "$what: ${state.rent(avenue).dollars}")
    fun deeds(state: MonopolyState) = Scene(laid(state.ownedBy(you).reversed().map(::Deed), kind = PieceKind.DEED))

    val (one, all, houses, hotels) = listOf(owning(0), owning(0, 0, 0), owning(1, 1, 1), owning(HOTEL, HOTEL, HOTEL))

    return Illustration(
        listOf(deeds(one).paying("One deed", one), deeds(all).paying("All 3", all), street(houses).paying("House", houses), street(hotels).paying("Hotel", hotels)),
        "With only Connecticut Avenue, its rent is ${one.rent(avenue).dollars}. With all three light blue properties, it is ${all.rent(avenue).dollars}. With a house there, it is ${houses.rent(avenue).dollars}, and with a hotel, ${hotels.rent(avenue).dollars}.",
    )
}

private fun building(rules: Rules): Illustration {
    val (before, even, uneven) = listOf(owning(1, 1, 1, rules = rules), owning(2, 1, 1, rules = rules), owning(3, 1, 1, rules = rules))

    return Illustration(
        listOf(street(even).copy(caption = "Within one", isAllowed = before.canBuild(avenue)), street(uneven).copy(caption = "Two ahead", isAllowed = even.canBuild(avenue))),
        "Each light blue property has one house. You can build a second on one of them, but not a third there before the other two have a second.",
    )
}

private fun street(state: MonopolyState) = Scene(state.seenBy(you).part(3..10, 20..23))
