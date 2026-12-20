package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A card that is all picture. */
@Serializable
@SerialName("print")
data class PrintedCard(val print: Print) : Piece {
    override fun toString() = print.word
}

/** Every picture on a card, in the order that those of a [deck] are on its sheet, which ends with its back. */
enum class Print(val deck: Deck, word: String? = null) {
    DUKE(Deck.COURT),
    ASSASSIN(Deck.COURT),
    CAPTAIN(Deck.COURT),
    AMBASSADOR(Deck.COURT),
    CONTESSA(Deck.COURT),

    SPY_A(Deck.LOYALTY, "Spy"),
    SPY_B(Deck.LOYALTY, "Spy"),
    SPY_C(Deck.LOYALTY, "Spy"),
    SPY_D(Deck.LOYALTY, "Spy"),
    LOYAL_A(Deck.LOYALTY, "Resistance"),
    LOYAL_B(Deck.LOYALTY, "Resistance"),
    LOYAL_C(Deck.LOYALTY, "Resistance"),
    LOYAL_D(Deck.LOYALTY, "Resistance"),
    LOYAL_E(Deck.LOYALTY, "Resistance"),
    LOYAL_F(Deck.LOYALTY, "Resistance"),

    SUCCESS(Deck.MISSION),
    FAIL(Deck.MISSION),

    MISSION_2(Deck.TABLEAU, "Mission for 2"),
    MISSION_3(Deck.TABLEAU, "Mission for 3"),
    MISSION_4(Deck.TABLEAU, "Mission for 4"),
    MISSION_5(Deck.TABLEAU, "Mission for 5"),
    MISSION_4_TWICE(Deck.TABLEAU, "Mission for 4, two fails required"),
    MISSION_5_TWICE(Deck.TABLEAU, "Mission for 5, two fails required"),
    SUCCEEDED(Deck.TABLEAU),
    FAILED(Deck.TABLEAU),
    LEADER(Deck.TABLEAU),
    TEAM(Deck.TABLEAU),
    APPROVE(Deck.TABLEAU),
    REJECT(Deck.TABLEAU),

    WEREWOLF(Deck.VILLAGE),
    VILLAGER(Deck.VILLAGE),
    SEER(Deck.VILLAGE),
    DOCTOR(Deck.VILLAGE),
    HUNTER(Deck.VILLAGE),
    WITCH(Deck.VILLAGE),

    TRAVEL_AGENT(Deck.CAREER, "Travel Agent"),
    ATHLETE(Deck.CAREER),
    SALESPERSON(Deck.CAREER),
    POLICE_OFFICER(Deck.CAREER, "Police Officer"),
    PHYSICIAN(Deck.CAREER, "Doctor"),
    ARTIST(Deck.CAREER),
    TEACHER(Deck.CAREER),
    SUPERSTAR(Deck.CAREER),
    ACCOUNTANT(Deck.CAREER),

    SALARY_20(Deck.SALARY, "$20,000 salary"),
    SALARY_30(Deck.SALARY, "$30,000 salary"),
    SALARY_40(Deck.SALARY, "$40,000 salary"),
    SALARY_50(Deck.SALARY, "$50,000 salary"),
    SALARY_60(Deck.SALARY, "$60,000 salary"),
    SALARY_70(Deck.SALARY, "$70,000 salary"),
    SALARY_80(Deck.SALARY, "$80,000 salary"),
    SALARY_90(Deck.SALARY, "$90,000 salary"),
    SALARY_100(Deck.SALARY, "$100,000 salary"),

    SPLIT_LEVEL(Deck.HOME, "Split-level"),
    MOBILE_HOME(Deck.HOME, "Mobile home"),
    LOG_CABIN(Deck.HOME, "Log cabin"),
    COUNTRY_COTTAGE(Deck.HOME, "Country cottage"),
    DUTCH_COLONIAL(Deck.HOME, "Dutch Colonial"),
    BEACH_HOUSE(Deck.HOME, "Beach house"),
    FARMHOUSE(Deck.HOME),
    TUDOR(Deck.HOME),
    VICTORIAN(Deck.HOME),

    STOCK_1(Deck.STOCK, "Stock 1"),
    STOCK_2(Deck.STOCK, "Stock 2"),
    STOCK_3(Deck.STOCK, "Stock 3"),
    STOCK_4(Deck.STOCK, "Stock 4"),
    STOCK_5(Deck.STOCK, "Stock 5"),
    STOCK_6(Deck.STOCK, "Stock 6"),
    STOCK_7(Deck.STOCK, "Stock 7"),
    STOCK_8(Deck.STOCK, "Stock 8"),
    STOCK_9(Deck.STOCK, "Stock 9"),

    CAR_INSURANCE(Deck.PAPER, "Automobile insurance"),
    HOME_INSURANCE(Deck.PAPER, "Homeowner's insurance"),

    SKATES(Deck.NOISE, "Roller skates"),
    BASEBALL(Deck.NOISE),
    BABY(Deck.NOISE, "Crying baby"),
    TELEVISION(Deck.NOISE),
    DOG(Deck.NOISE, "Barking dog"),
    TRICYCLE(Deck.NOISE),
    VASE(Deck.NOISE, "Broken vase"),
    CUCKOO_CLOCK(Deck.NOISE, "Cuckoo clock"),
    PARROT(Deck.NOISE, "Squawking parrot"),
    PICTURE_FRAME(Deck.NOISE, "Falling picture"),
    KEYBOARD(Deck.NOISE),
    FRUIT_BOWL(Deck.NOISE, "Fruit bowl"),
    CAT(Deck.NOISE, "Screeching cat"),
    CAKE(Deck.NOISE, "Dropped cake"),
    RADIO(Deck.NOISE, "Loud radio"),
    POTS(Deck.NOISE, "Pots and pans"),

    PACE_1(Deck.PACE, "1"),
    PACE_2(Deck.PACE, "2"),
    PACE_3(Deck.PACE, "3"),
    PACE_4(Deck.PACE, "4"),
    PACE_5(Deck.PACE, "5"),
    PACE_7(Deck.PACE, "7"),
    PACE_8(Deck.PACE, "8"),
    PACE_10(Deck.PACE, "10"),
    PACE_11(Deck.PACE, "11"),
    PACE_12(Deck.PACE, "12"),
    PACE_SORRY(Deck.PACE, "Sorry!"),

    RED_SINGLE(Deck.CANDY, "Red"),
    PURPLE_SINGLE(Deck.CANDY, "Purple"),
    YELLOW_SINGLE(Deck.CANDY, "Yellow"),
    BLUE_SINGLE(Deck.CANDY, "Blue"),
    ORANGE_SINGLE(Deck.CANDY, "Orange"),
    GREEN_SINGLE(Deck.CANDY, "Green"),
    RED_DOUBLE(Deck.CANDY, "Double red"),
    PURPLE_DOUBLE(Deck.CANDY, "Double purple"),
    YELLOW_DOUBLE(Deck.CANDY, "Double yellow"),
    BLUE_DOUBLE(Deck.CANDY, "Double blue"),
    ORANGE_DOUBLE(Deck.CANDY, "Double orange"),
    GREEN_DOUBLE(Deck.CANDY, "Double green"),
    CANDY_HEART(Deck.CANDY, "Candy heart"),
    PEPPERMINT_STICK(Deck.CANDY, "Peppermint stick"),
    GINGERBREAD(Deck.CANDY),
    GUMDROP(Deck.CANDY),
    PEANUT_BRITTLE(Deck.CANDY, "Peanut brittle"),
    LOLLIPOP(Deck.CANDY),
    ICE_CREAM_FLOAT(Deck.CANDY, "Ice cream float"),

    BRICK(Deck.RESOURCE),
    LUMBER(Deck.RESOURCE),
    WOOL(Deck.RESOURCE),
    GRAIN(Deck.RESOURCE),
    ORE(Deck.RESOURCE),
    PAPER(Deck.RESOURCE),
    CLOTH(Deck.RESOURCE),
    COIN(Deck.RESOURCE),

    KNIGHT(Deck.DEVELOPMENT),
    LIBRARY(Deck.DEVELOPMENT),
    MARKET(Deck.DEVELOPMENT),
    CHAPEL(Deck.DEVELOPMENT),
    GREAT_HALL(Deck.DEVELOPMENT, "Great Hall"),
    UNIVERSITY(Deck.DEVELOPMENT),
    ROAD_BUILDING(Deck.DEVELOPMENT, "Road Building"),
    YEAR_OF_PLENTY(Deck.DEVELOPMENT, "Year of Plenty"),
    MONOPOLY(Deck.DEVELOPMENT),
    LONGEST_ROAD(Deck.DEVELOPMENT, "Longest Road"),
    LARGEST_ARMY(Deck.DEVELOPMENT, "Largest Army"),

    ALCHEMIST(Deck.PROGRESS),
    CRANE(Deck.PROGRESS),
    ENGINEER(Deck.PROGRESS),
    INVENTOR(Deck.PROGRESS),
    IRRIGATION(Deck.PROGRESS),
    MEDICINE(Deck.PROGRESS),
    MINING(Deck.PROGRESS),
    PRINTER(Deck.PROGRESS),
    ROADS(Deck.PROGRESS, "Road Building"),
    SMITH(Deck.PROGRESS),
    BISHOP(Deck.PROGRESS),
    CONSTITUTION(Deck.PROGRESS),
    DESERTER(Deck.PROGRESS),
    DIPLOMAT(Deck.PROGRESS),
    INTRIGUE(Deck.PROGRESS),
    SABOTEUR(Deck.PROGRESS),
    SPY(Deck.PROGRESS),
    WARLORD(Deck.PROGRESS),
    WEDDING(Deck.PROGRESS),
    COMMERCIAL_HARBOR(Deck.PROGRESS, "Commercial Harbor"),
    MASTER_MERCHANT(Deck.PROGRESS, "Master Merchant"),
    MERCHANT(Deck.PROGRESS),
    MERCHANT_FLEET(Deck.PROGRESS, "Merchant Fleet"),
    RESOURCE_MONOPOLY(Deck.PROGRESS, "Resource Monopoly"),
    TRADE_MONOPOLY(Deck.PROGRESS, "Trade Monopoly"),
    DEFENDER(Deck.PROGRESS, "Defender of Catan"),

    /** The backs of three kinds, which tell anyone what sort of card it is. */
    SCIENCE_CARD(Deck.PROGRESS, "Science card"),
    POLITICS_CARD(Deck.PROGRESS, "Politics card"),
    TRADE_CARD(Deck.PROGRESS, "Trade card"),
    ;

    /** As a player says it. */
    val word = word ?: capitalized(name)

    companion object {
        /** Those of each deck that has any. */
        val sheets: Map<Deck, List<Print>> = entries.groupBy { it.deck }

        /** How many of a deck's pictures are side by side at most, in rows with its back after them. */
        const val ACROSS = 17
    }
}
