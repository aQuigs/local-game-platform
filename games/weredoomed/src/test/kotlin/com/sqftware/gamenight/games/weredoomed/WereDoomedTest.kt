package com.sqftware.gamenight.games.weredoomed

import com.sqftware.gamenight.games.weredoomed.Token.INFLUENCE
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.settled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A round, the clock and the rocket. */
class WereDoomedTest {
    @Test
    fun whoeverTurnsTheHourglassFirstStarts() {
        val dealt = WereDoomed.start(5, Rules.DEFAULT, seed = 3)
        assertTrue(WereDoomed.isContested(dealt))
        assertEquals(null, WereDoomed.timer(dealt))

        assertEquals(Stage.Act(CORP, CORP), dealt.makes(CORP, WereDoomed.flip).stage)
    }

    @Test
    fun thereIsOneOfEachCivilizationAndNoMoreThanTwo() {
        val counts = (4..10).associateWith { players -> WereDoomed.start(players, Rules.DEFAULT, seed = 5).civilizations.groupingBy { it }.eachCount() }

        assertTrue(counts.getValue(4).keys.none { it == Civilization.TECHNOCRACY })
        for ((players, each) in counts) assertEquals("$players", List(players) { it % 5 }.groupingBy { it }.eachCount().values.sorted(), each.values.sorted())
    }

    @Test
    fun eachCivilizationIsBetterAtOneAction() {
        fun did(seat: Seat, action: Action, at: Seat? = null) = table().onTurn(seat).does(seat, action, at)

        assertEquals(listOf(12, 13), listOf(AUTO, TECH).map { did(it, Action.PRODUCE)[it].resources })
        assertEquals(listOf(11, 12), listOf(AUTO, THEO).map { did(it, Action.INDOCTRINATE)[it].influence })
        assertEquals(listOf(Purse(9, 11), Purse(10, 11)), listOf(AUTO, CORP).map { did(it, Action.PROPAGANDIZE, DEMO)[it] })
        assertEquals(listOf(Purse(12, 9), Purse(12, 10)), listOf(AUTO, DEMO).map { did(it, Action.INVADE, THEO)[it] })
        assertEquals(listOf(5, 2), listOf(AUTO, DEMO).map { did(it, Action.NUKE, THEO)[it].resources })
    }

    @Test
    fun nobodyDoesWhatTheyCannotPayFor() {
        val poor = table(purse = Purse())

        assertEquals(listOf(Action.PRODUCE, Action.INDOCTRINATE), poor.actions(AUTO))
        assertEquals("from someone with nothing", listOf(Action.PRODUCE, Action.INDOCTRINATE, Action.INVADE), poor.actions(DEMO))
    }

    @Test
    fun anEmptyBagGivesNothing() {
        val influence = table(purse = Purse(0, 20))

        assertEquals(Token.INFLUENCE.many, influence.purses.sumOf { it.influence })
        assertEquals(20, influence.does(AUTO, Action.INDOCTRINATE)[AUTO].influence)
    }

    @Test
    fun aNukeTakesFiveSecondsToLandAndTakesAllThatTheyHave() {
        val launched = table().dealt(Event.SABOTAGE, DEMO).does(AUTO, Action.NUKE, DEMO)
        assertTrue(DEMO in launched.passing(4).living)

        val landed = launched.passing(5)
        assertFalse(DEMO in landed.living)
        assertEquals(Purse(), landed[DEMO])
        assertTrue(Event.SABOTAGE in landed.deck)
        assertEquals(emptyList<Move>(), landed.moves(DEMO))
        assertEquals("the next plays on", Stage.Act(CORP, AUTO), landed.stage)
    }

    @Test
    fun whoeverContributesTheMostGetsTheCoinAndAnEvent() {
        val open = table().run { everyone.fold(this) { state, seat -> state.does(seat, Action.INDOCTRINATE) } }
        assertTrue(open.stage is Stage.Contribute)

        val given = open.makes(DEMO, WereDoomed.contributing(3)).passing(4).makes(THEO, WereDoomed.contributing(2)).makes(THEO, WereDoomed.contributing(2))
        assertEquals(57, given.project)
        assertTrue("until nobody has for a while", given.passing(4).stage is Stage.Contribute)

        val won = given.passing(5)
        assertEquals(Stage.Draw, won.stage)
        assertEquals(THEO, won.coin)
        assertEquals(13, won[THEO].influence)
        assertEquals(listOf(THEO), won.everyone.filter { WereDoomed.draw in won.moves(it) })
    }

    @Test
    fun aRoundInWhichNobodyContributesBringsNoEvent() {
        val next = table().copy(stage = Stage.Contribute()).passing(8)

        assertEquals(Stage.Act(AUTO, AUTO), next.stage)
        assertEquals(2, next.round)
    }

    @Test
    fun aTieIsVotedOnUntilSomeoneWins() {
        val tied = table().copy(stage = Stage.Contribute()).makes(DEMO, WereDoomed.contributing(2)).makes(CORP, WereDoomed.contributing(2)).passing(5)
        assertEquals(listOf(DEMO, CORP).map(Move::Point), tied.moves(THEO).filterIsInstance<Move.Point>())

        val even = tied.copy(asks = tied.asks.map { (it as Ask.Pick).copy(of = setOf(AUTO, THEO)) }).points(AUTO, DEMO).points(THEO, CORP)
        assertEquals("again", 1, (even.asks.last() as Ask.Pick).tied)
        assertEquals(DEMO, even.points(AUTO, DEMO).points(THEO, DEMO).passing(2).coin)
    }

    @Test
    fun whoeverHoldsEveryoneUpIsCountedOutFromTen() {
        val counted = table().passing(DoomedState.PATIENCE).makes(DEMO, WereDoomed.countDown)

        assertFalse(AUTO in counted.passing(10).living)
        assertTrue("acts just in time", AUTO in counted.passing(9).does(AUTO, Action.PRODUCE).passing(5).living)
        assertTrue("nobody counts themselves down", WereDoomed.countDown !in table().passing(DoomedState.PATIENCE).moves(AUTO))
        assertTrue("nor anyone who has just been asked", WereDoomed.countDown !in table().moves(DEMO))
        assertTrue("even as another has taken long", WereDoomed.countDown !in counted.passing(10).also { assertEquals(setOf(DEMO), it.deciding) }.moves(CORP))
    }

    @Test
    fun whoeverIsAskedSomethingElseIsNotCountedDownForIt() {
        val counted = table().drawn(Event.BLOCKADE).points(AUTO, DEMO).onTurn(AUTO).passing(DoomedState.PATIENCE).makes(THEO, WereDoomed.countDown).passing(8)
        val charged = counted.makes(CORP, Move.PointAt(WereDoomed.before(DEMO), 0, word = "Caught!"))

        assertTrue(AUTO in charged.deciding)
        assertEquals(charged.asks, charged.passing(DoomedState.PATIENCE).asks)
    }

    @Test
    fun whatAnyoneCouldAnswerIsDroppedAndNobodyIsOut() {
        val duel = table().drawn(Event.GLADIATORIAL_COMBAT).points(AUTO, DEMO)

        assertFalse("a thumb war takes a while", WereDoomed.countDown in duel.moves(THEO))
        val counted = duel.passing(DoomedState.SLOW).makes(THEO, WereDoomed.countDown).passing(10)
        assertEquals(5, counted.living.size)
        assertTrue(counted.asks.isEmpty())
    }

    @Test
    fun whoeverCountsToSixtyIsNotHurried() {
        val slow = table().copy(laid = listOf(Laid(Event.RED_TAPE, DEMO, 1, before = AUTO)))

        assertFalse(WereDoomed.countDown in slow.moves(DEMO))
        assertTrue(WereDoomed.countDown in slow.passing(DoomedState.SLOW).moves(DEMO))
    }

    @Test
    fun aVoteIsSecretUntilEveryoneHasPointed() {
        val voting = table().drawn(Event.FAREWELL_TO_ARMS)

        assertEquals(voting.seenBy(THEO).copy(notice = null), voting.points(AUTO, DEMO).points(CORP, AUTO).seenBy(THEO).copy(notice = null))
    }

    @Test
    fun atTheEndOfTimeOnlyAnEventIsFinished() {
        val nuke = table(left = 3).does(AUTO, Action.NUKE, DEMO).passing(3)
        assertTrue("never lands", DEMO in nuke.living)
        assertTrue(nuke.stage is Stage.Board)

        val choosing = table(left = 3).drawn(Event.CATASTROPHIC_MELTDOWN).passing(3)
        assertEquals(20, choosing.says(AUTO, "Remove 30").project)
        assertTrue("nobody is unanimous in time", table(left = 3).drawn(Event.UNITED_FRONT).passing(3).stage is Stage.Board)
        assertTrue("whoever still has to choose can be counted out", WereDoomed.countDown in choosing.moves(DEMO))
    }

    // Boarding

    private fun rocket(project: Int, vararg influence: Int) = influence.foldIndexed(table(project = project, purse = Purse())) { index, state, many -> state.having(Seat(index), influence = many) }

    private fun DoomedState.with(event: Event, by: Seat = AUTO, before: Seat? = null) = copy(deck = deck - event, laid = laid + Laid(event, by, round, before))

    @Test
    fun theProjectMakesSeats() {
        val seats = mapOf(39 to 0, 40 to 1, 49 to 1, 50 to 2, 129 to 9, 130 to 10)

        assertEquals(seats, seats.mapValues { (project) -> table(project = project).built })
    }

    @Test
    fun seatsGoByInfluenceThenResourcesThenAVote() {
        assertEquals(listOf(CORP, AUTO, TECH), rocket(60, 5, 1, 9, 2, 3).boarded().seated)
        assertEquals(listOf(CORP, TECH), rocket(50, 5, 1, 9, 2, 5).having(TECH, resources = 1).boarded().seated)

        val tied = rocket(50, 5, 1, 9, 2, 5).boarded()
        assertEquals(setOf(Option.Who(AUTO), Option.Who(TECH)), (tied.asks.single() as Ask.Pick).options.toSet())
        val again = listOf(AUTO, DEMO).fold(tied.copy(asks = tied.asks.map { (it as Ask.Pick).copy(of = setOf(AUTO, DEMO)) })) { state, seat -> state.points(seat, if (seat == AUTO) AUTO else TECH) }
        val twice = again.points(AUTO, AUTO).points(DEMO, TECH)
        assertEquals("nearest clockwise from the first", listOf(CORP, TECH), WereDoomed.settled(twice).seated)

        assertEquals("with room for all, nobody has to vote", 5, rocket(80, 1, 1, 1, 1, 1).boarded().seated.size)
    }

    @Test
    fun theRichestAreVotedOnToo() {
        val tied = rocket(project = 40, 1, 3, 3).run { listOf(AUTO, DEMO, CORP).fold(this) { state, seat -> state.having(seat, resources = 9) } }.with(Event.ONE_PERCENT).boarded()

        assertEquals(setOf(DEMO, CORP), tied.asks.single().let { it as Ask.Pick }.options.map { (it as Option.Who).seat }.toSet())
    }

    @Test
    fun whoeverIsGoneBeforeItFliesLeavesTheirSeat() {
        val boarding = rocket(project = 50, 9, 8, 7).with(Event.POPULATION_CONTROL).run { copy(stage = Stage.Board(2, seated = listOf(AUTO, DEMO))) }

        assertEquals(listOf(DEMO), (boarding.eliminating(AUTO).stage as Stage.Board).seated)
    }

    @Test
    fun noFingerIsAskedForOnceTheTimeIsUp() {
        val mined = table(left = 1).copy(laid = listOf(Laid(Event.MINEFIELD, DEMO, 1, before = AUTO)))

        assertTrue(AUTO in mined.passing(30).living)
    }

    @Test
    fun costsComeOffTheProjectFirst() {
        assertEquals(1, rocket(60, 5, 4, 3, 2, 1).with(Event.INFLATION).boarded().seated.size)
        assertEquals(2, rocket(60, 5, 4, 3, 2, 1).with(Event.UNEXPECTED_COSTS).boarded().seated.size)
        assertEquals(2, rocket(130, 5, 4, 3, 2, 1).with(Event.MAX_CAPACITY).boarded().seated.size)
    }

    @Test
    fun otherOrdersOfBoarding() {
        assertEquals(listOf(TECH, THEO), rocket(50, 5, 4, 3, 2, 1).with(Event.CHAOS).boarded().seated)
        assertEquals(listOf(TECH, AUTO), rocket(50, 5, 4, 3, 2, 1).having(TECH, resources = 4).with(Event.ONE_PERCENT).boarded().seated)

        val chosen = rocket(50, 5, 4, 3, 2, 1).with(Event.EXECUTOR, before = THEO).boarded().points(THEO, TECH)
        assertEquals(listOf(TECH), WereDoomed.settled(WereDoomed.settled(chosen).says(THEO, "Nobody else")).seated)
    }

    @Test
    fun alliesAreSavedTogetherAndEnemiesNever() {
        assertEquals(listOf(DEMO, CORP), rocket(50, 5, 4, 3, 2, 1).with(Event.FORM_AN_ALLIANCE, before = TECH).boarded().seated)
        assertEquals("with room for both", listOf(AUTO, DEMO, CORP, THEO, TECH), rocket(80, 5, 4, 3, 2, 1).with(Event.FORM_AN_ALLIANCE, before = TECH).boarded().seated)
        assertEquals(listOf(CORP, THEO), rocket(50, 5, 4, 3, 2, 1).with(Event.SWORN_ENEMIES, before = DEMO).boarded().seated)
        assertEquals("the ally of one who can't board", listOf(DEMO, CORP), rocket(50, 5, 4, 3, 2, 1).with(Event.FORM_AN_ALLIANCE, before = TECH).with(Event.DEATH_BY_COMMITTEE, before = TECH).boarded().seated)
    }

    @Test
    fun theFirstAboardThrowsOneOverboardWithTheirAlly() {
        val throwing = rocket(80, 5, 4, 3, 2, 1).with(Event.POPULATION_CONTROL).with(Event.FORM_AN_ALLIANCE, by = CORP, before = TECH).boarded()

        assertEquals(listOf(AUTO, DEMO, THEO), throwing.points(AUTO, CORP).run { seated })
    }

    @Test
    fun aRocketWithNobodyAboardIsAWinForTheOrderAlone() {
        val none = rocket(30, 5, 4, 3, 2, 1)
        assertEquals("nobody won", 1, checkNotNull(WereDoomed.outcome(none.boarded())).places.size)

        assertEquals(setOf(CORP), none.with(Event.SACRED_CATACLYSM, by = CORP, before = CORP).boarded().run { winners(stage as Stage.Over) })
        assertEquals(setOf(AUTO), rocket(40, 5, 4, 3, 2, 1).with(Event.SACRED_CATACLYSM, by = CORP, before = CORP).boarded().run { winners(stage as Stage.Over) })
    }

    @Test
    fun everyoneSeatedWinsAndTheRestLose() {
        val outcome: Outcome = checkNotNull(WereDoomed.outcome(rocket(50, 5, 4, 3, 2, 1).boarded()))

        assertEquals(listOf(setOf(AUTO, DEMO), setOf(CORP, THEO, TECH)), outcome.places.map { it.toSet() })
    }

    @Test
    fun aFingerHasTimeToFindItsButtonOnceTheGameGoesOn() {
        val held = table().copy(laid = listOf(Laid(Event.MINEFIELD, DEMO, 1, AUTO, held = true)))
        val resumed = WereDoomed.resumed(held)

        assertTrue(AUTO in resumed.passing(9).living)
        assertFalse(AUTO in resumed.passing(10).living)
    }

    @Test
    fun aWholeMatchIsTimedByTheHost() {
        val match = Match.start(WereDoomed, 4, Rules.DEFAULT, seed = 2)
        val going = checkNotNull(match.play(Seat(0), WereDoomed.flip, match.version))

        assertEquals(899, going.timeUp().state.left)
        assertEquals(seats(4), going.seats)
        assertEquals(0, going.state[Seat(1)][INFLUENCE])
    }

    @Test
    fun aTokenIsShownToGoAtOnceButToWhoeverCantHaveIt() {
        val giving = table().run { copy(laid = listOf(Laid(Event.COVER_UP, DEMO, round, before = DEMO)), asks = listOf(Ask.Tokens(Case(Event.BOYCOTT, AUTO), Way.GIVE, mapOf(AUTO to 1), living.toSet()))) }
        val shown = giving.moves(AUTO).filterIsInstance<Move.Play>().filter { it.from.seat == AUTO && it.to.seat != null }.partition { WereDoomed.showsAtOnce(it, WereDoomed.view(giving, AUTO)) }

        assertEquals(listOf(WereDoomed.tokens(DEMO, INFLUENCE)), shown.second.map { it.to })
        assertEquals(7, shown.first.size)
    }
}
