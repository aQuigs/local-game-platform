package com.sqftware.gamenight.games.weredoomed

import com.sqftware.gamenight.games.weredoomed.Token.INFLUENCE
import com.sqftware.gamenight.games.weredoomed.Token.RESOURCE
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the events that are read aloud do, each drawn by the first player unless it says otherwise. */
class PublicTest {
    private fun DoomedState.influence() = living.map { this[it].influence }
    private fun DoomedState.resources() = living.map { this[it].resources }
    private fun DoomedState.onTurn(seat: Seat) = copy(stage = Stage.Act(seat, seat), asks = emptyList())
    private fun DoomedState.can(seat: Seat, action: Action) = action in onTurn(seat).actions(seat)

    @Test
    fun whoeverHasToChooseEitherPaysOrTheProjectDoes() {
        val meltdown = table().drawn(Event.CATASTROPHIC_MELTDOWN)
        assertEquals(20, meltdown.says(AUTO, "Remove 30").project)
        assertFalse(AUTO in meltdown.says(AUTO, "Be eliminated").living)

        val fuel = table().drawn(Event.OUT_OF_FUEL)
        assertEquals(35, fuel.says(AUTO, "Remove 15").project)
        assertFalse(fuel.says(AUTO, "Never Produce").can(AUTO, Action.PRODUCE))
        assertTrue(fuel.says(AUTO, "Never Produce").can(DEMO, Action.PRODUCE))

        val flaw = table().drawn(Event.COVER_UP)
        assertEquals(30, flaw.says(AUTO, "Remove 20").project)
        assertEquals("for good", 0, flaw.says(AUTO, "Have zero Influence").onTurn(AUTO).does(AUTO, Action.INDOCTRINATE)[AUTO].influence)

        val portal = table().drawn(Event.PORTAL_TO_HELL)
        assertEquals(listOf(37, 16), portal.says(AUTO, "Remove 13").run { listOf(project, this[AUTO].influence) })
        val opened = portal.says(AUTO, "Take 8 and Nuke")
        assertEquals(listOf(42, 18), listOf(opened.project, opened[AUTO].resources))
        assertEquals(listOf(Action.NUKE), opened.actions(AUTO))
        assertTrue("who can't pay for one acts as they like", opened.having(AUTO, resources = 4).can(AUTO, Action.PRODUCE))
    }

    @Test
    fun aStrikeLastsOneRound() {
        val struck = table().drawn(Event.STRIKE)

        assertEquals(0, struck.says(AUTO, "Discard all Influence")[AUTO].influence)
        val next = struck.says(AUTO, "Let them strike")
        assertFalse(next.can(TECH, Action.PRODUCE))
        assertTrue(next.nextRound().can(TECH, Action.PRODUCE))
    }

    @Test
    fun wordsThatAreCaughtCostInfluence() {
        for ((event, costs) in listOf(Event.RIGHTFUL_ADDRESS to 2, Event.DECORUM_IN_THE_FORUM to 1, Event.ARMCHAIR_CRITIC to 1)) {
            val caught = table().drawn(event).makes(DEMO, Move.PointAt(WereDoomed.inForce, 0, word = "Caught!")).points(DEMO, THEO)

            assertEquals("$event", 10 - costs, caught[THEO].influence)
            assertTrue(caught.isUp(event))
        }
    }

    @Test
    fun whatAPlayerMayNotDoIsHeldAgainstThem() {
        fun caught(event: Event, by: Seat = CORP) = table().drawn(event).points(AUTO, DEMO).makes(by, Move.PointAt(WereDoomed.before(DEMO), 0, word = "Caught!"))

        assertEquals(0, caught(Event.AT_ATTENTION)[DEMO].influence)
        assertFalse(DEMO in caught(Event.BLOCKADE).says(THEO, "Guilty").living)
        assertTrue("nobody bears them out", DEMO in caught(Event.BLOCKADE).says(THEO, "Not guilty").living)
        assertEquals(Purse(), caught(Event.RED_TAPE).says(THEO, "Guilty")[DEMO])
        assertFalse("who owns up needs nobody else", DEMO in caught(Event.BLOCKADE, by = DEMO).living)

        val touched = caught(Event.RESOURCES_FROM_CHERNOBYL)
        assertFalse(THEO in touched.points(CORP, THEO).says(TECH, "Guilty").living)
        assertFalse(DEMO in touched.points(CORP, DEMO).says(TECH, "Guilty").living)
    }

    @Test
    fun theHeadIsHeavy() {
        val balanced = table().drawn(Event.HEAVY_IS_THE_HEAD)
        assertEquals(13, balanced[AUTO].influence)

        val fell = balanced.makes(DEMO, Move.PointAt(WereDoomed.before(AUTO), 0, word = "Caught!"))
        assertEquals(0, fell[AUTO].influence)
        assertEquals(emptyList<Laid>(), fell.laid)
    }

    @Test
    fun falloutStaysWithWhoeverPlaysAfterTheFirstToBeNuked() {
        val hit = table().drawn(Event.FALLOUT).onTurn(AUTO).does(AUTO, Action.NUKE, DEMO).passing(5)

        assertEquals(CORP, hit.lies(Event.FALLOUT)?.before)
        assertEquals("produces 2, and discards 1", 11, hit.onTurn(CORP).does(CORP, Action.PRODUCE)[CORP].resources)
        assertEquals("only the first time", CORP, hit.onTurn(AUTO).does(AUTO, Action.NUKE, THEO).passing(5).lies(Event.FALLOUT)?.before)
    }

    @Test
    fun hiddenTokensShowWhenTheyAreGoneFor() {
        for ((event, token, action) in listOf(Triple(Event.ADMIT_NOTHING, RESOURCE, Action.INVADE), Triple(Event.DENY_EVERYTHING, INFLUENCE, Action.PROPAGANDIZE))) {
            val hidden = table().drawn(event)
            assertTrue(hidden.isHidden(DEMO, token))
            assertFalse(hidden.isHidden(DEMO, Token.entries.single { it != token }))

            val shown = hidden.onTurn(AUTO).does(AUTO, action, DEMO)
            assertFalse(shown.isHidden(DEMO, token))
            assertTrue("only for a while", shown.passing(6).isHidden(DEMO, token))
        }

        val account = table().drawn(Event.OFFSHORE_ACCOUNT)
        assertEquals(listOf(AUTO, AUTO), Token.entries.flatMap { token -> account.living.filter { account.isHidden(it, token) } })
    }

    @Test
    fun whoeverHidesNothingHasNothingTakenFromThem() {
        val taking = table().having(DEMO, resources = 0).drawn(Event.ADMIT_NOTHING).drawn(Event.MANIFEST_DESTINY)
        val tried = taking.hands(AUTO, RESOURCE, 1, DEMO)

        assertEquals("still six to take", 6, (tried.asks.last() as Ask.Tokens).owed[AUTO])
        assertTrue(tried.moves(AUTO).none { it is Move.Play && it.from == WereDoomed.tokens(DEMO, RESOURCE) })
    }

    @Test
    fun machinesRiseWithTwenty() = assertEquals(30, table().drawn(Event.RISE_OF_THE_MACHINES).project)

    @Test
    fun inAnarchyEveryoneTradesForAnotherCivilization() {
        val trading = table().drawn(Event.ANARCHY)
        assertTrue(trading.stage is Stage.Trade)

        val some = trading.points(AUTO, DEMO).points(DEMO, AUTO)
        assertEquals(listOf(Civilization.DEMOCRACY, Civilization.AUTOCRACY), some.civilizations.take(2))
        assertTrue(some.stage is Stage.Trade)

        val all = some.points(CORP, THEO).points(THEO, CORP).points(TECH, AUTO).points(AUTO, TECH)
        assertEquals(Stage.Act(AUTO, AUTO), all.stage)

        val late = trading.passing(21)
        assertEquals("else each goes left", trading.civilizations.last(), late.civilizations.first())
        assertTrue(late.stage is Stage.Act)
    }

    @Test
    fun whoeverLaysDownTheirArmsGetsThemBackForSix() {
        val laid = table().drawn(Event.FAREWELL_TO_ARMS).allPoint(DEMO)
        assertFalse(laid.can(DEMO, Action.INVADE) || laid.can(DEMO, Action.NUKE))

        fun given(many: Int) = laid.copy(stage = Stage.Contribute(), given = List(5) { 0 }).makes(DEMO, WereDoomed.contributing(many)).passing(5)
        assertTrue(given(5).isBefore(DEMO, Event.FAREWELL_TO_ARMS))
        assertFalse(given(6).isBefore(DEMO, Event.FAREWELL_TO_ARMS))
    }

    @Test
    fun hellIsPassedAroundAndComesBack() {
        val passed = table().drawn(Event.BUREAUCRATIC_HELL)
        val order = listOf(AUTO to DEMO, DEMO to THEO, THEO to THEO, THEO to CORP, CORP to DEMO, DEMO to TECH, TECH to AUTO)
        // The first is their left neighbor, who has it from the start
        val back = order.drop(1).fold(passed) { state, (from, to) -> state.points(from, to) }

        assertEquals(emptyList<Ask>(), back.asks)
    }

    @Test
    fun aChainReactionHitsBothNeighbors() {
        val hit = table().drawn(Event.CHAIN_REACTION).points(AUTO, AUTO)
        assertEquals(mapOf(DEMO to 2, TECH to 2, AUTO to 6), (hit.asks.last() as Ask.Tokens).owed)

        val done = hit.hands(AUTO, RESOURCE, 6).hands(DEMO, INFLUENCE, 2).hands(TECH, INFLUENCE, 1).hands(TECH, RESOURCE, 1)
        assertEquals(listOf(Purse(4, 10), Purse(10, 8), Purse(9, 9)), listOf(done[AUTO], done[DEMO], done[TECH]))
        assertEquals(emptyList<Ask>(), done.asks)
    }

    @Test
    fun onlyCorporatocraciesPropagandizeAfterATakeoverAndTheyBuyVotes() {
        val taken = table().drawn(Event.CORPORATE_TAKEOVER)
        assertEquals(listOf(CORP), taken.living.filter { taken.can(it, Action.PROPAGANDIZE) })

        val voted = taken.drawn(Event.FAREWELL_TO_ARMS).run { (asks.last() as Ask.Pick).of.fold(this) { state, seat -> state.points(seat, DEMO) } }
        val bought = voted.points(CORP, THEO)
        assertEquals(9, bought[CORP].resources)
        assertTrue(bought.passing(5).isBefore(THEO, Event.FAREWELL_TO_ARMS))
        assertTrue(voted.moves(THEO).none { it is Move.Point })
    }

    @Test
    fun inAColdWarTheRoundEndsWithAVote() {
        val cold = table().drawn(Event.COLD_WAR)
        assertFalse(cold.can(AUTO, Action.INVADE) || cold.can(AUTO, Action.NUKE))

        val voting = cold.everyone.fold(cold) { state, seat -> state.does(seat, Action.PRODUCE) }
        val won = voting.allPoint(THEO)
        assertEquals(THEO, won.coin)
        assertEquals("without the Influence of a contribution", 10, won[THEO].influence)
        assertEquals(Stage.Draw, won.stage)
        assertTrue("for one round", won.copy(stage = Stage.Resolve).goingOn().can(AUTO, Action.INVADE))
    }

    @Test
    fun aCommitteeLeavesSomeoneBehind() {
        val left = table().drawn(Event.DEATH_BY_COMMITTEE).allPoint(DEMO)

        assertEquals(listOf(40, 20), listOf(left.project, left[DEMO].resources))
        assertEquals(DEMO, left.coin)
        assertFalse(DEMO in left.having(DEMO, influence = 50).copy(project = 130).boarded().seated)
    }

    @Test
    fun aidIsARaceForAllThatSomeoneHas() {
        val racing = table().having(DEMO, 1, 1).dealt(Event.SABOTAGE, DEMO).drawn(Event.HUMANITARIAN_AID).points(AUTO, DEMO)
        assertTrue(GAME.isContested(racing))
        assertTrue(racing.moves(DEMO).none { it is Move.Play && it.from.seat == DEMO })

        val bare = racing.hands(THEO, RESOURCE, 1, DEMO).hands(CORP, INFLUENCE, 1, DEMO).makes(TECH, Move.PointAt(WereDoomed.held(DEMO), 0))
        assertEquals(listOf(11, 11), listOf(bare[THEO].resources, bare[CORP].influence))
        assertEquals(listOf(Event.SABOTAGE), bare.hands[TECH.index])
        assertEquals(emptyList<Ask>(), bare.asks)
    }

    @Test
    fun electionsNeedEveryoneAndMayBeThoughtBetterOf() {
        val electing = table().drawn(Event.ELECT_PROJECT_HEAD)
        val split = listOf(DEMO, CORP, THEO, TECH).fold(electing.points(AUTO, AUTO)) { state, seat -> state.points(seat, DEMO) }
        assertTrue("not of one mind", split.passing(30).asks.last().let { it is Ask.Pick && it.outcome == null })

        val head = split.points(AUTO, DEMO).passing(2)
        assertEquals(listOf(0, 60), head.says(DEMO, "Keep it all").run { listOf(project, this[DEMO].resources) })
        assertEquals(listOf(50, 10), head.says(DEMO, "Return it").run { listOf(project, this[DEMO].resources) })

        assertEquals(listOf(50, 0, 0, 0, 0), table().drawn(Event.UNITED_FRONT).allPoint(AUTO).influence())
    }

    @Test
    fun whatIsDoneToOneCivilizationIsDoneToAllOfIt() {
        val godless = table(players = 9, project = 20).drawn(Event.THERE_IS_NO_GOD)
        assertEquals(listOf(THEO, Seat(8)), godless.living.filter { godless[it].resources == 16 })
        assertTrue(godless.copy(project = 130).boarded().seated.none { it == THEO || it == Seat(8) })

        val tampered = table().drawn(Event.GERRYMANDERING)
        assertEquals(listOf(10, 0, 10, 10, 10), tampered.influence())
        assertFalse(DEMO in tampered.voters)

        val uploaded = table().drawn(Event.SINGULARITY)
        assertEquals(20, uploaded[TECH].influence)
        assertFalse(TECH in uploaded.targets(AUTO, Action.NUKE))

        val dominated = table().drawn(Event.WORLD_DOMINATION)
        assertEquals(listOf(44, 16), listOf(dominated.project, dominated[AUTO].resources))
        assertEquals(15, dominated.onTurn(DEMO).does(DEMO, Action.INVADE, AUTO)[AUTO].resources)
        assertFalse("nor by napalm", dominated.onTurn(DEMO).dealt(Event.SMELL_OF_NAPALM, DEMO).does(DEMO, Action.INVADE, AUTO).canPlay(DEMO, Event.SMELL_OF_NAPALM))

        assertFalse(table().drawn(Event.NEO_LUDDISM).can(TECH, Action.PRODUCE))
        assertEquals(10, table().drawn(Event.RELIABLE_SOURCES).onTurn(AUTO).does(AUTO, Action.INDOCTRINATE)[AUTO].influence)
    }

    @Test
    fun aRevolutionGivesDemocraciesEverything() {
        val risen = listOf(AUTO, CORP, THEO, TECH).fold(table().drawn(Event.REVOLUTION)) { state, seat -> state.points(seat, DEMO) }

        assertEquals(listOf(0, 50, 0, 0, 0), risen.influence())
        val outvoted = listOf(AUTO, CORP, THEO, TECH).fold(risen.drawn(Event.DEATH_BY_COMMITTEE).points(DEMO, AUTO)) { state, seat -> state.points(seat, if (seat == TECH) DEMO else CORP) }
        assertTrue("four against three", outvoted.passing(2).isBefore(AUTO, Event.DEATH_BY_COMMITTEE))
    }

    @Test
    fun aBoycottedCorporatocracyGivesFiveAway() {
        val giving = table().drawn(Event.BOYCOTT)
        val given = giving.hands(CORP, RESOURCE, 3, AUTO).hands(CORP, INFLUENCE, 2, TECH)

        assertEquals(listOf(Purse(7, 8), Purse(13, 10), Purse(10, 12)), listOf(given[CORP], given[AUTO], given[TECH]))
        assertFalse(given.can(CORP, Action.PROPAGANDIZE))
        assertTrue(given.can(AUTO, Action.PROPAGANDIZE))
    }

    @Test
    fun whoeverHoldsTheCoinWinsNothingByATinfoilHat() {
        fun won(state: DoomedState) = state.copy(stage = Stage.Contribute(), given = List(5) { 0 }).makes(DEMO, WereDoomed.contributing(1)).passing(5)

        assertEquals(11, won(table())[DEMO].influence)
        assertEquals(10, won(table().drawn(Event.TINFOIL_HATS))[DEMO].influence)
    }

    @Test
    fun whatHappensInTheRoomIsSaidByThePlayers() {
        assertEquals(13, table().drawn(Event.GLADIATORIAL_COMBAT).points(AUTO, DEMO).points(CORP, DEMO)[DEMO].influence)
        assertEquals(16, table().drawn(Event.RICH_GET_RICHER).points(CORP, THEO)[THEO].resources)
        assertEquals(15, table().drawn(Event.SYCOPHANTS).points(AUTO, THEO)[THEO].influence)
        assertEquals(36, table().everyone.fold(table().drawn(Event.SATELLITE_NETWORK)) { state, seat -> state.says(seat, if (seat < THEO) "Caught it" else "Dropped it") }.project)
        assertEquals(13, listOf(DEMO, CORP, THEO, TECH).fold(table().drawn(Event.TOUCHING_SPEECH)) { state, seat -> state.says(seat, if (seat == DEMO) "No" else "Yes") }[AUTO].influence)

        val anthems = table().drawn(Event.SONG_OF_MY_PEOPLE)
        assertFalse("nobody votes for their own", Move.Point(DEMO) in anthems.moves(DEMO))
        assertEquals(15, listOf(DEMO, CORP, THEO, TECH).fold(anthems.points(AUTO, TECH)) { state, seat -> state.points(seat, AUTO) }.passing(2)[AUTO].influence)

        val stare = table().having(THEO, 20, 5).having(CORP, 9, 13).drawn(Event.STARE_DOWN).points(DEMO, THEO)
        assertEquals(listOf(Purse(29, 18), Purse()), listOf(stare[CORP], stare[THEO]))
    }

    private operator fun Seat.compareTo(other: Seat) = index.compareTo(other.index)

    @Test
    fun aReaderIsBribedWithTokens() {
        val reading = table().run { copy(deck = listOf(Event.FILIBUSTER) + (deck - Event.FILIBUSTER), stage = Stage.Draw) }.makes(AUTO, WereDoomed.draw)
        val bribed = reading.makes(DEMO, Move.Play(WereDoomed.tokens(DEMO, RESOURCE), listOf(9), WereDoomed.tokens(AUTO, RESOURCE)))

        assertEquals(listOf(11, 9), listOf(bribed[AUTO].resources, bribed[DEMO].resources))
        assertTrue("nor is a long read counted down", WereDoomed.countDown !in bribed.moves(DEMO))
        assertTrue(bribed.makes(AUTO, WereDoomed.finish).asks.isEmpty())
    }

    @Test
    fun aShortageCostsOneOfWhatIsProduced() =
        assertEquals(12, table().drawn(Event.SHORTAGE).points(AUTO, TECH).onTurn(TECH).does(TECH, Action.PRODUCE)[TECH].resources)

    @Test
    fun terrorGoesOnUntilTheCoinIsCalled() {
        var state = table().drawn(Event.TERROR_CAMPAIGN)
        val hit = mutableListOf<Seat>()

        while (state.asks.lastOrNull() is Ask.Pick) {
            val next = listOf(DEMO, CORP).first { Move.Point(it) in state.moves(AUTO) }
            assertTrue("another player", next != hit.lastOrNull())
            hit += next
            state = state.points(AUTO, next).says(AUTO, "Eagle")
        }
        assertEquals(mapOf(hit.last() to 6), (state.asks.last() as Ask.Tokens).owed)
    }

    @Test
    fun inTheNextRoundWithoutActionsEveryoneContributesAtOnce() {
        val next = table().drawn(Event.LAISSEZ_FAIRE)

        assertTrue(next.stage is Stage.Contribute)
        assertTrue(next.nextRound().stage is Stage.Act)
    }

    @Test
    fun inAScrambleEachActsForTheirLeftNeighbor() {
        val next = table().drawn(Event.SCRAMBLE, by = DEMO)

        assertEquals("Democracy sits to the left of Autocracy", AUTO, next.chooser(DEMO))
        assertEquals(TECH, next.chooser(AUTO))
        assertEquals(12, next.does(AUTO, Action.PRODUCE)[DEMO].resources)
    }

    @Test
    fun destinyIsManifestForSixAtMost() {
        val taken = table().drawn(Event.MANIFEST_DESTINY).hands(AUTO, RESOURCE, 2, DEMO).hands(AUTO, INFLUENCE, 1, THEO).says(AUTO, "Done")

        assertEquals(Purse(12, 11), taken[AUTO])
        assertEquals(emptyList<Ask>(), taken.asks)
    }

    @Test
    fun maraudersMoveOnAfterEveryRoundOfActions() {
        val next = table().drawn(Event.MARAUDERS)
        val raided = next.everyone.fold(next) { state, seat -> state.does(seat, Action.INDOCTRINATE) }

        assertEquals(listOf(10, 8, 10, 10, 10), raided.resources())
        assertEquals(DEMO, raided.lies(Event.MARAUDERS)?.before)
    }

    @Test
    fun inANuclearZoneEachIsAskedCounterclockwise() {
        var state = table(project = 20).drawn(Event.NUCLEAR_ZONE, by = CORP)
        val asked = generateSequence {
            (state.asks.lastOrNull() as? Ask.Pick)?.of?.single()?.also { state = state.says(it, if (it == THEO) "Leave it" else "Take 8") }
        }.toList()

        assertEquals(listOf(DEMO, AUTO, TECH, THEO, CORP), asked)
        assertEquals("until it is empty", listOf(18, 18, 10, 10, 14), state.resources())
    }

    @Test
    fun theReptiliansPlayAlong() {
        val here = table().drawn(Event.REPTILIAN_OVERLORDS, by = DEMO)
        val lizards = here.reptilians
        assertEquals(5, here[lizards].influence)
        assertEquals(List(5) { 9 }, here.influence())

        assertTrue(lizards in here.targets(AUTO, Action.NUKE) && lizards in here.targets(AUTO, Action.PROPAGANDIZE) && lizards !in here.targets(AUTO, Action.INVADE))
        val theirs = here.does(DEMO, Action.PRODUCE)
        assertEquals("left of whoever drew them", Stage.Act(lizards, DEMO), theirs.stage)
        assertEquals(6, theirs.passing(1)[lizards].influence)
        assertEquals(Stage.Act(CORP, DEMO), theirs.passing(1).stage)
        assertEquals("The Reptilians gain 1 Influence", theirs.passing(1).notice?.text)
        val gone = here.onTurn(AUTO).does(AUTO, Action.NUKE, lizards).passing(5)
        assertEquals(null, gone.lies(Event.REPTILIAN_OVERLORDS))
        assertEquals("The Reptilians are eliminated", gone.notice?.text)
        assertEquals("can have a seat", listOf(lizards), here.having(lizards, influence = 20).copy(project = 40).boarded().seated)
    }

    @Test
    fun theIntelligenceNukesWhoeverHasTheMostInfluence() {
        val here = table().having(THEO, influence = 15).drawn(Event.ARTIFICIAL_INTELLIGENCE, by = DEMO)
        assertEquals(listOf(42, 8), listOf(here.project, here[here.ai].resources))
        assertTrue(here.ai !in here.targets(AUTO, Action.PROPAGANDIZE))

        val turn = here.onTurn(AUTO).does(AUTO, Action.PRODUCE)
        assertEquals("right of whoever drew it", Stage.Act(here.ai, AUTO), turn.stage)
        val launched = turn.passing(1)
        assertEquals(Ask.Falling(here.ai, THEO), launched.asks.single())
        assertFalse(THEO in launched.passing(5).living)

        val poor = turn.having(here.ai, resources = 7).passing(1)
        assertEquals(listOf(40, 9), listOf(poor.project, poor[here.ai].resources))
        assertEquals("nor in a Cold War", emptyList<Ask>(), turn.copy(laid = turn.laid + Laid(Event.COLD_WAR, AUTO, turn.round - 1)).passing(1).asks)
    }

    @Test
    fun blameIsWorthTenToWhoeverNukesThem() {
        val nuked = table().drawn(Event.BLAME).points(AUTO, DEMO).onTurn(THEO).does(THEO, Action.NUKE, DEMO).passing(5)

        assertEquals(20, nuked[THEO].influence)
        assertFalse(nuked.isUp(Event.BLAME))
    }

    @Test
    fun aRebootCancelsAsManyEventsAsItsReaderPaysFor() {
        val table = table().drawn(Event.INFLATION).drawn(Event.CHAOS).drawn(Event.MAX_CAPACITY).drawn(Event.SYSTEM_REBOOT)
        val rebooted = table.makes(AUTO, Move.PointAt(WereDoomed.inForce, 0)).makes(AUTO, Move.PointAt(WereDoomed.inForce, 1)).says(AUTO, "Done")

        assertEquals(listOf(Event.CHAOS), rebooted.laid.map { it.event })
        assertEquals(40, rebooted.project)
    }

    @Test
    fun theRighteousRiseWhileThereIsEnough() {
        val risen = table(players = 9, project = 15).drawn(Event.RAPTURE)
        val both = risen.says(THEO, "Rise").says(Seat(8), "Rise")

        assertEquals(5, both.project)
        assertEquals("the first from its reader on", listOf(THEO), both.everyone.filter { both.fates[it.index] == Fate.AWAY })
    }

    @Test
    fun theSleepingGiantTakesTwoAlong() {
        val nuked = table().drawn(Event.SLEEPING_GIANT).onTurn(AUTO).does(AUTO, Action.NUKE, DEMO).passing(5)
        assertFalse(DEMO in nuked.says(DEMO, "Stay dead").living)

        val risen = nuked.says(DEMO, "Rise").points(DEMO, AUTO).points(DEMO, TECH)
        assertEquals(listOf(DEMO, CORP, THEO), risen.living)
        assertEquals(Purse(), risen[DEMO])
        assertFalse(risen.isUp(Event.SLEEPING_GIANT))
    }

    @Test
    fun whoeverIsTooBigToFailIsBailedOutWithNothing() {
        val big = table().drawn(Event.TOO_BIG_TO_FAIL).allPoint(DEMO).onTurn(DEMO)
        assertTrue(WereDoomed.bailOut !in big.moves(DEMO))

        val broke = big.having(DEMO, resources = 0).makes(DEMO, WereDoomed.bailOut)
        assertEquals(listOf(44, 6), listOf(broke.project, broke[DEMO].resources))
        assertEquals("and then acts", Stage.Act(DEMO, DEMO), broke.stage)
    }

    @Test
    fun sixTrickleDownAsFarAsTheirReaderLetsThem() {
        val given = table().drawn(Event.TRICKLE_DOWN).hands(AUTO, RESOURCE, 2, DEMO).says(AUTO, "Done")

        assertEquals(listOf(44, 14, 12), listOf(given.project, given[AUTO].resources, given[DEMO].resources))
    }

    @Test
    fun theVisitorsAreFriendlyOrNot() {
        val outcomes = (0..9).map { chance ->
            val met = table().copy(chances = chance).drawn(Event.WE_COME_IN_PEACE).allPoint(DEMO).says(DEMO, "Rocket")

            Triple(DEMO in met.living, met.project, met[DEMO].resources)
        }

        assertEquals(setOf(Triple(true, 50, 18), Triple(false, 40, 0)), outcomes.toSet())
    }

    @Test
    fun historyRepeatsWithAnotherEvent() {
        val again = table().run { copy(deck = listOf(Event.HISTORY_REPEATS) + (deck - Event.HISTORY_REPEATS), stage = Stage.Draw) }.makes(AUTO, WereDoomed.draw).makes(AUTO, WereDoomed.finish)

        assertTrue(again.hands[AUTO.index].isNotEmpty() || again.asks.isNotEmpty() || again.laid.isNotEmpty())
    }

    @Test
    fun aFingerOnTheButtonAvengesOrTakesFromTheProject() {
        fun pressed(event: Event) = table().drawn(event).run { makes(AUTO, Move.Touch(WereDoomed.button(event), 0, isDown = true)) }

        val both = pressed(Event.MUTUALLY_ASSURED_DESTRUCTION).onTurn(THEO).does(THEO, Action.NUKE, AUTO).passing(5)
        assertEquals(listOf(DEMO, CORP, TECH), both.living)

        val demanding = pressed(Event.TERRORIST_DEMANDS)
        assertEquals(39, demanding.makes(AUTO, WereDoomed.demanding(10)).makes(AUTO, WereDoomed.demanding(1)).project)
        val gone = demanding.makes(AUTO, Move.Touch(WereDoomed.button(Event.TERRORIST_DEMANDS), 0, isDown = false))
        assertFalse(gone.isUp(Event.TERRORIST_DEMANDS))
        assertTrue("and nothing worse", AUTO in gone.living)
    }

    @Test
    fun aRoomCardIsDealtOnlyWhereTheHouseRuleSaysSo() {
        assertEquals(96, GAME.start(4, Rules.DEFAULT, 1).deck.size)
        assertEquals(78, GAME.start(4, Rules.DEFAULT.with(WereDoomed.inRoom, false), 1).deck.size)
    }
}
