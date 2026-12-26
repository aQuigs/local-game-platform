package com.sqftware.gamenight.games.life

import com.sqftware.gamenight.table.Print
import kotlinx.serialization.Serializable

const val STOCK = 50_000
const val DIVIDEND = 10_000
const val TICKET = 5_000
const val SCHOOL = 20_000

/** For each number on the wheel. */
const val PENSION = 20_000

const val LOAN = 20_000
const val REPAYMENT = 25_000

/** A card that says how someone earns their living. */
@Serializable
sealed interface Job {
    val print: Print
}

@Serializable
enum class Career(override val print: Print, val needsDegree: Boolean = false) : Job {
    TRAVEL_AGENT(Print.TRAVEL_AGENT),
    ATHLETE(Print.ATHLETE),
    SALESPERSON(Print.SALESPERSON),
    POLICE_OFFICER(Print.POLICE_OFFICER),
    DOCTOR(Print.PHYSICIAN, needsDegree = true),
    ARTIST(Print.ARTIST),
    TEACHER(Print.TEACHER, needsDegree = true),
    SUPERSTAR(Print.SUPERSTAR),
    ACCOUNTANT(Print.ACCOUNTANT, needsDegree = true),
    ;

    val title: String get() = print.word
}

/** What its holder collects on a pay day, and pays when taxes are due. */
@Serializable
enum class Salary(override val print: Print, val pay: Int, val taxes: Int) : Job {
    TWENTY(Print.SALARY_20, 20_000, 5_000),
    THIRTY(Print.SALARY_30, 30_000, 10_000),
    FORTY(Print.SALARY_40, 40_000, 15_000),
    FIFTY(Print.SALARY_50, 50_000, 20_000),
    SIXTY(Print.SALARY_60, 60_000, 25_000),
    SEVENTY(Print.SALARY_70, 70_000, 30_000),
    EIGHTY(Print.SALARY_80, 80_000, 35_000),
    NINETY(Print.SALARY_90, 90_000, 40_000),
    HUNDRED(Print.SALARY_100, 100_000, 45_000),
}

enum class Home(val print: Print, val price: Int, val insurance: Int) {
    SPLIT_LEVEL(Print.SPLIT_LEVEL, 40_000, 10_000),
    MOBILE_HOME(Print.MOBILE_HOME, 60_000, 15_000),
    LOG_CABIN(Print.LOG_CABIN, 80_000, 20_000),
    COUNTRY_COTTAGE(Print.COUNTRY_COTTAGE, 100_000, 25_000),
    DUTCH_COLONIAL(Print.DUTCH_COLONIAL, 120_000, 30_000),
    BEACH_HOUSE(Print.BEACH_HOUSE, 140_000, 35_000),
    FARMHOUSE(Print.FARMHOUSE, 160_000, 40_000),
    TUDOR(Print.TUDOR, 180_000, 45_000),
    VICTORIAN(Print.VICTORIAN, 200_000, 50_000),
}

/** What a player may buy, with a loan if need be. */
@Serializable
sealed interface Ware {
    val print: Print
}

@Serializable
enum class Policy(override val print: Print) : Ware {
    CAR(Print.CAR_INSURANCE),
    HOME(Print.HOME_INSURANCE),
}

/** By its number, which pays whenever anyone spins that. */
@Serializable
enum class Stock(override val print: Print) : Ware {
    ONE(Print.STOCK_1),
    TWO(Print.STOCK_2),
    THREE(Print.STOCK_3),
    FOUR(Print.STOCK_4),
    FIVE(Print.STOCK_5),
    SIX(Print.STOCK_6),
    SEVEN(Print.STOCK_7),
    EIGHT(Print.STOCK_8),
    NINE(Print.STOCK_9),
    ;

    val number: Int get() = ordinal + 1
}

/** What somebody turns out to have done with their life, and what it is worth. */
enum class Tile(val deed: String, val worth: Int) {
    PRESIDENT("Become President", 250_000),
    PEACE("Nobel Peace Prize", 250_000),
    POLLUTION("Solution to Pollution", 250_000),
    COLD("Cure the Common Cold", 200_000),
    ENERGY("Find New Energy Source", 200_000),
    SPECIES("Save Endangered Species", 200_000),
    TEACHING("Create New Teaching Method", 200_000),
    SYMPHONY("Compose a Symphony", 150_000),
    DERBY("Family Horse Wins Derby", 150_000),
    MASTERPIECE("Paint a Masterpiece", 150_000),
    TOY("Toy Invention Sells Big", 150_000),
    NOVEL("Write Great American Novel", 150_000),
    COMPUTER("Design New Computer", 100_000),
    PLANET("Discover New Planet", 100_000),
    HUMANITARIAN("Humanitarian Award", 100_000),
    LIFETIME("Lifetime Achievement Award", 100_000),
    HEALTH_FOOD("Open Health Food Chain", 100_000),
    PULITZER("Pulitzer Prize", 100_000),
    MOUSETRAP("Build Better Mousetrap", 50_000),
    EVEREST("Climb Mt. Everest", 50_000),
    ICE_CREAM("Invent New Ice Cream Flavor", 50_000),
    SPORT("Invent New Sport", 50_000),
    MILE("Run World Record Mile", 50_000),
    CHANNEL("Swim English Channel", 50_000),
    DANCE("Win Dance Contest", 50_000),
}
