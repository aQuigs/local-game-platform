package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A card that is all picture. */
@Serializable
@SerialName("print")
data class PrintedCard(val print: Print) : Piece {
    override fun seenAlsoAs(other: Piece?): Piece? = if (other == this) this else print.back?.let(::PrintedCard) ?: super.seenAlsoAs(other)

    override fun toString() = print.word
}

/** Every picture on a card, in the order that those of a [deck] are on its sheet, which ends with its back. One of several kinds in a deck has a [back] of its own, which tells anyone which it is. */
enum class Print(val deck: Deck, word: String? = null, val back: Print? = null) {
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
    HARBORMASTER(Deck.DEVELOPMENT),

    SCIENCE_CARD(Deck.PROGRESS, "Science card"),
    POLITICS_CARD(Deck.PROGRESS, "Politics card"),
    TRADE_CARD(Deck.PROGRESS, "Trade card"),
    ALCHEMIST(Deck.PROGRESS, back = SCIENCE_CARD),
    CRANE(Deck.PROGRESS, back = SCIENCE_CARD),
    ENGINEER(Deck.PROGRESS, back = SCIENCE_CARD),
    INVENTOR(Deck.PROGRESS, back = SCIENCE_CARD),
    IRRIGATION(Deck.PROGRESS, back = SCIENCE_CARD),
    MEDICINE(Deck.PROGRESS, back = SCIENCE_CARD),
    MINING(Deck.PROGRESS, back = SCIENCE_CARD),
    PRINTER(Deck.PROGRESS, back = SCIENCE_CARD),
    ROADS(Deck.PROGRESS, "Road Building", back = SCIENCE_CARD),
    SMITH(Deck.PROGRESS, back = SCIENCE_CARD),
    BISHOP(Deck.PROGRESS, back = POLITICS_CARD),
    CONSTITUTION(Deck.PROGRESS, back = POLITICS_CARD),
    DESERTER(Deck.PROGRESS, back = POLITICS_CARD),
    DIPLOMAT(Deck.PROGRESS, back = POLITICS_CARD),
    INTRIGUE(Deck.PROGRESS, back = POLITICS_CARD),
    SABOTEUR(Deck.PROGRESS, back = POLITICS_CARD),
    SPY(Deck.PROGRESS, back = POLITICS_CARD),
    WARLORD(Deck.PROGRESS, back = POLITICS_CARD),
    WEDDING(Deck.PROGRESS, back = POLITICS_CARD),
    COMMERCIAL_HARBOR(Deck.PROGRESS, "Commercial Harbor", back = TRADE_CARD),
    MASTER_MERCHANT(Deck.PROGRESS, "Master Merchant", back = TRADE_CARD),
    MERCHANT(Deck.PROGRESS, back = TRADE_CARD),
    MERCHANT_FLEET(Deck.PROGRESS, "Merchant Fleet", back = TRADE_CARD),
    RESOURCE_MONOPOLY(Deck.PROGRESS, "Resource Monopoly", back = TRADE_CARD),
    TRADE_MONOPOLY(Deck.PROGRESS, "Trade Monopoly", back = TRADE_CARD),
    DEFENDER(Deck.PROGRESS, "Defender of Catan"),

    KNIGHTHOOD(Deck.INVASION),
    SWIFT_KNIGHT(Deck.INVASION, "Swift Knight"),
    TREASON(Deck.INVASION),
    CAPTURE(Deck.INVASION, "Intrigue"),

    PATROL(Deck.TRADERS, "Knight"),
    SWIFT_JOURNEY(Deck.TRADERS, "Swift Journey"),
    TOOLMAKING(Deck.TRADERS),
    GLASSMAKING(Deck.TRADERS),
    QUARRY(Deck.TRADERS),
    TRAIN_BACK_2(Deck.TRADERS, "Baggage train 2"),
    TRAIN_BACK_3(Deck.TRADERS, "Baggage train 3"),
    TRAIN_BACK_4(Deck.TRADERS, "Baggage train 4"),
    TRAIN_BACK_5(Deck.TRADERS, "Baggage train 5"),
    TRAIN_1(Deck.TRADERS, "Baggage train 1"),
    TRAIN_2(Deck.TRADERS, "Baggage train 2", back = TRAIN_BACK_2),
    TRAIN_3(Deck.TRADERS, "Baggage train 3", back = TRAIN_BACK_3),
    TRAIN_4(Deck.TRADERS, "Baggage train 4", back = TRAIN_BACK_4),
    TRAIN_5(Deck.TRADERS, "Baggage train 5", back = TRAIN_BACK_5),

    PLENTIFUL_YEAR(Deck.EVENT, "2, Plentiful Year"),
    CONFLICT(Deck.EVENT, "3, Conflict"),
    ROBBER_FLEES(Deck.EVENT, "4, Robber Flees"),
    TOURNAMENT(Deck.EVENT, "5, Tournament"),
    TRADE_ADVANTAGE(Deck.EVENT, "5, Trade Advantage"),
    EARTHQUAKE(Deck.EVENT, "6, Earthquake"),
    GOOD_NEIGHBORS(Deck.EVENT, "6, Good Neighbors"),
    EPIDEMIC_6(Deck.EVENT, "6, Epidemic"),
    ROBBER_ATTACKS(Deck.EVENT, "7, Robber Attacks"),
    EPIDEMIC_8(Deck.EVENT, "8, Epidemic"),
    CALM_SEAS_9(Deck.EVENT, "9, Calm Seas"),
    NEIGHBORLY_ASSISTANCE_10(Deck.EVENT, "10, Neighborly Assistance"),
    NEIGHBORLY_ASSISTANCE_11(Deck.EVENT, "11, Neighborly Assistance"),
    CALM_SEAS_12(Deck.EVENT, "12, Calm Seas"),
    LABOR_3(Deck.EVENT, "3"),
    LABOR_4(Deck.EVENT, "4"),
    LABOR_5(Deck.EVENT, "5"),
    LABOR_6(Deck.EVENT, "6"),
    LABOR_8(Deck.EVENT, "8"),
    LABOR_9(Deck.EVENT, "9"),
    LABOR_10(Deck.EVENT, "10"),
    LABOR_11(Deck.EVENT, "11"),
    NEW_YEAR(Deck.EVENT, "New Year"),
    ;

    /** As a player says it. */
    val word = word ?: capitalized(name)

    companion object {
        /** Those of each deck that has any. */
        val sheets: Map<Deck, List<Print>> = entries.groupBy { it.deck }

        private const val MOST_ACROSS = 20

        /** How many pictures the sheet of [deck] has across and down, its back the last of them: rows as even as they go, none too long for an image to be read. */
        fun sheet(deck: Deck): Pair<Int, Int> {
            val pictures = sheets.getValue(deck).size + 1
            val rows = (pictures + MOST_ACROSS - 1) / MOST_ACROSS

            return (pictures + rows - 1) / rows to rows
        }
    }
}
