package com.sqftware.gamenight.games.life

import com.sqftware.gamenight.exact.atan2
import com.sqftware.gamenight.table.Rider
import kotlin.math.PI
import kotlin.math.roundToInt

/** What a space has whoever lands on it do. */
sealed interface Effect {
    /** Where a car stops, even with more of its spin to go. */
    sealed interface Stop : Effect

    /** Whoever lands there need not. */
    sealed interface Optional : Effect

    /** Paid by passing it, too. */
    data object PayDay : Effect

    data class Collect(val amount: Int) : Effect

    /** Goes [to] whoever has that career, else to the bank. Nothing is due with the policy that it is [unless]. */
    data class Pay(val amount: Int, val to: Career? = null, val perChild: Boolean = false, val unless: Policy? = null) : Effect

    data object TaxesDue : Effect

    /** Earns a LIFE tile. */
    data object GoodLife : Effect

    /** Earns a LIFE tile too. */
    data class Birth(val babies: List<Rider>) : Effect {
        constructor(vararg babies: Rider) : this(babies.toList())
    }

    data object LoseTurn : Effect

    /** For any but the one in the lead. */
    data object SpinAgain : Effect

    data object NewCareer : Effect

    data object StockGain : Effect

    data object StockLoss : Effect

    /** Pays by another spin. */
    data object Pension : Effect

    data object NightSchool : Optional

    data object SalaryTrade : Optional

    data object JobSearch : Stop

    data object Wedding : Stop

    data object HouseHunt : Stop

    data object Retirement : Stop

    /** Where a car is put down. */
    data object Start : Effect
}

/** A space with its [words], whose middle is at [column] and [row] of the board. */
data class Space(val column: Int, val row: Int, val words: String, val effect: Effect)

/** The road as the board of 1991 has it, where a car is on a space by its number. */
object Road {
    val spaces: List<Space> = listOf(
        Space(16, 49, "START COLLEGE", Effect.Start),
        Space(15, 38, "Scholarship! Collect $20,000", Effect.Collect(20_000)),
        Space(14, 33, "Buy books and supplies. Pay $5,000", Effect.Pay(5_000)),
        Space(8, 33, "Make new friends.", Effect.GoodLife),
        Space(6, 38, "Part-time job. Collect $5,000", Effect.Collect(5_000)),
        Space(7, 44, "Cram for exams. Lose next turn.", Effect.LoseTurn),
        Space(6, 49, "Study in Europe.", Effect.GoodLife),
        Space(6, 54, "Spring break in Florida. Pay $5,000", Effect.Pay(5_000)),
        Space(6, 59, "Dean's List!", Effect.GoodLife),
        Space(6, 65, "Write term paper. Lose next turn.", Effect.LoseTurn),
        Space(6, 70, "Graduation day!", Effect.GoodLife),
        Space(6, 75, "JOB SEARCH", Effect.JobSearch),

        Space(15, 57, "START CAREER", Effect.Start),
        Space(15, 66, "PAY DAY", Effect.PayDay),
        Space(15, 72, "Rent apartment. Pay $5,000", Effect.Pay(5_000)),
        Space(13, 79, "Raffle prize! Collect $10,000", Effect.Collect(10_000)),

        Space(7, 81, "PAY DAY", Effect.PayDay),
        Space(7, 88, "Adopt a pet.", Effect.GoodLife),
        Space(11, 92, "Lost! Lose next turn.", Effect.LoseTurn),
        Space(17, 93, "Birthday Party!", Effect.GoodLife),
        Space(23, 92, "Ski accident. Pay $5,000", Effect.Pay(5_000, to = Career.DOCTOR)),
        Space(28, 93, "Win marathon! Collect $10,000", Effect.Collect(10_000)),
        Space(32, 95, "Say NO to drugs.", Effect.GoodLife),
        Space(35, 91, "Don't drink and drive.", Effect.GoodLife),
        Space(31, 87, "PAY DAY", Effect.PayDay),
        Space(26, 84, "Flat tire. Lose next turn.", Effect.LoseTurn),
        Space(22, 78, "GET MARRIED", Effect.Wedding),
        Space(27, 72, "Wedding reception. Pay $10,000", Effect.Pay(10_000)),
        Space(34, 74, "Happy honeymoon!", Effect.GoodLife),
        Space(38, 77, "Buy furniture. Pay $10,000", Effect.Pay(10_000, to = Career.SALESPERSON)),
        Space(43, 81, "Car accident. Pay $10,000 if not insured.", Effect.Pay(10_000, unless = Policy.CAR)),
        Space(44, 86, "Move across country. Pay $10,000", Effect.Pay(10_000, to = Career.TRAVEL_AGENT)),
        Space(46, 92, "Night school. Pay $20,000", Effect.NightSchool),
        Space(51, 94, "PAY DAY", Effect.PayDay),
        Space(56, 91, "Taxes due.", Effect.TaxesDue),
        Space(57, 86, "Win lottery! Collect $50,000", Effect.Collect(50_000)),
        Space(57, 80, "Visit in-laws.", Effect.GoodLife),
        Space(57, 73, "BUY A HOUSE. Draw Deed", Effect.HouseHunt),
        Space(57, 67, "PAY DAY", Effect.PayDay),
        Space(57, 60, "\"You're fired!\" Start new career", Effect.NewCareer),
        Space(57, 54, "Baby boy!", Effect.Birth(Rider.BLUE)),
        Space(57, 48, "Furnish baby room. Pay $5,000", Effect.Pay(5_000, to = Career.SALESPERSON)),
        Space(57, 43, "Baby girl!", Effect.Birth(Rider.PINK)),
        Space(58, 37, "Win talent contest. Collect $10,000", Effect.Collect(10_000)),
        Space(60, 31, "PAY DAY", Effect.PayDay),
        Space(60, 25, "Twins!", Effect.Birth(Rider.PINK, Rider.BLUE)),
        Space(60, 20, "Box seats at World Series. Pay $20,000", Effect.Pay(20_000, to = Career.ATHLETE)),
        Space(62, 14, "Baby girl!", Effect.Birth(Rider.PINK)),
        Space(67, 11, "Attend Hollywood movie premiere. Pay $5,000", Effect.Pay(5_000, to = Career.SUPERSTAR)),
        Space(74, 10, "House flooded! Pay $40,000 if not insured.", Effect.Pay(40_000, unless = Policy.HOME)),

        Space(78, 16, "Family checkups. Pay $5,000", Effect.Pay(5_000, to = Career.DOCTOR)),
        Space(80, 21, "Trade salary card with any player.", Effect.SalaryTrade),
        Space(83, 26, "Baby boy!", Effect.Birth(Rider.BLUE)),
        Space(89, 26, "PAY DAY", Effect.PayDay),
        Space(95, 26, "Baby girl!", Effect.Birth(Rider.PINK)),
        Space(101, 26, "Tree falls on house. Pay $15,000 if not insured.", Effect.Pay(15_000, unless = Policy.HOME)),
        Space(107, 28, "Return lost wallet.", Effect.GoodLife),

        Space(81, 10, "Buy big screen TV. Pay $5,000", Effect.Pay(5_000, to = Career.SALESPERSON)),
        Space(88, 9, "Stock market zooms! Collect 1 stock.", Effect.StockGain),
        Space(95, 10, "Family picnic.", Effect.GoodLife),
        Space(103, 13, "Visit Mount Rushmore.", Effect.GoodLife),
        Space(110, 17, "PAY DAY", Effect.PayDay),
        Space(113, 23, "Car stolen! Pay $15,000 if not insured.", Effect.Pay(15_000, unless = Policy.CAR)),

        Space(113, 30, "Trade salary card with any player.", Effect.SalaryTrade),
        Space(110, 36, "Run for mayor.", Effect.GoodLife),
        Space(104, 39, "Vote!", Effect.GoodLife),
        Space(98, 40, "Baby boy!", Effect.Birth(Rider.BLUE)),
        Space(94, 44, "PAY DAY", Effect.PayDay),
        Space(94, 50, "Tropical vacation. Pay $25,000", Effect.Pay(25_000, to = Career.TRAVEL_AGENT)),
        Space(94, 56, "Night school. Pay $20,000", Effect.NightSchool),
        Space(95, 63, "Learn CPR.", Effect.GoodLife),
        Space(97, 68, "Art auction. Pay $20,000", Effect.Pay(20_000, to = Career.ARTIST)),
        Space(102, 73, "PAY DAY", Effect.PayDay),
        Space(107, 79, "Help out at Special Olympics.", Effect.GoodLife),
        Space(106, 85, "Win Beautiful Baby contest. Collect $10,000", Effect.Collect(10_000)),
        Space(102, 90, "Spin again if not in the lead.", Effect.SpinAgain),
        Space(96, 93, "Trade salary card with any player.", Effect.SalaryTrade),
        Space(89, 94, "Taxes due.", Effect.TaxesDue),
        Space(83, 94, "Lessons at Ace Tennis Camp. Pay $25,000", Effect.Pay(25_000, to = Career.ATHLETE)),
        Space(77, 94, "African safari. Pay $25,000", Effect.Pay(25_000, to = Career.TRAVEL_AGENT)),
        Space(71, 94, "PAY DAY", Effect.PayDay),
        Space(66, 93, "Stock market slumps. Return 1 stock.", Effect.StockLoss),
        Space(64, 89, "Be my Valentine!", Effect.GoodLife),
        Space(64, 83, "Day care. Pay $5,000 per child.", Effect.Pay(5_000, to = Career.TEACHER, perChild = true)),
        Space(64, 78, "Write best-seller. Collect $80,000", Effect.Collect(80_000)),
        Space(64, 72, "Adopt twins!", Effect.Birth(Rider.PINK, Rider.BLUE)),

        Space(63, 67, "Invest in Broadway play. Pay $15,000", Effect.Pay(15_000, to = Career.SUPERSTAR)),
        Space(64, 61, "PAY DAY", Effect.PayDay),
        Space(63, 56, "Join health club.", Effect.GoodLife),
        Space(64, 50, "Family portrait. Pay $35,000", Effect.Pay(35_000, to = Career.ARTIST)),
        Space(63, 45, "Trade salary card with any player.", Effect.SalaryTrade),
        Space(64, 39, "Buy sports car. Pay $25,000", Effect.Pay(25_000, to = Career.SALESPERSON)),
        Space(69, 39, "Tax refund! Collect $75,000", Effect.Collect(75_000)),

        Space(69, 70, "Host Police Charity Ball. Pay $15,000", Effect.Pay(15_000, to = Career.POLICE_OFFICER)),
        Space(70, 65, "PAY DAY", Effect.PayDay),
        Space(70, 59, "Find buried treasure! Collect $80,000", Effect.Collect(80_000)),
        Space(70, 54, "Taxes due.", Effect.TaxesDue),

        Space(70, 46, "PAY DAY", Effect.PayDay),
        Space(76, 47, "Give to Art Institute. Pay $25,000", Effect.Pay(25_000, to = Career.ARTIST)),
        Space(76, 52, "Recycle your trash.", Effect.GoodLife),
        Space(76, 58, "TV game show winner! Collect $95,000", Effect.Collect(95_000)),
        Space(76, 63, "Summer school. Pay $5,000 per child.", Effect.Pay(5_000, to = Career.TEACHER, perChild = true)),
        Space(76, 68, "Play a family game.", Effect.GoodLife),
        Space(77, 74, "Learn sign language.", Effect.GoodLife),
        Space(83, 74, "Buy cabin on lake. Pay $90,000", Effect.Pay(90_000)),
        Space(89, 75, "PAY DAY", Effect.PayDay),
        Space(89, 80, "Burglar! Pay $50,000 if not insured.", Effect.Pay(50_000, unless = Policy.HOME)),
        Space(84, 81, "Win Nobel Prize. Collect $100,000", Effect.Collect(100_000)),
        Space(80, 82, "Trade salary card with any player.", Effect.SalaryTrade),
        Space(80, 87, "Spring for gym equipment. Pay $30,000", Effect.Pay(30_000, to = Career.ATHLETE)),
        Space(85, 87, "Stock market slumps. Return 1 stock.", Effect.StockLoss),
        Space(91, 87, "Tornado tilts house! Pay $125,000 if not insured.", Effect.Pay(125_000, unless = Policy.HOME)),
        Space(95, 82, "PAY DAY", Effect.PayDay),
        Space(100, 78, "Moo-Shu flu attack! Pay $25,000", Effect.Pay(25_000, to = Career.DOCTOR)),
        Space(106, 67, "Taxes due.", Effect.TaxesDue),
        Space(112, 64, "Buy sailboat. Pay $30,000", Effect.Pay(30_000, to = Career.SALESPERSON)),
        Space(113, 58, "Sponsor Golf Tournament. Pay $35,000", Effect.Pay(35_000, to = Career.ATHLETE)),
        Space(113, 53, "Mid-life crisis. Start new career.", Effect.NewCareer),
        Space(113, 47, "Spin again if not in the lead.", Effect.SpinAgain),
        Space(113, 41, "PAY DAY", Effect.PayDay),
        Space(105, 33, "Produce rock video. Pay $100,000", Effect.Pay(100_000, to = Career.SUPERSTAR)),
        Space(98, 33, "Trade salary card with any player.", Effect.SalaryTrade),
        Space(91, 33, "Help the homeless.", Effect.GoodLife),
        Space(84, 32, "Spin again if not in the lead.", Effect.SpinAgain),
        Space(77, 30, "Have tattoos removed. Pay $100,000", Effect.Pay(100_000, to = Career.DOCTOR)),
        Space(74, 23, "College. Pay $50,000 per child.", Effect.Pay(50_000, to = Career.TEACHER, perChild = true)),
        Space(72, 17, "PAY DAY", Effect.PayDay),
        Space(67, 18, "Taxes due.", Effect.TaxesDue),
        Space(68, 25, "Spin again if not in the lead.", Effect.SpinAgain),
        Space(67, 32, "Visit war memorial.", Effect.GoodLife),
        Space(55, 32, "Sponsor an art exhibit. Pay $125,000", Effect.Pay(125_000, to = Career.ARTIST)),
        Space(49, 29, "Grand Canyon vacation.", Effect.GoodLife),
        Space(48, 22, "Trade salary card with any player.", Effect.SalaryTrade),
        Space(49, 17, "PAY DAY", Effect.PayDay),
        Space(50, 11, "Go fishing.", Effect.GoodLife),
        Space(47, 6, "Spin again if not in the lead.", Effect.SpinAgain),
        Space(41, 5, "Hire jockey for your racehorse. Pay $65,000", Effect.Pay(65_000, to = Career.ATHLETE)),
        Space(35, 5, "Take a hike!", Effect.GoodLife),
        Space(29, 5, "PAY DAY", Effect.PayDay),
        Space(24, 5, "Arbor Day! Plant a tree.", Effect.GoodLife),
        Space(18, 5, "Spin again if not in the lead.", Effect.SpinAgain),
        Space(12, 5, "Support wildlife fund.", Effect.GoodLife),
        Space(7, 8, "Tour Europe. Pay $45,000", Effect.Pay(45_000, to = Career.TRAVEL_AGENT)),
        Space(6, 13, "You're a grandparent!", Effect.GoodLife),
        Space(8, 19, "PAY DAY", Effect.PayDay),
        Space(14, 18, "Throw party for Grammy winners. Pay $35,000", Effect.Pay(35_000, to = Career.SUPERSTAR)),
        Space(17, 12, "Luxury cruise. Pay $55,000", Effect.Pay(55_000, to = Career.TRAVEL_AGENT)),
        Space(22, 12, "Pension. Collect $20,000 times spin.", Effect.Pension),
        Space(23, 20, "RETIRE. Go to Countryside Acres or Millionaire Estates", Effect.Retirement),
    )

    val college = spot("START COLLEGE")
    val career = spot("START CAREER")
    val retirement = spot(Effect.Retirement)

    /** Where the road does not go on to the space after. */
    private val turnings = mapOf(
        spot(Effect.JobSearch) to listOf(spot("Adopt a pet") - 1),
        spot("House flooded") to listOf(spot("Family checkups"), spot("Buy big")),
        spot("Return lost") to listOf(spot("Run for") - 1),
        spot("Adopt twins") to listOf(spot("Invest"), spot("Host Police")),
        spot("Tax refund") to listOf(spot("Give to") - 1),
        retirement to emptyList(),
    )

    /** The spaces after [spot], of which there are two where it forks. */
    fun after(spot: Int): List<Int> = turnings[spot] ?: listOf(spot + 1)

    /** How many spaces there are from [spot] to the last, by the shorter way. */
    fun left(spot: Int): Int = after(spot).minOfOrNull { left(it) + 1 } ?: 0

    /** Which way the road goes at each space, in degrees clockwise from straight up. Every view of every car asks. */
    private val headings = spaces.mapIndexed { spot, space ->
        val from = spaces.filterIndexed { before, _ -> spot in after(before) }.firstOrNull() ?: space
        val to = after(spot).firstOrNull()?.let(spaces::get) ?: space

        (atan2((to.column - from.column).toDouble(), (from.row - to.row).toDouble()) * 180 / PI).roundToInt().mod(360)
    }

    fun heading(spot: Int): Int = headings[spot]

    private fun spot(effect: Effect) = spaces.indexOfFirst { it.effect == effect }

    internal fun spot(words: String) = spaces.indexOf(spaces.first { it.words.startsWith(words) })
}
