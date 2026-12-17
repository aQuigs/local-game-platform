package com.sqftware.gamenight.games.life

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Rider
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.settled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LifeRulesTest {
    private val ann = Seat(0)
    private val bea = Seat(1)
    private val cal = Seat(2)

    private val couple = listOf(Rider.PINK, Rider.BLUE)

    private fun spot(words: String) = Road.spaces.indexOfFirst { it.words.startsWith(words) }.also { assertTrue(words, it >= 0) }

    private fun working(spot: Int, career: Career, salary: Salary, cash: Int = 100_000) = Player(cash, spot = spot, riders = couple, career = career, salary = salary)

    /** Ann is to spin, with the others behind her. */
    private fun midway(vararg others: Player = arrayOf(working(spot("Rent"), Career.ARTIST, Salary.THIRTY)), off: RuleOption<Boolean>? = null, change: Player.() -> Player = { this }): LifeState {
        val rules = if (off == null) Rules.DEFAULT else Rules.DEFAULT.with(off, false)
        val mover = working(spot("Adopt a pet"), Career.SALESPERSON, Salary.FIFTY).change()

        return Life.start(others.size + 1, rules, seed = 1).copy(players = listOf(mover) + others, turn = ann, todo = listOf(Task.Spin(first = true)))
    }

    private fun LifeState.at(words: String) = changed(turn) { copy(spot = spot(words)) }.copy(todo = listOf(Task.Land))

    /** With the mover's car on a space, once nothing more happens by itself. */
    private fun LifeState.landedOn(words: String) = Life.settled(at(words))

    private fun LifeState.driving(spaces: Int) = Life.settled(copy(todo = listOf(Task.Drive(spaces))))

    private fun LifeState.making(move: Move, seat: Seat = turn) = Life.making(this, seat, move)

    private fun LifeState.says(seat: Seat = turn) = Life.legalMoves(this, seat).mapNotNull { (it as? Move.Say)?.word }

    private fun LifeState.picks() = Life.legalMoves(this, turn).mapNotNull { (it as? Move.Flip)?.from }

    private fun pick(print: Print) = Piles.of(print).let { Move.Flip(it, it, "Choose") }


    private fun Player.worth() = cash - loans * LOAN

    /** One whose next spin is [number]. */
    private fun LifeState.about(number: Int) = generateSequence(1L) { it + 1 }.map { copy(seed = it) }.first { Life.play(it, it.turn, Say.spin).spun == number }

    @Test
    fun theRoadIsAsItIsOnTheBoard() {
        assertEquals(149, Road.spaces.size)
        assertEquals(listOf("Family checkups", "Buy big screen TV"), Road.after(spot("House flooded")).map { Road.spaces[it].words.substringBefore('.') })
        assertEquals(Road.after(spot("Return lost")), Road.after(spot("Car stolen")))
        assertEquals(Road.after(spot("Tax refund")), Road.after(spot("Find buried") + 1))
        assertEquals(Road.after(spot("JOB SEARCH")), Road.after(spot("Raffle prize")))
        assertEquals(0, Road.left(Road.retirement))

        val reached = generateSequence(setOf(Road.college, Road.career)) { spots -> spots + spots.flatMap(Road::after) }.zipWithNext().first { (these, next) -> these == next }.first
        assertEquals(Road.spaces.indices.toSet(), reached)
    }

    @Test
    fun aCareerStartsWithOneThatTakesNoDegreeAndASalary() {
        val start = Life.start(2, Rules.DEFAULT, seed = 1)
        val started = start.making(Say.blue).making(Say.career)

        assertEquals(listOf(Rider.BLUE), started.mover.riders)
        assertFalse(checkNotNull(started.mover.career).needsDegree)
        assertTrue(started.mover.salary != null)
        assertEquals(10_000, started.mover.cash)
        assertEquals(Task.Spin(first = true), started.task)
    }

    @Test
    fun collegeCostsTwoLoansAndEndsWithThreeCardsToPickFrom() {
        val start = Life.start(2, Rules.DEFAULT, seed = 1)
        val enrolled = start.making(Say.pink).making(Say.college)
        assertEquals(10_000 to 2, enrolled.mover.run { cash to loans })
        assertNull(enrolled.mover.career)

        val searching = enrolled.landedOn("JOB SEARCH")
        val jobs = (searching.task as Task.PickJob).drawn
        assertEquals(3, searching.picks().size)

        val hired = searching.making(pick(jobs.first().print))
        assertEquals(jobs.first(), hired.mover.career)
        assertTrue((hired.task as Task.PickJob).drawn.all { it is Salary })
    }

    @Test
    fun aPayDayPaysWhoeverLandsOnItOrPassesIt() {
        val before = midway { copy(spot = spot("Lost!") + 5) }
        assertEquals("Don't drink and drive.", Road.spaces[before.mover.spot!!].words)

        assertEquals(150_000, before.driving(1).player(ann).cash)
        assertEquals(150_000, before.driving(2).player(ann).cash)
    }

    @Test
    fun everyoneStopsAtARedSpaceAndSpinsAgain() {
        val married = midway { copy(spot = spot("Flat tire"), riders = couple.take(1)) }.driving(9)
        assertEquals(Task.PickPeg, married.task)
        assertEquals("GET MARRIED", Road.spaces[married.mover.spot!!].words)

        val settled = married.making(Say.blue)
        assertEquals(couple.take(1) + Rider.BLUE, settled.mover.riders)
        assertEquals(1, settled.mover.tiles.size)
        assertEquals(Task.Spin(), settled.task)
    }

    @Test
    fun aTakenSpaceIsDrivenPast() {
        val taken = midway(working(spot("Birthday"), Career.ARTIST, Salary.THIRTY))

        assertEquals(spot("Ski accident"), taken.driving(2).player(ann).spot)
    }

    @Test
    fun theRoadForksWhereItsDriverLikes() {
        val flooded = midway { copy(spot = spot("House flooded") - 1, policies = setOf(Policy.HOME)) }.driving(3)
        assertEquals(Task.Turn(2), flooded.task)
        assertEquals(listOf("Family checkups", "Buy big screen TV"), flooded.says())

        assertEquals(spot("Family checkups") + 1, flooded.making(Say.turn(spot("Family checkups"))).player(ann).spot)
    }

    @Test
    fun aSpaceWithACareerPaysWhoeverHasIt() {
        val doctor = midway(working(spot("Rent"), Career.DOCTOR, Salary.THIRTY)).landedOn("Ski accident")
        assertEquals(listOf(95_000, 105_000), doctor.players.map { it.cash })

        val bank = midway().landedOn("Ski accident")
        assertEquals(listOf(95_000, 100_000), bank.players.map { it.cash })

        val own = midway { copy(career = Career.DOCTOR) }.landedOn("Ski accident")
        assertEquals(listOf(100_000, 100_000), own.players.map { it.cash })
    }

    @Test
    fun nobodyIsPaidForACareerTheyHaveRetiredFrom() {
        val retired = working(0, Career.DOCTOR, Salary.THIRTY).copy(spot = null, estate = Estate.COUNTRYSIDE)

        assertEquals(listOf(95_000, 100_000), midway(retired).landedOn("Ski accident").players.map { it.cash })
    }

    @Test
    fun taxesAreByTheSalary() {
        val accountant = working(spot("Rent"), Career.ACCOUNTANT, Salary.THIRTY)

        assertEquals(listOf(80_000, 120_000), midway(accountant).landedOn("Taxes due").players.map { it.cash })
    }

    @Test
    fun whatIsInsuredCostsNothing() {
        assertEquals(90_000, midway().landedOn("Car accident").player(ann).cash)
        assertEquals(100_000, midway { copy(policies = setOf(Policy.CAR)) }.landedOn("Car accident").player(ann).cash)
    }

    @Test
    fun whatIsForChildrenCostsSoMuchForEach() {
        val family = midway { copy(riders = couple + couple + Rider.PINK) }

        assertEquals(85_000, family.landedOn("Day care").player(ann).cash)
        assertEquals(100_000, midway().landedOn("Day care").player(ann).cash)
    }

    @Test
    fun theBankLendsWhatSomeoneIsShortOf() {
        val broke = midway { copy(cash = 5_000) }.landedOn("Have tattoos").player(ann)

        assertEquals(5 to 5_000, broke.run { loans to cash })
    }

    @Test
    fun aLoanIsPaidOffBeforeASpinOrOnRetiring() {
        val owing = midway { copy(loans = 2) }
        assertEquals(1 to 75_000, owing.making(Say.repay).mover.run { loans to cash })
        assertFalse("Pay off a loan" in owing.changed(ann) { copy(cash = 24_000) }.says())

        assertEquals(0 to 50_000, owing.landedOn("RETIRE").mover.run { loans to cash })
        assertEquals(0 to -20_000, owing.changed(ann) { copy(cash = 30_000) }.landedOn("RETIRE").mover.run { loans to cash })
    }

    @Test
    fun onlyOneStockIsBoughtAndItPaysWheneverItsNumberIsSpun() {
        val shopping = midway().making(Say.buy)
        assertEquals(listOf(Print.CAR_INSURANCE, Print.STOCK_1), listOf(0, 1).map { index -> Print.entries.first { Piles.of(it) == shopping.picks()[index] } })

        val invested = shopping.making(pick(Print.STOCK_4))
        assertEquals(50_000, invested.mover.cash)
        assertFalse(Piles.of(Print.STOCK_5) in invested.making(Say.buy).picks())
        assertEquals("buys stock 4 for $50,000", invested.notice?.text)

        val spun = Life.play(invested.copy(turn = bea).about(4), bea, Say.spin).let { checkNotNull(Life.onward(it)) }
        assertEquals(60_000, spun.player(ann).cash)
    }

    @Test
    fun aStockThatTakesLoansIsAskedAboutFirst() {
        val asked = midway { copy(cash = 10_000) }.making(Say.buy).making(pick(Print.STOCK_5))
        assertEquals(listOf(Say.back.word, "Borrow $40,000"), asked.says())
        assertEquals(10_000 to 0, asked.mover.run { cash to loans })
        assertEquals(Task.Shop, asked.making(Say.back).task)

        val bought = asked.making(Say.borrow(40_000))
        assertEquals(0 to 2, bought.mover.run { cash to loans })
        assertEquals(setOf(Stock.FIVE), bought.mover.stocks)
        assertEquals("buys stock 5 for $50,000, with 2 loans", bought.notice?.text)
        assertEquals(Task.Spin(first = true), bought.task)
    }

    /** The officer's ticket money may come in meanwhile. */
    @Test
    fun whatNoLongerTakesALoanIsBoughtOutright() {
        val asked = midway { copy(cash = 45_000) }.making(Say.buy).making(pick(Print.STOCK_5))
        val paid = asked.changed(ann) { copy(cash = 50_000) }

        assertEquals(listOf(Say.back.word, "Buy"), paid.says())
        assertEquals(0 to 0, paid.making(Say.buy).mover.run { cash to loans })
    }

    @Test
    fun insuranceThatTakesALoanIsAskedAboutFirst() {
        val car = midway { copy(cash = 0) }.making(Say.buy).making(pick(Print.CAR_INSURANCE))
        assertEquals(listOf(Say.back.word, "Borrow $20,000"), car.says())
        assertEquals("insures their car for $10,000, with a loan", car.making(Say.borrow(20_000)).notice?.text)

        val home = midway { copy(cash = 0, home = Home.VICTORIAN) }.copy(todo = listOf(Task.InsureHome, Task.Spin()))
        val asked = home.making(Say.insure(50_000))
        assertEquals(Task.InsureHome, asked.making(Say.back).task)

        val insured = asked.making(Say.borrow(60_000))
        assertEquals(setOf(Policy.HOME), insured.mover.policies)
        assertEquals(Task.Spin(), insured.task)
    }

    @Test
    fun theCarThatMovedLastGlowsUntilAnotherMoves() {
        fun LifeState.glowing() = Life.view(this, bea).piles.filter { it.glow.isNotEmpty() }.map { it.id }
        val moved = midway().driving(1)

        assertEquals(0, midway().glowing().size)
        assertEquals(listOf(Piles.space(checkNotNull(moved.player(ann).spot))), moved.copy(turn = bea).glowing())
    }

    @Test
    fun aStockIsGivenOrLost() {
        val zooming = midway { copy(stocks = setOf(Stock.ONE)) }.landedOn("Stock market zooms")
        assertEquals(setOf(Stock.ONE, Stock.SIX), zooming.making(pick(Print.STOCK_6)).player(ann).stocks)

        assertEquals(emptySet<Stock>(), midway { copy(stocks = setOf(Stock.ONE)) }.landedOn("Stock market slumps").player(ann).stocks)

        val slumping = midway { copy(stocks = setOf(Stock.ONE, Stock.SIX)) }.landedOn("Stock market slumps")
        assertEquals(setOf(Stock.SIX), slumping.making(pick(Print.STOCK_1)).player(ann).stocks)
    }

    @Test
    fun theOfficerCallsOutATenBeforeTheNextSpin() {
        val officer = working(spot("Rent"), Career.POLICE_OFFICER, Salary.THIRTY)
        val speeding = Life.settled(Life.play(midway(officer).about(10), ann, Say.spin))
        assertEquals(ann, speeding.speeder)
        assertTrue("Speeding!" in speeding.says(bea))

        val caught = speeding.making(Say.speeding, bea)
        assertEquals(listOf(-TICKET, TICKET), caught.players.zip(speeding.players) { after, before -> after.worth() - before.worth() })
        assertFalse("Speeding!" in caught.says(bea))

        assertNull(Life.play(speeding.copy(turn = bea, todo = listOf(Task.Spin())), bea, Say.spin).speeder)
    }

    @Test
    fun aTenCostsTheSameUnaskedWhereNobodyHasToCallItOut() {
        val officer = working(spot("Rent"), Career.POLICE_OFFICER, Salary.THIRTY)
        val spinning = Life.play(midway(officer, off = Life.callingOut).about(10), ann, Say.spin)
        val stopped = checkNotNull(Life.onward(spinning))

        assertEquals(listOf(95_000, 105_000), stopped.players.map { it.cash })
        assertNull(stopped.speeder)
    }

    @Test
    fun aFineOnRetiringIsNotLent() {
        val officer = working(spot("Rent"), Career.POLICE_OFFICER, Salary.THIRTY)
        val retiring = midway(officer) { copy(cash = 30_000, loans = 2) }.copy(speeder = ann).landedOn("RETIRE")
        val caught = retiring.making(Say.speeding, bea)

        assertEquals(0 to -25_000, caught.player(ann).run { loans to cash })
    }

    @Test
    fun aCardThatWasDrawnIsPutAwayBeforeAnyoneSpins() {
        val shown = generateSequence(midway().at("Mid-life crisis")) { Life.onward(it) }.map { state -> Life.view(state, bea).piles.firstOrNull { it.id == Piles.middle }?.pieces?.single() }.toList()

        assertEquals(2, shown.filterIsInstance<PrintedCard>().distinct().size)
        assertNull(shown.last())
    }

    @Test
    fun onlyThoseBehindSpinAgain() {
        assertEquals(bea, midway().landedOn("Spin again").turn)

        val behind = midway(working(Road.retirement - 1, Career.ARTIST, Salary.THIRTY)).landedOn("Spin again")
        assertEquals(ann to Task.Spin(), behind.turn to behind.task)
    }

    @Test
    fun aTurnIsMissedOnce() {
        val lost = midway().landedOn("Lost!")
        assertTrue(lost.player(ann).losesTurn)

        val again = Life.settled(lost.copy(todo = emptyList()))
        assertEquals(bea, again.turn)
        assertFalse(again.player(ann).losesTurn)
    }

    @Test
    fun nightSchoolIsForThoseWhoWantIt() {
        val teacher = working(spot("Rent"), Career.TEACHER, Salary.THIRTY)
        val offered = midway(teacher).landedOn("Night school")
        assertEquals(Career.SALESPERSON, offered.making(Say.skip).player(ann).career)

        val learning = offered.making(Say.enroll)
        assertEquals(listOf(80_000, 120_000), learning.players.map { it.cash })
        assertEquals(2, learning.picks().size)
        assertTrue((learning.task as Task.PickJob).drawn.none { (it as Career).needsDegree })
        assertEquals(Career.SALESPERSON to Salary.FIFTY, learning.making(Say.keep).making(Say.keep).player(ann).run { career to salary })
    }

    @Test
    fun salariesAreTradedWithSomeoneStillWorking() {
        val retired = working(0, Career.DOCTOR, Salary.HUNDRED).copy(spot = null, estate = Estate.COUNTRYSIDE)
        val trading = midway(working(spot("Rent"), Career.ARTIST, Salary.NINETY), retired).landedOn("Trade salary")
        assertEquals(listOf(Move.Point(bea), Say.skip), Life.legalMoves(trading, ann))

        assertEquals(listOf(Salary.NINETY, Salary.FIFTY, Salary.HUNDRED), trading.making(Move.Point(bea)).players.map { it.salary })
    }

    @Test
    fun aHouseIsPaidForAndMayBeInsured() {
        val buying = midway().landedOn("BUY A HOUSE")
        val home = checkNotNull(buying.mover.home)
        assertEquals(100_000 - home.price, buying.mover.worth())

        val insured = buying.making(Say.insure(home.insurance))
        assertEquals(setOf(Policy.HOME), insured.mover.policies)
        assertEquals(buying.mover.worth() - home.insurance, insured.mover.worth())
        assertEquals(Task.Spin(), insured.task)
    }

    @Test
    fun onceTheTilesRunOutOneIsTakenFromSomeoneWhoseAreNotSafe() {
        val rich = working(spot("Rent"), Career.ARTIST, Salary.THIRTY).copy(tiles = listOf(Tile.DANCE))
        val safe = working(0, Career.DOCTOR, Salary.TWENTY).copy(spot = null, estate = Estate.COUNTRYSIDE, tiles = listOf(Tile.COLD))
        val taken = midway(rich, safe).copy(tiles = emptyList()).landedOn("Adopt a pet")
        assertEquals(listOf(1, 0, 1), taken.players.map { it.tiles.size })

        val two = midway(rich, rich.copy(career = Career.DOCTOR)).copy(tiles = emptyList()).landedOn("Adopt a pet")
        assertEquals(listOf(Move.Point(bea), Move.Point(cal)), Life.legalMoves(two, ann))

        assertEquals(listOf(0, 1), midway(rich, off = Life.takingTiles).copy(tiles = emptyList()).landedOn("Adopt a pet").players.map { it.tiles.size })
    }

    @Test
    fun aPensionPaysByAnotherSpin() {
        val pensioner = midway().landedOn("Pension").about(6)

        assertEquals(220_000, pensioner.making(Say.spin).player(ann).cash)
    }

    @Test
    fun theRichestAtMillionaireEstatesWinsItsTilesAndThenAllAreCounted() {
        val retired = listOf(300_000 to Estate.MILLIONAIRE, 200_000 to Estate.MILLIONAIRE, 900_000 to Estate.COUNTRYSIDE).map { (cash, estate) -> Player(cash, estate = estate, riders = couple) }
        val start = midway(retired[1], retired[2]) { retired[0] }.copy(todo = emptyList())
        val end = Life.settled(start)

        assertEquals(listOf(4, 0, 0), end.players.map { it.tiles.size })
        assertEquals(seats(3).sortedByDescending(end::worth), checkNotNull(end.outcome).places.map { it.single() })

        fun tied(seats: List<Seat>) = Life.settled(seats.fold(start) { state, seat -> state.changed(seat) { copy(cash = 300_000, estate = Estate.MILLIONAIRE) } })
        assertEquals(listOf(2, 2, 0), tied(listOf(bea)).players.map { it.tiles.size })
        assertEquals(listOf(1, 1, 1), tied(listOf(bea, cal)).players.map { it.tiles.size })
    }

    @Test
    fun countrysideAcresHasOneMoreTileEvenOnceTheyRunOut() {
        val retiring = midway().landedOn("RETIRE")
        val runOut = midway().changed(bea) { copy(tiles = listOf(Tile.DANCE)) }.copy(tiles = emptyList()).landedOn("RETIRE")

        assertEquals(1, retiring.making(Say.retire(Estate.COUNTRYSIDE)).player(ann).tiles.size)
        assertEquals(0, retiring.making(Say.retire(Estate.MILLIONAIRE)).player(ann).tiles.size)
        assertEquals(listOf(1, 0), runOut.making(Say.retire(Estate.COUNTRYSIDE)).players.map { it.tiles.size })
    }

    @Test
    fun nobodySeesWhatTheirTilesSayBeforeTheEnd() {
        val holding = midway { copy(tiles = listOf(Tile.PEACE)) }
        fun shown(state: LifeState) = seats(2).map { seat -> Life.view(state, seat).piles.single { it.id == Piles.tiles(ann) }.pieces.single() }

        assertEquals(listOf(null, null), shown(holding))
        assertTrue(shown(holding.copy(revealed = setOf(ann))).all { "$it".contains(Tile.PEACE.deed) })
    }

    @Test
    fun theWheelTellsNothingInWordsBeforeItStops() {
        val spinning = Life.play(midway().about(7), ann, Say.spin)
        val view = Life.view(spinning, bea)

        assertEquals("spins the wheel", view.notice?.text)
        assertEquals(1, view.piles.single { it.kind == PieceKind.SPINNER }.rolls.single())
        assertEquals("spins 7", Life.onward(spinning)?.notice?.text)
    }
}
